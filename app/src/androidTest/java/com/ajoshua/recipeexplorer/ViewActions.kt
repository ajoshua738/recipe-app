package com.ajoshua.recipeexplorer

import android.view.View
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import com.google.android.material.appbar.AppBarLayout
import org.hamcrest.Matcher

/** Collapses the details photo so the tab pages have the screen, even on a small device. */
fun collapseAppBar(): ViewAction = object : ViewAction {
    override fun getConstraints(): Matcher<View> = isAssignableFrom(AppBarLayout::class.java)
    override fun getDescription() = "collapse the app bar"
    override fun perform(uiController: UiController, view: View) {
        (view as AppBarLayout).setExpanded(false, false)
        uiController.loopMainThreadUntilIdle()
    }
}
