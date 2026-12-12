package com.ajoshua.recipeexplorer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ajoshua.recipeexplorer.data.RecipeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** App-wide UI state: the bookmark count on the tab, and a search handed to the Recipes tab. */
@HiltViewModel
class MainViewModel @Inject constructor(repository: RecipeRepository) : ViewModel() {
    val bookmarkCount: StateFlow<Int> = repository.observeBookmarkCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _pendingSearch = MutableStateFlow<String?>(null)
    val pendingSearch: StateFlow<String?> = _pendingSearch

    fun requestSearch(query: String) {
        _pendingSearch.value = query
    }

    fun consumeSearch() {
        _pendingSearch.value = null
    }
}
