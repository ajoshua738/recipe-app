package com.ajoshua.recipeexplorer.core.ui

import android.app.Dialog
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.view.Window
import androidx.annotation.DrawableRes
import androidx.core.graphics.drawable.toDrawable
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.setFragmentResult
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.databinding.DialogStickerBinding

/**
 * The app's dialog: Eggy, a headline, a line and one or two choices. A DialogFragment, so it
 * survives rotation; the choice comes back as a fragment result under [ARG_KEY].
 */
class StickerDialog : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val args = requireArguments()
        val binding = DialogStickerBinding.inflate(layoutInflater)
        val key = args.getString(ARG_KEY).orEmpty()
        binding.dialogEggy.setImageResource(args.getInt(ARG_EGGY))
        binding.dialogConfetti.isVisible = args.getBoolean(ARG_CONFETTI)
        binding.dialogTitle.text = args.getString(ARG_TITLE)
        binding.dialogBody.text = args.getString(ARG_BODY)
        binding.dialogPrimary.text = args.getString(ARG_PRIMARY)
        binding.dialogPrimary.setOnClickListener { choose(key, PRIMARY) }
        val secondary = args.getString(ARG_SECONDARY)
        binding.dialogSecondary.isVisible = secondary != null
        binding.dialogSecondary.text = secondary
        binding.dialogSecondary.setOnClickListener { choose(key, SECONDARY) }

        return Dialog(requireContext()).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(binding.root)
            window?.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
        }
    }

    override fun onStart() {
        super.onStart()
        val margin = resources.getDimensionPixelSize(R.dimen.dialog_margin) * 2
        val width = minOf(resources.displayMetrics.widthPixels - margin, resources.getDimensionPixelSize(R.dimen.dialog_max_width))
        dialog?.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun choose(key: String, choice: Int) {
        setFragmentResult(key, bundleOf(RESULT_CHOICE to choice))
        dismiss()
    }

    companion object {
        const val RESULT_CHOICE = "choice"
        const val PRIMARY = 1
        const val SECONDARY = 2
        private const val ARG_KEY = "key"
        private const val ARG_EGGY = "eggy"
        private const val ARG_CONFETTI = "confetti"
        private const val ARG_TITLE = "title"
        private const val ARG_BODY = "body"
        private const val ARG_PRIMARY = "primary"
        private const val ARG_SECONDARY = "secondary"

        fun newInstance(
            key: String,
            @DrawableRes eggy: Int,
            title: String,
            body: String,
            primary: String,
            secondary: String? = null,
            confetti: Boolean = false,
        ) = StickerDialog().apply {
            arguments = bundleOf(
                ARG_KEY to key, ARG_EGGY to eggy, ARG_CONFETTI to confetti, ARG_TITLE to title,
                ARG_BODY to body, ARG_PRIMARY to primary, ARG_SECONDARY to secondary,
            )
        }
    }
}
