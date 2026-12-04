package com.spendly.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.model.CurrencyResponse
import com.spendly.app.data.repository.ApiResult
import com.spendly.app.data.repository.UserRepository
import com.spendly.app.ui.UiText
import com.spendly.app.ui.toSessionActionText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnboardingUiState(
    val currencies: List<CurrencyResponse> = emptyList(),
    val selectedCode: String? = null,
    val isLoadingList: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: UiText? = null
)

class OnboardingViewModel(private val userRepository: UserRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        loadCurrencies()
    }

    fun loadCurrencies() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingList = true, errorMessage = null) }
            when (val result = userRepository.getCurrencies()) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isLoadingList = false, currencies = result.data)
                }
                is ApiResult.HttpError -> _uiState.update {
                    it.copy(
                        isLoadingList = false,
                        errorMessage = UiText(R.string.error_load_currencies, listOf(result.code))
                    )
                }
                is ApiResult.NetworkError -> _uiState.update {
                    it.copy(isLoadingList = false, errorMessage = UiText(R.string.error_network))
                }
                is ApiResult.Unexpected -> _uiState.update {
                    it.copy(isLoadingList = false, errorMessage = UiText(R.string.tickets_error_generic))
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
            when (val result = userRepository.completeOnboarding(code)) {
                is ApiResult.Success -> _uiState.update { it.copy(isSaving = false) }
                is ApiResult.Failure -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.toSessionActionText())
                }
            }
        }
    }
}
