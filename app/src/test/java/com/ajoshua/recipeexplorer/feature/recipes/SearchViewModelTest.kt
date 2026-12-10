package com.ajoshua.recipeexplorer.feature.recipes

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.ajoshua.recipeexplorer.core.model.AppError
import com.ajoshua.recipeexplorer.testutil.FakeConnectivity
import com.ajoshua.recipeexplorer.testutil.FakeRecipeRepository
import com.ajoshua.recipeexplorer.testutil.MainDispatcherRule
import com.ajoshua.recipeexplorer.testutil.recipe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    @get:Rule val main = MainDispatcherRule(StandardTestDispatcher())

    private val all = listOf(
        recipe(1, "Chicken Karahi"), recipe(2, "Butter Chicken"), recipe(3, "Caprese Salad"),
    ) + (4..30).map { recipe(it, "Chicken dish $it") }

    private fun vm(repo: FakeRecipeRepository, online: Boolean = true, saved: SavedStateHandle = SavedStateHandle()) =
        RecipesViewModel(repo, FakeConnectivity(online), saved)

    @Test
    fun `typing waits 300 ms and only the last query is sent`() = runTest {
        val repo = FakeRecipeRepository(all)
        val vm = vm(repo)
        vm.uiState.test {
            advanceUntilIdle()
            vm.onQueryChanged("chi")
            advanceTimeBy(100)
            vm.onQueryChanged("chick")
            advanceTimeBy(100)
            vm.onQueryChanged("chicken")
            advanceUntilIdle()

            assertEquals(listOf("chicken" to 0), repo.searchCalls)
            val state = expectMostRecentItem()
            assertEquals(Mode.SEARCH, state.mode)
            assertEquals(29, state.total)
            assertEquals(10, state.recipes.size)
        }
    }

    @Test
    fun `blank text shows the feed without calling search`() = runTest {
        val repo = FakeRecipeRepository(all)
        val vm = vm(repo)
        vm.uiState.test {
            vm.onQueryChanged("   ")
            advanceUntilIdle()
            assertEquals(Mode.FEED, expectMostRecentItem().mode)
            assertTrue(repo.searchCalls.isEmpty())
        }
    }

    @Test
    fun `no matches is its own state`() = runTest {
        val repo = FakeRecipeRepository(all)
        val vm = vm(repo)
        vm.uiState.test {
            vm.onQueryChanged("lasagne")
            advanceUntilIdle()
            assertEquals(Screen.NoResults("lasagne"), expectMostRecentItem().screen)
        }
    }

    @Test
    fun `search results page like the feed`() = runTest {
        val repo = FakeRecipeRepository(all)
        val vm = vm(repo)
        vm.uiState.test {
            vm.onQueryChanged("chicken")
            advanceUntilIdle()
            vm.loadMore(); advanceUntilIdle()
            vm.loadMore(); advanceUntilIdle()

            val state = expectMostRecentItem()
            assertEquals(29, state.recipes.size)
            assertEquals(Footer.End(29, isSearch = true), state.footer)
            assertEquals(listOf("chicken" to 0, "chicken" to 10, "chicken" to 20), repo.searchCalls)
        }
    }

    @Test
    fun `offline search reads saved recipes`() = runTest {
        val repo = FakeRecipeRepository(all, cached = all.take(3))
        val vm = vm(repo, online = false)
        vm.uiState.test {
            vm.onQueryChanged("chicken")
            advanceUntilIdle()

            val state = expectMostRecentItem()
            assertTrue(state.searchIsOffline)
            assertEquals(listOf(1, 2), state.recipes.map { it.id })
            assertTrue(repo.searchCalls.isEmpty())
        }
    }

    @Test
    fun `a failed search is an error screen with retry`() = runTest {
        val repo = FakeRecipeRepository(all)
        val vm = vm(repo)
        vm.uiState.test {
            advanceUntilIdle()
            repo.error = AppError.Server(502)
            vm.onQueryChanged("chicken")
            advanceUntilIdle()
            assertEquals(Screen.Error(AppError.Server(502)), expectMostRecentItem().screen)

            repo.error = null
            vm.refresh()
            advanceUntilIdle()
            val after = expectMostRecentItem()
            assertEquals("state was $after", Screen.Content, after.screen)
        }
    }

    @Test
    fun `the query survives process death`() = runTest {
        val repo = FakeRecipeRepository(all)
        val vm = vm(repo, saved = SavedStateHandle(mapOf("query" to "caprese")))
        vm.uiState.test {
            advanceUntilIdle()
            assertEquals(listOf(3), expectMostRecentItem().recipes.map { it.id })
        }
    }
}
