package com.ajoshua.recipeexplorer.feature.detail

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.ajoshua.recipeexplorer.testutil.FakeRecipeRepository
import com.ajoshua.recipeexplorer.testutil.MainDispatcherRule
import com.ajoshua.recipeexplorer.testutil.recipe
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DetailViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val repo = FakeRecipeRepository(all = listOf(recipe(1, "Pizza"), recipe(2, "Curry")))

    private fun vm(id: Int, saved: SavedStateHandle = SavedStateHandle(mapOf("recipeId" to id))) =
        DetailViewModel(repo, saved)

    @Test
    fun `loads the recipe from the local store`() = runTest {
        vm(2).uiState.test {
            val state = expectMostRecentItem() as DetailUiState.Loaded
            assertEquals("Curry", state.recipe.name)
        }
    }

    @Test
    fun `an unknown id shows the missing state`() = runTest {
        vm(99).uiState.test {
            assertEquals(DetailUiState.Missing, expectMostRecentItem())
        }
    }

    @Test
    fun `ticks toggle and survive process death`() = runTest {
        val saved = SavedStateHandle(mapOf("recipeId" to 1))
        val vm = vm(1, saved)
        vm.uiState.test {
            vm.toggleIngredient(0)
            vm.toggleIngredient(2)
            vm.toggleIngredient(0)
            assertEquals(setOf(2), (expectMostRecentItem() as DetailUiState.Loaded).checked)
        }
        vm(1, saved).uiState.test {
            assertEquals(setOf(2), (expectMostRecentItem() as DetailUiState.Loaded).checked)
        }
    }

    @Test
    fun `bookmarking says saved, removing offers undo in the old place`() = runTest {
        val vm = vm(1)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.events.test {
            vm.toggleBookmark()
            assertEquals(DetailEvent.Saved, awaitItem())
            val savedAt = repo.bookmarks.value.getValue(1)
            assertTrue((vm.uiState.value as DetailUiState.Loaded).recipe.isBookmarked)

            vm.toggleBookmark()
            assertEquals(DetailEvent.Removed(savedAt), awaitItem())
            assertFalse(1 in repo.bookmarks.value)

            vm.undoRemove(savedAt)
            assertEquals(savedAt, repo.bookmarks.value[1])
        }
    }
}
