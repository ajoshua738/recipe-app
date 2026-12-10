package com.ajoshua.recipeexplorer.feature.recipes

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.ajoshua.recipeexplorer.testutil.FakeConnectivity
import com.ajoshua.recipeexplorer.testutil.FakeRecipeRepository
import com.ajoshua.recipeexplorer.testutil.MainDispatcherRule
import com.ajoshua.recipeexplorer.testutil.recipe
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FilterViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val all = (1..30).map { recipe(it, difficulty = if (it % 3 == 0) "Medium" else "Easy") }

    @Test
    fun `filters narrow the loaded list and survive process death`() = runTest {
        val saved = SavedStateHandle()
        val vm = RecipesViewModel(FakeRecipeRepository(all), FakeConnectivity(), saved)
        vm.uiState.test {
            vm.setFilters(FilterState(difficulties = setOf("Medium")))
            val state = expectMostRecentItem()
            assertEquals(listOf(3, 6, 9), state.recipes.map { it.id })
            assertEquals(10, state.loaded.size)
        }

        val restored = RecipesViewModel(FakeRecipeRepository(all), FakeConnectivity(), saved)
        restored.uiState.test {
            assertEquals(setOf("Medium"), expectMostRecentItem().filters.difficulties)
        }
    }

    @Test
    fun `scrolling doesn't page while filters are on, the card does`() = runTest {
        val repo = FakeRecipeRepository(all)
        val vm = RecipesViewModel(repo, FakeConnectivity(), SavedStateHandle())
        vm.uiState.test {
            vm.toggleDifficulty("Medium")
            vm.loadMore()
            assertEquals(0, repo.pageCalls)

            vm.loadMoreForFilters()
            val state = expectMostRecentItem()
            assertEquals(1, repo.pageCalls)
            assertEquals(20, state.loaded.size)
            assertEquals(listOf(3, 6, 9, 12, 15, 18), state.recipes.map { it.id })
        }
    }

    @Test
    fun `clear filters shows everything loaded`() = runTest {
        val vm = RecipesViewModel(FakeRecipeRepository(all), FakeConnectivity(), SavedStateHandle())
        vm.uiState.test {
            vm.toggleDifficulty("Easy")
            vm.clearFilters()
            assertEquals(10, expectMostRecentItem().recipes.size)
        }
    }
}
