package com.ajoshua.recipeexplorer.feature.recipes

import com.ajoshua.recipeexplorer.core.model.AppError
import com.ajoshua.recipeexplorer.testutil.recipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeFilterTest {

    private val loaded = listOf(
        recipe(1, difficulty = "Easy", mealTypes = listOf("Dinner")),
        recipe(2, difficulty = "Medium", mealTypes = listOf("Lunch")),
        recipe(3, difficulty = "Easy", mealTypes = listOf("Snack", "Dessert")),
        recipe(4, difficulty = "Medium", mealTypes = listOf("Lunch", "Dinner")),
    )

    @Test
    fun `no filters keeps everything`() {
        assertEquals(loaded, loaded.filteredBy(FilterState()))
    }

    @Test
    fun `difficulty and meal type must both match`() {
        val result = loaded.filteredBy(FilterState(setOf("Easy"), setOf("Dinner")))
        assertEquals(listOf(1), result.map { it.id })
    }

    @Test
    fun `a recipe with several meal types matches any of them`() {
        val result = loaded.filteredBy(FilterState(mealTypes = setOf("Dinner")))
        assertEquals(listOf(1, 4), result.map { it.id })
    }

    @Test
    fun `picking two of one kind widens the match`() {
        val result = loaded.filteredBy(FilterState(difficulties = setOf("Easy", "Medium"), mealTypes = setOf("Dessert", "Lunch")))
        assertEquals(listOf(2, 3, 4), result.map { it.id })
    }

    @Test
    fun `options come from the data with counts`() {
        val options = filterOptions(loaded, FilterState())
        assertEquals(listOf(FilterOption("Easy", 2, false), FilterOption("Medium", 2, false)), options.difficulties)
        assertEquals(listOf("Dinner", "Lunch", "Dessert", "Snack"), options.mealTypes.map { it.value })
        assertEquals(2, options.mealTypes.first { it.value == "Dinner" }.count)
    }

    @Test
    fun `a picked option stays listed when nothing loaded has it`() {
        val options = filterOptions(loaded, FilterState(mealTypes = setOf("Breakfast")))
        assertTrue(FilterOption("Breakfast", 0, true) in options.mealTypes)
    }

    @Test
    fun `filters over a partial list explain that more pages exist`() {
        val base = reduceFeed(loaded, com.ajoshua.recipeexplorer.data.FeedMeta(50, 1), RequestState.Idle, RequestState.Idle, true)
        val state = applyFilters(base, FilterState(mealTypes = setOf("Dinner")))

        assertEquals(listOf(1, 4), state.recipes.map { it.id })
        assertEquals(Footer.FilterHint(loaded = 4, remaining = 46), state.footer)
        assertEquals(4, state.loaded.size)
    }

    @Test
    fun `no matches anywhere is its own state`() {
        val base = reduceFeed(loaded, com.ajoshua.recipeexplorer.data.FeedMeta(4, 1), RequestState.Idle, RequestState.Idle, true)
        val state = applyFilters(base, FilterState(mealTypes = setOf("Breakfast")))
        assertEquals(Screen.NoMatches(4), state.screen)
        assertEquals(Footer.None, state.footer)
    }

    @Test
    fun `a failed page under filters still offers retry`() {
        val base = reduceFeed(loaded, com.ajoshua.recipeexplorer.data.FeedMeta(50, 1), RequestState.Idle, RequestState.Failed(AppError.Timeout), true)
        assertEquals(Footer.Error(AppError.Timeout), applyFilters(base, FilterState(setOf("Easy"))).footer)
    }
}
