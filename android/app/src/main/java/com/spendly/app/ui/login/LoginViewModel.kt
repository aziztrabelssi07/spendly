package com.spendly.app.ui.login

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.R
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.local.SessionStore
import com.spendly.app.data.model.LoginRequest
import com.spendly.app.ui.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessage: UiText? = null
)

class LoginViewModel(application: Application) : AndroidViewModel(application) {

    private val store = SessionStore(application)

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
            try {
                val response = ApiClient.authApi.login(
                    LoginRequest(current.email.trim(), current.password)
                )
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    store.save(
                        token = body.token,
                        name = body.user.name,
                        onboardingCompleted = body.user.onboardingCompleted,
                        email = body.user.email.ifBlank { current.email.trim() },
                        languageCode = body.user.languageCode,
                        currencyCode = body.user.currencyCode
                    )
                    _uiState.update { it.copy(isLoading = false) }
                } else {
                    val message = when (response.code()) {
                        401 -> UiText(R.string.error_wrong_credentials)
                        400 -> UiText(R.string.error_check_credentials)
                        else -> UiText(R.string.error_server, listOf(response.code()))
                    }
                    _uiState.update { it.copy(isLoading = false, errorMessage = message) }
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = UiText(R.string.error_network))
                }
            }
        }
    }
}