package com.spendly.app.data.repository

import com.spendly.app.data.api.AuthApi
import com.spendly.app.data.local.Session
import com.spendly.app.data.local.SessionStore
import com.spendly.app.data.model.LoginRequest
import com.spendly.app.data.model.RegisterRequest
import kotlinx.coroutines.flow.Flow

class AuthRepository(
    private val authApi: AuthApi,
    private val sessionStore: SessionStore
) {

    val session: Flow<Session?> = sessionStore.session

    suspend fun login(email: String, password: String): ApiResult<Unit> =
        apiResponse { authApi.login(LoginRequest(email, password)) }
            .onSuccess { body ->
                sessionStore.save(
                    token = body.token,
                    name = body.user.name,
                    onboardingCompleted = body.user.onboardingCompleted,
                    email = body.user.email.ifBlank { email },
                    languageCode = body.user.languageCode,
                    currencyCode = body.user.currencyCode
                )
            }
            .map { }

    suspend fun register(name: String, email: String, password: String): ApiResult<Unit> =
        apiResponse { authApi.register(RegisterRequest(email = email, password = password, name = name)) }
            .map { }

    suspend fun logout() {
        sessionStore.clear()
    }
}
