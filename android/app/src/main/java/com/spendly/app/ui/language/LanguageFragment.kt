package com.spendly.app.ui.language

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.spendly.app.R
import com.spendly.app.data.model.LanguageResponse
import com.spendly.app.databinding.FragmentLanguageBinding
import kotlinx.coroutines.launch

class LanguageFragment : Fragment() {

    private var _binding: FragmentLanguageBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LanguageViewModel by viewModels()

    private var shownLanguages: List<LanguageResponse> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLanguageBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.languageDropdown.setOnItemClickListener { _, _, position, _ ->
            viewModel.onLanguageSelected(shownLanguages[position].code)
        }
        binding.continueButton.setOnClickListener { viewModel.save() }
        binding.retryButton.setOnClickListener { viewModel.loadLanguages() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state -> render(state) }
            }
        }
    }

    private fun render(state: LanguageUiState) {
        if (state.languages != shownLanguages) {
            shownLanguages = state.languages
            val labels = state.languages.map { label(it) }
            binding.languageDropdown.setAdapter(
                ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, labels)
            )
        }

        val selected = state.languages.firstOrNull { it.code == state.selectedCode }
        val text = selected?.let { label(it) }.orEmpty()
        if (binding.languageDropdown.text.toString() != text) {
            binding.languageDropdown.setText(text, false)
        }

        binding.progress.visibility = if (state.isLoadingList) View.VISIBLE else View.GONE
        binding.languageLayout.isEnabled = state.languages.isNotEmpty() && !state.isSaving

        binding.errorText.text = state.errorMessage as CharSequence?
        binding.errorText.visibility =
            if (state.errorMessage == null) View.GONE else View.VISIBLE

        binding.retryButton.visibility =
            if (!state.isLoadingList && state.languages.isEmpty()) View.VISIBLE else View.GONE

        binding.continueButton.isEnabled = state.selectedCode != null && !state.isSaving
        binding.continueButton.text = getString(
            if (state.isSaving) R.string.saving else R.string.continue_button
        )
    }

    // Each language shown in its own writing, with the English name next to it
    private fun label(language: LanguageResponse) = "${language.nativeName} - ${language.name}"

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}