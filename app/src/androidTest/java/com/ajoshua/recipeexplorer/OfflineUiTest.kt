package com.ajoshua.recipeexplorer

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.ajoshua.recipeexplorer.core.model.AppError
import com.ajoshua.recipeexplorer.core.network.ConnectivityModule
import com.ajoshua.recipeexplorer.core.network.ConnectivityObserver
import com.ajoshua.recipeexplorer.data.RecipeRepository
import com.ajoshua.recipeexplorer.data.RepositoryModule
import com.ajoshua.recipeexplorer.testutil.FakeConnectivity
import com.ajoshua.recipeexplorer.testutil.FakeRecipeRepository
import com.ajoshua.recipeexplorer.testutil.recipe
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** First launch with no connection and nothing saved, then the connection returns. */
@HiltAndroidTest
@UninstallModules(RepositoryModule::class, ConnectivityModule::class)
class OfflineUiTest {

    private val repo = FakeRecipeRepository(all = (1..5).map { recipe(it, "Dish $it") })
        .apply { error = AppError.NoInternet }

    @BindValue @JvmField val repository: RecipeRepository = repo
    @BindValue @JvmField val connectivity: ConnectivityObserver = FakeConnectivity(online = false)

    private val hilt = HiltAndroidRule(this)
    private val activity = ActivityScenarioRule(MainActivity::class.java)
    @get:Rule val rules: RuleChain = RuleChain.outerRule(hilt).around(activity)

    @Before fun inject() = hilt.inject()

    @Test
    fun noCache_showsTheError_andTryAgainRecovers() {
        eventually { onView(withText(R.string.error_offline_title)).check(matches(isDisplayed())) }

        repo.error = null
        onView(withId(R.id.state_action)).perform(click())

        eventually { onView(withText("Dish 1")).check(matches(isDisplayed())) }
    }
}
