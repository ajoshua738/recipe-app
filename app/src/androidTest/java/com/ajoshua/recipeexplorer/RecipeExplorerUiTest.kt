package com.ajoshua.recipeexplorer

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.swipeLeft
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.contrib.RecyclerViewActions
import androidx.test.espresso.matcher.ViewMatchers.hasDescendant
import androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withContentDescription
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.ajoshua.recipeexplorer.core.network.ConnectivityModule
import com.ajoshua.recipeexplorer.core.network.ConnectivityObserver
import com.ajoshua.recipeexplorer.core.ui.RecipeAdapter
import com.ajoshua.recipeexplorer.data.RecipeRepository
import com.ajoshua.recipeexplorer.data.RepositoryModule
import com.ajoshua.recipeexplorer.testutil.FakeConnectivity
import com.ajoshua.recipeexplorer.testutil.FakeRecipeRepository
import com.ajoshua.recipeexplorer.testutil.recipe
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import org.hamcrest.Matchers.allOf
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** End-to-end flows over a fake repository: no network, same answers every run. */
@HiltAndroidTest
@UninstallModules(RepositoryModule::class, ConnectivityModule::class)
class RecipeExplorerUiTest {

    private val repo = FakeRecipeRepository(
        all = listOf(
            recipe(1, "Classic Margherita Pizza", mealTypes = listOf("Dinner")),
            recipe(2, "Chicken Karahi", difficulty = "Medium", mealTypes = listOf("Lunch")),
            recipe(3, "Caprese Salad", mealTypes = listOf("Lunch")),
        ) + (4..15).map { recipe(it, "Dish $it") },
    )

    @BindValue @JvmField val repository: RecipeRepository = repo
    @BindValue @JvmField val connectivity: ConnectivityObserver = FakeConnectivity()

    private val hilt = HiltAndroidRule(this)
    private val activity = ActivityScenarioRule(MainActivity::class.java)

    // Hilt must inject before the activity starts.
    @get:Rule val rules: RuleChain = RuleChain.outerRule(hilt).around(activity)

    @Before fun inject() = hilt.inject()

    @Test
    fun openRecipe_showsIngredientsThenStepsOnSwipe() {
        eventually { onView(withText("Classic Margherita Pizza")).check(matches(isDisplayed())) }
        onView(withText("Classic Margherita Pizza")).perform(click())

        eventually { onView(withText("Ingredients (2)")).check(matches(isDisplayed())) }
        onView(withId(R.id.app_bar)).perform(collapseAppBar())
        onView(allOf(withText("Flour"), isDisplayed())).check(matches(isDisplayed()))

        onView(allOf(withText("Flour"), isDisplayed())).perform(swipeLeft())
        eventually { onView(allOf(withText("Bake"), isDisplayed())).check(matches(isDisplayed())) }
    }

    @Test
    fun search_findsMatches_andExplainsNoResults() {
        eventually { onView(withId(R.id.search_input)).check(matches(isDisplayed())) }
        onView(withId(R.id.search_input)).perform(replaceText("karahi"), closeSoftKeyboard())
        eventually { onView(withText("1 result for “karahi”")).check(matches(isDisplayed())) }
        onView(withText("Chicken Karahi")).check(matches(isDisplayed()))

        onView(withContentDescription(R.string.search_clear_text)).perform(click())
        onView(withId(R.id.search_input)).perform(replaceText("lasagne"), closeSoftKeyboard())
        eventually { onView(withText("No recipes match “lasagne”")).check(matches(isDisplayed())) }

        onView(withText(R.string.clear_search)).perform(click())
        eventually { onView(withText("15 recipes")).check(matches(isDisplayed())) }
    }

    @Test
    fun bookmark_showsOnBookmarksTab() {
        eventually { onView(withText("Classic Margherita Pizza")).check(matches(isDisplayed())) }
        onView(withId(R.id.list)).perform(
            RecyclerViewActions.scrollTo<RecipeAdapter.Holder>(hasDescendant(withText("Caprese Salad"))),
        )
        onView(withContentDescription("Bookmark Caprese Salad")).perform(click())

        onView(withId(R.id.bookmarks_graph)).perform(click())
        eventually { onView(withText("1 recipe, newest first. Works offline too.")).check(matches(isDisplayed())) }
        onView(withId(R.id.list)).check(matches(hasDescendant(withText("Caprese Salad"))))
    }

    @Test
    fun filters_narrowLoadedRecipes() {
        eventually { onView(withText("Classic Margherita Pizza")).check(matches(isDisplayed())) }
        onView(allOf(withText("Medium"), isDescendantOfA(withId(R.id.quick_chips)))).perform(click())
        eventually { onView(withText("1 match in 10 loaded")).check(matches(isDisplayed())) }
        onView(withText("Chicken Karahi")).check(matches(isDisplayed()))
    }

    @Test
    fun scrollingToTheEnd_loadsEveryPage() {
        eventually { onView(withText("Classic Margherita Pizza")).check(matches(isDisplayed())) }
        eventually {
            onView(withId(R.id.list)).perform(RecyclerViewActions.scrollToLastPosition<RecipeAdapter.Holder>())
            onView(withText("You've seen all 15 recipes!")).check(matches(isDisplayed()))
        }
    }
}
