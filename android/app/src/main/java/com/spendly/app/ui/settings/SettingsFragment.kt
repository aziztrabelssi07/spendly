package com.spendly.app.ui.settings

import com.spendly.app.ui.AppViewModelFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.spendly.app.R
import com.spendly.app.databinding.FragmentSettingsBinding
import com.spendly.app.ui.AppViewModel
import com.spendly.app.ui.UiText
import kotlinx.coroutines.launch

/** Fifth tab: change the current account's language and currency, or log out. */
class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SettingsViewModel by viewModels { AppViewModelFactory }
    private val appViewModel: AppViewModel by activityViewModels { AppViewModelFactory }

    private var languageAdapter: ArrayAdapter<String>? = null
    private var currencyAdapter: ArrayAdapter<String>? = null
    private var languageCodes: List<String> = emptyList()
    private var currencyCodes: List<String> = emptyList()
    private var lastSuccess: UiText? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.logoutButton.setOnClickListener { appViewModel.logout() }

        binding.languageDropdown.setOnItemClickListener { _, _, position, _ ->
            languageCodes.getOrNull(position)?.let { viewModel.changeLanguage(it) }
        }
        binding.currencyDropdown.setOnItemClickListener { _, _, position, _ ->
            currencyCodes.getOrNull(position)?.let { viewModel.changeCurrency(it) }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { render(it) }
            }
        }
    }

    private fun render(state: SettingsUiState) {
        binding.accountName.text = state.accountName.ifBlank {
            getString(R.string.settings_anonymous)
        }
        binding.accountEmail.text = state.accountEmail
        binding.accountInitial.text = state.accountName.trim().firstOrNull()
            ?.uppercaseChar()?.toString() ?: "?"

        bindLanguageDropdown(state)
        bindCurrencyDropdown(state)

        binding.languageProgress.visibility =
            if (state.isLoadingLanguages || state.isSavingLanguage) View.VISIBLE else View.GONE
        binding.currencyProgress.visibility =
            if (state.isLoadingCurrencies || state.isSavingCurrency) View.VISIBLE else View.GONE

        binding.languageDropdown.isEnabled = !state.isLoadingLanguages && !state.isSavingLanguage
        binding.currencyDropdown.isEnabled = !state.isLoadingCurrencies && !state.isSavingCurrency

        binding.errorText.text = state.errorMessage?.asString(requireContext())
        binding.errorText.visibility =
            if (state.errorMessage == null) View.GONE else View.VISIBLE

        val success = state.successMessage
        if (success != null && success != lastSuccess) {
            Toast.makeText(requireContext(), success.asString(requireContext()), Toast.LENGTH_SHORT)
                .show()
            viewModel.clearSuccessMessage()
        }
        lastSuccess = success
    }

    private fun bindLanguageDropdown(state: SettingsUiState) {
        val labels = state.languages.map { it.nativeName.ifBlank { it.name } }
        val codes = state.languages.map { it.code }
        if (languageCodes != codes || languageAdapter == null) {
            languageCodes = codes
            languageAdapter = ArrayAdapter(
                requireContext(), android.R.layout.simple_list_item_1, labels
            )
            binding.languageDropdown.setAdapter(languageAdapter!!)
        }
        val selected = labels.getOrNull(codes.indexOf(state.selectedLanguageCode)).orEmpty()
        if (binding.languageDropdown.text?.toString() != selected) {
            binding.languageDropdown.setText(selected, false)
        }
    }

    private fun bindCurrencyDropdown(state: SettingsUiState) {
        val labels = state.currencies.map { "${it.code} - ${it.name}" }
        val codes = state.currencies.map { it.code }
        if (currencyCodes != codes || currencyAdapter == null) {
            currencyCodes = codes
            currencyAdapter = ArrayAdapter(
                requireContext(), android.R.layout.simple_list_item_1, labels
            )
            binding.currencyDropdown.setAdapter(currencyAdapter!!)
        }
        val selected = labels.getOrNull(codes.indexOf(state.selectedCurrencyCode)).orEmpty()
        if (binding.currencyDropdown.text?.toString() != selected) {
            binding.currencyDropdown.setText(selected, false)
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
