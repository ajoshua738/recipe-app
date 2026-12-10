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
        // Only when the server said zero: Room re-queries meta and feed separately, so for a
        // moment after a refresh the meta can say 50 while the feed is still empty.
        meta?.total == 0 && refresh is RequestState.Idle -> Screen.Empty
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
        isAppending = append == RequestState.Loading,
        isOffline = !online && feed.isNotEmpty(),
        total = meta?.total,
        savedAt = meta?.lastRefreshedAt,
    )
}

/** Pure: what the list shows while searching. */
fun reduceSearch(search: SearchState, results: List<Recipe>?, online: Boolean): RecipesUiState {
    val recipes = results.orEmpty()
    val screen = when {
        search.first is RequestState.Failed -> Screen.Error(search.first.error)
        search.first == RequestState.Loading || results == null -> Screen.Skeleton
        search.ids.isEmpty() -> Screen.NoResults(search.query)
        else -> Screen.Content
    }
    val footer = when {
        screen != Screen.Content -> Footer.None
        search.append is RequestState.Failed -> Footer.Error(search.append.error)
        search.ids.size < search.total -> Footer.Loading
        else -> Footer.End(search.total, isSearch = true)
    }
    return RecipesUiState(
        mode = Mode.SEARCH,
        recipes = recipes,
        screen = screen,
        footer = footer,
        isOffline = false,
        total = search.total,
        query = search.query,
        searchIsOffline = search.offline,
        isAppending = search.append == RequestState.Loading,
    )
}

/** Pure: narrows what's loaded to the filters, and explains when more pages could hold matches. */
fun applyFilters(base: RecipesUiState, filters: FilterState): RecipesUiState {
    val options = filterOptions(base.recipes, filters)
    if (!filters.isActive) return base.copy(loaded = base.recipes, filters = filters, filterOptions = options)
    val matches = base.recipes.filteredBy(filters)
    val hasMore = base.footer == Footer.Loading
    val footer = when {
        base.screen != Screen.Content -> base.footer
        base.isAppending -> Footer.Loading
        hasMore -> Footer.FilterHint(loaded = base.recipes.size, remaining = (base.total ?: 0) - base.recipes.size)
        else -> base.footer
    }
    val screen = if (base.screen == Screen.Content && matches.isEmpty() && !hasMore) {
        Screen.NoMatches(base.recipes.size)
    } else {
        base.screen
    }
    return base.copy(
        recipes = matches,
        footer = if (screen is Screen.NoMatches) Footer.None else footer,
        screen = screen,
        loaded = base.recipes,
        filters = filters,
        filterOptions = options,
    )
}
