package com.ajoshua.recipeexplorer

import android.app.Application
import com.ajoshua.recipeexplorer.core.prefs.ThemePreference
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class RecipeApp : Application() {

    @Inject lateinit var themePreference: ThemePreference

    override fun onCreate() {
        super.onCreate()
        // Before any Activity starts, so launch never flashes the wrong theme.
        themePreference.applySaved()
    }
}
