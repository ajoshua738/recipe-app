package com.ajoshua.recipeexplorer

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withContentDescription
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.rules.ActivityScenarioRule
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
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.allOf
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

/** Cook mode end to end, and search on a saved list, over a fake repository. */
@HiltAndroidTest
@UninstallModules(RepositoryModule::class, ConnectivityModule::class)
class CookAndSavedListsUiTest {

    // Each recipe has two ingredients (Flour, Water) and two steps (Mix, Bake).
    private val repo = FakeRecipeRepository(
        all = listOf(
            recipe(1, "Classic Margherita Pizza"),
            recipe(2, "Chicken Karahi", difficulty = "Medium"),
            recipe(3, "Caprese Salad"),
        ),
    )

    @BindValue @JvmField val repository: RecipeRepository = repo
    @BindValue @JvmField val connectivity: ConnectivityObserver = FakeConnectivity()

    private val hilt = HiltAndroidRule(this)
    private val activity = ActivityScenarioRule(MainActivity::class.java)

    @get:Rule val rules: RuleChain = RuleChain.outerRule(hilt).around(activity)

    @Before fun inject() = hilt.inject()

    @Test
    fun cookARecipe_fromBookmarkToBonAppetit_landsInCompleted() {
        eventually { onView(withText("Classic Margherita Pizza")).check(matches(isDisplayed())) }
        onView(withText("Classic Margherita Pizza")).perform(click())

        // Not bookmarked: the lists are read-only and the card asks for a bookmark first.
        eventually { onView(withText(R.string.cook_locked_title)).check(matches(isDisplayed())) }
        onView(withText(R.string.cook_locked_action)).perform(clickInHeader())
        eventually { onView(withText(R.string.cook_ready_action)).check(matches(isDisplayed())) }
        onView(withText(R.string.cook_ready_action)).perform(clickInHeader())

        // Each wait is for the rows to redraw as checkboxes, which lands a frame after the state.
        eventually { onView(withText(R.string.ingredients_note)).check(matches(isDisplayed())) }
        onView(allOf(withText("Flour"), isDisplayed())).perform(click())
        eventually { onView(withText("1 of 2 ticked")).check(matches(isDisplayed())) }
        onView(allOf(withText("Water"), isDisplayed())).perform(click())
        eventually { onView(allOf(withText(R.string.go_to_steps), isDisplayed())).check(matches(isDisplayed())) }
        onView(allOf(withText(R.string.go_to_steps), isDisplayed())).perform(click())

        eventually { onView(allOf(withText(R.string.step_up_next), isDisplayed())).check(matches(isDisplayed())) }
        onView(allOf(withText("Mix"), isDisplayed())).perform(click())
        eventually { onView(withText("3 of 4 done")).check(matches(isDisplayed())) }
        onView(allOf(withText("Bake"), isDisplayed())).perform(click())

        eventually { onView(withText(R.string.cook_done_title)).check(matches(isDisplayed())) }
        onView(withText(R.string.cook_done_see)).perform(click())

        eventually { onView(withText("Done 1×")).check(matches(isDisplayed())) }
        onView(withText("Classic Margherita Pizza")).check(matches(isDisplayed()))
    }

    @Test
    fun searchBookmarks_narrowsLocally_andHandsANoMatchToRecipes() {
        runBlocking {
            repo.setBookmarked(1, true, savedAt = 10)
            repo.setBookmarked(3, true, savedAt = 30)
        }
        eventually { onView(withText("Classic Margherita Pizza")).check(matches(isDisplayed())) }
        onView(withId(R.id.bookmarks_graph)).perform(click())

        eventually { onView(withId(R.id.search_input)).check(matches(isDisplayed())) }
        onView(withId(R.id.search_input)).perform(replaceText("PIZZA"), closeSoftKeyboard())
        eventually { onView(withText("1 of 2 matches “PIZZA”")).check(matches(isDisplayed())) }

        onView(withId(R.id.search_input)).perform(replaceText("karahi"), closeSoftKeyboard())
        eventually { onView(withText(R.string.bookmarks_no_match_title)).check(matches(isDisplayed())) }
        onView(withText(R.string.list_search_all)).perform(click())

        // Recipes searches everything for the same words and finds it.
        eventually { onView(withText("1 result for “karahi”")).check(matches(isDisplayed())) }
        onView(withText("Chicken Karahi")).check(matches(isDisplayed()))
    }

    @Test
    fun switchingTabs_alwaysLandsOnTheList_notARecipeLeftOpen() {
        eventually { onView(withText("Caprese Salad")).check(matches(isDisplayed())) }
        onView(withText("Caprese Salad")).perform(click())
        eventually { onView(withContentDescription("Bookmark Caprese Salad")).check(matches(isDisplayed())) }
        onView(withContentDescription("Bookmark Caprese Salad")).perform(click())

        // "View" on the snackbar jumps to Bookmarks; Recipes then opens on its list.
        eventually { onView(withText(R.string.bookmark_view)).perform(click()) }
        eventually { onView(withText("1 recipe, newest first. Works offline too.")).check(matches(isDisplayed())) }
        onView(withId(R.id.recipes_graph)).perform(click())
        eventually { onView(withId(R.id.search_input)).check(matches(isDisplayed())) }
        onView(withText("Classic Margherita Pizza")).check(matches(isDisplayed()))
    }
}
