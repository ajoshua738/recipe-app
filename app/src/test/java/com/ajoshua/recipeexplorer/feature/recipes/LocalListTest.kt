package com.ajoshua.recipeexplorer.feature.recipes

import androidx.lifecycle.SavedStateHandle
import com.ajoshua.recipeexplorer.core.ui.RecipeCard
import com.ajoshua.recipeexplorer.testutil.recipe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalListTest {

    private val pizza = recipe(1, "Classic Margherita Pizza", "Easy", listOf("Dinner"))
    private val creme = recipe(2, "Crème Brûlée", "Medium", listOf("Dessert"))
    private val curry = recipe(3, "Chicken Curry", "Medium", listOf("Lunch", "Dinner")).copy(cuisine = "Indian", tags = listOf("Spicy"))
    private val cards = listOf(pizza, creme, curry).map(::RecipeCard)

    private fun ids(state: LocalListState) = state.shown.map { it.recipe.id }

    @Test
    fun `search ignores case, accents and extra spaces`() {
        assertEquals(listOf(1), ids(LocalListState(cards, query = "  PIZZA ")))
        assertEquals(listOf(2), ids(LocalListState(cards, query = "creme brulee")))
    }

    @Test
    fun `every word must match, across name, cuisine and tags`() {
        assertEquals(listOf(3), ids(LocalListState(cards, query = "indian spicy")))
        assertEquals(emptyList<Int>(), ids(LocalListState(cards, query = "indian pizza")))
    }

    @Test
    fun `filters apply on top of the search`() {
        val state = LocalListState(cards, query = "", filters = FilterState(difficulties = setOf("Medium"), mealTypes = setOf("Dinner")))
        assertEquals(listOf(3), ids(state))
        assertTrue(state.isNarrowed)
        assertFalse(LocalListState(cards).isNarrowed)
    }

    @Test
    fun `the filter sheet counts what the search left, the chip row the whole list`() {
        val state = LocalListState(cards, query = "chicken")
        assertEquals(listOf(3), state.searched.map { it.recipe.id })
        assertEquals(listOf("Easy", "Medium"), state.options.difficulties.map { it.value })
    }

    @Test
    fun `loading shows nothing rather than an empty list`() {
        assertNull(LocalListState().all)
        assertEquals(emptyList<RecipeCard>(), LocalListState().shown)
    }

    @Test
    fun `query and filters live in saved state`() = runTest {
        val handle = SavedStateHandle()
        LocalListControls(handle).apply {
            setQuery("curry")
            toggleDifficulty("Medium")
        }
        // A new controls object over the same handle, as after process death.
        val restored = LocalListControls(handle)
        val state = restored.state(flowOf(cards)).first()
        assertEquals("curry", state.query)
        assertEquals(setOf("Medium"), state.filters.difficulties)
        assertEquals(listOf(3), ids(state))

        restored.toggleDifficulty("Medium")
        assertEquals(FilterState(), restored.currentFilters)
        restored.clearAll()
        assertEquals("", restored.query.value)
    }
}
