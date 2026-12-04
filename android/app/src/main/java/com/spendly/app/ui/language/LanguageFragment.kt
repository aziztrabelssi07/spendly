package com.spendly.app.ui.language

import com.spendly.app.ui.AppViewModelFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.navigation.fragment.findNavController
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.spendly.app.R
import com.spendly.app.databinding.FragmentLanguageBinding
import kotlinx.coroutines.launch

class LanguageFragment : Fragment() {

    private var _binding: FragmentLanguageBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LanguageViewModel by viewModels { AppViewModelFactory }

    private val adapter = LanguageAdapter { viewModel.onLanguageSelected(it.code) }

    private var query = ""
    private var lastState = LanguageUiState()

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

        binding.rvLanguages.adapter = adapter
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        binding.searchInput.doAfterTextChanged {
            query = it?.toString().orEmpty().trim()
            showRows(lastState)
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
        lastState = state
        showRows(state)

        binding.progress.visibility = if (state.isLoadingList) View.VISIBLE else View.GONE
        binding.rvLanguages.alpha = if (state.isSaving) 0.6f else 1f

        binding.errorText.text = state.errorMessage?.asString(requireContext())
        binding.errorText.visibility =
            if (state.errorMessage == null) View.GONE else View.VISIBLE

        binding.retryButton.visibility =
            if (!state.isLoadingList && state.languages.isEmpty()) View.VISIBLE else View.GONE

        binding.continueButton.isEnabled = state.selectedCode != null && !state.isSaving
        binding.continueButton.text = getString(
            if (state.isSaving) R.string.saving else R.string.language_finish
        )
    }

    private fun showRows(state: LanguageUiState) {
        val shown = if (query.isEmpty()) state.languages else state.languages.filter {
            it.nativeName.contains(query, ignoreCase = true) ||
                it.name.contains(query, ignoreCase = true) ||
                it.code.contains(query, ignoreCase = true)
        }
        adapter.submit(shown, state.selectedCode)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}