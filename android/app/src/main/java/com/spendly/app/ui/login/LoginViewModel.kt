package com.spendly.app.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.repository.ApiResult
import com.spendly.app.data.repository.AuthRepository
import com.spendly.app.ui.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessage: UiText? = null
)

class LoginViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun login() {
        val current = _uiState.value
        if (current.email.isBlank() || current.password.isBlank()) {
            _uiState.update { it.copy(errorMessage = UiText(R.string.error_enter_credentials)) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = authRepository.login(current.email.trim(), current.password)) {
                is ApiResult.Success -> _uiState.update { it.copy(isLoading = false) }
                is ApiResult.HttpError -> {
                    val message = when (result.code) {
                        401 -> UiText(R.string.error_wrong_credentials)
                        400 -> UiText(R.string.error_check_credentials)
                        else -> UiText(R.string.error_server, listOf(result.code))
                    }
                    _uiState.update { it.copy(isLoading = false, errorMessage = message) }
                }
                is ApiResult.NetworkError -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = UiText(R.string.error_network))
                }
                is ApiResult.Unexpected -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = UiText(R.string.tickets_error_generic))
                }
            }
        }
    }
}
