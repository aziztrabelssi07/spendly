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