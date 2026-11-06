package com.spendly.app.ui.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.model.RegisterRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class RegisterUiState(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isRegistered: Boolean = false
)

class RegisterViewModel : ViewModel() {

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

    fun register() {
        val current = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, isRegistered = false) }
            try {
                val response = ApiClient.authApi.register(
                    RegisterRequest(
                        email = current.email.trim(),
                        password = current.password,
                        name = current.name.trim()
                    )
                )
                if (response.isSuccessful) {
                    _uiState.update { it.copy(isLoading = false, isRegistered = true) }
                } else {
                    val message = when (response.code()) {
                        409 -> "This email is already registered"
                        400 -> "Please check your details (password: 8 characters minimum)"
                        else -> "Server error (${response.code()})"
                    }
                    _uiState.update { it.copy(isLoading = false, errorMessage = message) }
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Cannot reach the server. Check your Wi-Fi."
                    )
                }
            }
        }
    }
}