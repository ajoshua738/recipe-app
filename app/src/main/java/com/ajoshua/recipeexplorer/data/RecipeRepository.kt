package com.ajoshua.recipeexplorer.data

import com.ajoshua.recipeexplorer.core.model.AppResult
import com.ajoshua.recipeexplorer.core.model.CompletedRecipe
import com.ajoshua.recipeexplorer.core.model.Completion
import com.ajoshua.recipeexplorer.core.model.CookProgress
import com.ajoshua.recipeexplorer.core.model.Recipe
import kotlinx.coroutines.flow.Flow

/** Where the server's total and the last refresh time are kept. */
data class FeedMeta(val total: Int, val lastRefreshedAt: Long)

/** One page of search results: the ids in API order and the server's total. */
data class SearchPage(val ids: List<Int>, val total: Int)

/**
 * Offline first: screens observe Room through these flows, and the suspend calls
 * only write fresh data into Room (or report why they couldn't).
 */
interface RecipeRepository {
    fun observeFeed(): Flow<List<Recipe>>
    fun observeFeedMeta(): Flow<FeedMeta?>

    /** Fetches page one and starts the feed over. Cached data stays if it fails. */
    suspend fun refreshFeed(): AppResult<Unit>

    /** Appends the next page; does nothing once the whole feed is loaded. */
    suspend fun loadNextFeedPage(): AppResult<Unit>

    suspend fun search(query: String, skip: Int): AppResult<SearchPage>
    suspend fun searchOffline(query: String): List<Recipe>
    fun observeRecipes(ids: List<Int>): Flow<List<Recipe>>

    fun observeRecipe(id: Int): Flow<Recipe?>

    fun observeBookmarks(): Flow<List<Recipe>>
    fun observeBookmarkCount(): Flow<Int>

    /**
     * [savedAt] lets Undo put a bookmark back in its old place. Returns when it was saved:
     * the new time when adding, the old one when removing.
     */
    suspend fun setBookmarked(id: Int, bookmarked: Boolean, savedAt: Long? = null): Long

    // Cook mode: ticks live in Room, so a cook survives leaving the screen or the app.
    fun observeCookProgress(id: Int): Flow<CookProgress?>
    fun observeAllCookProgress(): Flow<List<CookProgress>>
    fun observeCompletion(id: Int): Flow<Completion?>
    fun observeCompleted(): Flow<List<CompletedRecipe>>

    /** Starts (or restarts) a cook with nothing ticked. */
    suspend fun startCooking(id: Int)
    suspend fun saveCookProgress(progress: CookProgress)
    suspend fun stopCooking(id: Int)

    /** Ends the cook and counts it; returns the updated completion. */
    suspend fun completeCooking(id: Int): Completion
}
