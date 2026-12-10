package com.ajoshua.recipeexplorer.core.ui

import androidx.annotation.IdRes

/** Lets a screen switch bottom tabs, e.g. "View" on the saved-to-bookmarks snackbar. */
interface TabHost {
    fun openTab(@IdRes graphId: Int)
}
