package com.ajoshua.recipeexplorer.feature.recipes

import com.ajoshua.recipeexplorer.core.model.Recipe

/** Client-side filters over the recipes already loaded (as the brief asks). */
data class FilterState(
    val difficulties: Set<String> = emptySet(),
    val mealTypes: Set<String> = emptySet(),
) {
    val isActive: Boolean get() = difficulties.isNotEmpty() || mealTypes.isNotEmpty()
    val count: Int get() = difficulties.size + mealTypes.size
}

/** Difficulty must be one of those picked; a recipe with several meal types matches if ANY is picked. */
fun FilterState.matches(recipe: Recipe): Boolean =
    (difficulties.isEmpty() || recipe.difficulty in difficulties) &&
        (mealTypes.isEmpty() || recipe.mealTypes.any { it in mealTypes })

fun List<Recipe>.filteredBy(state: FilterState): List<Recipe> =
    if (state.isActive) filter(state::matches) else this

data class FilterOption(val value: String, val count: Int, val selected: Boolean)

data class FilterOptions(
    val difficulties: List<FilterOption> = emptyList(),
    val mealTypes: List<FilterOption> = emptyList(),
)

private val DIFFICULTY_ORDER = listOf("Easy", "Medium", "Hard")

/**
 * Options come from the data, not a fixed list (the API has no "Hard"), each with how many
 * loaded recipes have it. A picked option stays listed even at 0 so it can be unpicked.
 */
fun filterOptions(recipes: List<Recipe>, state: FilterState): FilterOptions {
    val difficultyCounts = recipes.filter { it.difficulty.isNotEmpty() }.groupingBy { it.difficulty }.eachCount()
    val mealCounts = recipes.flatMap { it.mealTypes.distinct() }.groupingBy { it }.eachCount()
    val difficulties = (difficultyCounts.keys + state.difficulties)
        .sortedWith(compareBy({ DIFFICULTY_ORDER.indexOf(it).let { i -> if (i < 0) Int.MAX_VALUE else i } }, { it }))
        .map { FilterOption(it, difficultyCounts[it] ?: 0, it in state.difficulties) }
    val mealTypes = (mealCounts.keys + state.mealTypes)
        .sortedWith(compareByDescending<String> { mealCounts[it] ?: 0 }.thenBy { it })
        .map { FilterOption(it, mealCounts[it] ?: 0, it in state.mealTypes) }
    return FilterOptions(difficulties, mealTypes)
}
