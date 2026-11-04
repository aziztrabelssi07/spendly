package com.spendly.app.data.api

import com.spendly.app.data.model.RegisterRequest
import com.spendly.app.data.model.UserResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface AuthApi {

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<UserResponse>
}