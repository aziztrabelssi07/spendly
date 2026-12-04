package com.spendly.app.ui.onboarding

import com.spendly.app.ui.AppViewModelFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.spendly.app.R
import com.spendly.app.databinding.FragmentOnboardingBinding
import kotlinx.coroutines.launch

class OnboardingFragment : Fragment() {

    private var _binding: FragmentOnboardingBinding? = null
    private val binding get() = _binding!!

    private val viewModel: OnboardingViewModel by viewModels { AppViewModelFactory }

    private val adapter = CurrencyAdapter { viewModel.onCurrencySelected(it.code) }

    /** What the user typed in the search box: filters the cards by code or name. */
    private var query = ""
    private var lastState = OnboardingUiState()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOnboardingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.rvCurrencies.adapter = adapter
        binding.searchInput.doAfterTextChanged {
            query = it?.toString().orEmpty().trim()
            showCards(lastState)
        }
        binding.continueButton.setOnClickListener { viewModel.save() }
        binding.retryButton.setOnClickListener { viewModel.loadCurrencies() }

        // MainActivity routes to the home screen once the setup is complete on the server.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state -> render(state) }
            }
        }
    }

    private fun render(state: OnboardingUiState) {
        lastState = state
        showCards(state)

        binding.progress.visibility = if (state.isLoadingList) View.VISIBLE else View.GONE
        binding.rvCurrencies.alpha = if (state.isSaving) 0.6f else 1f

        binding.errorText.text = state.errorMessage?.asString(requireContext())
        binding.errorText.visibility =
            if (state.errorMessage == null) View.GONE else View.VISIBLE

        binding.retryButton.visibility =
            if (!state.isLoadingList && state.currencies.isEmpty()) View.VISIBLE else View.GONE

        binding.continueButton.isEnabled = state.selectedCode != null && !state.isSaving
        binding.continueButton.text = getString(
            if (state.isSaving) R.string.saving else R.string.continue_button
        )
    }

    private fun showCards(state: OnboardingUiState) {
        val shown = if (query.isEmpty()) state.currencies else state.currencies.filter {
            it.code.contains(query, ignoreCase = true) ||
                it.name.contains(query, ignoreCase = true) ||
                it.symbol.contains(query, ignoreCase = true)
        }
        adapter.submit(shown, state.selectedCode)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}