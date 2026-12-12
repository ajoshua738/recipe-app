package com.ajoshua.recipeexplorer.feature.bookmarks

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.ajoshua.recipeexplorer.testutil.FakeRecipeRepository
import com.ajoshua.recipeexplorer.testutil.MainDispatcherRule
import com.ajoshua.recipeexplorer.testutil.recipe
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class BookmarksViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val repo = FakeRecipeRepository(all = (1..3).map { recipe(it) })

    @Test
    fun `nothing shows until the store answers, then newest first`() = runTest {
        repo.setBookmarked(1, true, savedAt = 10)
        repo.setBookmarked(3, true, savedAt = 30)
        val vm = BookmarksViewModel(repo, SavedStateHandle())

        assertNull("no empty-state flash before loading", vm.uiState.value.recipes)
        vm.uiState.test {
            assertEquals(listOf(3, 1), expectMostRecentItem().recipes?.map { it.recipe.id })
        }
    }

    @Test
    fun `undo puts a removed bookmark back where it was`() = runTest {
        repo.setBookmarked(1, true, savedAt = 10)
        repo.setBookmarked(2, true, savedAt = 20)
        repo.setBookmarked(3, true, savedAt = 30)
        val vm = BookmarksViewModel(repo, SavedStateHandle())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.removed.test {
            vm.remove(vm.uiState.value.recipes!!.first { it.recipe.id == 2 }.recipe)
            val removed = awaitItem()
            assertEquals(BookmarkRemoved(2, "Recipe 2", 20), removed)
            assertEquals(listOf(3, 1), vm.uiState.value.recipes?.map { it.recipe.id })

            vm.undo(removed)
            assertEquals(listOf(3, 2, 1), vm.uiState.value.recipes?.map { it.recipe.id })
        }
    }

    @Test
    fun `a bookmark mid-cook shows how far along it is`() = runTest {
        repo.setBookmarked(1, true, savedAt = 10)
        repo.saveCookProgress(com.ajoshua.recipeexplorer.core.model.CookProgress(1, setOf(0, 1), setOf(0)))
        val vm = BookmarksViewModel(repo, SavedStateHandle())

        vm.uiState.test {
            val card = expectMostRecentItem().recipes!!.single()
            assertEquals(com.ajoshua.recipeexplorer.core.ui.CardStatus.Cooking(done = 3, total = 4), card.status)
        }
    }

    @Test
    fun `search and filters narrow the bookmarks without touching them`() = runTest {
        repo.setBookmarked(1, true, savedAt = 10)
        repo.setBookmarked(2, true, savedAt = 20)
        val vm = BookmarksViewModel(repo, SavedStateHandle())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.controls.setQuery("recipe 1")
        assertEquals(listOf(1), vm.uiState.value.list.shown.map { it.recipe.id })
        assertEquals("all bookmarks are still there", 2, vm.uiState.value.recipes?.size)

        vm.controls.setQuery("")
        vm.controls.toggleDifficulty("Hard")
        assertEquals(emptyList<Int>(), vm.uiState.value.list.shown.map { it.recipe.id })
        vm.controls.clearAll()
        assertEquals(listOf(2, 1), vm.uiState.value.list.shown.map { it.recipe.id })
    }
}
