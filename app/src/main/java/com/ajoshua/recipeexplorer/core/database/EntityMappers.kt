package com.ajoshua.recipeexplorer.core.database

import com.ajoshua.recipeexplorer.core.model.Recipe

fun Recipe.toEntity(now: Long) = RecipeEntity(
    id = id, name = name, imageUrl = imageUrl, cuisine = cuisine, difficulty = difficulty,
    mealTypes = mealTypes, tags = tags, ingredients = ingredients, instructions = instructions,
    prepMinutes = prepMinutes, cookMinutes = cookMinutes, servings = servings,
    caloriesPerServing = caloriesPerServing, rating = rating, reviewCount = reviewCount, updatedAt = now,
)

fun RecipeRow.toRecipe() = Recipe(
    id = recipe.id, name = recipe.name, imageUrl = recipe.imageUrl, cuisine = recipe.cuisine,
    difficulty = recipe.difficulty, mealTypes = recipe.mealTypes, tags = recipe.tags,
    ingredients = recipe.ingredients, instructions = recipe.instructions,
    prepMinutes = recipe.prepMinutes, cookMinutes = recipe.cookMinutes, servings = recipe.servings,
    caloriesPerServing = recipe.caloriesPerServing, rating = recipe.rating,
    reviewCount = recipe.reviewCount, isBookmarked = isBookmarked,
)
