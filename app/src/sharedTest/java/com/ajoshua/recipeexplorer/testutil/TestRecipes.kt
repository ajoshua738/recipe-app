package com.ajoshua.recipeexplorer.testutil

import com.ajoshua.recipeexplorer.core.database.RecipeEntity
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.core.network.RecipeDto

fun recipe(
    id: Int,
    name: String = "Recipe $id",
    difficulty: String = "Easy",
    mealTypes: List<String> = listOf("Dinner"),
) = Recipe(
    id = id, name = name, imageUrl = "https://cdn.dummyjson.com/recipe-images/$id.webp",
    cuisine = "Italian", difficulty = difficulty, mealTypes = mealTypes, tags = listOf("Tag"),
    ingredients = listOf("Flour", "Water"), instructions = listOf("Mix", "Bake"),
    prepMinutes = 10, cookMinutes = 20, servings = 4, caloriesPerServing = 300,
    rating = 4.5, reviewCount = 10,
)

fun entity(id: Int, name: String = "Recipe $id", updatedAt: Long = 0L) = RecipeEntity(
    id = id, name = name, imageUrl = null, cuisine = "Italian", difficulty = "Easy",
    mealTypes = listOf("Dinner"), tags = emptyList(), ingredients = listOf("Flour"),
    instructions = listOf("Bake"), prepMinutes = 10, cookMinutes = 20, servings = 4,
    caloriesPerServing = 300, rating = 4.5, reviewCount = 10, updatedAt = updatedAt,
)

fun dto(id: Int, name: String = "Recipe $id") = RecipeDto(
    id = id, name = name, image = "https://cdn.dummyjson.com/recipe-images/$id.webp",
    cuisine = "Italian", difficulty = "Easy", mealType = listOf("Dinner"),
    ingredients = listOf("Flour"), instructions = listOf("Bake"),
    prepTimeMinutes = 10, cookTimeMinutes = 20, servings = 4, rating = 4.5, reviewCount = 10,
)
