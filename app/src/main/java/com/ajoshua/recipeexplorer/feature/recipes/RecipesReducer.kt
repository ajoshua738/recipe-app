package com.ajoshua.recipeexplorer.feature.recipes

import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.data.FeedMeta

/** Pure: everything the list shows, worked out from the cache and request states. */
fun reduceFeed(
    feed: List<Recipe>,
    meta: FeedMeta?,
    refresh: RequestState,
    append: RequestState,
    online: Boolean,
): RecipesUiState {
    val hasMore = meta == null || feed.size < meta.total
    val screen = when {
        feed.isNotEmpty() -> Screen.Content
        refresh is RequestState.Failed -> Screen.Error(refresh.error)
        meta != null && refresh is RequestState.Idle -> Screen.Empty
        else -> Screen.Skeleton
    }
    val footer = when {
        feed.isEmpty() -> Footer.None
        append is RequestState.Failed -> Footer.Error(append.error)
        hasMore -> Footer.Loading
        else -> Footer.End(meta?.total ?: feed.size)
    }
    return RecipesUiState(
        recipes = feed,
        screen = screen,
        footer = footer,
        isRefreshing = refresh is RequestState.Loading && feed.isNotEmpty(),
        isOffline = !online && feed.isNotEmpty(),
        total = meta?.total,
        savedAt = meta?.lastRefreshedAt,
    )
}
