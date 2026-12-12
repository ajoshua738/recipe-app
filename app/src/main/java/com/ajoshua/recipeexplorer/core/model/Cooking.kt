package com.ajoshua.recipeexplorer.core.model

/** A cook in progress: which ingredient and step positions are ticked. */
data class CookProgress(
    val recipeId: Int,
    val ingredientsDone: Set<Int> = emptySet(),
    val stepsDone: Set<Int> = emptySet(),
) {
    val doneCount: Int get() = ingredientsDone.size + stepsDone.size
}

/** How often a recipe has been cooked to the end, and when last. */
data class Completion(val recipeId: Int, val times: Int, val lastCompletedAt: Long)

data class CompletedRecipe(val recipe: Recipe, val times: Int, val lastCompletedAt: Long)
