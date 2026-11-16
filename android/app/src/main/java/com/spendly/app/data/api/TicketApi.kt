package com.spendly.app.data.api

import com.spendly.app.data.model.TicketResponse
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.*

interface TicketApi {

    @Multipart
    @POST("tickets/upload")
    suspend fun uploadTicket(
        @Part file: MultipartBody.Part
    ): Response<TicketResponse>

    @GET("tickets")
    suspend fun getUserTickets(): Response<List<TicketResponse>>

    @GET("tickets/{id}")
    suspend fun getTicket(
        @Path("id") ticketId: Long
    ): Response<TicketResponse>

    @POST("tickets/{id}/retry")
    suspend fun retryExtraction(
        @Path("id") ticketId: Long
    ): Response<TicketResponse>
}