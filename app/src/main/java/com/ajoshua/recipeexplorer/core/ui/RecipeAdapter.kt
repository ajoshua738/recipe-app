package com.ajoshua.recipeexplorer.core.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.databinding.ItemRecipeBinding

/** Recipe cards, shared by the list, search results, bookmarks and completed recipes. */
class RecipeAdapter(
    private val onOpen: (Recipe) -> Unit,
    private val onToggleBookmark: (Recipe) -> Unit,
) : ListAdapter<RecipeCard, RecipeAdapter.Holder>(Diff) {

    init {
        setHasStableIds(true)
    }

    override fun getItemId(position: Int): Long = getItem(position).recipe.id.toLong()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemRecipeBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position), position)

    override fun onBindViewHolder(holder: Holder, position: Int, payloads: MutableList<Any>) {
        if (payloads.contains(PAYLOAD_BOOKMARK)) holder.bindBookmark(getItem(position).recipe, animate = true)
        else super.onBindViewHolder(holder, position, payloads)
    }

    inner class Holder(private val b: ItemRecipeBinding) : RecyclerView.ViewHolder(b.root) {

        fun bind(card: RecipeCard, position: Int) {
            val recipe = card.recipe
            val context = b.root.context
            b.name.text = recipe.name
            b.meta.text = listOf(recipe.cuisine, context.formatMinutes(recipe.totalMinutes))
                .filter { it.isNotEmpty() }
                .joinToString(" · ")
            b.rating.text = context.getString(R.string.rating_with_count, formatRating(recipe.rating), recipe.reviewCount)
            b.difficulty.text = recipe.difficulty
            b.difficulty.backgroundTintList = ContextCompat.getColorStateList(context, difficultyColor(recipe.difficulty))
            bindStatus(card.status)
            // Stickers sit at slightly different angles, like they were stuck on by hand.
            b.photo.rotation = TILTS[position % TILTS.size]
            b.photo.loadRecipeImage(recipe.imageUrl, stickerFor(recipe))
            b.root.contentDescription = listOfNotNull(context.describeRecipe(recipe), card.status?.let(::describeStatus))
                .joinToString(", ")
            b.root.setOnClickListener { onOpen(recipe) }
            bindBookmark(recipe, animate = false)
        }

        /** The status chip takes the difficulty chip's place, so the row never gets taller. */
        private fun bindStatus(status: CardStatus?) {
            val context = b.root.context
            b.difficulty.isVisible = status == null && b.difficulty.text.isNotEmpty()
            b.status.isVisible = status != null
            if (status == null) return
            val (text, tint, icon) = when (status) {
                is CardStatus.Cooking -> Triple(
                    context.getString(R.string.card_status_cooking, status.done, status.total), R.color.mint_fixed, R.drawable.ic_pot,
                )
                is CardStatus.Completed -> Triple(
                    context.getString(R.string.card_status_completed, status.times), R.color.lilac_fixed, R.drawable.ic_check,
                )
            }
            b.status.text = text
            b.status.backgroundTintList = ContextCompat.getColorStateList(context, tint)
            val size = context.resources.getDimensionPixelSize(R.dimen.status_icon)
            val drawable = ContextCompat.getDrawable(context, icon)?.mutate()?.apply {
                setTint(ContextCompat.getColor(context, R.color.ink))
                setBounds(0, 0, size, size)
            }
            b.status.setCompoundDrawablesRelative(drawable, null, null, null)
        }

        private fun describeStatus(status: CardStatus): String {
            val context = b.root.context
            return when (status) {
                is CardStatus.Cooking -> context.getString(R.string.a11y_status_cooking, status.done, status.total)
                is CardStatus.Completed ->
                    context.resources.getQuantityString(R.plurals.a11y_status_completed, status.times, status.times)
            }
        }

        fun bindBookmark(recipe: Recipe, animate: Boolean) {
            b.bookmark.bindBookmark(recipe.isBookmarked, recipe.name, animate)
            b.bookmark.setOnClickListener { onToggleBookmark(recipe) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<RecipeCard>() {
        override fun areItemsTheSame(old: RecipeCard, new: RecipeCard) = old.recipe.id == new.recipe.id
        override fun areContentsTheSame(old: RecipeCard, new: RecipeCard) = old == new
        override fun getChangePayload(old: RecipeCard, new: RecipeCard): Any? =
            if (old.copy(recipe = old.recipe.copy(isBookmarked = new.recipe.isBookmarked)) == new) PAYLOAD_BOOKMARK else null
    }

    private companion object {
        const val PAYLOAD_BOOKMARK = "bookmark"
        val TILTS = floatArrayOf(-3f, 2f, -2f, 3f, -1.5f, 2.5f)
    }
}

fun difficultyColor(difficulty: String): Int = when (difficulty.lowercase()) {
    "easy" -> R.color.mint_fixed
    "medium" -> R.color.peach_fixed
    else -> R.color.pink_fixed
}
