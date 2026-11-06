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
    val languageCode: String
)

data class LoginRequest(val email: String, val password: String)
data class LoginResponse(val token: String, val user: UserResponse)