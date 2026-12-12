package com.ajoshua.recipeexplorer.feature.recipes

import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import com.ajoshua.recipeexplorer.R
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import java.text.NumberFormat

/** The row under a search box: Filters (with a count), a quick chip per difficulty, Meal type. */
class FilterRow(
    private val button: View,
    private val badge: TextView,
    private val quickChips: ChipGroup,
    private val mealTypeChip: Chip,
    private val onToggleDifficulty: (String) -> Unit,
    onOpenSheet: () -> Unit,
) {
    private var renderedOptions: List<FilterOption>? = null

    init {
        button.setOnClickListener { onOpenSheet() }
        mealTypeChip.setOnClickListener { onOpenSheet() }
        mealTypeChip.setOnCloseIconClickListener { onOpenSheet() }
    }

    fun render(filters: FilterState, difficulties: List<FilterOption>) {
        val res = button.resources
        badge.isVisible = filters.isActive
        badge.text = NumberFormat.getIntegerInstance().format(filters.count)
        button.contentDescription = if (filters.isActive) {
            res.getQuantityString(R.plurals.filters_active, filters.count, filters.count)
        } else {
            res.getString(R.string.filters)
        }

        // Rebuilt only when the options change, so a tap doesn't flicker the row.
        if (difficulties != renderedOptions) {
            renderedOptions = difficulties
            quickChips.removeAllViews()
            difficulties.forEach { option ->
                quickChips.addView(Chip(quickChips.context).apply {
                    text = option.value
                    isCheckable = true
                    isChecked = option.selected
                    setOnClickListener { onToggleDifficulty(option.value) }
                })
            }
        }

        val meals = filters.mealTypes.sorted()
        mealTypeChip.text = when (meals.size) {
            0 -> res.getString(R.string.meal_type)
            1 -> meals.first()
            else -> res.getString(R.string.meal_type_more, meals.first(), meals.size - 1)
        }
        // Checked look without letting a tap toggle it: the tap opens the sheet.
        mealTypeChip.isCheckable = true
        mealTypeChip.isChecked = meals.isNotEmpty()
        mealTypeChip.isCheckable = false
    }
}
