package com.ajoshua.recipeexplorer.feature.bookmarks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ajoshua.recipeexplorer.core.model.Recipe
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

/** [recipes] is null until Room answers, so the empty state never flashes on open. */
data class BookmarksUiState(val recipes: List<Recipe>? = null)

data class BookmarkRemoved(val recipeId: Int, val name: String, val savedAt: Long)

@HiltViewModel
class BookmarksViewModel @Inject constructor(
    private val repository: RecipeRepository,
) : ViewModel() {

    val uiState: StateFlow<BookmarksUiState> = repository.observeBookmarks()
        .map { BookmarksUiState(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), BookmarksUiState())

    private val _removed = Channel<BookmarkRemoved>(Channel.BUFFERED)
    val removed = _removed.receiveAsFlow()

    fun remove(recipe: Recipe) {
        viewModelScope.launch {
            val savedAt = repository.setBookmarked(recipe.id, bookmarked = false)
            _removed.send(BookmarkRemoved(recipe.id, recipe.name, savedAt))
        }
    }

    /** Puts it back with its old time, so it lands where it was. */
    fun undo(removed: BookmarkRemoved) {
        viewModelScope.launch { repository.setBookmarked(removed.recipeId, true, removed.savedAt) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
