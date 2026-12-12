package com.ajoshua.recipeexplorer.feature.detail

import android.animation.ValueAnimator
import android.content.res.Configuration
import android.os.Bundle
import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.core.ui.StickerDialog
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
    private var collapseWhenCooking = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        applyInsets()
        binding.back.setOnClickListener { findNavController().navigateUp() }
        binding.bookmark.setOnClickListener { viewModel.toggleBookmark() }
        binding.appBar.addOnOffsetChangedListener(titleFader)

        ingredients = IngredientAdapter(onToggle = viewModel::toggleIngredient, onGoToSteps = { showPage(STEPS) })
        steps = StepAdapter(onToggle = viewModel::toggleStep, onGoToIngredients = { showPage(INGREDIENTS) })
        pages = DetailPagesAdapter(ingredients, steps)
        binding.pager.adapter = pages
        binding.pager.offscreenPageLimit = 1
        // The mediator rebuilds tabs whenever the pages change, so it owns the titles.
        mediator = TabLayoutMediator(binding.tabs, binding.pager) { tab, position ->
            tab.text = tabTitles.getOrNull(position)
        }.also { it.attach() }

        childFragmentManager.setFragmentResultListener(DONE_DIALOG, viewLifecycleOwner) { _, result ->
            if (result.getInt(StickerDialog.RESULT_CHOICE) == StickerDialog.PRIMARY) {
                (activity as? TabHost)?.openTab(R.id.completed_graph)
            }
        }
        childFragmentManager.setFragmentResultListener(STOP_DIALOG, viewLifecycleOwner) { _, result ->
            if (result.getInt(StickerDialog.RESULT_CHOICE) == StickerDialog.SECONDARY) viewModel.confirmStopCooking()
        }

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
                // Collapse once the cooking layout is drawn. The new state can arrive before or
                // after this event, so collapse now if it's already here, else on its render.
                DetailEvent.StartedCooking -> {
                    val cook = (viewModel.uiState.value as? DetailUiState.Loaded)?.cook
                    if (cook is CookState.Cooking) collapseForCooking() else collapseWhenCooking = true
                }
                is DetailEvent.ConfirmStopCooking -> showDialog(
                    STOP_DIALOG,
                    StickerDialog.newInstance(
                        key = STOP_DIALOG,
                        eggy = R.drawable.ic_eggy_sad,
                        title = getString(R.string.cook_stop_title),
                        body = resources.getQuantityString(R.plurals.cook_stop_body, event.ticks, event.ticks),
                        primary = getString(R.string.cook_stop_keep),
                        secondary = getString(R.string.cook_stop_remove),
                    ),
                )
                is DetailEvent.DoStepFirst ->
                    Snackbar.make(binding.root, getString(R.string.step_do_first, event.stepNumber), Snackbar.LENGTH_SHORT).show()
                DetailEvent.StoppedCooking -> Snackbar.make(binding.root, R.string.cook_stopped, Snackbar.LENGTH_LONG).show()
                is DetailEvent.Completed -> {
                    // Behind the dialog, open the photo again so the "Cook again" card is in view.
                    binding.appBar.setExpanded(true, false)
                    showCompletedDialog(event)
                }
            }
        }
    }

    private fun showCompletedDialog(event: DetailEvent.Completed) {
        showDialog(
            DONE_DIALOG,
            StickerDialog.newInstance(
                key = DONE_DIALOG,
                eggy = R.drawable.ic_eggy_happy,
                title = getString(R.string.cook_done_title),
                body = resources.getQuantityString(R.plurals.cook_done_body, event.times, event.times, event.ticks),
                primary = getString(R.string.cook_done_see),
                secondary = getString(R.string.cook_done_back),
                confetti = true,
            ),
        )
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
        renderCook(recipe, state.cook)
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

    /** The card before cooking, the progress strip during it, and the pages for both. */
    private fun renderCook(recipe: Recipe, cook: CookState) {
        val ingredientCount = recipe.ingredients.size
        val stepCount = recipe.instructions.size
        val cooking = cook as? CookState.Cooking
        binding.cookCard.root.isVisible = cooking == null
        binding.cookProgress.root.isVisible = cooking != null
        if (cooking != null && collapseWhenCooking) collapseForCooking()
        when (cook) {
            CookState.Locked -> bindCookCard(
                background = R.drawable.bg_cook_card_lilac, eggy = R.drawable.ic_eggy_search,
                title = getString(R.string.cook_locked_title), body = getString(R.string.cook_locked_body),
                action = getString(R.string.cook_locked_action), icon = R.drawable.ic_bookmark,
            ) { viewModel.toggleBookmark() }
            is CookState.Ready -> {
                val again = cook.timesCompleted > 0
                bindCookCard(
                    background = R.drawable.bg_cook_card_cream, eggy = R.drawable.ic_eggy_happy,
                    title = if (again) {
                        resources.getQuantityString(R.plurals.cook_again_title, cook.timesCompleted, cook.timesCompleted)
                    } else {
                        getString(R.string.cook_ready_title)
                    },
                    body = when {
                        !cook.hasAnythingToTick -> getString(R.string.cook_nothing_body)
                        again && cook.lastCompletedAt != null ->
                            getString(R.string.cook_again_body, formatDay(cook.lastCompletedAt))
                        else -> getString(
                            R.string.cook_ready_body,
                            resources.getQuantityString(R.plurals.cook_ingredients, ingredientCount, ingredientCount),
                            resources.getQuantityString(R.plurals.cook_steps, stepCount, stepCount),
                        )
                    },
                    action = getString(if (again) R.string.cook_again_action else R.string.cook_ready_action).takeIf { cook.hasAnythingToTick },
                    icon = R.drawable.ic_pot,
                ) { viewModel.startCooking() }
            }
            is CookState.Cooking -> {
                val strip = binding.cookProgress
                strip.cookDoneLabel.text = getString(R.string.cook_done_count, cook.doneCount, cook.total)
                strip.cookProgressBar.max = cook.total
                strip.cookProgressBar.setProgress(cook.doneCount, true)
                strip.cookPhase.text = if (cook.stepsUnlocked) {
                    getString(R.string.cook_phase_steps)
                } else {
                    resources.getQuantityString(R.plurals.cook_phase_ingredients, cook.ingredientsLeft, cook.ingredientsLeft)
                }
            }
        }

        ingredients.submit(
            IngredientsView(
                items = recipe.ingredients,
                tickable = cooking != null,
                done = cooking?.ingredientsDone.orEmpty(),
                showReady = cooking != null && cooking.stepsUnlocked && cooking.stepsDone.isEmpty() && stepCount > 0,
            ),
        )
        steps.submit(
            StepsView(
                items = recipe.instructions,
                mode = when {
                    cooking == null -> StepsMode.READ_ONLY
                    cooking.stepsUnlocked -> StepsMode.TICKABLE
                    else -> StepsMode.LOCKED
                },
                done = cooking?.stepsDone.orEmpty(),
                next = cooking?.nextStep,
                ingredientsLeft = cooking?.ingredientsLeft ?: 0,
                note = stepsNote(recipe),
            ),
        )
        tabTitles = if (cooking != null) {
            listOf(
                getString(R.string.tab_ingredients_progress, cooking.ingredientsDone.size, ingredientCount),
                getString(R.string.tab_steps_progress, cooking.stepsDone.size, stepCount),
            )
        } else {
            listOf(getString(R.string.tab_ingredients, ingredientCount), getString(R.string.tab_steps, stepCount))
        }
    }

    /**
     * Photo away, Ingredients up. Just before the next frame, which comes after layout: the bar's
     * height must no longer include the cook card, or the collapse lands short. (A plain post can
     * run before that layout pass.)
     */
    private fun collapseForCooking() {
        collapseWhenCooking = false
        val bar = binding.appBar
        bar.requestLayout()
        bar.doOnPreDraw {
            val b = _binding ?: return@doOnPreDraw
            // With "Remove animations" on, an animated collapse is ignored and the photo stays.
            val animate = ValueAnimator.areAnimatorsEnabled()
            b.appBar.setExpanded(false, animate)
            b.pager.setCurrentItem(INGREDIENTS, animate)
        }
    }

    private fun bindCookCard(
        background: Int,
        eggy: Int,
        title: String,
        body: String,
        action: String?,
        icon: Int,
        onAction: () -> Unit,
    ) {
        val card = binding.cookCard
        card.root.setBackgroundResource(background)
        card.cookEggy.setImageResource(eggy)
        card.cookTitle.text = title
        card.cookBody.text = body
        card.cookAction.isVisible = action != null
        card.cookAction.text = action
        card.cookAction.setIconResource(icon)
        card.cookAction.setOnClickListener { onAction() }
    }

    private fun formatDay(millis: Long): String =
        DateUtils.formatDateTime(requireContext(), millis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)

    private fun showPage(page: Int) {
        _binding?.pager?.setCurrentItem(page, true)
    }

    private fun showDialog(tag: String, dialog: StickerDialog) {
        if (childFragmentManager.findFragmentByTag(tag) == null) dialog.show(childFragmentManager, tag)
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
        // Only the photo drifts slower than the page; the info and cook card scroll 1:1, so nothing clips.
        b.hero.translationY = abs(offset) * HERO_PARALLAX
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
        const val HERO_PARALLAX = 0.4f
        const val INGREDIENTS = 0
        const val STEPS = 1
        const val DONE_DIALOG = "cook_done"
        const val STOP_DIALOG = "cook_stop"
    }
}
