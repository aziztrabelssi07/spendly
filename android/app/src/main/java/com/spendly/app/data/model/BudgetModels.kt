package com.spendly.app.data.model

import java.math.BigDecimal

/** B-02: a budget with what the current period has used. */
data class BudgetResponse(
    val id: Long,
    val categoryCode: String,
    val categoryName: String,     // already in the user's language
    val period: String,           // WEEKLY | MONTHLY | YEARLY
    val threshold: BigDecimal,
    val currencyCode: String,
    val spent: BigDecimal,
    val remaining: BigDecimal,    // negative once the budget is exceeded
    val percent: Double,          // spent / threshold, may go over 100
    val status: String,           // OK | NEAR (90% or more) | EXCEEDED
    val periodStart: String,      // yyyy-MM-dd
    val periodEnd: String         // yyyy-MM-dd
)

/** B-01 */
data class BudgetRequest(
    val categoryCode: String,
    val period: String,           // WEEKLY | MONTHLY | YEARLY
    val threshold: BigDecimal
)
