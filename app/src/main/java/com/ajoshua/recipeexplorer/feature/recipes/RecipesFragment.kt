package com.ajoshua.recipeexplorer.feature.recipes

import android.os.Bundle
import android.os.Parcelable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.text.HtmlCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.core.prefs.ThemePreference
import com.ajoshua.recipeexplorer.core.ui.FooterAdapter
import com.ajoshua.recipeexplorer.core.ui.RecipeAdapter
import com.ajoshua.recipeexplorer.core.ui.RecipeCard
import com.ajoshua.recipeexplorer.core.ui.aboveTabs
import com.ajoshua.recipeexplorer.core.ui.SkeletonPulse
import com.ajoshua.recipeexplorer.core.ui.bindThemeButton
import com.ajoshua.recipeexplorer.core.ui.collectWhileStarted
import com.ajoshua.recipeexplorer.core.ui.formatSavedTime
import com.ajoshua.recipeexplorer.core.ui.padForStatusBar
import com.ajoshua.recipeexplorer.core.ui.show
import com.ajoshua.recipeexplorer.core.ui.showThemeMenu
import com.ajoshua.recipeexplorer.core.ui.text
import com.ajoshua.recipeexplorer.databinding.FragmentRecipesBinding
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import java.text.NumberFormat
import javax.inject.Inject

@AndroidEntryPoint
class RecipesFragment : Fragment() {

    @Inject lateinit var themePreference: ThemePreference

    private val viewModel: RecipesViewModel by viewModels()
    private var _binding: FragmentRecipesBinding? = null
    private val binding get() = _binding!!

    private lateinit var recipeAdapter: RecipeAdapter
    private lateinit var footerAdapter: FooterAdapter
    private var skeletonPulse: SkeletonPulse? = null

    // The feed's scroll position while a search is showing, restored when the search is cleared.
    private var lastMode: Mode? = null
    private var lastFilters: FilterState? = null
    private var feedScroll: Parcelable? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentRecipesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.header.padForStatusBar()
        skeletonPulse = SkeletonPulse(binding.skeleton)
        setUpList()
        setUpSearch()
        binding.filtersButton.setOnClickListener { openFilterSheet() }
        binding.mealTypeChip.setOnClickListener { openFilterSheet() }
        binding.mealTypeChip.setOnCloseIconClickListener { openFilterSheet() }
        binding.mealTypeChip.closeIconContentDescription = getString(R.string.choose_meal_type)
        binding.clearFilters.setOnClickListener { viewModel.clearFilters() }

        binding.themeButton.bindThemeButton(themePreference.mode)
        binding.themeButton.setOnClickListener { button ->
            showThemeMenu(button, themePreference.mode) { mode -> themePreference.mode = mode }
        }

        collectWhileStarted(viewModel.uiState, ::render)
        collectWhileStarted(viewModel.events) { event ->
            when (event) {
                is RecipesEvent.RefreshFailed ->
                    Snackbar.make(binding.root, R.string.refresh_failed, Snackbar.LENGTH_LONG)
                        .setAction(R.string.retry) { viewModel.refresh() }
                        .aboveTabs(this)
                .show()
                RecipesEvent.SearchingOffline ->
                    Snackbar.make(binding.root, R.string.searching_offline, Snackbar.LENGTH_LONG).aboveTabs(this).show()
            }
        }
    }

    private fun setUpList() {
        recipeAdapter = RecipeAdapter(onOpen = ::openRecipe, onToggleBookmark = viewModel::toggleBookmark)
        footerAdapter = FooterAdapter(onRetry = viewModel::retryLoadMore, onLoadMore = viewModel::loadMoreForFilters)
        binding.list.adapter = ConcatAdapter(
            ConcatAdapter.Config.Builder().setIsolateViewTypes(true).build(),
            recipeAdapter,
            footerAdapter,
        )
        binding.list.addOnScrollListener(nearEndListener)
        binding.swipeRefresh.setColorSchemeResources(R.color.ink)
        binding.swipeRefresh.setProgressBackgroundColorSchemeResource(R.color.sunny)
        binding.swipeRefresh.setOnRefreshListener { viewModel.refresh() }
    }

    private fun setUpSearch() {
        val input = binding.searchInput
        if (input.text.toString() != viewModel.queryText.value) input.setText(viewModel.queryText.value)
        input.doAfterTextChanged { text ->
            viewModel.onQueryChanged(text?.toString().orEmpty())
            binding.searchClear.isVisible = !text.isNullOrEmpty()
        }
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) hideKeyboard()
            actionId == EditorInfo.IME_ACTION_SEARCH
        }
        binding.searchClear.isVisible = input.text.isNotEmpty()
        binding.searchClear.setOnClickListener { input.text?.clear() }
        binding.searchBack.setOnClickListener {
            input.text?.clear()
            hideKeyboard()
        }
    }

    private fun render(state: RecipesUiState) {
        val context = requireContext()
        val modeChanged = lastMode != null && lastMode != state.mode
        val filtersChanged = lastFilters != null && lastFilters != state.filters
        lastFilters = state.filters
        if (modeChanged && state.mode == Mode.SEARCH) feedScroll = binding.list.layoutManager?.onSaveInstanceState()
        lastMode = state.mode

        // Footer after the cards land, or the list anchors on the footer and opens scrolled down.
        recipeAdapter.submitList(state.recipes.map(::RecipeCard)) {
            val b = _binding ?: return@submitList
            footerAdapter.footer = state.footer
            if (modeChanged) {
                if (state.mode == Mode.FEED && feedScroll != null) b.list.layoutManager?.onRestoreInstanceState(feedScroll)
                else b.list.scrollToPosition(0)
            } else if (filtersChanged) {
                b.list.scrollToPosition(0)
            }
            requestMoreIfNearEnd()
        }
        binding.swipeRefresh.isRefreshing = state.isRefreshing

        val searching = state.mode == Mode.SEARCH
        binding.greetingRow.isVisible = !searching
        binding.searchIcon.isVisible = !searching
        binding.searchBack.isVisible = searching
        binding.searchInput.hint = state.total
            ?.takeIf { !searching }
            ?.let { getString(R.string.search_hint, it) }
            ?: getString(R.string.search_hint_plain)

        val showSkeleton = state.screen == Screen.Skeleton
        binding.skeleton.isVisible = showSkeleton
        if (showSkeleton) skeletonPulse?.start() else skeletonPulse?.stop()
        binding.swipeRefresh.isVisible = state.screen == Screen.Content
        binding.state.root.isVisible = state.screen !is Screen.Content && !showSkeleton
        renderStateMessage(state)

        binding.statusRow.isVisible = state.screen == Screen.Content || showSkeleton || state.screen is Screen.NoMatches
        binding.statusLeft.text = statusText(state)
        binding.statusRight.text = state.savedAt
            ?.takeIf { state.screen == Screen.Content && !state.isOffline && !searching && !state.filters.isActive }
            ?.let { getString(R.string.updated_at, context.formatSavedTime(it)) }
            .orEmpty()

        renderFilters(state)

        binding.offlineBanner.isVisible = state.isOffline
        if (state.isOffline) {
            val time = state.savedAt?.let(context::formatSavedTime).orEmpty()
            binding.offlineText.text = HtmlCompat.fromHtml(
                getString(R.string.offline_banner, time), HtmlCompat.FROM_HTML_MODE_COMPACT,
            )
        }
    }

    private fun statusText(state: RecipesUiState): String {
        val query = state.query.orEmpty()
        val total = state.total ?: state.recipes.size
        return when {
            state.filters.isActive && state.screen != Screen.Skeleton ->
                resources.getQuantityString(R.plurals.matches_in_loaded, state.recipes.size, state.recipes.size, state.loaded.size)
            state.screen == Screen.Skeleton ->
                getString(if (state.mode == Mode.SEARCH) R.string.searching else R.string.loading_recipes)
            state.mode == Mode.SEARCH && state.searchIsOffline ->
                resources.getQuantityString(R.plurals.search_saved_results, total, total, query)
            state.mode == Mode.SEARCH -> resources.getQuantityString(R.plurals.search_results, total, total, query)
            state.isOffline -> resources.getQuantityString(R.plurals.saved_recipes_count, state.recipes.size, state.recipes.size)
            else -> resources.getQuantityString(R.plurals.recipes_count, total, total)
        }
    }

    private fun renderStateMessage(state: RecipesUiState) {
        when (val screen = state.screen) {
            is Screen.Error -> {
                val text = screen.error.text()
                binding.state.show(R.drawable.ic_eggy_sad, text.title, getString(text.body), R.string.try_again) {
                    viewModel.refresh()
                }
            }
            is Screen.NoResults -> binding.state.show(
                R.drawable.ic_eggy_search,
                getString(R.string.no_results_title, screen.query),
                getString(if (state.searchIsOffline) R.string.no_results_offline_body else R.string.no_results_body),
                R.string.clear_search,
            ) { binding.searchInput.text?.clear() }
            is Screen.NoMatches -> binding.state.show(
                R.drawable.ic_eggy_search, R.string.no_matches_title,
                getString(R.string.no_matches_body, screen.loaded), R.string.clear_filters,
            ) { viewModel.clearFilters() }
            Screen.Empty -> binding.state.show(
                R.drawable.ic_eggy_search, R.string.empty_feed_title, getString(R.string.empty_feed_body),
                R.string.try_again,
            ) { viewModel.refresh() }
            else -> Unit
        }
    }

    private var renderedOptions: List<FilterOption>? = null

    private fun renderFilters(state: RecipesUiState) {
        val filters = state.filters
        binding.filterScroll.isVisible = state.screen != Screen.Skeleton && state.screen !is Screen.Error &&
            state.screen != Screen.Empty && state.loaded.isNotEmpty()
        binding.filtersBadge.isVisible = filters.isActive
        binding.filtersBadge.text = NumberFormat.getIntegerInstance().format(filters.count)
        binding.filtersButton.contentDescription = if (filters.isActive) {
            resources.getQuantityString(R.plurals.filters_active, filters.count, filters.count)
        } else {
            getString(R.string.filters)
        }
        binding.clearFilters.isVisible = filters.isActive

        // Quick chips: one per difficulty in the loaded data; rebuilt only when the options change.
        val difficulties = state.filterOptions.difficulties
        if (difficulties != renderedOptions) {
            renderedOptions = difficulties
            binding.quickChips.removeAllViews()
            difficulties.forEach { option ->
                binding.quickChips.addView(com.google.android.material.chip.Chip(requireContext()).apply {
                    text = option.value
                    isCheckable = true
                    isChecked = option.selected
                    setOnClickListener { viewModel.toggleDifficulty(option.value) }
                })
            }
        }

        val meals = filters.mealTypes.sorted()
        binding.mealTypeChip.text = when (meals.size) {
            0 -> getString(R.string.meal_type)
            1 -> meals.first()
            else -> getString(R.string.meal_type_more, meals.first(), meals.size - 1)
        }
        binding.mealTypeChip.isCheckable = true
        binding.mealTypeChip.isChecked = meals.isNotEmpty()
        binding.mealTypeChip.isCheckable = false
    }

    private fun openFilterSheet() {
        if (childFragmentManager.findFragmentByTag(FilterSheet.TAG) == null) {
            FilterSheet().show(childFragmentManager, FilterSheet.TAG)
        }
    }

    private val nearEndListener = object : RecyclerView.OnScrollListener() {
        override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
            // dy is 0 for jumps (TalkBack scroll actions, keyboard End), which must page too.
            if (dy >= 0) requestMoreIfNearEnd()
        }

        override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
            // Scrolling the list means reading, not typing.
            if (newState == RecyclerView.SCROLL_STATE_DRAGGING) hideKeyboard()
        }
    }

    /** Prefetch: ask for the next page a few cards before the end, or when the list is too short to scroll. */
    private fun requestMoreIfNearEnd() {
        val b = _binding ?: return
        val layoutManager = b.list.layoutManager as? LinearLayoutManager ?: return
        val lastVisible = layoutManager.findLastVisibleItemPosition()
        if (lastVisible == RecyclerView.NO_POSITION) return
        if (lastVisible >= recipeAdapter.itemCount - 1 - PREFETCH_DISTANCE) viewModel.loadMore()
    }

    private fun hideKeyboard() {
        val b = _binding ?: return
        b.searchInput.clearFocus()
        ViewCompat.getWindowInsetsController(b.root)?.hide(WindowInsetsCompat.Type.ime())
    }

    private fun openRecipe(recipe: Recipe) {
        hideKeyboard()
        findNavController().navigate(RecipesFragmentDirections.toDetail(recipeId = recipe.id))
    }

    override fun onDestroyView() {
        skeletonPulse?.stop()
        skeletonPulse = null
        binding.list.adapter = null
        lastMode = null
        lastFilters = null
        renderedOptions = null
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val PREFETCH_DISTANCE = 3
    }
}
