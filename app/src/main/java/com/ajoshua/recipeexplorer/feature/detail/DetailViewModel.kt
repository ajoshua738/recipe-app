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
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface DetailUiState {
    data object Loading : DetailUiState
    /** Not in the local database (e.g. cleaned up long after it was opened). */
    data object Missing : DetailUiState
    data class Loaded(val recipe: Recipe, val checked: Set<Int>) : DetailUiState
}

sealed interface DetailEvent {
    data object Saved : DetailEvent
    data class Removed(val savedAt: Long) : DetailEvent
}

/** Reads one recipe from Room: details never need the network, so they work offline. */
@HiltViewModel
class DetailViewModel @Inject constructor(
    private val repository: RecipeRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val recipeId: Int = savedState[KEY_ID] ?: -1
    private val checked = savedState.getStateFlow(KEY_CHECKED, arrayListOf<Int>())

    private val _events = Channel<DetailEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<DetailUiState> =
        combine(repository.observeRecipe(recipeId), checked) { recipe, ticked ->
            if (recipe == null) DetailUiState.Missing else DetailUiState.Loaded(recipe, ticked.toSet())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DetailUiState.Loading)

    /** Ticks are a cooking aid for this visit, kept across rotation and process death. */
    fun toggleIngredient(index: Int) {
        val current = checked.value
        savedState[KEY_CHECKED] = ArrayList(if (index in current) current - index else current + index)
    }

    fun toggleBookmark() {
        val recipe = (uiState.value as? DetailUiState.Loaded)?.recipe ?: return
        viewModelScope.launch {
            val time = repository.setBookmarked(recipe.id, !recipe.isBookmarked)
            _events.send(if (recipe.isBookmarked) DetailEvent.Removed(time) else DetailEvent.Saved)
        }
    }

    fun undoRemove(savedAt: Long) {
        viewModelScope.launch { repository.setBookmarked(recipeId, true, savedAt) }
    }

    private companion object {
        const val KEY_ID = "recipeId"
        const val KEY_CHECKED = "checked"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
