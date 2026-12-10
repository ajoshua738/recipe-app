package com.ajoshua.recipeexplorer.core.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.databinding.ItemFooterBinding
import com.ajoshua.recipeexplorer.feature.recipes.Footer

/** One-row adapter after the cards: loading, failed with Retry, the filter hint, or the end of the list. */
class FooterAdapter(
    private val onRetry: () -> Unit,
    private val onLoadMore: () -> Unit = onRetry,
) : RecyclerView.Adapter<FooterAdapter.Holder>() {

    var footer: Footer = Footer.None
        set(value) {
            if (field == value) return
            val wasShown = field != Footer.None
            field = value
            val isShown = value != Footer.None
            when {
                wasShown && isShown -> notifyItemChanged(0)
                isShown -> notifyItemInserted(0)
                wasShown -> notifyItemRemoved(0)
            }
        }

    override fun getItemCount() = if (footer == Footer.None) 0 else 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemFooterBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(footer)

    inner class Holder(private val b: ItemFooterBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(footer: Footer) {
            b.loading.isVisible = footer == Footer.Loading
            b.error.isVisible = footer is Footer.Error
            b.end.isVisible = footer is Footer.End
            b.filterHint.isVisible = footer is Footer.FilterHint
            if (footer is Footer.FilterHint) {
                b.filterHintText.text = androidx.core.text.HtmlCompat.fromHtml(
                    b.root.context.getString(R.string.filter_hint, footer.loaded, footer.remaining),
                    androidx.core.text.HtmlCompat.FROM_HTML_MODE_COMPACT,
                )
            }
            b.loadMore.setOnClickListener { onLoadMore() }
            if (footer is Footer.Error) b.errorText.setText(footer.error.text().short)
            if (footer is Footer.End) b.endText.text = if (footer.isSearch) {
                b.root.resources.getQuantityString(R.plurals.footer_end_search, footer.total, footer.total)
            } else {
                b.root.resources.getQuantityString(R.plurals.footer_end, footer.total, footer.total)
            }
            b.retry.setOnClickListener { onRetry() }
        }
    }
}
