package com.ajoshua.recipeexplorer.core.prefs

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode(val nightMode: Int) {
    SYSTEM(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM),
    LIGHT(AppCompatDelegate.MODE_NIGHT_NO),
    DARK(AppCompatDelegate.MODE_NIGHT_YES),
}

/** The app's only setting. One value, so SharedPreferences rather than DataStore. */
@Singleton
class ThemePreference @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var mode: ThemeMode
        get() = prefs.getString(KEY_MODE, null)
            ?.let { saved -> ThemeMode.entries.firstOrNull { it.name == saved } }
            ?: ThemeMode.SYSTEM
        set(value) {
            prefs.edit { putString(KEY_MODE, value.name) }
            apply(value)
        }

    fun applySaved() = apply(mode)

    private fun apply(mode: ThemeMode) {
        if (AppCompatDelegate.getDefaultNightMode() != mode.nightMode) {
            AppCompatDelegate.setDefaultNightMode(mode.nightMode)
        }
    }

    private companion object {
        const val FILE = "settings"
        const val KEY_MODE = "theme_mode"
    }
}
