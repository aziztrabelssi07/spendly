package com.spendly.app.data.api

import com.spendly.app.data.model.ExpenseResponse
import com.spendly.app.data.model.ReorderPartsRequest
import com.spendly.app.data.model.TicketResponse
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.PUT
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

    /** E-07: the analysis failed, so the user fills an empty expense in by hand. */
    @POST("tickets/{id}/expense")
    suspend fun createManualExpense(@Path("id") id: Long): ExpenseResponse

    // ---- S-03 / S-04: a long ticket captured in several parts ----

    @POST("tickets/draft")
    suspend fun createDraft(): TicketResponse

    @Multipart
    @POST("tickets/{id}/parts")
    suspend fun addPart(@Path("id") id: Long, @Part image: MultipartBody.Part): TicketResponse

    @GET("tickets/{id}/parts/{partId}/image")
    suspend fun partImage(@Path("id") id: Long, @Path("partId") partId: Long): ResponseBody

    @DELETE("tickets/{id}/parts/{partId}")
    suspend fun removePart(@Path("id") id: Long, @Path("partId") partId: Long): TicketResponse

    @PUT("tickets/{id}/parts/order")
    suspend fun reorderParts(@Path("id") id: Long, @Body request: ReorderPartsRequest): TicketResponse

    @POST("tickets/{id}/confirm")
    suspend fun confirm(@Path("id") id: Long): TicketResponse

    @DELETE("tickets/{id}")
    suspend fun discard(@Path("id") id: Long)
}