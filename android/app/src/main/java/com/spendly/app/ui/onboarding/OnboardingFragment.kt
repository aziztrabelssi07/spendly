package com.spendly.app.ui.onboarding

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
import androidx.navigation.fragment.findNavController
import com.spendly.app.R
import com.spendly.app.data.model.CurrencyResponse
import com.spendly.app.databinding.FragmentOnboardingBinding
import kotlinx.coroutines.launch

class OnboardingFragment : Fragment() {

    private var _binding: FragmentOnboardingBinding? = null
    private val binding get() = _binding!!

    private val viewModel: OnboardingViewModel by viewModels()

    private var shownCurrencies: List<CurrencyResponse> = emptyList()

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

        binding.currencyDropdown.setOnItemClickListener { _, _, position, _ ->
            viewModel.onCurrencySelected(shownCurrencies[position].code)
        }
        binding.continueButton.setOnClickListener { viewModel.save() }
        binding.retryButton.setOnClickListener { viewModel.loadCurrencies() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state -> render(state) }
                }
                launch {
                    viewModel.saved.collect {
                        findNavController().navigate(R.id.languageFragment)
                    }
                }
            }
        }
    }

    private fun render(state: OnboardingUiState) {
        if (state.currencies != shownCurrencies) {
            shownCurrencies = state.currencies
            val labels = state.currencies.map { label(it) }
            binding.currencyDropdown.setAdapter(
                ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, labels)
            )
        }

        val selected = state.currencies.firstOrNull { it.code == state.selectedCode }
        val text = selected?.let { label(it) }.orEmpty()
        if (binding.currencyDropdown.text.toString() != text) {
            binding.currencyDropdown.setText(text, false)
        }

        binding.progress.visibility = if (state.isLoadingList) View.VISIBLE else View.GONE
        binding.currencyLayout.isEnabled = state.currencies.isNotEmpty() && !state.isSaving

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

    private fun label(currency: CurrencyResponse) =
        "${currency.code} - ${currency.name} (${currency.symbol})"

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}