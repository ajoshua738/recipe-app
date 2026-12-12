package com.ajoshua.recipeexplorer.feature.completed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.core.ui.CardStatus
import com.ajoshua.recipeexplorer.core.ui.RecipeCard
import com.ajoshua.recipeexplorer.data.RecipeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [cards] is null until Room answers, so the empty state never flashes on open. */
data class CompletedUiState(val cards: List<RecipeCard>? = null, val timesInTotal: Int = 0)

sealed interface CompletedEvent {
    data class Saved(val name: String) : CompletedEvent
    data class Unsaved(val recipeId: Int, val name: String, val savedAt: Long) : CompletedEvent
}

/** Every recipe cooked to the end, latest first. Removing a bookmark never removes it from here. */
@HiltViewModel
class CompletedViewModel @Inject constructor(
    private val repository: RecipeRepository,
) : ViewModel() {

    val uiState: StateFlow<CompletedUiState> = repository.observeCompleted()
        .map { list ->
            CompletedUiState(
                cards = list.map { RecipeCard(it.recipe, CardStatus.Completed(it.times)) },
                timesInTotal = list.sumOf { it.times },
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CompletedUiState())

    private val _events = Channel<CompletedEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun toggleBookmark(recipe: Recipe) {
        viewModelScope.launch {
            val time = repository.setBookmarked(recipe.id, !recipe.isBookmarked)
            _events.send(
                if (recipe.isBookmarked) CompletedEvent.Unsaved(recipe.id, recipe.name, time)
                else CompletedEvent.Saved(recipe.name),
            )
        }
    }

    fun undoUnsave(event: CompletedEvent.Unsaved) {
        viewModelScope.launch { repository.setBookmarked(event.recipeId, true, event.savedAt) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
