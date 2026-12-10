package com.ajoshua.recipeexplorer.feature.detail

import android.annotation.SuppressLint
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.CheckBox
import android.view.ViewGroup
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
        if (list.adapter == null || list.adapter !== adapterFor(position)) list.adapter = adapterFor(position)
        list.updatePadding(bottom = list.resources.getDimensionPixelSize(R.dimen.space_xl) + bottomInset)
    }

    private fun adapterFor(position: Int): RecyclerView.Adapter<*> = if (position == 0) ingredients else steps

    class Holder(val binding: ItemDetailPageBinding) : RecyclerView.ViewHolder(binding.root)
}

/** Ingredient checklist with a progress header. */
class IngredientAdapter(private val onToggle: (Int) -> Unit) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var items: List<String> = emptyList()
    private var checked: Set<Int> = emptySet()

    @SuppressLint("NotifyDataSetChanged")
    fun submit(newItems: List<String>, newChecked: Set<Int>) {
        if (newItems != items) {
            items = newItems
            checked = newChecked
            notifyDataSetChanged()
            return
        }
        val changed = (checked - newChecked) + (newChecked - checked)
        checked = newChecked
        changed.forEach { notifyItemChanged(it + 1) }
        if (changed.isNotEmpty()) notifyItemChanged(0)
    }

    override fun getItemCount() = if (items.isEmpty()) 0 else items.size + 1
    override fun getItemViewType(position: Int) = if (position == 0) HEADER else ROW

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == HEADER) HeaderHolder(ItemPageHeaderBinding.inflate(inflater, parent, false))
        else RowHolder(ItemIngredientBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is HeaderHolder -> holder.bind(checked.size, items.size)
            is RowHolder -> holder.bind(items[position - 1], position - 1 in checked)
        }
    }

    private class HeaderHolder(private val b: ItemPageHeaderBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(done: Int, total: Int) {
            val context = b.root.context
            b.headerText.text = when (done) {
                0 -> context.getString(R.string.ingredients_note)
                total -> context.getString(R.string.ingredients_done)
                else -> context.getString(R.string.ingredients_progress, done, total)
            }
            b.headerProgress.isVisible = true
            b.headerProgress.max = total
            b.headerProgress.setProgress(done, true)
        }
    }

    private inner class RowHolder(private val b: ItemIngredientBinding) : RecyclerView.ViewHolder(b.root) {
        private var isChecked = false

        init {
            b.root.setOnClickListener {
                val index = bindingAdapterPosition - 1
                if (index >= 0) onToggle(index)
            }
            b.root.accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = CheckBox::class.java.name
                    info.isCheckable = true
                    info.isChecked = isChecked
                }
            }
        }

        fun bind(text: String, checked: Boolean) {
            isChecked = checked
            b.text.text = text
            b.root.contentDescription = text
            b.root.isActivated = checked
            b.text.paintFlags = if (checked) b.text.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            else b.text.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            b.text.setTextColor(ContextCompat.getColor(b.root.context, if (checked) R.color.done_text else R.color.on_surface))
        }
    }

    private companion object {
        const val HEADER = 0
        const val ROW = 1
    }
}

/** Numbered steps; number stickers cycle through the palette. */
class StepAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var steps: List<String> = emptyList()
    private var note: String = ""

    @SuppressLint("NotifyDataSetChanged")
    fun submit(newSteps: List<String>, newNote: String) {
        if (newSteps == steps && newNote == note) return
        steps = newSteps
        note = newNote
        notifyDataSetChanged()
    }

    override fun getItemCount() = if (steps.isEmpty()) 0 else steps.size + 1
    override fun getItemViewType(position: Int) = if (position == 0) 0 else 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == 0) object : RecyclerView.ViewHolder(ItemPageHeaderBinding.inflate(inflater, parent, false).root) {}
        else StepHolder(ItemStepBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is StepHolder) {
            holder.bind(position, steps[position - 1])
        } else {
            val b = ItemPageHeaderBinding.bind(holder.itemView)
            b.headerText.text = note
            b.headerProgress.isVisible = false
        }
    }

    private class StepHolder(private val b: ItemStepBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(number: Int, text: String) {
            val context = b.root.context
            b.number.text = NumberFormat.getIntegerInstance().format(number)
            b.number.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ContextCompat.getColor(context, COLORS[(number - 1) % COLORS.size]))
                setStroke(context.resources.getDimensionPixelSize(R.dimen.stroke), ContextCompat.getColor(context, R.color.ink))
            }
            b.text.text = text
            b.root.contentDescription = "${context.getString(R.string.step_number, number)}. $text"
        }
    }

    private companion object {
        val COLORS = intArrayOf(R.color.sunny, R.color.peach_fixed, R.color.sky_fixed, R.color.mint_fixed)
    }
}
