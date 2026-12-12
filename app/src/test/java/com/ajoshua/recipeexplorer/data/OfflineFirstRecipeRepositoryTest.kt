package com.ajoshua.recipeexplorer.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ajoshua.recipeexplorer.core.database.AppDatabase
import com.ajoshua.recipeexplorer.core.model.AppError
import com.ajoshua.recipeexplorer.core.model.AppResult
import com.ajoshua.recipeexplorer.testutil.FakeRecipeApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineFirstRecipeRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var api: FakeRecipeApi
    private var now = 1_000L

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        api = FakeRecipeApi(total = 25)
    }

    @After
    fun tearDown() = db.close()

    private fun kotlinx.coroutines.test.TestScope.repo() =
        OfflineFirstRecipeRepository(api, db.recipeDao(), { now }, StandardTestDispatcher(testScheduler))

    @Test
    fun `pages load in order and stop at the total`() = runTest {
        val repo = repo()
        repo.refreshFeed()
        repeat(5) { repo.loadNextFeedPage() }

        assertEquals((1..25).toList(), repo.observeFeed().first().map { it.id })
        assertEquals("no call past the end", listOf(0, 10, 20), api.feedCalls)
        assertEquals(25, repo.observeFeedMeta().first()!!.total)
    }

    @Test
    fun `two load-more calls at once fetch the page once`() = runTest {
        val repo = repo()
        repo.refreshFeed()
        api.gate = CompletableDeferred()

        val first = async { repo.loadNextFeedPage() }
        val second = async { repo.loadNextFeedPage() }
        yield()
        api.gate!!.complete(Unit)
        first.await(); second.await()

        assertEquals(listOf(0, 10, 20), api.feedCalls)
        assertEquals((1..25).toList(), repo.observeFeed().first().map { it.id })
    }

    @Test
    fun `a failed refresh keeps the cached feed`() = runTest {
        val repo = repo()
        repo.refreshFeed()
        api.failWith = FakeRecipeApi.offline()

        val result = repo.refreshFeed()

        assertEquals(AppResult.Failure(AppError.NoInternet), result)
        assertEquals((1..10).toList(), repo.observeFeed().first().map { it.id })
    }

    @Test
    fun `load more on an empty cache loads page one`() = runTest {
        val repo = repo()
        repo.loadNextFeedPage()

        assertEquals(listOf(0), api.feedCalls)
        assertEquals(10, repo.observeFeed().first().size)
    }

    @Test
    fun `bookmarks survive a refresh and show on feed rows`() = runTest {
        val repo = repo()
        repo.refreshFeed()
        repo.setBookmarked(3, bookmarked = true)

        repo.refreshFeed()

        assertTrue(repo.observeFeed().first().first { it.id == 3 }.isBookmarked)
        assertEquals(listOf(3), repo.observeBookmarks().first().map { it.id })
    }

    @Test
    fun `undo puts a bookmark back in its old place`() = runTest {
        val repo = repo()
        repo.refreshFeed()
        now = 10; val savedAt = repo.setBookmarked(1, true)
        now = 20; repo.setBookmarked(2, true)
        now = 30
        assertEquals("removing returns the old time", 10L, repo.setBookmarked(1, false))

        repo.setBookmarked(1, true, savedAt = savedAt)

        assertEquals(listOf(2, 1), repo.observeBookmarks().first().map { it.id })
    }

    @Test
    fun `search results are cached so details can open them`() = runTest {
        val repo = repo()
        val page = (repo.search("recipe 2", skip = 0) as AppResult.Success).data

        assertEquals(listOf(2, 20, 21, 22, 23, 24, 25), page.ids)
        assertEquals("Recipe 21", repo.observeRecipe(21).first()!!.name)
        assertEquals(listOf(20, 2), repo.observeRecipes(listOf(20, 2)).first().map { it.id })
    }

    @Test
    fun `offline search reads the cache by name`() = runTest {
        val repo = repo()
        repo.refreshFeed()

        assertEquals(listOf(1, 10), repo.searchOffline("Recipe 1").map { it.id })
        assertEquals(emptyList<Int>(), repo.searchOffline("100%").map { it.id })
    }

    @Test
    fun `cook progress round-trips and completing counts it`() = runTest {
        val repo = repo()
        repo.refreshFeed()
        repo.startCooking(1)
        repo.saveCookProgress(com.ajoshua.recipeexplorer.core.model.CookProgress(1, setOf(0, 2), setOf(1)))

        assertEquals(setOf(0, 2), repo.observeCookProgress(1).first()?.ingredientsDone)

        now = 5_000
        val done = repo.completeCooking(1)
        assertEquals(1, done.times)
        assertEquals(5_000L, done.lastCompletedAt)
        assertEquals(null, repo.observeCookProgress(1).first())
        assertEquals(listOf(1), repo.observeCompleted().first().map { it.recipe.id })
    }

    @Test
    fun `a fresh bookmark drops old ticks, but Undo keeps them`() = runTest {
        val repo = repo()
        repo.refreshFeed()
        repo.setBookmarked(1, true)
        repo.saveCookProgress(com.ajoshua.recipeexplorer.core.model.CookProgress(1, setOf(0)))

        val savedAt = repo.setBookmarked(1, false)
        repo.setBookmarked(1, true, savedAt = savedAt)
        assertEquals(setOf(0), repo.observeCookProgress(1).first()?.ingredientsDone)

        repo.setBookmarked(1, false)
        repo.setBookmarked(1, true)
        assertEquals(null, repo.observeCookProgress(1).first())
    }

    @Test
    fun `bookmarking a completed recipe mid-cook keeps the cook`() = runTest {
        val repo = repo()
        repo.refreshFeed()
        repo.completeCooking(1)
        repo.startCooking(1)
        repo.saveCookProgress(com.ajoshua.recipeexplorer.core.model.CookProgress(1, setOf(0)))

        repo.setBookmarked(1, true)

        assertEquals(setOf(0), repo.observeCookProgress(1).first()?.ingredientsDone)
    }
}
