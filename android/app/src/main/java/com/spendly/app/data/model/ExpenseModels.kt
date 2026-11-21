package com.spendly.app.data.model

import java.math.BigDecimal

data class ExpenseItemResponse(
    val name: String,
    val quantity: Int,
    val price: BigDecimal?        // unit price
)

data class ExpenseResponse(
    val id: Long,
    val ticketId: Long?,          // null if the ticket was removed; used to load the original image
    val merchant: String?,
    val date: String?,            // yyyy-MM-dd
    val totalAmount: BigDecimal?,
    val taxAmount: BigDecimal?,
    val currencyCode: String?,
    val categoryCode: String?,
    val categoryName: String?,    // already in the user's language
    val status: String,           // PENDING | VALIDATED
    val inconsistent: Boolean,    // the total does not match items + taxes (V-03)
    val items: List<ExpenseItemResponse>
)

data class CategoryResponse(val code: String, val name: String)

data class ExpenseItemRequest(
    val name: String,
    val quantity: Int,
    val price: BigDecimal?
)

data class ExpenseRequest(
    val merchant: String?,
    val date: String?,            // yyyy-MM-dd
    val totalAmount: BigDecimal?,
    val taxAmount: BigDecimal?,
    val currencyCode: String?,
    val categoryCode: String?,
    val items: List<ExpenseItemRequest>
)

/** One line of the history (X-01). */
data class ExpenseSummaryResponse(
    val id: Long,
    val merchant: String?,
    val date: String?,            // yyyy-MM-dd
    val totalAmount: BigDecimal?,
    val currencyCode: String?,
    val categoryCode: String?,
    val categoryName: String?,    // already in the user's language
    val inconsistent: Boolean
)

data class CategoryStat(
    val code: String,
    val name: String,             // already in the user's language
    val total: BigDecimal,
    val percent: Double
)

/** Validated spending over one period, in a single currency (ST-01, ST-02, ST-04). */
data class StatisticsResponse(
    val period: String,           // WEEK | MONTH | YEAR
    val from: String,             // yyyy-MM-dd
    val to: String,               // yyyy-MM-dd
    val currencyCode: String,
    val availableCurrencies: List<String>,
    val total: BigDecimal,
    val expenseCount: Long,
    val categories: List<CategoryStat>
)
