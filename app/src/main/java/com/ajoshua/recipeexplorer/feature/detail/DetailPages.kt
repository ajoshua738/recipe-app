package com.ajoshua.recipeexplorer.feature.detail

import android.annotation.SuppressLint
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.CheckBox
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.RecyclerView
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.databinding.ItemDetailPageBinding
import com.ajoshua.recipeexplorer.databinding.ItemIngredientBinding
import com.ajoshua.recipeexplorer.databinding.ItemPageHeaderBinding
import com.ajoshua.recipeexplorer.databinding.ItemStepBinding
import java.text.NumberFormat

/** The two tab pages, each a RecyclerView (not fragments: they only show lists). */
class DetailPagesAdapter(
    private val ingredients: IngredientAdapter,
    private val steps: StepAdapter,
) : RecyclerView.Adapter<DetailPagesAdapter.Holder>() {

    var bottomInset = 0
        @SuppressLint("NotifyDataSetChanged")
        set(value) {
            if (field == value) return
            field = value
            notifyDataSetChanged()
        }

    override fun getItemCount() = 2

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemDetailPageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val list = holder.binding.root
        if (list.adapter !== adapterFor(position)) list.adapter = adapterFor(position)
        list.updatePadding(bottom = list.resources.getDimensionPixelSize(R.dimen.space_xl) + bottomInset)
    }

    private fun adapterFor(position: Int): RecyclerView.Adapter<*> = if (position == 0) ingredients else steps

    class Holder(val binding: ItemDetailPageBinding) : RecyclerView.ViewHolder(binding.root)
}

/** What the Ingredients page shows: a plain list, or a checklist while cooking. */
data class IngredientsView(
    val items: List<String> = emptyList(),
    val tickable: Boolean = false,
    val done: Set<Int> = emptySet(),
    val showReady: Boolean = false,
)

class IngredientAdapter(
    private val onToggle: (Int) -> Unit,
    private val onGoToSteps: () -> Unit,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var view = IngredientsView()

    @SuppressLint("NotifyDataSetChanged")
    fun submit(next: IngredientsView) {
        if (next == view) return
        val sameRows = next.items == view.items
        view = next
        // A tick redraws the rows in place: same views, no cross-fade, and a tap that lands
        // before the next layout still reaches its row. Only a new recipe rebuilds the list.
        if (sameRows) notifyItemRangeChanged(0, itemCount, REDRAW) else notifyDataSetChanged()
    }

    override fun getItemCount() = if (view.items.isEmpty()) 0 else view.items.size + 1
    override fun getItemViewType(position: Int) = if (position == 0) HEADER else ROW

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == HEADER) HeaderHolder(ItemPageHeaderBinding.inflate(inflater, parent, false))
        else RowHolder(ItemIngredientBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is HeaderHolder -> holder.bind()
            is RowHolder -> holder.bind(view.items[position - 1], position - 1)
        }
    }

    private inner class HeaderHolder(private val b: ItemPageHeaderBinding) : RecyclerView.ViewHolder(b.root) {
        init {
            b.goToSteps.setOnClickListener { onGoToSteps() }
        }

        fun bind() {
            val res = b.root.resources
            val total = view.items.size
            val done = view.done.size
            b.lockedCard.isVisible = false
            b.headerProgress.isVisible = view.tickable
            b.readyBanner.isVisible = view.showReady
            if (!view.tickable) {
                b.headerText.text = res.getQuantityString(R.plurals.cook_ingredients, total, total)
                return
            }
            b.headerText.text = when (done) {
                0 -> res.getString(R.string.ingredients_note)
                total -> res.getString(R.string.ingredients_done)
                else -> res.getString(R.string.ingredients_progress, done, total)
            }
            b.headerProgress.max = total
            b.headerProgress.setProgress(done, true)
            b.readyText.text = res.getString(R.string.ingredients_ready, total)
        }
    }

    private inner class RowHolder(private val b: ItemIngredientBinding) : RecyclerView.ViewHolder(b.root) {
        private var checked = false
        private var tickable = false
        private var index = -1

        init {
            // The index bound last, not bindingAdapterPosition: that reads NO_POSITION between a
            // redraw and the next layout, which would drop a quick second tap.
            b.root.setOnClickListener { if (tickable && index >= 0) onToggle(index) }
            b.root.accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    if (!tickable) return
                    info.className = CheckBox::class.java.name
                    info.isCheckable = true
                    info.isChecked = checked
                }
            }
        }

        fun bind(text: String, index: Int) {
            this.index = index
            tickable = view.tickable
            checked = tickable && index in view.done
            b.text.text = text
            b.root.contentDescription = text
            b.root.isClickable = tickable
            b.root.isActivated = checked
            b.box.setImageResource(if (tickable) R.drawable.checkbox_sticker else R.drawable.ic_bullet)
            b.text.strike(checked)
        }
    }

    private companion object {
        const val HEADER = 0
        const val ROW = 1
    }
}

/** Payload for an in-place redraw; its presence is what lets RecyclerView keep the view. */
private const val REDRAW = "redraw"

enum class StepsMode { READ_ONLY, LOCKED, TICKABLE }

/** What the Steps page shows: plain, locked until the ingredients are in, or ticking. */
data class StepsView(
    val items: List<String> = emptyList(),
    val mode: StepsMode = StepsMode.READ_ONLY,
    val done: Set<Int> = emptySet(),
    val next: Int? = null,
    val ingredientsLeft: Int = 0,
    val note: String = "",
)

class StepAdapter(
    private val onToggle: (Int) -> Unit,
    private val onGoToIngredients: () -> Unit,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var view = StepsView()

    @SuppressLint("NotifyDataSetChanged")
    fun submit(next: StepsView) {
        if (next == view) return
        val sameRows = next.items == view.items
        view = next
        // A tick redraws the rows in place: same views, no cross-fade, and a tap that lands
        // before the next layout still reaches its row. Only a new recipe rebuilds the list.
        if (sameRows) notifyItemRangeChanged(0, itemCount, REDRAW) else notifyDataSetChanged()
    }

    override fun getItemCount() = if (view.items.isEmpty()) 0 else view.items.size + 1
    override fun getItemViewType(position: Int) = if (position == 0) HEADER else ROW

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == HEADER) HeaderHolder(ItemPageHeaderBinding.inflate(inflater, parent, false))
        else StepHolder(ItemStepBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is HeaderHolder -> holder.bind()
            is StepHolder -> holder.bind(position - 1)
        }
    }

    private inner class HeaderHolder(private val b: ItemPageHeaderBinding) : RecyclerView.ViewHolder(b.root) {
        init {
            b.goToIngredients.setOnClickListener { onGoToIngredients() }
        }

        fun bind() {
            b.headerText.text = view.note
            b.headerProgress.isVisible = false
            b.readyBanner.isVisible = false
            b.lockedCard.isVisible = view.mode == StepsMode.LOCKED
            b.lockedText.text = b.root.resources.getQuantityString(
                R.plurals.steps_locked_body, view.ingredientsLeft, view.ingredientsLeft,
            )
            // The note sits under the locked card's prompt, not above it.
            b.headerText.isVisible = view.mode != StepsMode.LOCKED
        }
    }

    private inner class StepHolder(private val b: ItemStepBinding) : RecyclerView.ViewHolder(b.root) {
        private var checked = false
        private var tickable = false
        private var index = -1

        init {
            // The index bound last, not bindingAdapterPosition: that reads NO_POSITION between a
            // redraw and the next layout, which would drop a quick second tap.
            b.root.setOnClickListener { if (tickable && index >= 0) onToggle(index) }
            b.root.accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    if (!tickable) return
                    info.className = CheckBox::class.java.name
                    info.isCheckable = true
                    info.isChecked = checked
                }
            }
        }

        fun bind(index: Int) {
            this.index = index
            val context = b.root.context
            val number = index + 1
            tickable = view.mode == StepsMode.TICKABLE
            checked = tickable && index in view.done
            val isNext = tickable && index == view.next

            b.number.text = NumberFormat.getIntegerInstance().format(number)
            b.number.isVisible = !checked
            b.check.isVisible = checked
            val fill = if (checked) R.color.tick_green else COLORS[index % COLORS.size]
            val circle = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ContextCompat.getColor(context, fill))
                setStroke(context.resources.getDimensionPixelSize(R.dimen.stroke), ContextCompat.getColor(context, R.color.ink))
            }
            b.number.background = circle
            b.check.background = circle

            b.text.text = view.items[index]
            b.text.strike(checked)
            b.upNext.isVisible = isNext
            b.root.setBackgroundResource(if (isNext) R.drawable.bg_step_next else R.drawable.bg_outline_card)
            // The raised card draws its shadow inside the row: pad for it so content stays centred.
            val res = b.root.resources
            val pad = res.getDimensionPixelSize(R.dimen.step_padding)
            val shadow = if (isNext) res.getDimensionPixelSize(R.dimen.shadow_offset) else 0
            b.root.setPaddingRelative(pad, pad, pad + shadow, pad + shadow)
            b.root.alpha = if (view.mode == StepsMode.LOCKED) LOCKED_ALPHA else 1f
            b.root.isClickable = tickable
            b.root.contentDescription = buildString {
                append(context.getString(R.string.step_number, number)).append(". ")
                if (isNext) append(context.getString(R.string.step_up_next)).append(". ")
                append(view.items[index])
            }
        }
    }

    private companion object {
        const val HEADER = 0
        const val ROW = 1
        const val LOCKED_ALPHA = 0.55f
        val COLORS = intArrayOf(R.color.sunny, R.color.peach_fixed, R.color.sky_fixed, R.color.mint_fixed)
    }
}

private fun TextView.strike(done: Boolean) {
    paintFlags = if (done) paintFlags or Paint.STRIKE_THRU_TEXT_FLAG else paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
    setTextColor(ContextCompat.getColor(context, if (done) R.color.done_text else R.color.on_surface))
}
