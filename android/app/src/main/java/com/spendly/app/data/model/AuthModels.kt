package com.spendly.app.data.model

data class RegisterRequest(
    val email: String,
    val password: String,
    val name: String
)

data class UserResponse(
    val id: Long,
    val email: String,
    val name: String,
    val currencyCode: String,
    val languageCode: String,
    val onboardingCompleted: Boolean

)

data class LoginRequest(val email: String, val password: String)
data class LoginResponse(val token: String, val user: UserResponse)

data class CurrencyResponse(val code: String, val symbol: String, val name: String)

data class UpdateCurrencyRequest(val currencyCode: String)

data class LanguageResponse(
    val code: String,
    val name: String,
    val nativeName: String,
    val rtl: Boolean
)

data class UpdateLanguageRequest(val languageCode: String)