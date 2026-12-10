package com.ajoshua.recipeexplorer.core.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.core.model.Recipe
import com.ajoshua.recipeexplorer.databinding.ItemRecipeBinding

/** Recipe cards, shared by the list, search results and bookmarks. */
class RecipeAdapter(
    private val onOpen: (Recipe) -> Unit,
    private val onToggleBookmark: (Recipe) -> Unit,
) : ListAdapter<Recipe, RecipeAdapter.Holder>(Diff) {

    init {
        setHasStableIds(true)
    }

    override fun getItemId(position: Int): Long = getItem(position).id.toLong()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemRecipeBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position), position)

    override fun onBindViewHolder(holder: Holder, position: Int, payloads: MutableList<Any>) {
        if (payloads.contains(PAYLOAD_BOOKMARK)) holder.bindBookmark(getItem(position), animate = true)
        else super.onBindViewHolder(holder, position, payloads)
    }

    inner class Holder(private val b: ItemRecipeBinding) : RecyclerView.ViewHolder(b.root) {

        fun bind(recipe: Recipe, position: Int) {
            val context = b.root.context
            b.name.text = recipe.name
            b.meta.text = listOf(recipe.cuisine, context.formatMinutes(recipe.totalMinutes))
                .filter { it.isNotEmpty() }
                .joinToString(" · ")
            b.rating.text = context.getString(R.string.rating_with_count, formatRating(recipe.rating), recipe.reviewCount)
            b.difficulty.text = recipe.difficulty
            b.difficulty.backgroundTintList = ContextCompat.getColorStateList(context, difficultyColor(recipe.difficulty))
            // Stickers sit at slightly different angles, like they were stuck on by hand.
            b.photo.rotation = TILTS[position % TILTS.size]
            b.photo.loadRecipeImage(recipe.imageUrl, stickerFor(recipe))
            b.root.contentDescription = context.describeRecipe(recipe)
            b.root.setOnClickListener { onOpen(recipe) }
            bindBookmark(recipe, animate = false)
        }

        fun bindBookmark(recipe: Recipe, animate: Boolean) {
            b.bookmark.bindBookmark(recipe.isBookmarked, recipe.name, animate)
            b.bookmark.setOnClickListener { onToggleBookmark(recipe) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<Recipe>() {
        override fun areItemsTheSame(old: Recipe, new: Recipe) = old.id == new.id
        override fun areContentsTheSame(old: Recipe, new: Recipe) = old == new
        override fun getChangePayload(old: Recipe, new: Recipe): Any? =
            if (old.copy(isBookmarked = new.isBookmarked) == new) PAYLOAD_BOOKMARK else null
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
