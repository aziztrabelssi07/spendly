package com.spendly.app.ui.register

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.model.RegisterRequest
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

    var uiState by mutableStateOf(RegisterUiState())
        private set

    fun onNameChange(value: String) {
        uiState = uiState.copy(name = value, errorMessage = null)
    }

    fun onEmailChange(value: String) {
        uiState = uiState.copy(email = value, errorMessage = null)
    }

    fun onPasswordChange(value: String) {
        uiState = uiState.copy(password = value, errorMessage = null)
    }

    fun register() {
        if (uiState.isLoading) return
        uiState = uiState.copy(isLoading = true, errorMessage = null)

        viewModelScope.launch {
            try {
                val response = ApiClient.authApi.register(
                    RegisterRequest(
                        email = uiState.email.trim(),
                        password = uiState.password,
                        name = uiState.name.trim()
                    )
                )
                uiState = if (response.isSuccessful) {
                    uiState.copy(isLoading = false, isRegistered = true)
                } else {
                    val message = when (response.code()) {
                        409 -> "An account with this email already exists"
                        400 -> "Please check your details (valid email, password of at least 8 characters)"
                        else -> "Something went wrong (error ${response.code()})"
                    }
                    uiState.copy(isLoading = false, errorMessage = message)
                }
            } catch (e: IOException) {
                uiState = uiState.copy(
                    isLoading = false,
                    errorMessage = "Cannot reach the server. Check your connection."
                )
            }
        }
    }
}