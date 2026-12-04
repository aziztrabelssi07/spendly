package com.spendly.app.data.api

import com.spendly.app.data.model.SavingsDepositRequest
import com.spendly.app.data.model.SavingsGoalDetailResponse
import com.spendly.app.data.model.SavingsGoalRequest
import com.spendly.app.data.model.SavingsGoalResponse
import com.spendly.app.data.model.SavingsOverviewResponse
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface SavingsApi {

    /** Goals plus the optional suggestion from unused budget and this month's savings rate. */
    @GET("savings-goals")
    suspend fun overview(): SavingsOverviewResponse

    @POST("savings-goals")
    suspend fun create(@Body request: SavingsGoalRequest): SavingsGoalResponse

    /** One goal plus every deposit and withdrawal. */
    @GET("savings-goals/{id}")
    suspend fun detail(@Path("id") id: Long): SavingsGoalDetailResponse

    /** Renames a goal or changes its target; the saved amount stays. */
    @PUT("savings-goals/{id}")
    suspend fun update(@Path("id") id: Long, @Body request: SavingsGoalRequest): SavingsGoalResponse

    /** App-side tracking only: no real money is moved. */
    @POST("savings-goals/{id}/deposit")
    suspend fun deposit(@Path("id") id: Long, @Body request: SavingsDepositRequest): SavingsGoalResponse

    /** Takes money back out, for example to undo a typo. */
    @POST("savings-goals/{id}/withdraw")
    suspend fun withdraw(@Path("id") id: Long, @Body request: SavingsDepositRequest): SavingsGoalResponse

    @DELETE("savings-goals/{id}")
    suspend fun delete(@Path("id") id: Long)
}
