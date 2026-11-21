package com.spendly.app.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.local.SessionStore
import com.spendly.app.data.model.CurrencyResponse
import com.spendly.app.data.model.LanguageResponse
import com.spendly.app.data.model.UpdateCurrencyRequest
import com.spendly.app.data.model.UpdateLanguageRequest
import com.spendly.app.ui.LocaleManager
import com.spendly.app.ui.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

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
class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val store = SessionStore(application)

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            store.session.collect { session ->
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
            try {
                val response = ApiClient.userApi.getLanguages()
                val body = response.body()
                if (response.isSuccessful && !body.isNullOrEmpty()) {
                    _uiState.update { it.copy(isLoadingLanguages = false, languages = body) }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoadingLanguages = false,
                            languages = fallbackLanguages,
                            errorMessage = if (response.isSuccessful) null else
                                UiText(R.string.error_load_languages, listOf(response.code()))
                        )
                    }
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(
                        isLoadingLanguages = false,
                        languages = fallbackLanguages,
                        errorMessage = UiText(R.string.error_network)
                    )
                }
            }
        }
    }

    private fun loadCurrencies() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCurrencies = true, errorMessage = null) }
            try {
                val response = ApiClient.userApi.getCurrencies()
                val body = response.body()
                if (response.isSuccessful && !body.isNullOrEmpty()) {
                    _uiState.update { it.copy(isLoadingCurrencies = false, currencies = body) }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoadingCurrencies = false,
                            currencies = fallbackCurrencies,
                            errorMessage = if (response.isSuccessful) null else
                                UiText(R.string.error_load_currencies, listOf(response.code()))
                        )
                    }
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(
                        isLoadingCurrencies = false,
                        currencies = fallbackCurrencies,
                        errorMessage = UiText(R.string.error_network)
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
            try {
                val response = ApiClient.userApi.changeLanguage(UpdateLanguageRequest(code))
                if (!response.isSuccessful) {
                    fail(response.code(), language = true)
                    return@launch
                }
                store.saveLanguage(code)
                store.markLanguageSelected()
                LocaleManager.apply(code)
                _uiState.update {
                    it.copy(
                        isSavingLanguage = false,
                        selectedLanguageCode = code,
                        successMessage = UiText(R.string.settings_language_updated)
                    )
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(isSavingLanguage = false, errorMessage = UiText(R.string.error_network))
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
            try {
                val response = ApiClient.userApi.changeCurrency(UpdateCurrencyRequest(code))
                if (!response.isSuccessful) {
                    fail(response.code(), language = false)
                    return@launch
                }
                store.saveCurrency(code)
                _uiState.update {
                    it.copy(
                        isSavingCurrency = false,
                        selectedCurrencyCode = code,
                        successMessage = UiText(R.string.settings_currency_updated)
                    )
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(isSavingCurrency = false, errorMessage = UiText(R.string.error_network))
                }
            }
        }
    }

    fun clearSuccessMessage() {
        _uiState.update { it.copy(successMessage = null) }
    }

    private suspend fun fail(httpCode: Int, language: Boolean) {
        if (httpCode == 401) store.clear()
        val message = if (httpCode == 401) {
            UiText(R.string.error_session_expired)
        } else {
            UiText(R.string.error_server, listOf(httpCode))
        }
        _uiState.update { state ->
            if (language) {
                state.copy(isSavingLanguage = false, errorMessage = message)
            } else {
                state.copy(isSavingCurrency = false, errorMessage = message)
            }
        }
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
