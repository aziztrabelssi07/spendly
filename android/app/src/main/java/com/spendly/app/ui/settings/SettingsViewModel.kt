package com.spendly.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.model.CurrencyResponse
import com.spendly.app.data.model.LanguageResponse
import com.spendly.app.data.repository.ApiResult
import com.spendly.app.data.repository.UserRepository
import com.spendly.app.ui.LocaleManager
import com.spendly.app.ui.UiText
import com.spendly.app.ui.toSessionActionText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val accountName: String = "",
    val accountEmail: String = "",
    val languages: List<LanguageResponse> = emptyList(),
    val currencies: List<CurrencyResponse> = emptyList(),
    val selectedLanguageCode: String = "",
    val selectedCurrencyCode: String = "",
    val isLoadingLanguages: Boolean = true,
    val isLoadingCurrencies: Boolean = true,
    val isSavingLanguage: Boolean = false,
    val isSavingCurrency: Boolean = false,
    val errorMessage: UiText? = null,
    val successMessage: UiText? = null
)

/**
 * Settings for the signed-in account only. The selected codes come from the
 * per-account session, so changing language here never affects another user.
 */
class SettingsViewModel(private val userRepository: UserRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            userRepository.session.collect { session ->
                if (session == null) return@collect
                _uiState.update {
                    it.copy(
                        accountName = session.name,
                        accountEmail = session.email,
                        selectedLanguageCode = session.languageCode,
                        selectedCurrencyCode = session.currencyCode
                    )
                }
            }
        }
        loadOptions()
    }

    fun loadOptions() {
        loadLanguages()
        loadCurrencies()
    }

    private fun loadLanguages() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingLanguages = true, errorMessage = null) }
            when (val result = userRepository.getLanguages()) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        isLoadingLanguages = false,
                        languages = result.data.ifEmpty { fallbackLanguages }
                    )
                }
                is ApiResult.HttpError -> _uiState.update {
                    it.copy(
                        isLoadingLanguages = false,
                        languages = fallbackLanguages,
                        errorMessage = UiText(R.string.error_load_languages, listOf(result.code))
                    )
                }
                is ApiResult.NetworkError -> _uiState.update {
                    it.copy(
                        isLoadingLanguages = false,
                        languages = fallbackLanguages,
                        errorMessage = UiText(R.string.error_network)
                    )
                }
                is ApiResult.Unexpected -> _uiState.update {
                    it.copy(
                        isLoadingLanguages = false,
                        languages = fallbackLanguages,
                        errorMessage = UiText(R.string.tickets_error_generic)
                    )
                }
            }
        }
    }

    private fun loadCurrencies() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCurrencies = true, errorMessage = null) }
            when (val result = userRepository.getCurrencies()) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        isLoadingCurrencies = false,
                        currencies = result.data.ifEmpty { fallbackCurrencies }
                    )
                }
                is ApiResult.HttpError -> _uiState.update {
                    it.copy(
                        isLoadingCurrencies = false,
                        currencies = fallbackCurrencies,
                        errorMessage = UiText(R.string.error_load_currencies, listOf(result.code))
                    )
                }
                is ApiResult.NetworkError -> _uiState.update {
                    it.copy(
                        isLoadingCurrencies = false,
                        currencies = fallbackCurrencies,
                        errorMessage = UiText(R.string.error_network)
                    )
                }
                is ApiResult.Unexpected -> _uiState.update {
                    it.copy(
                        isLoadingCurrencies = false,
                        currencies = fallbackCurrencies,
                        errorMessage = UiText(R.string.tickets_error_generic)
                    )
                }
            }
        }
    }

    /** Applies a new language to this account and to the whole app immediately. */
    fun changeLanguage(code: String) {
        if (code.isBlank() || code == _uiState.value.selectedLanguageCode) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isSavingLanguage = true, errorMessage = null, successMessage = null)
            }
            when (val result = userRepository.changeLanguage(code)) {
                is ApiResult.Success -> {
                    LocaleManager.apply(code)
                    _uiState.update {
                        it.copy(
                            isSavingLanguage = false,
                            selectedLanguageCode = code,
                            successMessage = UiText(R.string.settings_language_updated)
                        )
                    }
                }
                is ApiResult.Failure -> _uiState.update {
                    it.copy(isSavingLanguage = false, errorMessage = result.toSessionActionText())
                }
            }
        }
    }

    /** Changes the base currency of this account only. */
    fun changeCurrency(code: String) {
        if (code.isBlank() || code == _uiState.value.selectedCurrencyCode) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isSavingCurrency = true, errorMessage = null, successMessage = null)
            }
            when (val result = userRepository.changeCurrency(code)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        isSavingCurrency = false,
                        selectedCurrencyCode = code,
                        successMessage = UiText(R.string.settings_currency_updated)
                    )
                }
                is ApiResult.Failure -> _uiState.update {
                    it.copy(isSavingCurrency = false, errorMessage = result.toSessionActionText())
                }
            }
        }
    }

    fun clearSuccessMessage() {
        _uiState.update { it.copy(successMessage = null) }
    }

    private companion object {
        val fallbackLanguages = listOf(
            LanguageResponse("en", "English", "English", false),
            LanguageResponse("fr", "French", "Français", false),
            LanguageResponse("ar", "Arabic", "العربية", true)
        )

        // Only used when the server cannot be reached; online the real list is used.
        val fallbackCurrencies = listOf(
            CurrencyResponse("USD", "$", "US Dollar"),
            CurrencyResponse("EUR", "€", "Euro"),
            CurrencyResponse("GBP", "£", "British Pound"),
            CurrencyResponse("MAD", "د.م.", "Moroccan Dirham"),
            CurrencyResponse("SAR", "﷼", "Saudi Riyal"),
            CurrencyResponse("AED", "د.إ", "UAE Dirham"),
            CurrencyResponse("DZD", "د.ج", "Algerian Dinar"),
            CurrencyResponse("TND", "د.ت", "Tunisian Dinar")
        )
    }
}
