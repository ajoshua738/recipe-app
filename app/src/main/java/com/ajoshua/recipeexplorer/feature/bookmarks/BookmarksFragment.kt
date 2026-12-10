package com.ajoshua.recipeexplorer.feature.bookmarks

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.databinding.FragmentPlaceholderBinding
import dagger.hilt.android.AndroidEntryPoint

/** Placeholder until the real screen is built. */
@AndroidEntryPoint
class BookmarksFragment : Fragment() {

    private var _binding: FragmentPlaceholderBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPlaceholderBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.message.setText(R.string.placeholder_bookmarks)
        binding.action.isVisible = true
        binding.action.setOnClickListener {
            findNavController().navigate(BookmarksFragmentDirections.toDetail(recipeId = 1))
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
