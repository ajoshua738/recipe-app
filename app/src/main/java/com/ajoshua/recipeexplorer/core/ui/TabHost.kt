package com.ajoshua.recipeexplorer.core.ui

import android.view.View
import androidx.annotation.IdRes
import androidx.fragment.app.Fragment
import com.google.android.material.snackbar.Snackbar

/** The activity's bottom tabs, as screens see them. */
interface TabHost {
    /** Switches tab, e.g. "View" on the saved-to-bookmarks snackbar. */
    fun openTab(@IdRes graphId: Int)

    /** Opens Recipes and searches every recipe for [query] (from a saved list with no match). */
    fun searchAllRecipes(query: String)

    /** Snackbars on tab screens sit above this, not over the tabs. */
    val snackbarAnchor: View?
}

fun Snackbar.aboveTabs(fragment: Fragment): Snackbar {
    (fragment.activity as? TabHost)?.snackbarAnchor?.takeIf { it.isShown }?.let { anchorView = it }
    return this
}
