package com.spendly.app.data.api

import com.spendly.app.data.model.CategoryResponse
import com.spendly.app.data.model.ExpenseRequest
import com.spendly.app.data.model.ExpenseResponse
import com.spendly.app.data.model.ExpenseSummaryResponse
import com.spendly.app.data.model.StatisticsResponse
import retrofit2.http.DELETE
import retrofit2.http.PUT
import retrofit2.http.Query
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface ExpenseApi {

    /** Categories named in the user's language. */
    @GET("categories")
    suspend fun categories(): List<CategoryResponse>

    /** Saves the user's corrections and validates the expense (PENDING -> VALIDATED). */
    @POST("expenses/{id}/validate")
    suspend fun validate(@Path("id") id: Long, @Body request: ExpenseRequest): ExpenseResponse

    /** X-01 + X-03: validated expenses, newest first; every filter is optional (null = not sent). */
    @GET("expenses")
    suspend fun list(
        @Query("q") query: String?,
        @Query("category") category: String?,
        @Query("from") from: String?,
        @Query("to") to: String?,
        @Query("minAmount") minAmount: String?,
        @Query("maxAmount") maxAmount: String?
    ): List<ExpenseSummaryResponse>

    /** X-02 */
    @GET("expenses/{id}")
    suspend fun get(@Path("id") id: Long): ExpenseResponse

    /** X-04: edits an already validated expense. */
    @PUT("expenses/{id}")
    suspend fun update(@Path("id") id: Long, @Body request: ExpenseRequest): ExpenseResponse

    /** X-05 */
    @DELETE("expenses/{id}")
    suspend fun delete(@Path("id") id: Long)

    /** ST-01, ST-02: offset 0 = this period, -1 = the previous one... */
    @GET("statistics")
    suspend fun statistics(
        @Query("period") period: String,
        @Query("offset") offset: Int,
        @Query("currency") currency: String?
    ): StatisticsResponse
}
