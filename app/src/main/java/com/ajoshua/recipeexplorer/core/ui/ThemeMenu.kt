package com.ajoshua.recipeexplorer.core.ui

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.PopupWindow
import androidx.core.view.isInvisible
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.core.prefs.ThemeMode
import com.ajoshua.recipeexplorer.databinding.ItemThemeOptionBinding
import com.ajoshua.recipeexplorer.databinding.PopupThemeMenuBinding

private fun ThemeMode.icon() = when (this) {
    ThemeMode.SYSTEM -> R.drawable.ic_theme_system
    ThemeMode.LIGHT -> R.drawable.ic_theme_light
    ThemeMode.DARK -> R.drawable.ic_theme_dark
}

private fun ThemeMode.label() = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

/** Shows the current choice on the header button. */
fun ImageButton.bindThemeButton(mode: ThemeMode) {
    setImageResource(mode.icon())
    contentDescription = context.getString(R.string.theme_button_description, context.getString(mode.label()))
}

/** Opens the System / Light / Dark menu under [anchor]. */
fun showThemeMenu(anchor: View, current: ThemeMode, onPick: (ThemeMode) -> Unit) {
    val binding = PopupThemeMenuBinding.inflate(LayoutInflater.from(anchor.context))
    // Inflated without a parent, so the root's 240dp width must be given here.
    val width = anchor.resources.getDimensionPixelSize(R.dimen.theme_menu_width)
    val popup = PopupWindow(binding.root, width, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, true)
    val options = listOf(
        binding.optionSystem to ThemeMode.SYSTEM,
        binding.optionLight to ThemeMode.LIGHT,
        binding.optionDark to ThemeMode.DARK,
    )
    options.forEach { (row, mode) -> row.bind(mode, selected = mode == current) {
        popup.dismiss()
        if (mode != current) onPick(mode)
    } }
    popup.elevation = 0f
    popup.showAsDropDown(anchor, 0, anchor.resources.getDimensionPixelSize(R.dimen.space_s), Gravity.END)
    binding.optionSystem.root.post { options.first { it.second == current }.first.root.requestFocus() }
}

private fun ItemThemeOptionBinding.bind(mode: ThemeMode, selected: Boolean, onClick: () -> Unit) {
    icon.setImageResource(mode.icon())
    label.setText(mode.label())
    check.isInvisible = !selected
    root.isSelected = selected
    root.contentDescription = label.text
    root.accessibilityDelegate = object : View.AccessibilityDelegate() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: android.view.accessibility.AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(host, info)
            info.isCheckable = true
            info.isChecked = selected
        }
    }
    root.setOnClickListener { onClick() }
}
