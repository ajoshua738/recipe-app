package com.ajoshua.recipeexplorer.feature.recipes

import com.ajoshua.recipeexplorer.core.model.AppError
import com.ajoshua.recipeexplorer.data.FeedMeta
import com.ajoshua.recipeexplorer.testutil.recipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipesReducerTest {

    private val ten = (1..10).map { recipe(it) }

    @Test
    fun `first load with no cache shows the skeleton`() {
        val state = reduceFeed(emptyList(), null, RequestState.Loading, RequestState.Idle, online = true)
        assertEquals(Screen.Skeleton, state.screen)
        assertEquals(Footer.None, state.footer)
    }

    @Test
    fun `failure with no cache is a full-screen error`() {
        val state = reduceFeed(emptyList(), null, RequestState.Failed(AppError.NoInternet), RequestState.Idle, online = false)
        assertEquals(Screen.Error(AppError.NoInternet), state.screen)
        assertFalse("no banner without cached recipes", state.isOffline)
    }

    @Test
    fun `failure with a cache keeps the cards`() {
        val state = reduceFeed(ten, FeedMeta(50, 1), RequestState.Failed(AppError.Timeout), RequestState.Idle, online = true)
        assertEquals(Screen.Content, state.screen)
        assertFalse(state.isRefreshing)
    }

    @Test
    fun `more pages show a loading footer, the last shows the end`() {
        assertEquals(Footer.Loading, reduceFeed(ten, FeedMeta(50, 1), RequestState.Idle, RequestState.Idle, true).footer)
        assertEquals(Footer.End(10), reduceFeed(ten, FeedMeta(10, 1), RequestState.Idle, RequestState.Idle, true).footer)
    }

    @Test
    fun `a failed page shows the retry footer`() {
        val state = reduceFeed(ten, FeedMeta(50, 1), RequestState.Idle, RequestState.Failed(AppError.Server(503)), true)
        assertEquals(Footer.Error(AppError.Server(503)), state.footer)
    }

    @Test
    fun `offline with a cache shows the banner`() {
        val state = reduceFeed(ten, FeedMeta(50, 99), RequestState.Idle, RequestState.Idle, online = false)
        assertTrue(state.isOffline)
        assertEquals(99L, state.savedAt)
    }

    @Test
    fun `an empty server response is an empty state, not an error`() {
        val state = reduceFeed(emptyList(), FeedMeta(0, 1), RequestState.Idle, RequestState.Idle, true)
        assertEquals(Screen.Empty, state.screen)
    }

    @Test
    fun `meta arriving before the feed rows is still loading, not empty`() {
        val state = reduceFeed(emptyList(), FeedMeta(50, 1), RequestState.Idle, RequestState.Idle, true)
        assertEquals(Screen.Skeleton, state.screen)
    }

    @Test
    fun `pull to refresh spins only over existing cards`() {
        assertTrue(reduceFeed(ten, FeedMeta(50, 1), RequestState.Loading, RequestState.Idle, true).isRefreshing)
        assertFalse(reduceFeed(emptyList(), null, RequestState.Loading, RequestState.Idle, true).isRefreshing)
    }
}
