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
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class CompletedFragment : Fragment() {

    private val viewModel: CompletedViewModel by viewModels()
    private var _binding: FragmentCompletedBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: RecipeAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCompletedBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.header.padForStatusBar()
        adapter = RecipeAdapter(onOpen = ::openRecipe, onToggleBookmark = viewModel::toggleBookmark)
        binding.list.adapter = adapter
        binding.empty.show(
            R.drawable.ic_eggy_sleepy, R.string.completed_empty_title, getString(R.string.completed_empty_body),
            R.string.completed_empty_action,
        ) { (activity as? TabHost)?.openTab(R.id.bookmarks_graph) }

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
        adapter.submitList(cards)
        binding.empty.root.isVisible = cards.isEmpty()
        binding.list.isVisible = cards.isNotEmpty()
        binding.headerEggy.isVisible = cards.isNotEmpty()
        binding.count.isVisible = cards.isNotEmpty()
        binding.count.text = getString(
            R.string.completed_count,
            resources.getQuantityString(R.plurals.completed_count_recipes, cards.size, cards.size),
            resources.getQuantityString(R.plurals.completed_count_times, state.timesInTotal, state.timesInTotal),
        )
    }

    private fun openRecipe(recipe: Recipe) {
        findNavController().navigate(CompletedFragmentDirections.toDetail(recipeId = recipe.id))
    }

    override fun onDestroyView() {
        binding.list.adapter = null
        super.onDestroyView()
        _binding = null
    }
}
