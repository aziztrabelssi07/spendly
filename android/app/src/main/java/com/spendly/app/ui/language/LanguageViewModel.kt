package com.spendly.app.ui.language

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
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

data class LanguageUiState(
    val languages: List<LanguageResponse> = emptyList(),
    val selectedCode: String? = null,
    val isLoadingList: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: UiText? = null
)

class LanguageViewModel(private val userRepository: UserRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(LanguageUiState())
    val uiState: StateFlow<LanguageUiState> = _uiState.asStateFlow()

    init {
        loadLanguages()
    }

    fun loadLanguages() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingList = true, errorMessage = null) }
            when (val result = userRepository.getLanguages()) {
                is ApiResult.Success -> {
                    // The language step must never block the setup, even offline.
                    _uiState.update {
                        it.copy(
                            isLoadingList = false,
                            languages = result.data.ifEmpty { fallbackLanguages }
                        )
                    }
                }
                is ApiResult.HttpError -> _uiState.update {
                    it.copy(
                        isLoadingList = false,
                        languages = fallbackLanguages,
                        errorMessage = UiText(R.string.error_load_languages, listOf(result.code))
                    )
                }
                is ApiResult.NetworkError -> _uiState.update {
                    it.copy(
                        isLoadingList = false,
                        languages = fallbackLanguages,
                        errorMessage = UiText(R.string.error_network)
                    )
                }
                is ApiResult.Unexpected -> _uiState.update {
                    it.copy(
                        isLoadingList = false,
                        languages = fallbackLanguages,
                        errorMessage = UiText(R.string.tickets_error_generic)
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
            when (val result = userRepository.changeLanguage(code)) {
                is ApiResult.Success -> {
                    LocaleManager.apply(code)
                    _uiState.update { it.copy(isSaving = false) }
                }
                is ApiResult.Failure -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.toSessionActionText())
                }
            }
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
