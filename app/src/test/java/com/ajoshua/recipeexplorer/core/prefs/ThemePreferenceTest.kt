package com.ajoshua.recipeexplorer.core.prefs

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThemePreferenceTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun `first run follows the system`() {
        assertEquals(ThemeMode.SYSTEM, ThemePreference(context).mode)
    }

    @Test
    fun `chosen mode is saved and applied`() {
        ThemePreference(context).mode = ThemeMode.DARK

        assertEquals(ThemeMode.DARK, ThemePreference(context).mode)
        assertEquals(AppCompatDelegate.MODE_NIGHT_YES, AppCompatDelegate.getDefaultNightMode())
    }

    @Test
    fun `unknown saved value falls back to system`() {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("theme_mode", "PURPLE").commit()

        assertEquals(ThemeMode.SYSTEM, ThemePreference(context).mode)
    }
}
