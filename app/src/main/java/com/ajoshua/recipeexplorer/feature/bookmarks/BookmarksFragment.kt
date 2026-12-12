package com.ajoshua.recipeexplorer.feature.bookmarks

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.ItemTouchHelper
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.core.ui.RecipeAdapter
import com.ajoshua.recipeexplorer.core.ui.TabHost
import com.ajoshua.recipeexplorer.core.ui.UNDO_DURATION_MS
import com.ajoshua.recipeexplorer.core.ui.aboveTabs
import com.ajoshua.recipeexplorer.core.ui.collectWhileStarted
import com.ajoshua.recipeexplorer.core.ui.padForStatusBar
import com.ajoshua.recipeexplorer.core.ui.show
import com.ajoshua.recipeexplorer.databinding.FragmentBookmarksBinding
import com.ajoshua.recipeexplorer.feature.recipes.FilterHost
import com.ajoshua.recipeexplorer.feature.recipes.FilterSheet
import com.ajoshua.recipeexplorer.feature.recipes.FilterState
import com.ajoshua.recipeexplorer.feature.recipes.ListTools
import com.ajoshua.recipeexplorer.feature.recipes.showNoMatch
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class BookmarksFragment : Fragment(), FilterHost {

    private val viewModel: BookmarksViewModel by viewModels()
    private var _binding: FragmentBookmarksBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: RecipeAdapter
    private lateinit var tools: ListTools

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentBookmarksBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.header.padForStatusBar()
        // Every card here is bookmarked, so its bookmark button removes it (with Undo, like a swipe).
        adapter = RecipeAdapter(onOpen = ::openRecipe, onToggleBookmark = viewModel::remove)
        binding.list.adapter = adapter
        ItemTouchHelper(SwipeToRemove { position -> adapter.currentList.getOrNull(position)?.let { viewModel.remove(it.recipe) } })
            .attachToRecyclerView(binding.list)
        val controls = viewModel.controls
        tools = ListTools(
            binding.tools, R.string.bookmarks_search_hint, controls.query.value, binding.list,
            onQuery = controls::setQuery, onToggleDifficulty = controls::toggleDifficulty,
            onOpenFilters = { openFilterSheet() }, onClearFilters = { controls.setFilters(FilterState()) },
        )

        collectWhileStarted(viewModel.uiState, ::render)
        collectWhileStarted(viewModel.removed) { removed ->
            Snackbar.make(binding.root, getString(R.string.bookmark_removed_named, removed.name), UNDO_DURATION_MS)
                .setAction(R.string.undo) { viewModel.undo(removed) }
                .aboveTabs(this)
                .show()
        }
    }

    private fun render(state: BookmarksUiState) {
        val recipes = state.recipes ?: return
        val list = state.list
        adapter.submitList(list.shown)
        tools.render(list)
        binding.empty.root.isVisible = list.shown.isEmpty()
        binding.list.isVisible = list.shown.isNotEmpty()
        binding.count.isVisible = recipes.isNotEmpty()
        binding.headerEggy.isVisible = recipes.isNotEmpty()
        binding.count.text = resources.getQuantityString(R.plurals.bookmarks_count, recipes.size, recipes.size)
        if (recipes.isEmpty()) {
            binding.empty.show(
                R.drawable.ic_eggy_sleepy, R.string.bookmarks_empty_title, getString(R.string.bookmarks_empty_body),
                R.string.bookmarks_empty_action,
            ) { (activity as? TabHost)?.openTab(R.id.recipes_graph) }
        } else if (list.shown.isEmpty()) {
            binding.empty.showNoMatch(this, list, R.string.bookmarks_no_match_title, viewModel.controls, tools)
        }
    }

    override val filterSource: List<Recipe> get() = viewModel.uiState.value.list.searched.map { it.recipe }
    override val currentFilters: FilterState get() = viewModel.controls.currentFilters
    override fun applyFilters(filters: FilterState) = viewModel.controls.setFilters(filters)
    override fun filterNote(count: Int): String = getString(R.string.bookmarks_filter_note, count)
    override fun showAllLabel(count: Int): String = getString(R.string.filter_show_all_saved, count)

    private fun openFilterSheet() {
        if (childFragmentManager.findFragmentByTag(FilterSheet.TAG) == null) {
            FilterSheet().show(childFragmentManager, FilterSheet.TAG)
        }
    }

    private fun openRecipe(recipe: Recipe) {
        tools.hideKeyboard()
        findNavController().navigate(BookmarksFragmentDirections.toDetail(recipeId = recipe.id))
    }

    override fun onDestroyView() {
        binding.list.adapter = null
        super.onDestroyView()
        _binding = null
    }
}
