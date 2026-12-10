package com.ajoshua.recipeexplorer.core.network

import kotlinx.serialization.Serializable

// Every field is optional: a missing or null value falls back to a safe default in the mapper.
@Serializable
data class RecipesPageDto(
    val recipes: List<RecipeDto> = emptyList(),
    val total: Int = 0,
    val skip: Int = 0,
    val limit: Int = 0,
)

@Serializable
data class RecipeDto(
    val id: Int? = null,
    val name: String? = null,
    val image: String? = null,
    val cuisine: String? = null,
    val difficulty: String? = null,
    val mealType: List<String>? = null,
    val tags: List<String>? = null,
    val ingredients: List<String>? = null,
    val instructions: List<String>? = null,
    val prepTimeMinutes: Int? = null,
    val cookTimeMinutes: Int? = null,
    val servings: Int? = null,
    val caloriesPerServing: Int? = null,
    val rating: Double? = null,
    val reviewCount: Int? = null,
)
