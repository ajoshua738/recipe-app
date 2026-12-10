package com.ajoshua.recipeexplorer.feature.recipes

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.text.HtmlCompat
import androidx.core.view.isVisible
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

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentRecipesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.header.padForStatusBar()
        skeletonPulse = SkeletonPulse(binding.skeleton)

        recipeAdapter = RecipeAdapter(onOpen = ::openRecipe, onToggleBookmark = viewModel::toggleBookmark)
        footerAdapter = FooterAdapter(onRetry = viewModel::retryLoadMore)
        binding.list.adapter = ConcatAdapter(
            ConcatAdapter.Config.Builder().setIsolateViewTypes(true).build(),
            recipeAdapter,
            footerAdapter,
        )
        binding.list.addOnScrollListener(nearEndListener)

        binding.swipeRefresh.setColorSchemeResources(R.color.ink)
        binding.swipeRefresh.setProgressBackgroundColorSchemeResource(R.color.sunny)
        binding.swipeRefresh.setOnRefreshListener { viewModel.refresh() }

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
                        .show()
            }
        }
    }

    private fun render(state: RecipesUiState) {
        val context = requireContext()
        // Footer after the cards land, or the list anchors on the footer and opens scrolled down.
        recipeAdapter.submitList(state.recipes) {
            if (_binding == null) return@submitList
            footerAdapter.footer = state.footer
            requestMoreIfNearEnd()
        }
        binding.swipeRefresh.isRefreshing = state.isRefreshing

        val showSkeleton = state.screen == Screen.Skeleton
        binding.skeleton.isVisible = showSkeleton
        if (showSkeleton) skeletonPulse?.start() else skeletonPulse?.stop()
        binding.swipeRefresh.isVisible = state.screen == Screen.Content
        binding.state.root.isVisible = state.screen is Screen.Error || state.screen == Screen.Empty
        when (val screen = state.screen) {
            is Screen.Error -> {
                val text = screen.error.text()
                binding.state.show(R.drawable.ic_eggy_sad, text.title, getString(text.body), R.string.try_again) {
                    viewModel.refresh()
                }
            }
            Screen.Empty -> binding.state.show(
                R.drawable.ic_eggy_search, R.string.empty_feed_title, getString(R.string.empty_feed_body),
                R.string.try_again,
            ) { viewModel.refresh() }
            else -> Unit
        }

        binding.statusRow.isVisible = state.screen != Screen.Empty && state.screen !is Screen.Error
        binding.statusLeft.text = when {
            showSkeleton -> getString(R.string.loading_recipes)
            state.isOffline -> getString(R.string.saved_recipes_count, state.recipes.size)
            else -> getString(R.string.recipes_count, state.total ?: state.recipes.size)
        }
        binding.statusRight.text = state.savedAt
            ?.takeIf { state.screen == Screen.Content && !state.isOffline }
            ?.let { getString(R.string.updated_at, context.formatSavedTime(it)) }
            .orEmpty()

        binding.offlineBanner.isVisible = state.isOffline
        if (state.isOffline) {
            val time = state.savedAt?.let(context::formatSavedTime).orEmpty()
            binding.offlineText.text = HtmlCompat.fromHtml(
                getString(R.string.offline_banner, time), HtmlCompat.FROM_HTML_MODE_COMPACT,
            )
        }
    }

    private val nearEndListener = object : RecyclerView.OnScrollListener() {
        override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
            if (dy > 0) requestMoreIfNearEnd()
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

    private fun openRecipe(recipe: Recipe) {
        findNavController().navigate(RecipesFragmentDirections.toDetail(recipeId = recipe.id))
    }

    override fun onDestroyView() {
        skeletonPulse?.stop()
        skeletonPulse = null
        binding.list.adapter = null
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val PREFETCH_DISTANCE = 3
    }
}
