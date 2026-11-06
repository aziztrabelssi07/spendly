package com.spendly.app.data.api

import com.spendly.app.data.model.LoginResponse
import com.spendly.app.data.model.LoginRequest
import com.spendly.app.data.model.RegisterRequest
import com.spendly.app.data.model.UserResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface AuthApi {

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<UserResponse>

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>
}