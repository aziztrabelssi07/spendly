package com.spendly.app.ui.onboarding

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.local.SessionStore
import com.spendly.app.data.model.CurrencyResponse
import com.spendly.app.data.model.UpdateCurrencyRequest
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
    val errorMessage: String? = null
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
                            errorMessage = "Could not load the currencies (${response.code()})"
                        )
                    }
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(
                        isLoadingList = false,
                        errorMessage = "Cannot reach the server. Check your Wi-Fi."
                    )
                }
            }
        }
    }

    fun onCurrencySelected(code: String) {
        _uiState.update { it.copy(selectedCode = code, errorMessage = null) }
    }

    fun save() {
        val code = _uiState.value.selectedCode ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                val currencyResponse = ApiClient.userApi.changeCurrency(UpdateCurrencyRequest(code))
                if (!currencyResponse.isSuccessful) {
                    fail(currencyResponse.code())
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
                    it.copy(
                        isSaving = false,
                        errorMessage = "Cannot reach the server. Check your Wi-Fi."
                    )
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
                    "Your session has expired. Please log in again."
                } else {
                    "Server error ($httpCode)"
                }
            )
        }
    }
}