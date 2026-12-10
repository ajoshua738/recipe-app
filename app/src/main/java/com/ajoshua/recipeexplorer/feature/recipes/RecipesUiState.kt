package com.ajoshua.recipeexplorer.feature.recipes

import com.ajoshua.recipeexplorer.core.model.AppError
import com.ajoshua.recipeexplorer.core.model.Recipe

/** One network request's progress. */
sealed interface RequestState {
    data object Idle : RequestState
    data object Loading : RequestState
    data class Failed(val error: AppError) : RequestState
}

sealed interface Screen {
    data object Skeleton : Screen
    data object Content : Screen
    data object Empty : Screen
    data class NoResults(val query: String) : Screen
    data class NoMatches(val loaded: Int) : Screen
    data class Error(val error: AppError) : Screen
}

sealed interface Footer {
    data object None : Footer
    data object Loading : Footer
    data class Error(val error: AppError) : Footer
    data class End(val total: Int, val isSearch: Boolean = false) : Footer

    /** Filters on and more pages exist: explain that only loaded recipes are filtered. */
    data class FilterHint(val loaded: Int, val remaining: Int) : Footer
}

enum class Mode { FEED, SEARCH }

data class RecipesUiState(
    val mode: Mode = Mode.FEED,
    val recipes: List<Recipe> = emptyList(),
    val screen: Screen = Screen.Skeleton,
    val footer: Footer = Footer.None,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val total: Int? = null,
    val savedAt: Long? = null,
    val query: String? = null,
    val searchIsOffline: Boolean = false,
    val isAppending: Boolean = false,
    /** Everything loaded, before filters: the filter sheet counts from this. */
    val loaded: List<Recipe> = emptyList(),
    val filters: FilterState = FilterState(),
    val filterOptions: FilterOptions = FilterOptions(),
)

sealed interface RecipesEvent {
    data class RefreshFailed(val error: AppError) : RecipesEvent
    data object SearchingOffline : RecipesEvent
}

/** A running search: result ids in API order, the server's total and request progress. */
data class SearchState(
    val query: String,
    val ids: List<Int> = emptyList(),
    val total: Int = 0,
    val first: RequestState = RequestState.Loading,
    val append: RequestState = RequestState.Idle,
    val offline: Boolean = false,
)
