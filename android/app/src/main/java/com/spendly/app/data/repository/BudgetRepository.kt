package com.spendly.app.data.repository

import com.spendly.app.data.api.BudgetApi
import com.spendly.app.data.model.BudgetRequest
import com.spendly.app.data.model.BudgetResponse

class BudgetRepository(private val budgetApi: BudgetApi) {

    suspend fun list(): ApiResult<List<BudgetResponse>> = apiCall { budgetApi.list() }

    suspend fun create(request: BudgetRequest): ApiResult<BudgetResponse> =
        apiCall { budgetApi.create(request) }
}
