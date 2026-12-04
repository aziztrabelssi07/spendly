package com.spendly.app.ui.register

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

data class RegisterUiState(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val isLoading: Boolean = false,
    val errorMessage: UiText? = null,
    val isRegistered: Boolean = false
)

class RegisterViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onNameChange(value: String) {
        _uiState.update { it.copy(name = value, errorMessage = null, isRegistered = false) }
    }

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, errorMessage = null, isRegistered = false) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null, isRegistered = false) }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update { it.copy(confirmPassword = value, errorMessage = null, isRegistered = false) }
    }

    fun register() {
        val current = _uiState.value
        if (current.password != current.confirmPassword) {
            _uiState.update { it.copy(errorMessage = UiText(R.string.error_passwords_mismatch)) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, isRegistered = false) }
            val result = authRepository.register(
                name = current.name.trim(),
                email = current.email.trim(),
                password = current.password
            )
            when (result) {
                is ApiResult.Success -> _uiState.update { it.copy(isLoading = false, isRegistered = true) }
                is ApiResult.HttpError -> {
                    val message = when (result.code) {
                        409 -> UiText(R.string.error_email_taken)
                        400 -> UiText(R.string.error_check_register_details)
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
