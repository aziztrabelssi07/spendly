package com.spendly.app.ui.login

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.local.SessionStore
import com.spendly.app.data.model.LoginRequest
import kotlinx.coroutines.launch
import java.io.IOException

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class LoginViewModel(application: Application) : AndroidViewModel(application) {

    private val store = SessionStore(application)

    var uiState by mutableStateOf(LoginUiState())
        private set

    fun onEmailChange(value: String) {
        uiState = uiState.copy(email = value, errorMessage = null)
    }

    fun onPasswordChange(value: String) {
        uiState = uiState.copy(password = value, errorMessage = null)
    }

    fun login() {
        if (uiState.email.isBlank() || uiState.password.isBlank()) {
            uiState = uiState.copy(errorMessage = "Please enter your email and password")
            return
        }
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, errorMessage = null)
            try {
                val response = ApiClient.authApi.login(
                    LoginRequest(uiState.email.trim(), uiState.password)
                )
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    store.save(body.token, body.user.name)
                    uiState = uiState.copy(isLoading = false)
                } else {
                    val message = when (response.code()) {
                        401 -> "Wrong email or password"
                        400 -> "Please check your email and password"
                        else -> "Server error (${response.code()})"
                    }
                    uiState = uiState.copy(isLoading = false, errorMessage = message)
                }
            } catch (e: IOException) {
                uiState = uiState.copy(
                    isLoading = false,
                    errorMessage = "Cannot reach the server. Check your Wi-Fi."
                )
            }
        }
    }
}