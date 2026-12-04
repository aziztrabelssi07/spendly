package com.spendly.app.data.api

import com.spendly.app.data.model.BudgetRequest
import com.spendly.app.data.model.BudgetResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface BudgetApi {

    /** B-02: the budgets with the progress of the current period. */
    @GET("budgets")
    suspend fun list(): List<BudgetResponse>

    /** B-01 */
    @POST("budgets")
    suspend fun create(@Body request: BudgetRequest): BudgetResponse
}
