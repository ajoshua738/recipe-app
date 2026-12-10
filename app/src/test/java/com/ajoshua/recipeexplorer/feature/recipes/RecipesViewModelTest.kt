package com.ajoshua.recipeexplorer.feature.recipes

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.ajoshua.recipeexplorer.core.model.AppError
import com.ajoshua.recipeexplorer.testutil.FakeConnectivity
import com.ajoshua.recipeexplorer.testutil.FakeRecipeRepository
import com.ajoshua.recipeexplorer.testutil.MainDispatcherRule
import com.ajoshua.recipeexplorer.testutil.recipe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RecipesViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    @Test
    fun `first launch loads page one`() = runTest {
        val repo = FakeRecipeRepository()
        val vm = RecipesViewModel(repo, FakeConnectivity(), SavedStateHandle())

        vm.uiState.test {
            val state = expectMostRecentItem()
            assertEquals(Screen.Content, state.screen)
            assertEquals(10, state.recipes.size)
            assertEquals(Footer.Loading, state.footer)
        }
    }

    @Test
    fun `load more appends until the end`() = runTest {
        val repo = FakeRecipeRepository()
        val vm = RecipesViewModel(repo, FakeConnectivity(), SavedStateHandle())

        vm.uiState.test {
            repeat(5) { vm.loadMore() }
            val state = expectMostRecentItem()
            assertEquals(25, state.recipes.size)
            assertEquals(Footer.End(25), state.footer)
            assertEquals("stops asking once everything is loaded", 2, repo.pageCalls)
        }
    }

    @Test
    fun `a failed page waits for retry`() = runTest {
        val repo = FakeRecipeRepository()
        val vm = RecipesViewModel(repo, FakeConnectivity(), SavedStateHandle())

        vm.uiState.test {
            repo.error = AppError.Timeout
            vm.loadMore()
            assertEquals(Footer.Error(AppError.Timeout), expectMostRecentItem().footer)

            vm.loadMore()
            assertEquals("scrolling doesn't retry by itself", 1, repo.pageCalls)

            repo.error = null
            vm.retryLoadMore()
            assertEquals(20, expectMostRecentItem().recipes.size)
        }
    }

    @Test
    fun `offline with a cache waits instead of failing, then refreshes when back`() = runTest {
        val repo = FakeRecipeRepository(cached = (1..10).map { recipe(it) })
        val connectivity = FakeConnectivity(online = false)
        val vm = RecipesViewModel(repo, connectivity, SavedStateHandle())

        vm.uiState.test {
            assertTrue(expectMostRecentItem().isOffline)
            assertEquals(0, repo.refreshCalls)

            connectivity.isOnline.value = true
            assertEquals(false, expectMostRecentItem().isOffline)
            assertEquals(1, repo.refreshCalls)
        }
    }

    @Test
    fun `a failed refresh over a cache is a snackbar, not an error screen`() = runTest {
        val repo = FakeRecipeRepository(cached = (1..10).map { recipe(it) })
        repo.error = AppError.Server(500)
        val vm = RecipesViewModel(repo, FakeConnectivity(), SavedStateHandle())

        vm.events.test {
            assertEquals(RecipesEvent.RefreshFailed(AppError.Server(500)), awaitItem())
        }
        assertEquals(Screen.Content, vm.uiState.first { it.recipes.isNotEmpty() }.screen)
    }

    @Test
    fun `bookmarking updates the card`() = runTest {
        val repo = FakeRecipeRepository()
        val vm = RecipesViewModel(repo, FakeConnectivity(), SavedStateHandle())

        vm.uiState.test {
            val first = expectMostRecentItem().recipes.first()
            vm.toggleBookmark(first)
            assertTrue(expectMostRecentItem().recipes.first().isBookmarked)
        }
    }
}
