package com.ajoshua.recipeexplorer.core.ui

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.View

/** Gentle pulse while content loads; still when the system turns animations off. */
class SkeletonPulse(private val view: View) {
    private var animator: ObjectAnimator? = null

    fun start() {
        if (animator != null || !ValueAnimator.areAnimatorsEnabled()) return
        animator = ObjectAnimator.ofFloat(view, View.ALPHA, 1f, 0.45f).apply {
            duration = 750
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }
    }

    fun stop() {
        animator?.cancel()
        animator = null
        view.alpha = 1f
    }
}
