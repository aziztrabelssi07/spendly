package com.spendly.app.ui.language

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.local.SessionStore
import com.spendly.app.data.model.LanguageResponse
import com.spendly.app.data.model.UpdateLanguageRequest
import com.spendly.app.ui.LocaleManager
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
                if (response.isSuccessful && body != null && body.isNotEmpty()) {
                    _uiState.update { it.copy(isLoadingList = false, languages = body) }
                } else {
                    // The language step must never block the setup, even offline.
                    _uiState.update {
                        it.copy(
                            isLoadingList = false,
                            languages = fallbackLanguages,
                            errorMessage = if (response.isSuccessful) null else
                                UiText(R.string.error_load_languages, listOf(response.code()))
                        )
                    }
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(
                        isLoadingList = false,
                        languages = fallbackLanguages,
                        errorMessage = UiText(R.string.error_network)
                    )
                }
            }
        }
    }

    fun onLanguageSelected(code: String) {
        _uiState.update { it.copy(selectedCode = code, errorMessage = null) }
    }

    /** First step of the setup: save the language and apply it before moving on to the currency. */
    fun save() {
        val code = _uiState.value.selectedCode ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                val response = ApiClient.userApi.changeLanguage(UpdateLanguageRequest(code))
                if (!response.isSuccessful) {
                    fail(response.code())
                    return@launch
                }
                store.saveLanguage(code)
                store.markLanguageSelected()
                LocaleManager.apply(code)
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

    private companion object {
        val fallbackLanguages = listOf(
            LanguageResponse("en", "English", "English", false),
            LanguageResponse("fr", "French", "Français", false),
            LanguageResponse("ar", "Arabic", "العربية", true)
        )
    }
}
