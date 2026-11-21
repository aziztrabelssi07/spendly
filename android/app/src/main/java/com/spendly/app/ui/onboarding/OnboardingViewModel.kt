package com.spendly.app.ui.onboarding

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.local.SessionStore
import com.spendly.app.data.model.CurrencyResponse
import com.spendly.app.data.model.UpdateCurrencyRequest
import com.spendly.app.ui.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class OnboardingUiState(
    val currencies: List<CurrencyResponse> = emptyList(),
    val selectedCode: String? = null,
    val isLoadingList: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: UiText? = null
)

class OnboardingViewModel(application: Application) : AndroidViewModel(application) {

    private val store = SessionStore(application)

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        loadCurrencies()
    }

    fun loadCurrencies() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingList = true, errorMessage = null) }
            try {
                val response = ApiClient.userApi.getCurrencies()
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    _uiState.update { it.copy(isLoadingList = false, currencies = body) }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoadingList = false,
                            errorMessage = UiText(R.string.error_load_currencies, listOf(response.code()))
                        )
                    }
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(isLoadingList = false, errorMessage = UiText(R.string.error_network))
                }
            }
        }
    }

    fun onCurrencySelected(code: String) {
        _uiState.update { it.copy(selectedCode = code, errorMessage = null) }
    }

    /** Last step of the setup: save the currency, mark onboarding done, then go home. */
    fun save() {
        val code = _uiState.value.selectedCode ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                val response = ApiClient.userApi.changeCurrency(UpdateCurrencyRequest(code))
                if (!response.isSuccessful) {
                    fail(response.code())
                    return@launch
                }
                val doneResponse = ApiClient.userApi.completeOnboarding()
                if (!doneResponse.isSuccessful) {
                    fail(doneResponse.code())
                    return@launch
                }
                store.markOnboardingCompleted()
                _uiState.update { it.copy(isSaving = false) }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(isSaving = false, errorMessage = UiText(R.string.error_network))
                }
            }
        }
    }

    private suspend fun fail(httpCode: Int) {
        if (httpCode == 401) {
            // The token is expired or invalid: forget the session, the user logs in again
            store.clear()
        }
        _uiState.update {
            it.copy(
                isSaving = false,
                errorMessage = if (httpCode == 401) {
                    UiText(R.string.error_session_expired)
                } else {
                    UiText(R.string.error_server, listOf(httpCode))
                }
            )
        }
    }
}
