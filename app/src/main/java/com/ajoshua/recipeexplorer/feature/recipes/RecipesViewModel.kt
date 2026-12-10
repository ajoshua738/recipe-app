package com.ajoshua.recipeexplorer.feature.recipes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ajoshua.recipeexplorer.core.model.AppError
import com.ajoshua.recipeexplorer.core.model.AppResult
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.core.network.ConnectivityObserver
import com.ajoshua.recipeexplorer.data.RecipeRepository
import com.ajoshua.recipeexplorer.data.normalizeQuery
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class RecipesViewModel @Inject constructor(
    private val repository: RecipeRepository,
    private val connectivity: ConnectivityObserver,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val refreshState = MutableStateFlow<RequestState>(RequestState.Loading)
    private val appendState = MutableStateFlow<RequestState>(RequestState.Idle)
    private var refreshJob: Job? = null

    /** Raw text in the search field; survives process death. */
    val queryText: StateFlow<String> = savedState.getStateFlow(KEY_QUERY, "")
    private val search = MutableStateFlow<SearchState?>(null)
    private var searchPageJob: Job? = null

    private val _events = Channel<RecipesEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val feedState = combine(
        repository.observeFeed(),
        repository.observeFeedMeta(),
        refreshState,
        appendState,
        connectivity.isOnline,
        ::reduceFeed,
    )

    private val searchResults = search
        .map { it?.takeIf { s -> s.first == RequestState.Idle }?.ids }
        .distinctUntilChanged()
        .flatMapLatest { ids -> if (ids == null) flowOf(null) else repository.observeRecipes(ids) }

    /** Filters survive rotation and process death. */
    private val filters = combine(
        savedState.getStateFlow(KEY_DIFFICULTIES, arrayListOf<String>()),
        savedState.getStateFlow(KEY_MEAL_TYPES, arrayListOf<String>()),
    ) { difficulties, mealTypes -> FilterState(difficulties.toSet(), mealTypes.toSet()) }

    val uiState: StateFlow<RecipesUiState> =
        combine(feedState, search, searchResults, connectivity.isOnline, filters) { feed, s, results, online, f ->
            applyFilters(if (s == null) feed else reduceSearch(s, results, online), f)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), RecipesUiState())

    init {
        viewModelScope.launch {
            val hasCache = repository.observeFeed().first().isNotEmpty()
            // Offline with a cache: show it and wait for the connection instead of failing.
            if (hasCache && !connectivity.isOnline.value) refreshState.value = RequestState.Idle
            else refresh(userInitiated = false)
        }
        viewModelScope.launch {
            connectivity.isOnline.drop(1).filter { it }.collect { refreshFeed(userInitiated = false) }
        }
        viewModelScope.launch {
            // Wait for typing to pause; a new query cancels the older request (collectLatest).
            queryText
                .map(::normalizeQuery)
                .debounce { if (it == null) 0L else SEARCH_DEBOUNCE_MS }
                .distinctUntilChanged()
                .collectLatest { query ->
                    searchPageJob?.cancel()
                    if (query == null) search.value = null else runSearch(query)
                }
        }
    }

    fun onQueryChanged(text: String) {
        savedState[KEY_QUERY] = text
    }

    fun clearSearch() = onQueryChanged("")

    /** Pull-to-refresh and Try again: whatever is on screen is fetched again. */
    fun refresh(userInitiated: Boolean = true) {
        val s = search.value
        if (s == null) refreshFeed(userInitiated) else viewModelScope.launch { runSearch(s.query) }
    }

    private fun refreshFeed(userInitiated: Boolean) {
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
                    if (hasCache && search.value == null && (userInitiated || connectivity.isOnline.value)) {
                        _events.send(RecipesEvent.RefreshFailed(result.error))
                    }
                }
            }
        }
    }

    private suspend fun runSearch(query: String) {
        search.value = SearchState(query)
        if (!connectivity.isOnline.value) return searchOffline(query)
        when (val result = repository.search(query, skip = 0)) {
            is AppResult.Success -> search.value = SearchState(query, result.data.ids, result.data.total, RequestState.Idle)
            is AppResult.Failure ->
                if (result.error == AppError.NoInternet) searchOffline(query)
                else search.value = SearchState(query, first = RequestState.Failed(result.error))
        }
    }

    private suspend fun searchOffline(query: String) {
        val local = repository.searchOffline(query)
        search.value = SearchState(query, local.map { it.id }, local.size, RequestState.Idle, offline = true)
        if (local.isNotEmpty()) _events.send(RecipesEvent.SearchingOffline)
    }

    fun setFilters(state: FilterState) {
        savedState[KEY_DIFFICULTIES] = ArrayList(state.difficulties.sorted())
        savedState[KEY_MEAL_TYPES] = ArrayList(state.mealTypes.sorted())
    }

    fun toggleDifficulty(value: String) {
        val current = uiState.value.filters
        val next = if (value in current.difficulties) current.difficulties - value else current.difficulties + value
        setFilters(current.copy(difficulties = next))
    }

    fun clearFilters() = setFilters(FilterState())

    /** "Load 10 more" on the filter card: the one way to page while filters are on. */
    fun loadMoreForFilters() = retryLoadMore()

    /**
     * Called as the list nears its end. After a failure it waits for [retryLoadMore].
     * With filters on, paging is explicit so the filters stay on what's loaded.
     */
    fun loadMore() {
        if (uiState.value.filters.isActive) return
        val s = search.value
        if (s != null) {
            if (s.append !is RequestState.Failed) fetchNextSearchPage()
        } else if (appendState.value !is RequestState.Failed) {
            fetchNextFeedPage()
        }
    }

    fun retryLoadMore() {
        if (search.value != null) fetchNextSearchPage() else fetchNextFeedPage()
    }

    private fun fetchNextFeedPage() {
        if (appendState.value == RequestState.Loading || refreshJob?.isActive == true) return
        val state = uiState.value
        val total = state.total ?: return
        if (state.mode != Mode.FEED || state.loaded.size >= total) return
        viewModelScope.launch {
            appendState.value = RequestState.Loading
            appendState.value = when (val result = repository.loadNextFeedPage()) {
                is AppResult.Success -> RequestState.Idle
                is AppResult.Failure -> RequestState.Failed(result.error)
            }
        }
    }

    private fun fetchNextSearchPage() {
        val s = search.value ?: return
        if (s.offline || s.first != RequestState.Idle || s.append == RequestState.Loading || s.ids.size >= s.total) return
        searchPageJob = viewModelScope.launch {
            search.update { it?.copy(append = RequestState.Loading) }
            val result = repository.search(s.query, skip = s.ids.size)
            search.update { current ->
                if (current?.query != s.query) return@update current
                when (result) {
                    is AppResult.Success -> current.copy(
                        ids = (current.ids + result.data.ids).distinct(),
                        total = result.data.total,
                        append = RequestState.Idle,
                    )
                    is AppResult.Failure -> current.copy(append = RequestState.Failed(result.error))
                }
            }
        }
    }

    fun toggleBookmark(recipe: Recipe) {
        viewModelScope.launch { repository.setBookmarked(recipe.id, !recipe.isBookmarked) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val SEARCH_DEBOUNCE_MS = 300L
        const val KEY_QUERY = "query"
        const val KEY_DIFFICULTIES = "difficulties"
        const val KEY_MEAL_TYPES = "mealTypes"
    }
}
