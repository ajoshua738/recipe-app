package com.ajoshua.recipeexplorer.feature.bookmarks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.core.ui.RecipeCard
import com.ajoshua.recipeexplorer.feature.detail.cookingStatus
import com.ajoshua.recipeexplorer.data.RecipeRepository
import com.ajoshua.recipeexplorer.feature.recipes.LocalListControls
import com.ajoshua.recipeexplorer.feature.recipes.LocalListState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BookmarksUiState(val list: LocalListState = LocalListState()) {
    /** Every bookmark; null until Room answers, so the empty state never flashes on open. */
    val recipes: List<RecipeCard>? get() = list.all
}

data class BookmarkRemoved(val recipeId: Int, val name: String, val savedAt: Long)

@HiltViewModel
class BookmarksViewModel @Inject constructor(
    private val repository: RecipeRepository,
    savedState: SavedStateHandle,
) : ViewModel() {

    /** Search and filters over the bookmarks, on the device. */
    val controls = LocalListControls(savedState)

    private val cards = combine(repository.observeBookmarks(), repository.observeAllCookProgress()) { recipes, cooks ->
        val byId = cooks.associateBy { it.recipeId }
        recipes.map { RecipeCard(it, cookingStatus(it, byId[it.id])) }
    }

    val uiState: StateFlow<BookmarksUiState> = controls.state(cards)
        .map(::BookmarksUiState)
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
