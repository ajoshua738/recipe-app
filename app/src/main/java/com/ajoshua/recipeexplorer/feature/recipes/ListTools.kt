package com.ajoshua.recipeexplorer.feature.recipes

import android.view.inputmethod.EditorInfo
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.RecyclerView
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.core.ui.TabHost
import com.ajoshua.recipeexplorer.core.ui.show
import com.ajoshua.recipeexplorer.databinding.ViewListToolsBinding
import com.ajoshua.recipeexplorer.databinding.ViewStateMessageBinding

/** Search, filters and a "2 of 5 match" line above a saved list. */
class ListTools(
    private val b: ViewListToolsBinding,
    @StringRes hint: Int,
    initialQuery: String,
    list: RecyclerView,
    onQuery: (String) -> Unit,
    onToggleDifficulty: (String) -> Unit,
    onOpenFilters: () -> Unit,
    onClearFilters: () -> Unit,
) {
    private val filterRow = FilterRow(b.filtersButton, b.filtersBadge, b.quickChips, b.mealTypeChip, onToggleDifficulty) {
        hideKeyboard()
        onOpenFilters()
    }

    init {
        val input = b.searchInput
        input.setHint(hint)
        if (input.text.toString() != initialQuery) input.setText(initialQuery)
        b.searchClear.isVisible = initialQuery.isNotEmpty()
        input.doAfterTextChanged { text ->
            onQuery(text?.toString().orEmpty())
            b.searchClear.isVisible = !text.isNullOrEmpty()
        }
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) hideKeyboard()
            actionId == EditorInfo.IME_ACTION_SEARCH
        }
        b.searchClear.setOnClickListener { input.text?.clear() }
        b.clearFilters.setOnClickListener { onClearFilters() }
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) hideKeyboard()
            }
        })
    }

    fun render(state: LocalListState) {
        // Nothing to narrow until there's something saved.
        b.root.isVisible = !state.all.isNullOrEmpty()
        if (b.searchInput.text.toString() != state.query) b.searchInput.setText(state.query)
        filterRow.render(state.filters, state.options.difficulties)

        b.statusRow.isVisible = state.isNarrowed
        b.clearFilters.isVisible = state.filters.isActive
        val shown = state.shown.size
        val total = state.all.orEmpty().size
        val query = state.query.trim()
        val res = b.root.resources
        b.statusText.text = when {
            state.isSearching && state.filters.isActive ->
                res.getQuantityString(R.plurals.list_match_both, shown, shown, total, query)
            state.isSearching -> res.getQuantityString(R.plurals.list_match_query, shown, shown, total, query)
            else -> res.getQuantityString(R.plurals.list_match_filters, shown, shown, total)
        }
    }

    fun hideKeyboard() {
        b.searchInput.clearFocus()
        ViewCompat.getWindowInsetsController(b.root)?.hide(WindowInsetsCompat.Type.ime())
    }
}

/** A saved list with nothing left after search or filters: say why, and how to get out. */
fun ViewStateMessageBinding.showNoMatch(
    fragment: Fragment,
    state: LocalListState,
    @StringRes title: Int,
    controls: LocalListControls,
    tools: ListTools,
) {
    val query = state.query.trim()
    val searching = state.isSearching
    show(
        eggy = R.drawable.ic_eggy_search,
        title = fragment.getString(title),
        body = if (searching) fragment.getString(R.string.list_no_match_query, query) else fragment.getString(R.string.list_no_match_filters),
        action = if (searching) R.string.list_clear_search else R.string.clear_filters,
        onAction = { if (searching) controls.setQuery("") else controls.setFilters(FilterState()) },
        secondary = R.string.list_search_all.takeIf { searching },
        onSecondary = {
            tools.hideKeyboard()
            (fragment.activity as? TabHost)?.searchAllRecipes(query)
        },
    )
}
