package com.spendly.app.data.api

import com.spendly.app.data.model.ExpenseResponse
import com.spendly.app.data.model.TicketResponse
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path

interface TicketApi {
    @Multipart
    @POST("tickets")
    suspend fun upload(@Part image: MultipartBody.Part): TicketResponse

    @GET("tickets")
    suspend fun list(): List<TicketResponse>

    @GET("tickets/{id}")
    suspend fun get(@Path("id") id: Long): TicketResponse

    @GET("tickets/{id}/image")
    suspend fun image(@Path("id") id: Long): ResponseBody

    @POST("tickets/{id}/retry")
    suspend fun retry(@Path("id") id: Long): TicketResponse

    @GET("tickets/{id}/expense")
    suspend fun expense(@Path("id") id: Long): ExpenseResponse
}