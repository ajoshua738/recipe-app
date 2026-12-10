package com.ajoshua.recipeexplorer.core.ui

import android.animation.ValueAnimator
import android.widget.ImageButton
import androidx.core.content.ContextCompat
import com.ajoshua.recipeexplorer.R

/** Bookmark toggle look: grape and filled when saved, with a small pop when it changes. */
fun ImageButton.bindBookmark(bookmarked: Boolean, recipeName: String, animate: Boolean) {
    setImageResource(if (bookmarked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark)
    setBackgroundResource(if (bookmarked) R.drawable.bg_sticker_circle_bookmarked else R.drawable.bg_sticker_circle)
    imageTintList = ContextCompat.getColorStateList(context, if (bookmarked) R.color.grape else R.color.on_surface_soft)
    contentDescription = context.getString(
        if (bookmarked) R.string.bookmark_remove else R.string.bookmark_add, recipeName,
    )
    isSelected = bookmarked
    if (animate && ValueAnimator.areAnimatorsEnabled()) {
        animate().cancel()
        scaleX = 0.7f
        scaleY = 0.7f
        animate().scaleX(1f).scaleY(1f).setDuration(260)
            .setInterpolator(android.view.animation.OvershootInterpolator(3f)).start()
    }
}
