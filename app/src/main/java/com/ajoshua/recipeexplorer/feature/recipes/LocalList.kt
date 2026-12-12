package com.ajoshua.recipeexplorer.feature.recipes

import androidx.lifecycle.SavedStateHandle
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.core.ui.RecipeCard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import java.text.Normalizer
import java.util.Locale

/**
 * A saved list (Bookmarks, Completed) narrowed on the device: a search over what's already
 * stored, then the same filters as Recipes. No network, so it works offline.
 */
data class LocalListState(
    /** Null until Room answers, so the empty state never flashes on open. */
    val all: List<RecipeCard>? = null,
    val query: String = "",
    val filters: FilterState = FilterState(),
) {
    /** What the search leaves; filter counts and "Show N" are worked out from these. */
    val searched: List<RecipeCard> = all.orEmpty().filter { it.recipe.matchesQuery(query) }
    val shown: List<RecipeCard> = searched.filter { filters.matches(it.recipe) }
    /** From the whole list, so the chip row doesn't jump while typing. */
    val options: FilterOptions = filterOptions(all.orEmpty().map { it.recipe }, filters)
    val isSearching: Boolean get() = query.isNotBlank()
    val isNarrowed: Boolean get() = isSearching || filters.isActive
}

/** Every word must appear in the name, cuisine or a tag; case and accents don't matter. */
fun Recipe.matchesQuery(query: String): Boolean {
    val words = query.searchable().split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return true
    val haystack = (listOf(name, cuisine) + tags).joinToString(" ").searchable()
    return words.all { it in haystack }
}

private val MARKS = Regex("\\p{Mn}+")
private val SPACES = Regex("\\s+")

private fun String.searchable(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(MARKS, "").lowercase(Locale.ROOT).replace(SPACES, " ").trim()

/** The query and filters of a local list, kept in [SavedStateHandle] so they survive process death. */
class LocalListControls(private val handle: SavedStateHandle) {

    val query: StateFlow<String> = handle.getStateFlow(KEY_QUERY, "")

    private val filters: Flow<FilterState> = combine(
        handle.getStateFlow(KEY_DIFFICULTIES, arrayListOf<String>()),
        handle.getStateFlow(KEY_MEAL_TYPES, arrayListOf<String>()),
    ) { difficulties, meals -> FilterState(difficulties.toSet(), meals.toSet()) }

    val currentFilters: FilterState
        get() = FilterState(
            handle.get<ArrayList<String>>(KEY_DIFFICULTIES).orEmpty().toSet(),
            handle.get<ArrayList<String>>(KEY_MEAL_TYPES).orEmpty().toSet(),
        )

    fun state(cards: Flow<List<RecipeCard>>): Flow<LocalListState> =
        combine(cards, query, filters) { all, q, f -> LocalListState(all, q, f) }

    fun setQuery(text: String) {
        handle[KEY_QUERY] = text
    }

    fun setFilters(state: FilterState) {
        handle[KEY_DIFFICULTIES] = ArrayList(state.difficulties.sorted())
        handle[KEY_MEAL_TYPES] = ArrayList(state.mealTypes.sorted())
    }

    fun toggleDifficulty(value: String) {
        val current = currentFilters
        val next = if (value in current.difficulties) current.difficulties - value else current.difficulties + value
        setFilters(current.copy(difficulties = next))
    }

    fun clearAll() {
        setQuery("")
        setFilters(FilterState())
    }

    private companion object {
        const val KEY_QUERY = "local_query"
        const val KEY_DIFFICULTIES = "local_difficulties"
        const val KEY_MEAL_TYPES = "local_meal_types"
    }
}
