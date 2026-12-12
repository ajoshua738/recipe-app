package com.ajoshua.recipeexplorer.core.ui

import com.ajoshua.recipeexplorer.core.model.Recipe

/** A recipe as a list shows it, with an optional chip about the user's cooking. */
data class RecipeCard(val recipe: Recipe, val status: CardStatus? = null)

sealed interface CardStatus {
    data class Cooking(val done: Int, val total: Int) : CardStatus
    data class Completed(val times: Int) : CardStatus
}
