package com.ajoshua.recipeexplorer.core.ui

import android.animation.ValueAnimator
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.widget.ImageView
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions

/**
 * The only way the app loads photos. Glide sizes the request to the view, so the
 * 1000px originals are downsampled, and it caches in memory and on disk (the CDN
 * sends no-store, so Glide's cache is the only image cache). The food sticker shows
 * while loading and stays if the photo fails or there's no URL.
 *
 * [stickerWhileLoading] false keeps the view's own background while loading: a cross-fade
 * from a square sticker into a wide photo would draw the photo squashed.
 */
fun ImageView.loadRecipeImage(
    url: String?,
    sticker: FoodSticker,
    stickerInset: Float = 0.2f,
    stickerWhileLoading: Boolean = true,
) {
    if (stickerWhileLoading) setBackgroundColor(ContextCompat.getColor(context, sticker.tile))
    val placeholder: Drawable? = ContextCompat.getDrawable(context, sticker.drawable)
        ?.let { InsetDrawable(it, stickerInset) }
    Glide.with(this)
        .load(url)
        .placeholder(placeholder.takeIf { stickerWhileLoading })
        .error(placeholder)
        .fallback(placeholder)
        .transition(
            if (ValueAnimator.areAnimatorsEnabled()) DrawableTransitionOptions.withCrossFade(CROSSFADE_MS)
            else DrawableTransitionOptions().dontTransition(),
        )
        .centerCrop()
        .into(this)
}

private const val CROSSFADE_MS = 180
