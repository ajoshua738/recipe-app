package com.ajoshua.recipeexplorer.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {

    // --- Recipes -----------------------------------------------------------------

    @Upsert
    suspend fun upsertRecipes(recipes: List<RecipeEntity>)

    @Query("$ROW_SELECT WHERE r.id = :id")
    fun observeRecipe(id: Int): Flow<RecipeRow?>

    @Query("$ROW_SELECT WHERE r.id IN (:ids)")
    fun observeRecipes(ids: List<Int>): Flow<List<RecipeRow>>

    /** Offline search; matches the name only, like the API. LIKE ignores case for ASCII. */
    @Query("$ROW_SELECT WHERE r.name LIKE '%' || :query || '%' ESCAPE '\\' ORDER BY r.name")
    suspend fun searchByName(query: String): List<RecipeRow>

    /** Drops recipes nothing points at, keeping anything touched since [olderThan] (recent search results). */
    @Query(
        """DELETE FROM recipes WHERE updatedAt < :olderThan
           AND id NOT IN (SELECT recipeId FROM feed)
           AND id NOT IN (SELECT recipeId FROM bookmarks)
           AND id NOT IN (SELECT recipeId FROM completions)
           AND id NOT IN (SELECT recipeId FROM cook_progress)""",
    )
    suspend fun pruneOrphans(olderThan: Long)

    // --- Feed --------------------------------------------------------------------

    @Query("$ROW_SELECT JOIN feed f ON f.recipeId = r.id ORDER BY f.position")
    fun observeFeed(): Flow<List<RecipeRow>>

    @Query("SELECT COUNT(*) FROM feed")
    suspend fun feedCount(): Int

    @Query("SELECT recipeId FROM feed")
    suspend fun feedIds(): List<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFeedEntries(entries: List<FeedEntryEntity>)

    @Query("DELETE FROM feed")
    suspend fun clearFeed()

    @Upsert
    suspend fun upsertMeta(meta: FeedMetaEntity)

    @Query("SELECT * FROM feed_meta WHERE id = 0")
    fun observeMeta(): Flow<FeedMetaEntity?>

    @Query("SELECT * FROM feed_meta WHERE id = 0")
    suspend fun meta(): FeedMetaEntity?

    /** First page after a refresh: the feed starts over, recipes and bookmarks stay. */
    @Transaction
    suspend fun replaceFeed(recipes: List<RecipeEntity>, total: Int, now: Long) {
        upsertRecipes(recipes)
        clearFeed()
        insertFeedEntries(recipes.mapIndexed { i, r -> FeedEntryEntity(position = i, recipeId = r.id) })
        upsertMeta(FeedMetaEntity(total = total, lastRefreshedAt = now))
        pruneOrphans(olderThan = now - ORPHAN_GRACE_MS)
    }

    /** Next page: appended after the current feed, skipping ids it already holds. */
    @Transaction
    suspend fun appendFeed(recipes: List<RecipeEntity>, total: Int, now: Long) {
        upsertRecipes(recipes)
        val existing = feedIds().toSet()
        val start = feedCount()
        val fresh = recipes.filter { it.id !in existing }
        insertFeedEntries(fresh.mapIndexed { i, r -> FeedEntryEntity(position = start + i, recipeId = r.id) })
        val lastRefreshedAt = meta()?.lastRefreshedAt ?: now
        upsertMeta(FeedMetaEntity(total = total, lastRefreshedAt = lastRefreshedAt))
    }

    // --- Bookmarks -----------------------------------------------------------------

    @Query("SELECT savedAt FROM bookmarks WHERE recipeId = :id")
    suspend fun bookmarkSavedAt(id: Int): Long?

    @Query(
        """SELECT r.*, 1 AS isBookmarked FROM bookmarks b
           JOIN recipes r ON r.id = b.recipeId ORDER BY b.savedAt DESC""",
    )
    fun observeBookmarks(): Flow<List<RecipeRow>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE recipeId = :recipeId")
    suspend fun deleteBookmark(recipeId: Int)

    @Query("SELECT COUNT(*) FROM bookmarks")
    fun observeBookmarkCount(): Flow<Int>

    // --- Cooking -------------------------------------------------------------------

    @Query("SELECT * FROM cook_progress WHERE recipeId = :id")
    fun observeProgress(id: Int): Flow<CookProgressEntity?>

    @Query("SELECT * FROM cook_progress")
    fun observeAllProgress(): Flow<List<CookProgressEntity>>

    @Upsert
    suspend fun upsertProgress(progress: CookProgressEntity)

    @Query("DELETE FROM cook_progress WHERE recipeId = :id")
    suspend fun deleteProgress(id: Int)

    @Query("SELECT * FROM completions WHERE recipeId = :id")
    fun observeCompletion(id: Int): Flow<CompletionEntity?>

    @Query("SELECT * FROM completions WHERE recipeId = :id")
    suspend fun completion(id: Int): CompletionEntity?

    @Upsert
    suspend fun upsertCompletion(completion: CompletionEntity)

    @Query(
        """SELECT r.*, (b.recipeId IS NOT NULL) AS isBookmarked, c.timesCompleted, c.lastCompletedAt
           FROM completions c JOIN recipes r ON r.id = c.recipeId
           LEFT JOIN bookmarks b ON b.recipeId = r.id ORDER BY c.lastCompletedAt DESC""",
    )
    fun observeCompleted(): Flow<List<CompletedRow>>

    /** The last tick: the cook ends and the recipe's completion count goes up, together. */
    @Transaction
    suspend fun completeCook(id: Int, now: Long): CompletionEntity {
        deleteProgress(id)
        val next = CompletionEntity(id, timesCompleted = (completion(id)?.timesCompleted ?: 0) + 1, lastCompletedAt = now)
        upsertCompletion(next)
        return next
    }

    companion object {
        const val ROW_SELECT =
            "SELECT r.*, (b.recipeId IS NOT NULL) AS isBookmarked FROM recipes r LEFT JOIN bookmarks b ON b.recipeId = r.id"
        const val ORPHAN_GRACE_MS = 24L * 60 * 60 * 1000
    }
}
