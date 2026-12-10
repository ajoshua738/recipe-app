package com.ajoshua.recipeexplorer.feature.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ajoshua.recipeexplorer.core.model.AppResult
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.core.network.ConnectivityObserver
import com.ajoshua.recipeexplorer.data.RecipeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RecipesViewModel @Inject constructor(
    private val repository: RecipeRepository,
    private val connectivity: ConnectivityObserver,
) : ViewModel() {

    private val refreshState = MutableStateFlow<RequestState>(RequestState.Loading)
    private val appendState = MutableStateFlow<RequestState>(RequestState.Idle)

    private var refreshJob: Job? = null

    private val _events = Channel<RecipesEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<RecipesUiState> = combine(
        repository.observeFeed(),
        repository.observeFeedMeta(),
        refreshState,
        appendState,
        connectivity.isOnline,
        ::reduceFeed,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), RecipesUiState())

    init {
        viewModelScope.launch {
            val hasCache = repository.observeFeed().first().isNotEmpty()
            // Offline with a cache: show it and wait for the connection instead of failing.
            if (hasCache && !connectivity.isOnline.value) refreshState.value = RequestState.Idle
            else refresh(userInitiated = false)
        }
        viewModelScope.launch {
            connectivity.isOnline.drop(1).filter { it }.collect { refresh(userInitiated = false) }
        }
    }

    fun refresh(userInitiated: Boolean = true) {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            refreshState.value = RequestState.Loading
            when (val result = repository.refreshFeed()) {
                is AppResult.Success -> {
                    refreshState.value = RequestState.Idle
                    appendState.value = RequestState.Idle
                }
                is AppResult.Failure -> {
                    refreshState.value = RequestState.Failed(result.error)
                    // With a cache on screen the failure is a snackbar; offline, the banner already says so.
                    val hasCache = repository.observeFeed().first().isNotEmpty()
                    if (hasCache && (userInitiated || connectivity.isOnline.value)) {
                        _events.send(RecipesEvent.RefreshFailed(result.error))
                    }
                }
            }
        }
    }

    /** Called as the list nears its end. After a failure it waits for [retryLoadMore]. */
    fun loadMore() {
        if (appendState.value is RequestState.Failed) return
        fetchNextPage()
    }

    fun retryLoadMore() = fetchNextPage()

    private fun fetchNextPage() {
        if (appendState.value == RequestState.Loading || refreshJob?.isActive == true) return
        val state = uiState.value
        val total = state.total ?: return
        if (state.recipes.size >= total) return
        viewModelScope.launch {
            appendState.value = RequestState.Loading
            appendState.value = when (val result = repository.loadNextFeedPage()) {
                is AppResult.Success -> RequestState.Idle
                is AppResult.Failure -> RequestState.Failed(result.error)
            }
        }
    }

    fun toggleBookmark(recipe: Recipe) {
        viewModelScope.launch { repository.setBookmarked(recipe.id, !recipe.isBookmarked) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
