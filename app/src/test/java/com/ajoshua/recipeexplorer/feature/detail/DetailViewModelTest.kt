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

    // Two ingredients and two steps each.
    private val repo = FakeRecipeRepository(all = listOf(recipe(1, "Pizza"), recipe(2, "Curry")))

    private fun kotlinx.coroutines.test.TestScope.vm(id: Int): DetailViewModel {
        val vm = DetailViewModel(repo, SavedStateHandle(mapOf("recipeId" to id)))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    private fun DetailViewModel.cook() = (uiState.value as DetailUiState.Loaded).cook

    @Test
    fun `loads the recipe from the local store`() = runTest {
        val vm = vm(2)
        assertEquals("Curry", (vm.uiState.value as DetailUiState.Loaded).recipe.name)
    }

    @Test
    fun `an unknown id shows the missing state`() = runTest {
        assertEquals(DetailUiState.Missing, vm(99).uiState.value)
    }

    @Test
    fun `not bookmarked is locked, and ticking does nothing`() = runTest {
        val vm = vm(1)
        assertEquals(CookState.Locked, vm.cook())
        vm.startCooking()
        vm.toggleIngredient(0)
        assertEquals(CookState.Locked, vm.cook())
        assertTrue(repo.progress.value.isEmpty())
    }

    @Test
    fun `a full cook goes ingredients, then steps, then completed`() = runTest {
        repo.setBookmarked(1, true)
        val vm = vm(1)
        vm.events.test {
            vm.startCooking()
            assertEquals(DetailEvent.StartedCooking, awaitItem())

            vm.toggleStep(0)
            assertEquals("steps are locked first", emptySet<Int>(), (vm.cook() as CookState.Cooking).stepsDone)

            vm.toggleIngredient(0)
            vm.toggleIngredient(1)
            assertTrue((vm.cook() as CookState.Cooking).stepsUnlocked)

            vm.toggleStep(0)
            vm.toggleStep(1)
            assertEquals(DetailEvent.Completed(times = 1, ticks = 4), awaitItem())
        }
        assertEquals(CookState.Ready(1, repo.completions.value.getValue(1).lastCompletedAt, true), vm.cook())
        assertTrue(repo.progress.value.isEmpty())
    }

    @Test
    fun `fast taps are all kept`() = runTest {
        repo.setBookmarked(1, true)
        val vm = vm(1)
        vm.startCooking()
        vm.toggleIngredient(0)
        vm.toggleIngredient(1)
        vm.toggleStep(0)
        assertEquals(3, (vm.cook() as CookState.Cooking).doneCount)
    }

    @Test
    fun `removing the bookmark mid-cook asks first, then clears the ticks`() = runTest {
        repo.setBookmarked(1, true)
        val vm = vm(1)
        vm.startCooking()
        vm.toggleIngredient(0)
        vm.events.test {
            assertEquals(DetailEvent.StartedCooking, awaitItem())
            vm.toggleBookmark()
            assertEquals(DetailEvent.ConfirmStopCooking(ticks = 1), awaitItem())
            assertTrue("nothing removed yet", 1 in repo.bookmarks.value)

            vm.confirmStopCooking()
            assertEquals(DetailEvent.StoppedCooking, awaitItem())
        }
        assertFalse(1 in repo.bookmarks.value)
        assertEquals(CookState.Locked, vm.cook())
    }

    @Test
    fun `a completed recipe can be cooked again without a bookmark`() = runTest {
        repo.completeCooking(1)
        val vm = vm(1)
        assertTrue(vm.cook() is CookState.Ready)
        vm.startCooking()
        assertTrue(vm.cook() is CookState.Cooking)
    }

    @Test
    fun `bookmarking says saved, removing offers undo in the old place`() = runTest {
        val vm = vm(1)
        vm.events.test {
            vm.toggleBookmark()
            assertEquals(DetailEvent.Saved, awaitItem())
            val savedAt = repo.bookmarks.value.getValue(1)

            vm.toggleBookmark()
            assertEquals(DetailEvent.Removed(savedAt), awaitItem())
            vm.undoRemove(savedAt)
            assertEquals(savedAt, repo.bookmarks.value[1])
        }
    }

    @Test
    fun `a later step says which one to do first, and ticks nothing`() = runTest {
        repo.setBookmarked(1, true)
        val vm = vm(1)
        vm.startCooking()
        vm.toggleIngredient(0)
        vm.toggleIngredient(1)
        vm.events.test {
            assertEquals(DetailEvent.StartedCooking, awaitItem())
            vm.toggleStep(1)
            assertEquals(DetailEvent.DoStepFirst(stepNumber = 1), awaitItem())
        }
        assertEquals(emptySet<Int>(), (vm.cook() as CookState.Cooking).stepsDone)
    }
}
