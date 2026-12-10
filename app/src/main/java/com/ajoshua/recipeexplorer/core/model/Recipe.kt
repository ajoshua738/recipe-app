package com.ajoshua.recipeexplorer.core.model

data class Recipe(
    val id: Int,
    val name: String,
    val imageUrl: String?,
    val cuisine: String,
    val difficulty: String,
    val mealTypes: List<String>,
    val tags: List<String>,
    val ingredients: List<String>,
    val instructions: List<String>,
    val prepMinutes: Int,
    val cookMinutes: Int,
    val servings: Int,
    val caloriesPerServing: Int,
    val rating: Double,
    val reviewCount: Int,
    val isBookmarked: Boolean = false,
) {
    val totalMinutes: Int get() = prepMinutes + cookMinutes
}
