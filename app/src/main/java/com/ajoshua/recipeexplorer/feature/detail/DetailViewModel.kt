package com.ajoshua.recipeexplorer.feature.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.data.RecipeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

sealed interface DetailUiState {
    data object Loading : DetailUiState
    /** Not in the local database (e.g. cleaned up long after it was opened). */
    data object Missing : DetailUiState
    data class Loaded(val recipe: Recipe, val cook: CookState) : DetailUiState
}

sealed interface DetailEvent {
    data object Saved : DetailEvent
    data class Removed(val savedAt: Long) : DetailEvent
    data object StartedCooking : DetailEvent
    /** Removing the bookmark mid-cook would clear these ticks, so ask first. */
    data class ConfirmStopCooking(val ticks: Int) : DetailEvent
    data object StoppedCooking : DetailEvent
    data class Completed(val times: Int, val ticks: Int) : DetailEvent
    /** A later step was tapped; [stepNumber] (1-based) is the one to do first. */
    data class DoStepFirst(val stepNumber: Int) : DetailEvent
}

/** Reads one recipe and its cook from Room: details never need the network, so they work offline. */
@HiltViewModel
class DetailViewModel @Inject constructor(
    private val repository: RecipeRepository,
    savedState: SavedStateHandle,
) : ViewModel() {

    private val recipeId: Int = savedState[KEY_ID] ?: -1

    // Ticks are written one at a time, each read fresh from Room, so fast taps are never lost.
    private val cookLock = Mutex()

    private val _events = Channel<DetailEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<DetailUiState> = combine(
        repository.observeRecipe(recipeId),
        repository.observeCookProgress(recipeId),
        repository.observeCompletion(recipeId),
    ) { recipe, progress, completion ->
        if (recipe == null) DetailUiState.Missing else DetailUiState.Loaded(recipe, cookState(recipe, progress, completion))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DetailUiState.Loading)

    fun toggleBookmark() {
        val loaded = uiState.value as? DetailUiState.Loaded ?: return
        val recipe = loaded.recipe
        val cook = loaded.cook
        viewModelScope.launch {
            if (recipe.isBookmarked && cook is CookState.Cooking) {
                _events.send(DetailEvent.ConfirmStopCooking(cook.doneCount))
                return@launch
            }
            val time = repository.setBookmarked(recipe.id, !recipe.isBookmarked)
            _events.send(if (recipe.isBookmarked) DetailEvent.Removed(time) else DetailEvent.Saved)
        }
    }

    fun undoRemove(savedAt: Long) {
        viewModelScope.launch { repository.setBookmarked(recipeId, true, savedAt) }
    }

    fun confirmStopCooking() {
        viewModelScope.launch {
            cookLock.withLock {
                repository.stopCooking(recipeId)
                repository.setBookmarked(recipeId, false)
            }
            _events.send(DetailEvent.StoppedCooking)
        }
    }

    fun startCooking() {
        val cook = (uiState.value as? DetailUiState.Loaded)?.cook as? CookState.Ready ?: return
        if (!cook.hasAnythingToTick) return
        viewModelScope.launch {
            cookLock.withLock { repository.startCooking(recipeId) }
            _events.send(DetailEvent.StartedCooking)
        }
    }

    fun toggleIngredient(index: Int) = updateCook { it.tickIngredient(index) }

    fun toggleStep(index: Int) = updateCook(
        refused = { cook -> cook.nextStep?.takeIf { index > it }?.let { DetailEvent.DoStepFirst(it + 1) } },
    ) { it.tickStep(index) }

    private fun updateCook(
        refused: (CookState.Cooking) -> DetailEvent? = { null },
        change: (CookState.Cooking) -> CookState.Cooking?,
    ) {
        viewModelScope.launch {
            cookLock.withLock {
                val recipe = repository.observeRecipe(recipeId).first() ?: return@withLock
                val current = cookState(
                    recipe,
                    repository.observeCookProgress(recipeId).first(),
                    repository.observeCompletion(recipeId).first(),
                ) as? CookState.Cooking ?: return@withLock
                val next = change(current)
                if (next == null) {
                    refused(current)?.let { _events.send(it) }
                    return@withLock
                }
                if (next.isComplete) {
                    val completion = repository.completeCooking(recipeId)
                    _events.send(DetailEvent.Completed(completion.times, next.total))
                } else {
                    repository.saveCookProgress(next.toProgress(recipeId))
                }
            }
        }
    }

    private companion object {
        const val KEY_ID = "recipeId"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
