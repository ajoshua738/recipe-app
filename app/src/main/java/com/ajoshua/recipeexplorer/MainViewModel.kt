package com.ajoshua.recipeexplorer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ajoshua.recipeexplorer.data.RecipeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** App-wide UI state: the bookmark count on the tab. */
@HiltViewModel
class MainViewModel @Inject constructor(repository: RecipeRepository) : ViewModel() {
    val bookmarkCount: StateFlow<Int> = repository.observeBookmarkCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
}
