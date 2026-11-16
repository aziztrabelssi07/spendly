package com.spendly.app.ui.language

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.local.SessionStore
import com.spendly.app.data.model.LanguageResponse
import com.spendly.app.data.model.UpdateLanguageRequest
import com.spendly.app.ui.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class LanguageUiState(
    val languages: List<LanguageResponse> = emptyList(),
    val selectedCode: String? = null,
    val isLoadingList: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: UiText? = null
)

class LanguageViewModel(application: Application) : AndroidViewModel(application) {

    private val store = SessionStore(application)

    private val _uiState = MutableStateFlow(LanguageUiState())
    val uiState: StateFlow<LanguageUiState> = _uiState.asStateFlow()

    init {
        loadLanguages()
    }

    fun loadLanguages() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingList = true, errorMessage = null) }
            try {
                val response = ApiClient.userApi.getLanguages()
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    _uiState.update { it.copy(isLoadingList = false, languages = body) }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoadingList = false,
                            errorMessage = UiText(R.string.error_load_languages, listOf(response.code()))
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

    fun onLanguageSelected(code: String) {
        _uiState.update { it.copy(selectedCode = code, errorMessage = null) }
    }

    fun save() {
        val code = _uiState.value.selectedCode ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                val languageResponse = ApiClient.userApi.changeLanguage(UpdateLanguageRequest(code))
                if (!languageResponse.isSuccessful) {
                    fail(languageResponse.code())
                    return@launch
                }
                // Last page of the setup: mark it as done on the server, then on the phone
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