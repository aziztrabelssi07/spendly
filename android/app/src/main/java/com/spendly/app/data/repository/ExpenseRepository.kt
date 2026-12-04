package com.spendly.app.data.repository

import com.spendly.app.data.api.ExpenseApi
import com.spendly.app.data.model.CategoryResponse
import com.spendly.app.data.model.ExpenseFilter
import com.spendly.app.data.model.ExpenseRequest
import com.spendly.app.data.model.ExpenseResponse
import com.spendly.app.data.model.ExpenseSummaryResponse
import com.spendly.app.data.model.StatisticsResponse

class ExpenseRepository(private val expenseApi: ExpenseApi) {

    suspend fun categories(): ApiResult<List<CategoryResponse>> =
        apiCall { expenseApi.categories() }

    /** X-01 + X-03: the history, narrowed by the filter when it has anything in it. */
    suspend fun list(filter: ExpenseFilter = ExpenseFilter()): ApiResult<List<ExpenseSummaryResponse>> =
        apiCall {
            expenseApi.list(
                query = filter.query.trim().ifEmpty { null },
                category = filter.categoryCode,
                from = filter.from?.toString(),
                to = filter.to?.toString(),
                minAmount = filter.minAmount?.toPlainString(),
                maxAmount = filter.maxAmount?.toPlainString()
            )
        }

    suspend fun get(id: Long): ApiResult<ExpenseResponse> =
        apiCall { expenseApi.get(id) }

    suspend fun validate(id: Long, request: ExpenseRequest): ApiResult<ExpenseResponse> =
        apiCall { expenseApi.validate(id, request) }

    suspend fun update(id: Long, request: ExpenseRequest): ApiResult<ExpenseResponse> =
        apiCall { expenseApi.update(id, request) }

    suspend fun delete(id: Long): ApiResult<Unit> =
        apiCall { expenseApi.delete(id) }

    suspend fun statistics(period: String, offset: Int, currency: String?): ApiResult<StatisticsResponse> =
        apiCall { expenseApi.statistics(period, offset, currency) }
}
