package com.ajoshua.recipeexplorer.testutil

import com.ajoshua.recipeexplorer.core.model.AppError
import com.ajoshua.recipeexplorer.core.model.AppResult
import com.ajoshua.recipeexplorer.core.model.CompletedRecipe
import com.ajoshua.recipeexplorer.core.model.Completion
import com.ajoshua.recipeexplorer.core.model.CookProgress
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.core.network.ConnectivityObserver
import com.ajoshua.recipeexplorer.data.FeedMeta
import com.ajoshua.recipeexplorer.data.RecipeRepository
import com.ajoshua.recipeexplorer.data.SearchPage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class FakeConnectivity(online: Boolean = true) : ConnectivityObserver {
    override val isOnline = MutableStateFlow(online)
}

/** In-memory repository: [all] is the server, [feed] the cache. */
class FakeRecipeRepository(
    val all: List<Recipe> = (1..25).map { recipe(it) },
    cached: List<Recipe> = emptyList(),
) : RecipeRepository {

    val feed = MutableStateFlow(cached)
    val meta = MutableStateFlow(if (cached.isEmpty()) null else FeedMeta(all.size, 0L))
    val bookmarks = MutableStateFlow<Map<Int, Long>>(emptyMap())
    var error: AppError? = null
    var refreshCalls = 0
    var pageCalls = 0
    val searchCalls = mutableListOf<Pair<String, Int>>()
    var searchMatches: (String) -> List<Recipe> = { q -> all.filter { it.name.contains(q, ignoreCase = true) } }

    private fun Recipe.marked() = copy(isBookmarked = id in bookmarks.value)

    override fun observeFeed(): Flow<List<Recipe>> =
        combine(feed, bookmarks) { list, _ -> list.map { it.marked() } }

    override fun observeFeedMeta(): Flow<FeedMeta?> = meta

    override suspend fun refreshFeed(): AppResult<Unit> {
        refreshCalls++
        error?.let { return AppResult.Failure(it) }
        feed.value = all.take(10)
        meta.value = FeedMeta(all.size, 1L)
        return AppResult.Success(Unit)
    }

    override suspend fun loadNextFeedPage(): AppResult<Unit> {
        pageCalls++
        error?.let { return AppResult.Failure(it) }
        feed.value = all.take(feed.value.size + 10)
        meta.value = FeedMeta(all.size, meta.value?.lastRefreshedAt ?: 1L)
        return AppResult.Success(Unit)
    }

    override suspend fun search(query: String, skip: Int): AppResult<SearchPage> {
        searchCalls += query to skip
        error?.let { return AppResult.Failure(it) }
        val matches = searchMatches(query)
        return AppResult.Success(SearchPage(matches.drop(skip).take(10).map { it.id }, matches.size))
    }

    override suspend fun searchOffline(query: String): List<Recipe> =
        feed.value.filter { it.name.contains(query, ignoreCase = true) }.map { it.marked() }

    override fun observeRecipes(ids: List<Int>): Flow<List<Recipe>> =
        bookmarks.map { ids.mapNotNull { id -> all.firstOrNull { it.id == id }?.marked() } }

    override fun observeRecipe(id: Int): Flow<Recipe?> =
        combine(feed, bookmarks) { list, _ -> (list + all).firstOrNull { it.id == id }?.marked() }

    override fun observeBookmarks(): Flow<List<Recipe>> = bookmarks.map { saved ->
        saved.entries.sortedByDescending { it.value }.mapNotNull { (id, _) -> all.firstOrNull { it.id == id }?.marked() }
    }

    override fun observeBookmarkCount(): Flow<Int> = bookmarks.map { it.size }

    override suspend fun setBookmarked(id: Int, bookmarked: Boolean, savedAt: Long?): Long {
        if (!bookmarked) {
            val previous = bookmarks.value[id] ?: 0L
            bookmarks.value = bookmarks.value - id
            return previous
        }
        val time = savedAt ?: (bookmarks.value.values.maxOrNull() ?: 0L) + 1
        bookmarks.value = bookmarks.value + (id to time)
        return time
    }

    val progress = MutableStateFlow<Map<Int, CookProgress>>(emptyMap())
    val completions = MutableStateFlow<Map<Int, Completion>>(emptyMap())
    var clock = 100L

    override fun observeCookProgress(id: Int): Flow<CookProgress?> = progress.map { it[id] }
    override fun observeAllCookProgress(): Flow<List<CookProgress>> = progress.map { it.values.toList() }
    override fun observeCompletion(id: Int): Flow<Completion?> = completions.map { it[id] }

    override fun observeCompleted(): Flow<List<CompletedRecipe>> =
        combine(completions, bookmarks) { done, _ ->
            done.values.sortedByDescending { it.lastCompletedAt }.mapNotNull { c ->
                all.firstOrNull { it.id == c.recipeId }?.let { CompletedRecipe(it.marked(), c.times, c.lastCompletedAt) }
            }
        }

    override suspend fun startCooking(id: Int) {
        progress.value = progress.value + (id to CookProgress(id))
    }

    override suspend fun saveCookProgress(progress: CookProgress) {
        this.progress.value = this.progress.value + (progress.recipeId to progress)
    }

    override suspend fun stopCooking(id: Int) {
        progress.value = progress.value - id
    }

    override suspend fun completeCooking(id: Int): Completion {
        progress.value = progress.value - id
        val next = Completion(id, (completions.value[id]?.times ?: 0) + 1, ++clock)
        completions.value = completions.value + (id to next)
        return next
    }
}
