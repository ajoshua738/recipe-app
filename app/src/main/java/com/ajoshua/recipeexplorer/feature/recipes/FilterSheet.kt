package com.ajoshua.recipeexplorer.feature.recipes

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.databinding.SheetFiltersBinding
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

/** The screen a [FilterSheet] filters: Recipes (what's loaded) or a saved list. */
interface FilterHost {
    /** Recipes the counts and "Show N" are worked out from. */
    val filterSource: List<Recipe>
    val currentFilters: FilterState
    fun applyFilters(filters: FilterState)
    fun filterNote(count: Int): String

    /** The button with no filters picked, e.g. "Show all 30 loaded". */
    fun showAllLabel(count: Int): String
}

/**
 * Filters edit a draft; nothing changes on the list until "Show N recipes". Counts and the
 * preview come from the parent screen's recipes ([FilterHost]).
 */
class FilterSheet : BottomSheetDialogFragment() {

    private val host get() = requireParentFragment() as FilterHost
    private var _binding: SheetFiltersBinding? = null
    private val binding get() = _binding!!
    private lateinit var draft: FilterState

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = SheetFiltersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        (dialog as? BottomSheetDialog)?.behavior?.apply {
            state = BottomSheetBehavior.STATE_EXPANDED
            skipCollapsed = true
        }
        draft = savedInstanceState?.toFilterState() ?: host.currentFilters
        binding.clearAll.setOnClickListener {
            draft = FilterState()
            render()
        }
        binding.apply.setOnClickListener {
            host.applyFilters(draft)
            dismiss()
        }
        render()
    }

    private fun render() {
        val loaded = host.filterSource
        val options = filterOptions(loaded, draft)
        binding.difficultyGroup.setOptions(options.difficulties) { value ->
            draft = draft.copy(difficulties = draft.difficulties.toggle(value))
            render()
        }
        binding.mealGroup.setOptions(options.mealTypes) { value ->
            draft = draft.copy(mealTypes = draft.mealTypes.toggle(value))
            render()
        }
        binding.note.text = host.filterNote(loaded.size)
        binding.clearAll.isEnabled = draft.isActive
        renderApply(loaded)
    }

    private fun renderApply(loaded: List<Recipe>) {
        val matches = loaded.filteredBy(draft).size
        val none = draft.isActive && matches == 0
        binding.apply.text = when {
            !draft.isActive -> host.showAllLabel(loaded.size)
            none -> getString(R.string.filter_show_none)
            else -> resources.getQuantityString(R.plurals.filter_show, matches, matches)
        }
        binding.apply.isEnabled = !none
    }

    private fun ChipGroup.setOptions(options: List<FilterOption>, onToggle: (String) -> Unit) {
        removeAllViews()
        options.forEach { option ->
            addView(Chip(context).apply {
                text = getString(R.string.filter_option_count, option.value, option.count)
                contentDescription = resources.getQuantityString(R.plurals.filter_option_a11y, option.count, option.value, option.count)
                isCheckable = true
                isChecked = option.selected
                setOnClickListener { onToggle(option.value) }
            })
        }
    }

    private fun Set<String>.toggle(value: String) = if (value in this) this - value else this + value

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::draft.isInitialized) {
            outState.putAll(bundleOf(
                KEY_DIFFICULTIES to ArrayList(draft.difficulties),
                KEY_MEALS to ArrayList(draft.mealTypes),
            ))
        }
    }

    private fun Bundle.toFilterState(): FilterState? {
        val difficulties = getStringArrayList(KEY_DIFFICULTIES) ?: return null
        val meals = getStringArrayList(KEY_MEALS) ?: return null
        return FilterState(difficulties.toSet(), meals.toSet())
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "filters"
        private const val KEY_DIFFICULTIES = "draft_difficulties"
        private const val KEY_MEALS = "draft_meals"
    }
}
