package com.ajoshua.recipeexplorer.feature.detail

import com.ajoshua.recipeexplorer.core.model.Completion
import com.ajoshua.recipeexplorer.core.model.CookProgress
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.core.ui.CardStatus

/** Where a recipe is in cook mode. Pure, so the rules are tested without Android. */
sealed interface CookState {
    /** Not bookmarked and never completed: lists are read-only. */
    data object Locked : CookState

    /** Can start (again). [timesCompleted] is 0 before the first cook. */
    data class Ready(val timesCompleted: Int, val lastCompletedAt: Long?, val hasAnythingToTick: Boolean) : CookState

    data class Cooking(
        val ingredientsDone: Set<Int>,
        val stepsDone: Set<Int>,
        val ingredientCount: Int,
        val stepCount: Int,
    ) : CookState {
        /** Steps unlock once every ingredient is ticked. */
        val stepsUnlocked: Boolean get() = ingredientsDone.size >= ingredientCount
        val doneCount: Int get() = ingredientsDone.size + stepsDone.size
        val total: Int get() = ingredientCount + stepCount
        val isComplete: Boolean get() = stepsUnlocked && stepsDone.size >= stepCount
        val nextStep: Int? get() = if (stepsUnlocked) (0 until stepCount).firstOrNull { it !in stepsDone } else null
        val ingredientsLeft: Int get() = ingredientCount - ingredientsDone.size

        fun tickIngredient(index: Int): Cooking? =
            if (index !in 0 until ingredientCount) null else copy(ingredientsDone = ingredientsDone.toggle(index))

        /**
         * Steps go in order: only [nextStep] ticks, and unticking a step unticks every step after
         * it, so the done steps are always 1, 2, 3… Null while steps are locked or out of order.
         */
        fun tickStep(index: Int): Cooking? = when {
            !stepsUnlocked || index !in 0 until stepCount -> null
            index in stepsDone -> copy(stepsDone = stepsDone.filterTo(mutableSetOf()) { it < index })
            index == nextStep -> copy(stepsDone = stepsDone + index)
            else -> null
        }

        fun toProgress(recipeId: Int) = CookProgress(recipeId, ingredientsDone, stepsDone)
    }
}

/** A recipe can be cooked once it's bookmarked, or again once it's been completed. */
fun cookState(recipe: Recipe, progress: CookProgress?, completion: Completion?): CookState {
    val canCook = recipe.isBookmarked || completion != null
    val ingredients = recipe.ingredients.size
    val steps = recipe.instructions.size
    return when {
        !canCook -> CookState.Locked
        progress != null -> CookState.Cooking(
            // A refresh can shorten a list; ticks past its end are dropped.
            ingredientsDone = progress.ingredientsDone.filterTo(mutableSetOf()) { it in 0 until ingredients },
            stepsDone = progress.stepsDone.filterTo(mutableSetOf()) { it in 0 until steps },
            ingredientCount = ingredients,
            stepCount = steps,
        )
        else -> CookState.Ready(completion?.times ?: 0, completion?.lastCompletedAt, ingredients + steps > 0)
    }
}

/** The "Cooking 8/12" chip for a bookmarked recipe mid-cook, or null. */
fun cookingStatus(recipe: Recipe, progress: CookProgress?): CardStatus.Cooking? =
    (cookState(recipe, progress, completion = null) as? CookState.Cooking)
        ?.let { CardStatus.Cooking(it.doneCount, it.total) }

private fun Set<Int>.toggle(index: Int) = if (index in this) this - index else this + index
