package com.ajoshua.recipeexplorer.feature.detail

import android.content.res.Configuration
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.core.ui.TabHost
import com.ajoshua.recipeexplorer.core.ui.UNDO_DURATION_MS
import com.ajoshua.recipeexplorer.core.ui.bindBookmark
import com.ajoshua.recipeexplorer.core.ui.collectWhileStarted
import com.ajoshua.recipeexplorer.core.ui.difficultyColor
import com.ajoshua.recipeexplorer.core.ui.formatMinutes
import com.ajoshua.recipeexplorer.core.ui.formatRating
import com.ajoshua.recipeexplorer.core.ui.loadRecipeImage
import com.ajoshua.recipeexplorer.core.ui.show
import com.ajoshua.recipeexplorer.core.ui.stickerFor
import com.ajoshua.recipeexplorer.core.ui.withEggy
import com.ajoshua.recipeexplorer.databinding.FragmentDetailBinding
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayoutMediator
import dagger.hilt.android.AndroidEntryPoint
import kotlin.math.abs

@AndroidEntryPoint
class DetailFragment : Fragment() {

    private val viewModel: DetailViewModel by viewModels()
    private var _binding: FragmentDetailBinding? = null
    private val binding get() = _binding!!

    private lateinit var ingredients: IngredientAdapter
    private lateinit var steps: StepAdapter
    private var pages: DetailPagesAdapter? = null
    private var mediator: TabLayoutMediator? = null
    private var shownRecipeId: Int? = null
    private var tabTitles: List<String> = emptyList()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        applyInsets()
        binding.back.setOnClickListener { findNavController().navigateUp() }
        binding.bookmark.setOnClickListener { viewModel.toggleBookmark() }
        binding.appBar.addOnOffsetChangedListener(titleFader)

        ingredients = IngredientAdapter(onToggle = viewModel::toggleIngredient)
        steps = StepAdapter()
        pages = DetailPagesAdapter(ingredients, steps)
        binding.pager.adapter = pages
        binding.pager.offscreenPageLimit = 1
        // The mediator rebuilds tabs whenever the pages change, so it owns the titles.
        mediator = TabLayoutMediator(binding.tabs, binding.pager) { tab, position ->
            tab.text = tabTitles.getOrNull(position)
        }.also { it.attach() }

        collectWhileStarted(viewModel.uiState, ::render)
        collectWhileStarted(viewModel.events) { event ->
            when (event) {
                DetailEvent.Saved -> Snackbar.make(binding.root, R.string.bookmark_saved, Snackbar.LENGTH_LONG)
                    .withEggy()
                    .setAction(R.string.bookmark_view) { (activity as? TabHost)?.openTab(R.id.bookmarks_graph) }
                    .show()
                is DetailEvent.Removed -> Snackbar.make(binding.root, R.string.bookmark_removed, UNDO_DURATION_MS)
                    .setAction(R.string.undo) { viewModel.undoRemove(event.savedAt) }
                    .show()
            }
        }
    }

    private fun render(state: DetailUiState) {
        binding.content.isVisible = state is DetailUiState.Loaded
        binding.missing.root.isVisible = state == DetailUiState.Missing
        when (state) {
            DetailUiState.Loading -> Unit
            DetailUiState.Missing -> binding.missing.show(
                R.drawable.ic_eggy_sad, R.string.missing_title, getString(R.string.missing_body), R.string.missing_action,
            ) { findNavController().navigateUp() }
            is DetailUiState.Loaded -> renderRecipe(state)
        }
    }

    private fun renderRecipe(state: DetailUiState.Loaded) {
        val recipe = state.recipe
        val firstBind = shownRecipeId != recipe.id
        shownRecipeId = recipe.id
        binding.bookmark.bindBookmark(recipe.isBookmarked, recipe.name, animate = !firstBind)
        ingredients.submit(recipe.ingredients, state.checked)
        steps.submit(recipe.instructions, stepsNote(recipe))
        tabTitles = listOf(
            getString(R.string.tab_ingredients, recipe.ingredients.size),
            getString(R.string.tab_steps, recipe.instructions.size),
        )
        tabTitles.forEachIndexed { i, title -> binding.tabs.getTabAt(i)?.text = title }
        if (!firstBind) return

        binding.hero.loadRecipeImage(recipe.imageUrl, stickerFor(recipe), stickerInset = 0.3f, stickerWhileLoading = false)
        binding.name.text = recipe.name
        binding.barTitle.text = recipe.name
        binding.rating.text = resources.getQuantityString(R.plurals.rating_reviews, recipe.reviewCount, formatRating(recipe.rating), recipe.reviewCount)
        binding.tags.isVisible = recipe.tags.isNotEmpty()
        binding.tags.text = recipe.tags.joinToString("  ") { "#$it" }
        binding.tags.contentDescription = getString(R.string.tags, recipe.tags.joinToString(", "))
        renderPills(recipe)
        renderStats(recipe)
    }

    private fun stepsNote(recipe: Recipe): String =
        if (recipe.totalMinutes > 0) {
            resources.getQuantityString(R.plurals.steps_note, recipe.instructions.size, recipe.instructions.size, requireContext().formatMinutes(recipe.totalMinutes))
        } else {
            resources.getQuantityString(R.plurals.steps_count, recipe.instructions.size, recipe.instructions.size)
        }

    private fun renderPills(recipe: Recipe) {
        binding.pills.removeAllViews()
        fun pill(text: String, color: Int) = binding.pills.addView(
            TextView(requireContext(), null, 0, R.style.Widget_Recipe_Badge).apply {
                this.text = text
                backgroundTintList = ContextCompat.getColorStateList(context, color)
            },
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, resources.getDimensionPixelSize(R.dimen.badge_height)),
        )
        if (recipe.cuisine.isNotEmpty()) pill(recipe.cuisine, R.color.lilac_fixed)
        if (recipe.difficulty.isNotEmpty()) pill(recipe.difficulty, difficultyColor(recipe.difficulty))
        recipe.mealTypes.forEach { pill(it, R.color.sky_fixed) }
    }

    private fun renderStats(recipe: Recipe) {
        val context = requireContext()
        fun minutes(value: Int) = if (value > 0) context.formatMinutes(value) else getString(R.string.stat_none)
        fun number(value: Int) = if (value > 0) value.toString() else getString(R.string.stat_none)
        val stats = listOf(
            Triple(binding.statPrep, binding.statPrepValue, minutes(recipe.prepMinutes) to R.string.stat_prep),
            Triple(binding.statCook, binding.statCookValue, minutes(recipe.cookMinutes) to R.string.stat_cook),
            Triple(binding.statServes, binding.statServesValue, number(recipe.servings) to R.string.stat_serves),
            Triple(binding.statCalories, binding.statCaloriesValue, number(recipe.caloriesPerServing) to R.string.stat_calories),
        )
        stats.forEach { (tile, value, data) ->
            value.text = data.first
            tile.contentDescription = "${getString(data.second)}: ${data.first}"
        }
    }

    /** Hero runs under the status bar; the bar and pages make room for the system bars. */
    private fun applyInsets() {
        val barHeight = resources.getDimensionPixelSize(R.dimen.detail_bar_height)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            binding.toolbar.updateLayoutParams { height = barHeight + bars.top }
            binding.toolbar.updatePadding(top = bars.top)
            binding.missing.root.updatePadding(top = bars.top, bottom = bars.bottom)
            pages?.bottomInset = bars.bottom
            insets
        }
    }

    /** The name fades into the bar once the photo has scrolled away. */
    private val titleFader = AppBarLayout.OnOffsetChangedListener { appBar, offset ->
        val b = _binding ?: return@OnOffsetChangedListener
        val range = (b.collapsing.height - b.collapsing.minimumHeight).coerceAtLeast(1)
        val collapsed = abs(offset).toFloat() / range
        b.barTitle.alpha = ((collapsed - FADE_START) / (1 - FADE_START)).coerceIn(0f, 1f)
        // White status icons over the photo, the theme's own once the bar is solid.
        setLightStatusBar(if (collapsed < FADE_START) false else !isNightMode())
    }

    private fun isNightMode() =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private fun setLightStatusBar(light: Boolean) {
        val window = activity?.window ?: return
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (controller.isAppearanceLightStatusBars != light) controller.isAppearanceLightStatusBars = light
    }

    override fun onDestroyView() {
        binding.appBar.removeOnOffsetChangedListener(titleFader)
        setLightStatusBar(!isNightMode())
        mediator?.detach()
        mediator = null
        binding.pager.adapter = null
        pages = null
        shownRecipeId = null
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val FADE_START = 0.75f
    }
}
