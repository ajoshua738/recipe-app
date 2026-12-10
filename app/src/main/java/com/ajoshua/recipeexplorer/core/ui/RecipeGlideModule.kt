package com.ajoshua.recipeexplorer.core.ui

import android.content.Context
import com.bumptech.glide.GlideBuilder
import com.bumptech.glide.annotation.GlideModule
import com.bumptech.glide.load.engine.cache.InternalCacheDiskCacheFactory
import com.bumptech.glide.module.AppGlideModule

@GlideModule
class RecipeGlideModule : AppGlideModule() {
    override fun applyOptions(context: Context, builder: GlideBuilder) {
        builder.setDiskCache(InternalCacheDiskCacheFactory(context, "recipe_images", DISK_CACHE_BYTES))
    }

    override fun isManifestParsingEnabled() = false

    private companion object {
        const val DISK_CACHE_BYTES = 100L * 1024 * 1024
    }
}
