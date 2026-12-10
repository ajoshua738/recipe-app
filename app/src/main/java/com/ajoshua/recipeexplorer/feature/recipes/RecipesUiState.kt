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
    data class Error(val error: AppError) : Screen
}

sealed interface Footer {
    data object None : Footer
    data object Loading : Footer
    data class Error(val error: AppError) : Footer
    data class End(val total: Int) : Footer
}

data class RecipesUiState(
    val recipes: List<Recipe> = emptyList(),
    val screen: Screen = Screen.Skeleton,
    val footer: Footer = Footer.None,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val total: Int? = null,
    val savedAt: Long? = null,
)

sealed interface RecipesEvent {
    data class RefreshFailed(val error: AppError) : RecipesEvent
}
