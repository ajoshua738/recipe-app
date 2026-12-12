package com.ajoshua.recipeexplorer.feature.detail

import com.ajoshua.recipeexplorer.core.model.Completion
import com.ajoshua.recipeexplorer.core.model.CookProgress
import com.ajoshua.recipeexplorer.testutil.recipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CookRulesTest {

    // Two ingredients, two steps.
    private val saved = recipe(1).copy(isBookmarked = true)

    @Test
    fun `not bookmarked and never completed is locked`() {
        assertEquals(CookState.Locked, cookState(recipe(1), progress = null, completion = null))
    }

    @Test
    fun `a bookmark makes it ready`() {
        assertEquals(CookState.Ready(0, null, true), cookState(saved, null, null))
    }

    @Test
    fun `a completed recipe can be cooked again without a bookmark`() {
        val state = cookState(recipe(1), null, Completion(1, times = 2, lastCompletedAt = 50))
        assertEquals(CookState.Ready(2, 50, true), state)
    }

    @Test
    fun `progress without a bookmark or completion stays locked`() {
        assertEquals(CookState.Locked, cookState(recipe(1), CookProgress(1, setOf(0)), null))
    }

    @Test
    fun `steps stay locked until every ingredient is ticked`() {
        var cooking = cookState(saved, CookProgress(1), null) as CookState.Cooking
        assertNull(cooking.tickStep(0))

        cooking = cooking.tickIngredient(0)!!
        assertFalse(cooking.stepsUnlocked)
        cooking = cooking.tickIngredient(1)!!
        assertTrue(cooking.stepsUnlocked)
        assertEquals(0, cooking.nextStep)

        cooking = cooking.tickStep(0)!!
        assertEquals(1, cooking.nextStep)
        assertFalse(cooking.isComplete)
        cooking = cooking.tickStep(1)!!
        assertTrue(cooking.isComplete)
        assertEquals(4, cooking.doneCount)
    }

    @Test
    fun `unticking an ingredient locks the steps again but keeps their ticks`() {
        val cooking = (cookState(saved, CookProgress(1, setOf(0, 1), setOf(0)), null) as CookState.Cooking)
            .tickIngredient(1)!!
        assertFalse(cooking.stepsUnlocked)
        assertEquals(setOf(0), cooking.stepsDone)
        assertNull(cooking.nextStep)
    }

    @Test
    fun `ticks past the end of a shortened list are dropped`() {
        val cooking = cookState(saved, CookProgress(1, setOf(0, 5), setOf(9)), null) as CookState.Cooking
        assertEquals(setOf(0), cooking.ingredientsDone)
        assertEquals(emptySet<Int>(), cooking.stepsDone)
        assertNull(cooking.tickIngredient(7))
    }

    @Test
    fun `a recipe with nothing to tick can't be started`() {
        val empty = saved.copy(ingredients = emptyList(), instructions = emptyList())
        assertEquals(CookState.Ready(0, null, false), cookState(empty, null, null))
    }

    @Test
    fun `steps tick in order, and unticking one unticks the rest`() {
        var cooking = cookState(saved.copy(instructions = listOf("A", "B", "C")), CookProgress(1, setOf(0, 1)), null) as CookState.Cooking
        assertEquals(0, cooking.nextStep)
        assertNull("step 3 before step 1", cooking.tickStep(2))

        cooking = cooking.tickStep(0)!!.tickStep(1)!!.tickStep(2)!!
        assertEquals(setOf(0, 1, 2), cooking.stepsDone)

        cooking = cooking.tickStep(1)!!
        assertEquals("unticking step 2 also unticks step 3", setOf(0), cooking.stepsDone)
        assertEquals(1, cooking.nextStep)
    }
}
