package com.ajoshua.recipeexplorer.core.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import com.ajoshua.recipeexplorer.databinding.ViewStateMessageBinding

/** Fills the shared full-screen message: Eggy's mood, title, body and an optional action. */
fun ViewStateMessageBinding.show(
    @DrawableRes eggy: Int,
    title: CharSequence,
    body: CharSequence,
    @StringRes action: Int? = null,
    @StringRes secondary: Int? = null,
    onSecondary: (() -> Unit)? = null,
    // Last, so a trailing lambda at the call site is the main action.
    onAction: (() -> Unit)? = null,
) {
    stateEggy.setImageResource(eggy)
    stateTitle.text = title
    stateBody.text = body
    stateAction.isVisible = action != null
    if (action != null) {
        stateAction.setText(action)
        stateAction.setOnClickListener { onAction?.invoke() }
    }
    stateSecondary.isVisible = secondary != null
    if (secondary != null) {
        stateSecondary.setText(secondary)
        stateSecondary.setOnClickListener { onSecondary?.invoke() }
    }
}

fun ViewStateMessageBinding.show(
    @DrawableRes eggy: Int,
    @StringRes title: Int,
    body: CharSequence,
    @StringRes action: Int? = null,
    onAction: (() -> Unit)? = null,
) = show(eggy, root.context.getString(title), body, action, onAction = onAction)
