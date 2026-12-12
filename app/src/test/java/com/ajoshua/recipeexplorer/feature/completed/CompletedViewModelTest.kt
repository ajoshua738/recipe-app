package com.ajoshua.recipeexplorer.feature.completed

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.ajoshua.recipeexplorer.core.ui.CardStatus
import com.ajoshua.recipeexplorer.testutil.FakeRecipeRepository
import com.ajoshua.recipeexplorer.testutil.MainDispatcherRule
import com.ajoshua.recipeexplorer.testutil.recipe
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CompletedViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val repo = FakeRecipeRepository(all = (1..3).map { recipe(it) })

    @Test
    fun `completed recipes list latest first with their counts`() = runTest {
        repo.completeCooking(2)
        repo.completeCooking(1)
        repo.completeCooking(2)
        val vm = CompletedViewModel(repo, SavedStateHandle())

        assertNull("no empty-state flash before loading", vm.uiState.value.cards)
        vm.uiState.test {
            val state = expectMostRecentItem()
            assertEquals(listOf(2, 1), state.cards!!.map { it.recipe.id })
            assertEquals(CardStatus.Completed(2), state.cards!!.first().status)
            assertEquals(3, state.timesInTotal)
        }
    }

    @Test
    fun `removing the bookmark keeps it here, and Undo restores the bookmark`() = runTest {
        repo.setBookmarked(1, true, savedAt = 7)
        repo.completeCooking(1)
        val vm = CompletedViewModel(repo, SavedStateHandle())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.events.test {
            vm.toggleBookmark(vm.uiState.value.cards!!.single().recipe)
            val event = awaitItem() as CompletedEvent.Unsaved
            assertEquals(1, vm.uiState.value.cards!!.size)
            assertTrue(1 !in repo.bookmarks.value)

            vm.undoUnsave(event)
            assertEquals(7L, repo.bookmarks.value[1])
        }
    }
}
