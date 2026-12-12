package com.ajoshua.recipeexplorer.feature.completed

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.core.ui.RecipeAdapter
import com.ajoshua.recipeexplorer.core.ui.TabHost
import com.ajoshua.recipeexplorer.core.ui.UNDO_DURATION_MS
import com.ajoshua.recipeexplorer.core.ui.aboveTabs
import com.ajoshua.recipeexplorer.core.ui.collectWhileStarted
import com.ajoshua.recipeexplorer.core.ui.padForStatusBar
import com.ajoshua.recipeexplorer.core.ui.show
import com.ajoshua.recipeexplorer.core.ui.withEggy
import com.ajoshua.recipeexplorer.databinding.FragmentCompletedBinding
import com.ajoshua.recipeexplorer.feature.recipes.FilterHost
import com.ajoshua.recipeexplorer.feature.recipes.FilterSheet
import com.ajoshua.recipeexplorer.feature.recipes.FilterState
import com.ajoshua.recipeexplorer.feature.recipes.ListTools
import com.ajoshua.recipeexplorer.feature.recipes.showNoMatch
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class CompletedFragment : Fragment(), FilterHost {

    private val viewModel: CompletedViewModel by viewModels()
    private var _binding: FragmentCompletedBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: RecipeAdapter
    private lateinit var tools: ListTools

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCompletedBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.header.padForStatusBar()
        adapter = RecipeAdapter(onOpen = ::openRecipe, onToggleBookmark = viewModel::toggleBookmark)
        binding.list.adapter = adapter
        val controls = viewModel.controls
        tools = ListTools(
            binding.tools, R.string.completed_search_hint, controls.query.value, binding.list,
            onQuery = controls::setQuery, onToggleDifficulty = controls::toggleDifficulty,
            onOpenFilters = { openFilterSheet() }, onClearFilters = { controls.setFilters(FilterState()) },
        )

        collectWhileStarted(viewModel.uiState, ::render)
        collectWhileStarted(viewModel.events) { event ->
            when (event) {
                is CompletedEvent.Saved -> Snackbar.make(binding.root, R.string.bookmark_saved, Snackbar.LENGTH_SHORT)
                    .withEggy().aboveTabs(this).show()
                is CompletedEvent.Unsaved ->
                    Snackbar.make(binding.root, getString(R.string.bookmark_removed_named, event.name), UNDO_DURATION_MS)
                        .setAction(R.string.undo) { viewModel.undoUnsave(event) }
                        .aboveTabs(this)
                        .show()
            }
        }
    }

    private fun render(state: CompletedUiState) {
        val cards = state.cards ?: return
        val list = state.list
        adapter.submitList(list.shown)
        tools.render(list)
        binding.empty.root.isVisible = list.shown.isEmpty()
        binding.list.isVisible = list.shown.isNotEmpty()
        if (cards.isEmpty()) {
            binding.empty.show(
                R.drawable.ic_eggy_sleepy, R.string.completed_empty_title, getString(R.string.completed_empty_body),
                R.string.completed_empty_action,
            ) { (activity as? TabHost)?.openTab(R.id.bookmarks_graph) }
        } else if (list.shown.isEmpty()) {
            binding.empty.showNoMatch(this, list, R.string.completed_no_match_title, viewModel.controls, tools)
        }
        binding.headerEggy.isVisible = cards.isNotEmpty()
        binding.count.isVisible = cards.isNotEmpty()
        binding.count.text = getString(
            R.string.completed_count,
            resources.getQuantityString(R.plurals.completed_count_recipes, cards.size, cards.size),
            resources.getQuantityString(R.plurals.completed_count_times, state.timesInTotal, state.timesInTotal),
        )
    }

    override val filterSource: List<Recipe> get() = viewModel.uiState.value.list.searched.map { it.recipe }
    override val currentFilters: FilterState get() = viewModel.controls.currentFilters
    override fun applyFilters(filters: FilterState) = viewModel.controls.setFilters(filters)
    override fun filterNote(count: Int): String = getString(R.string.completed_filter_note, count)
    override fun showAllLabel(count: Int): String = getString(R.string.filter_show_all_saved, count)

    private fun openFilterSheet() {
        if (childFragmentManager.findFragmentByTag(FilterSheet.TAG) == null) {
            FilterSheet().show(childFragmentManager, FilterSheet.TAG)
        }
    }

    private fun openRecipe(recipe: Recipe) {
        tools.hideKeyboard()
        findNavController().navigate(CompletedFragmentDirections.toDetail(recipeId = recipe.id))
    }

    override fun onDestroyView() {
        binding.list.adapter = null
        super.onDestroyView()
        _binding = null
    }
}
