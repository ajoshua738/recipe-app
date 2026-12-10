package com.ajoshua.recipeexplorer.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecipeMapperTest {

    @Test
    fun `a recipe without an id is dropped`() {
        assertNull(RecipeDto(id = null, name = "Ghost").toRecipe())
    }

    @Test
    fun `missing fields get safe defaults`() {
        val recipe = RecipeDto(id = 3).toRecipe()!!

        assertEquals("Untitled recipe", recipe.name)
        assertNull(recipe.imageUrl)
        assertEquals(emptyList<String>(), recipe.ingredients)
        assertEquals(0, recipe.totalMinutes)
        assertEquals(0.0, recipe.rating, 0.0)
    }

    @Test
    fun `Snacks and Snack become one meal type`() {
        val recipe = RecipeDto(id = 14, mealType = listOf("Lunch", "Snacks", " Snack ")).toRecipe()!!

        assertEquals(listOf("Lunch", "Snack"), recipe.mealTypes)
    }

    @Test
    fun `out-of-range numbers are clamped`() {
        val recipe = RecipeDto(id = 1, rating = 7.5, servings = -2, prepTimeMinutes = -5).toRecipe()!!

        assertEquals(5.0, recipe.rating, 0.0)
        assertEquals(0, recipe.servings)
        assertEquals(0, recipe.prepMinutes)
    }

    @Test
    fun `non-https images are ignored`() {
        assertNull(RecipeDto(id = 1, image = "http://example.com/a.webp").toRecipe()!!.imageUrl)
    }

    @Test
    fun `total time adds prep and cook`() {
        assertEquals(35, RecipeDto(id = 1, prepTimeMinutes = 20, cookTimeMinutes = 15).toRecipe()!!.totalMinutes)
    }
}
