package com.ajoshua.recipeexplorer.feature.bookmarks

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.ajoshua.recipeexplorer.R

/** Swipe a card either way to remove it: a pink sticker with a bin shows underneath. */
class SwipeToRemove(private val onSwiped: (position: Int) -> Unit) :
    ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT) {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder) = false

    override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
        val position = viewHolder.bindingAdapterPosition
        if (position != RecyclerView.NO_POSITION) onSwiped(position)
    }

    override fun onChildDraw(
        c: Canvas, rv: RecyclerView, vh: RecyclerView.ViewHolder,
        dX: Float, dY: Float, actionState: Int, isCurrentlyActive: Boolean,
    ) {
        if (dX != 0f) drawBackground(c, vh.itemView, dX)
        super.onChildDraw(c, rv, vh, dX, dY, actionState, isCurrentlyActive)
    }

    private fun drawBackground(c: Canvas, view: android.view.View, dX: Float) {
        val context = view.context
        val res = context.resources
        val shadow = res.getDimension(R.dimen.shadow_offset)
        val radius = res.getDimension(R.dimen.radius_card)
        val strokeWidth = res.getDimension(R.dimen.stroke)
        rect.set(view.left + strokeWidth, view.top + strokeWidth, view.right - shadow - strokeWidth, view.bottom - shadow - strokeWidth)
        fill.color = ContextCompat.getColor(context, R.color.swipe_remove)
        stroke.color = ContextCompat.getColor(context, R.color.ink)
        stroke.strokeWidth = strokeWidth
        c.drawRoundRect(rect, radius, radius, fill)
        c.drawRoundRect(rect, radius, radius, stroke)

        val icon = ContextCompat.getDrawable(context, R.drawable.ic_trash) ?: return
        val size = res.getDimensionPixelSize(R.dimen.swipe_icon)
        val margin = res.getDimensionPixelSize(R.dimen.space_xl)
        val top = (rect.centerY() - size / 2f).toInt()
        label.color = stroke.color
        label.textSize = res.getDimension(R.dimen.swipe_label)
        label.typeface = androidx.core.content.res.ResourcesCompat.getFont(context, R.font.nunito_extrabold)
        val text = context.getString(R.string.swipe_remove)
        val textY = rect.centerY() - (label.descent() + label.ascent()) / 2
        icon.setTint(stroke.color)
        if (dX > 0) {
            val left = (rect.left + margin).toInt()
            icon.setBounds(left, top, left + size, top + size)
            c.drawText(text, left + size + margin / 3f, textY, label)
        } else {
            val right = (rect.right - margin).toInt()
            icon.setBounds(right - size, top, right, top + size)
            c.drawText(text, right - size - margin / 3f - label.measureText(text), textY, label)
        }
        icon.draw(c)
    }
}
