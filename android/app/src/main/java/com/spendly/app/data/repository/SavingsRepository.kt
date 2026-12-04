package com.spendly.app.data.repository

import com.spendly.app.data.api.SavingsApi
import com.spendly.app.data.model.SavingsDepositRequest
import com.spendly.app.data.model.SavingsGoalDetailResponse
import com.spendly.app.data.model.SavingsGoalRequest
import com.spendly.app.data.model.SavingsGoalResponse
import com.spendly.app.data.model.SavingsOverviewResponse

class SavingsRepository(private val savingsApi: SavingsApi) {

    suspend fun overview(): ApiResult<SavingsOverviewResponse> = apiCall { savingsApi.overview() }

    suspend fun detail(id: Long): ApiResult<SavingsGoalDetailResponse> =
        apiCall { savingsApi.detail(id) }

    suspend fun create(request: SavingsGoalRequest): ApiResult<SavingsGoalResponse> =
        apiCall { savingsApi.create(request) }

    suspend fun update(id: Long, request: SavingsGoalRequest): ApiResult<SavingsGoalResponse> =
        apiCall { savingsApi.update(id, request) }

    suspend fun deposit(id: Long, amount: SavingsDepositRequest): ApiResult<SavingsGoalResponse> =
        apiCall { savingsApi.deposit(id, amount) }

    suspend fun withdraw(id: Long, amount: SavingsDepositRequest): ApiResult<SavingsGoalResponse> =
        apiCall { savingsApi.withdraw(id, amount) }

    suspend fun delete(id: Long): ApiResult<Unit> = apiCall { savingsApi.delete(id) }
}
