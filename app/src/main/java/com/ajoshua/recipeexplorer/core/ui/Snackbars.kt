package com.ajoshua.recipeexplorer.core.ui

import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import com.ajoshua.recipeexplorer.R
import com.google.android.material.snackbar.Snackbar

/** Puts a small Eggy before the snackbar's text. */
fun Snackbar.withEggy(@DrawableRes eggy: Int = R.drawable.ic_eggy_happy): Snackbar {
    val text = view.findViewById<TextView>(com.google.android.material.R.id.snackbar_text)
    val size = context.resources.getDimensionPixelSize(R.dimen.snackbar_eggy)
    val drawable = ContextCompat.getDrawable(context, eggy)?.apply { setBounds(0, 0, size, size) }
    text.setCompoundDrawablesRelative(drawable, null, null, null)
    text.compoundDrawablePadding = context.resources.getDimensionPixelSize(R.dimen.space_m)
    return this
}

/** Long enough to read and reach Undo; TalkBack users get more time from the system anyway. */
const val UNDO_DURATION_MS = 5_000
