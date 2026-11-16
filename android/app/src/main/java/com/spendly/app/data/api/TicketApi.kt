package com.spendly.app.data.api

import com.spendly.app.data.model.TicketResponse
import okhttp3.MultipartBody
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

interface TicketApi {
    @Multipart
    @POST("tickets")
    suspend fun upload(@Part image: MultipartBody.Part): TicketResponse

    @GET("tickets")
    suspend fun list(): List<TicketResponse>
}