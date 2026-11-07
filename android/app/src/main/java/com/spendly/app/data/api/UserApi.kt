package com.spendly.app.data.api

import com.spendly.app.data.model.CurrencyResponse
import com.spendly.app.data.model.LanguageResponse
import com.spendly.app.data.model.UpdateCurrencyRequest
import com.spendly.app.data.model.UpdateLanguageRequest
import com.spendly.app.data.model.UserResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT

interface UserApi {

    @GET("currencies")
    suspend fun getCurrencies(): Response<List<CurrencyResponse>>

    @GET("languages")
    suspend fun getLanguages(): Response<List<LanguageResponse>>

    @PUT("users/me/currency")
    suspend fun changeCurrency(@Body request: UpdateCurrencyRequest): Response<UserResponse>

    @PUT("users/me/language")
    suspend fun changeLanguage(@Body request: UpdateLanguageRequest): Response<UserResponse>

    @POST("users/me/onboarding/complete")
    suspend fun completeOnboarding(): Response<UserResponse>
}