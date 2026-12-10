package com.ajoshua.recipeexplorer.core.network

import com.ajoshua.recipeexplorer.core.model.Recipe

/** Returns null for a recipe without an id; everything else gets a safe default. */
fun RecipeDto.toRecipe(): Recipe? {
    val id = id ?: return null
    return Recipe(
        id = id,
        name = name?.trim().orEmpty().ifEmpty { "Untitled recipe" },
        imageUrl = image?.takeIf { it.startsWith("https://") },
        cuisine = cuisine?.trim().orEmpty(),
        difficulty = difficulty?.trim().orEmpty(),
        mealTypes = mealType.orEmpty().map(::normalizeMealType).filter { it.isNotEmpty() }.distinct(),
        tags = tags.orEmpty().map { it.trim() }.filter { it.isNotEmpty() },
        ingredients = ingredients.orEmpty().map { it.trim() }.filter { it.isNotEmpty() },
        instructions = instructions.orEmpty().map { it.trim() }.filter { it.isNotEmpty() },
        prepMinutes = (prepTimeMinutes ?: 0).coerceAtLeast(0),
        cookMinutes = (cookTimeMinutes ?: 0).coerceAtLeast(0),
        servings = (servings ?: 0).coerceAtLeast(0),
        caloriesPerServing = (caloriesPerServing ?: 0).coerceAtLeast(0),
        rating = (rating ?: 0.0).coerceIn(0.0, 5.0),
        reviewCount = (reviewCount ?: 0).coerceAtLeast(0),
    )
}

/** The API has both "Snack" and "Snacks"; filters should see one option. */
fun normalizeMealType(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.equals("Snacks", ignoreCase = true)) "Snack" else trimmed
}
