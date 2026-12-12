package com.ajoshua.recipeexplorer.data

import com.ajoshua.recipeexplorer.core.database.BookmarkEntity
import com.ajoshua.recipeexplorer.core.database.RecipeDao
import com.ajoshua.recipeexplorer.core.database.toEntity
import com.ajoshua.recipeexplorer.core.database.toRecipe
import com.ajoshua.recipeexplorer.core.di.IoDispatcher
import com.ajoshua.recipeexplorer.core.database.toModel
import com.ajoshua.recipeexplorer.core.model.AppResult
import com.ajoshua.recipeexplorer.core.model.CompletedRecipe
import com.ajoshua.recipeexplorer.core.model.Completion
import com.ajoshua.recipeexplorer.core.model.CookProgress
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.core.model.map
import com.ajoshua.recipeexplorer.core.network.RecipeApi
import com.ajoshua.recipeexplorer.core.network.RecipesPageDto
import com.ajoshua.recipeexplorer.core.network.safeApiCall
import com.ajoshua.recipeexplorer.core.network.toRecipe
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OfflineFirstRecipeRepository @Inject constructor(
    private val api: RecipeApi,
    private val dao: RecipeDao,
    private val clock: Clock,
    @IoDispatcher private val io: CoroutineDispatcher,
) : RecipeRepository {

    // One feed request at a time, so fast scrolling can't fetch or append the same page twice.
    private val feedMutex = Mutex()

    override fun observeFeed(): Flow<List<Recipe>> =
        dao.observeFeed().map { rows -> rows.map { it.toRecipe() } }

    override fun observeFeedMeta(): Flow<FeedMeta?> =
        dao.observeMeta().map { meta -> meta?.let { FeedMeta(it.total, it.lastRefreshedAt) } }

    override suspend fun refreshFeed(): AppResult<Unit> = withContext(io) {
        feedMutex.withLock {
            fetchPage(skip = 0).map { page ->
                dao.replaceFeed(page.toEntities(), page.total, clock.now())
            }
        }
    }

    override suspend fun loadNextFeedPage(): AppResult<Unit> = withContext(io) {
        feedMutex.withLock {
            val loaded = dao.feedCount()
            val total = dao.meta()?.total
            when {
                total == null || loaded == 0 -> fetchPage(skip = 0).map { page ->
                    dao.replaceFeed(page.toEntities(), page.total, clock.now())
                }
                loaded >= total -> AppResult.Success(Unit)
                else -> fetchPage(skip = loaded).map { page ->
                    dao.appendFeed(page.toEntities(), page.total, clock.now())
                }
            }
        }
    }

    override suspend fun search(query: String, skip: Int): AppResult<SearchPage> = withContext(io) {
        safeApiCall { api.searchRecipes(query = query, limit = PAGE_SIZE, skip = skip) }.map { page ->
            val entities = page.toEntities()
            dao.upsertRecipes(entities)
            SearchPage(ids = entities.map { it.id }, total = page.total)
        }
    }

    override suspend fun searchOffline(query: String): List<Recipe> = withContext(io) {
        dao.searchByName(escapeLike(query)).map { it.toRecipe() }
    }

    override fun observeRecipes(ids: List<Int>): Flow<List<Recipe>> =
        dao.observeRecipes(ids).map { rows ->
            val byId = rows.associateBy { it.recipe.id }
            ids.mapNotNull { byId[it]?.toRecipe() }
        }

    override fun observeRecipe(id: Int): Flow<Recipe?> =
        dao.observeRecipe(id).map { it?.toRecipe() }

    override fun observeBookmarks(): Flow<List<Recipe>> =
        dao.observeBookmarks().map { rows -> rows.map { it.toRecipe() } }

    override fun observeBookmarkCount(): Flow<Int> = dao.observeBookmarkCount()

    override suspend fun setBookmarked(id: Int, bookmarked: Boolean, savedAt: Long?): Long = withContext(io) {
        if (bookmarked) {
            val time = savedAt ?: clock.now()
            // A fresh bookmark (not an Undo) drops ticks left from an earlier, abandoned cook.
            if (savedAt == null && dao.completion(id) == null) dao.deleteProgress(id)
            dao.insertBookmark(BookmarkEntity(recipeId = id, savedAt = time))
            time
        } else {
            // The old time, so Undo can put it back in its place.
            val previous = dao.bookmarkSavedAt(id) ?: clock.now()
            dao.deleteBookmark(id)
            previous
        }
    }

    override fun observeCookProgress(id: Int): Flow<CookProgress?> =
        dao.observeProgress(id).map { it?.toModel() }

    override fun observeAllCookProgress(): Flow<List<CookProgress>> =
        dao.observeAllProgress().map { rows -> rows.map { it.toModel() } }

    override fun observeCompletion(id: Int): Flow<Completion?> =
        dao.observeCompletion(id).map { it?.toModel() }

    override fun observeCompleted(): Flow<List<CompletedRecipe>> =
        dao.observeCompleted().map { rows -> rows.map { it.toModel() } }

    override suspend fun startCooking(id: Int) = withContext(io) {
        dao.upsertProgress(CookProgress(id).toEntity(updatedAt = clock.now()))
    }

    override suspend fun saveCookProgress(progress: CookProgress) = withContext(io) {
        dao.upsertProgress(progress.toEntity(updatedAt = clock.now()))
    }

    override suspend fun stopCooking(id: Int) = withContext(io) { dao.deleteProgress(id) }

    override suspend fun completeCooking(id: Int): Completion = withContext(io) {
        dao.completeCook(id, clock.now()).toModel()
    }

    private suspend fun fetchPage(skip: Int): AppResult<RecipesPageDto> =
        safeApiCall { api.getRecipes(limit = PAGE_SIZE, skip = skip) }

    private fun RecipesPageDto.toEntities() =
        recipes.mapNotNull { it.toRecipe() }.distinctBy { it.id }.map { it.toEntity(clock.now()) }

    companion object {
        const val PAGE_SIZE = 10
    }
}
