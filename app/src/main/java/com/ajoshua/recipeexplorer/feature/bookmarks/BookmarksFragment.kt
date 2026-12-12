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
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class BookmarksFragment : Fragment() {

    private val viewModel: BookmarksViewModel by viewModels()
    private var _binding: FragmentBookmarksBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: RecipeAdapter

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
        binding.empty.show(
            R.drawable.ic_eggy_sleepy, R.string.bookmarks_empty_title, getString(R.string.bookmarks_empty_body),
            R.string.bookmarks_empty_action,
        ) { (activity as? TabHost)?.openTab(R.id.recipes_graph) }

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
        adapter.submitList(recipes)
        binding.empty.root.isVisible = recipes.isEmpty()
        binding.list.isVisible = recipes.isNotEmpty()
        binding.count.isVisible = recipes.isNotEmpty()
        binding.headerEggy.isVisible = recipes.isNotEmpty()
        binding.count.text = resources.getQuantityString(R.plurals.bookmarks_count, recipes.size, recipes.size)
    }

    private fun openRecipe(recipe: Recipe) {
        findNavController().navigate(BookmarksFragmentDirections.toDetail(recipeId = recipe.id))
    }

    override fun onDestroyView() {
        binding.list.adapter = null
        super.onDestroyView()
        _binding = null
    }
}
