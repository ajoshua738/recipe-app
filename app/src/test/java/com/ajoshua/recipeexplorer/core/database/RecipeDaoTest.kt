package com.ajoshua.recipeexplorer.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ajoshua.recipeexplorer.testutil.entity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecipeDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: RecipeDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.recipeDao()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `feed keeps page order across appends`() = runTest {
        dao.replaceFeed(listOf(entity(3), entity(1)), total = 50, now = 1_000)
        dao.appendFeed(listOf(entity(7), entity(2)), total = 50, now = 2_000)

        assertEquals(listOf(3, 1, 7, 2), dao.observeFeed().first().map { it.recipe.id })
    }

    @Test
    fun `append skips recipes already in the feed`() = runTest {
        dao.replaceFeed(listOf(entity(1), entity(2)), total = 50, now = 1_000)
        dao.appendFeed(listOf(entity(2), entity(3)), total = 50, now = 2_000)

        assertEquals(listOf(1, 2, 3), dao.observeFeed().first().map { it.recipe.id })
    }

    @Test
    fun `refresh rewrites the feed but keeps bookmarks`() = runTest {
        dao.replaceFeed(listOf(entity(1), entity(2)), total = 50, now = 1_000)
        dao.insertBookmark(BookmarkEntity(recipeId = 2, savedAt = 1_500))

        dao.replaceFeed(listOf(entity(5)), total = 50, now = 1_000 + RecipeDao.ORPHAN_GRACE_MS * 2)

        assertEquals(listOf(5), dao.observeFeed().first().map { it.recipe.id })
        assertEquals(listOf(2), dao.observeBookmarks().first().map { it.recipe.id })
        assertNull("unreferenced old recipe is pruned", dao.observeRecipe(1).first())
    }

    @Test
    fun `recent search results survive pruning`() = runTest {
        dao.upsertRecipes(listOf(entity(9, updatedAt = 5_000)))

        dao.replaceFeed(listOf(entity(1)), total = 50, now = 6_000)

        assertTrue(dao.observeRecipe(9).first() != null)
    }

    @Test
    fun `rows report whether they are bookmarked`() = runTest {
        dao.replaceFeed(listOf(entity(1), entity(2)), total = 50, now = 1_000)
        dao.insertBookmark(BookmarkEntity(recipeId = 1, savedAt = 1))

        val feed = dao.observeFeed().first()
        assertTrue(feed[0].isBookmarked)
        assertFalse(feed[1].isBookmarked)
    }

    @Test
    fun `bookmarks are newest first`() = runTest {
        dao.upsertRecipes(listOf(entity(1), entity(2), entity(3)))
        dao.insertBookmark(BookmarkEntity(1, savedAt = 10))
        dao.insertBookmark(BookmarkEntity(3, savedAt = 30))
        dao.insertBookmark(BookmarkEntity(2, savedAt = 20))

        assertEquals(listOf(3, 2, 1), dao.observeBookmarks().first().map { it.recipe.id })
        dao.deleteBookmark(2)
        assertEquals(2, dao.observeBookmarkCount().first())
    }

    @Test
    fun `offline search matches names only, ignoring case`() = runTest {
        dao.upsertRecipes(listOf(entity(1, "Chicken Karahi"), entity(2, "Butter CHICKEN"), entity(3, "Caprese Salad")))

        assertEquals(listOf(2, 1), dao.searchByName("chick").map { it.recipe.id })
        assertEquals(emptyList<Int>(), dao.searchByName("Italian").map { it.recipe.id })
    }

    @Test
    fun `meta stores total and last refresh`() = runTest {
        dao.replaceFeed(listOf(entity(1)), total = 50, now = 1_234)
        dao.appendFeed(listOf(entity(2)), total = 50, now = 9_999)

        val meta = dao.observeMeta().first()!!
        assertEquals(50, meta.total)
        assertEquals("appending keeps the refresh time", 1_234, meta.lastRefreshedAt)
    }
}
