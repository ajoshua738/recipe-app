package com.ajoshua.recipeexplorer.feature.detail

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.navArgs
import com.ajoshua.recipeexplorer.R
import com.ajoshua.recipeexplorer.databinding.FragmentPlaceholderBinding
import dagger.hilt.android.AndroidEntryPoint

/** Placeholder until the details screen is built. */
@AndroidEntryPoint
class DetailFragment : Fragment() {

    private val args: DetailFragmentArgs by navArgs()
    private var _binding: FragmentPlaceholderBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPlaceholderBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.message.text = getString(R.string.placeholder_detail, args.recipeId)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
