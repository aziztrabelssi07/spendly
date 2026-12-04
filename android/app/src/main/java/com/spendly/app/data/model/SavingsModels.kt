package com.spendly.app.data.model

import java.math.BigDecimal

/** One manual savings goal with its progress and, when set, its monthly pace. */
data class SavingsGoalResponse(
    val id: Long,
    val name: String,
    val targetAmount: BigDecimal,
    val savedAmount: BigDecimal,
    val remainingAmount: BigDecimal,
    val percent: Double,
    val status: String,           // ON_TRACK | NEAR | COMPLETED
    val currencyCode: String,
    val createdAt: String,        // yyyy-MM-dd
    val deadline: String? = null, // yyyy-MM-dd
    val monthlyTarget: BigDecimal? = null,
    val onTrack: Boolean? = null,
    val behindAmount: BigDecimal? = null
)

/** One deposit or withdrawal on a goal. */
data class SavingsMovementResponse(
    val id: Long,
    val amount: BigDecimal,
    val type: String,             // DEPOSIT | WITHDRAW
    val note: String? = null,
    val createdAt: String         // yyyy-MM-ddTHH:mm:ss
)

/** A goal plus its full movement history. */
data class SavingsGoalDetailResponse(
    val goal: SavingsGoalResponse,
    val movements: List<SavingsMovementResponse> = emptyList()
)

/** Suggestion based on a share of the unused part of current budgets. */
data class SavingsSuggestionResponse(
    val leftoverAmount: BigDecimal,
    val amount: BigDecimal,
    val currencyCode: String,
    val percent: Int
)

/** How much of this month's spending was saved, and the same figure for last month. */
data class SavingsRateResponse(
    val savedThisMonth: BigDecimal,
    val spentThisMonth: BigDecimal,
    val percent: Int,
    val previousPercent: Int,
    val currencyCode: String
)

data class SavingsOverviewResponse(
    val goals: List<SavingsGoalResponse>,
    val suggestion: SavingsSuggestionResponse,
    val rate: SavingsRateResponse? = null
)

data class SavingsGoalRequest(
    val name: String,
    val targetAmount: BigDecimal,
    val deadline: String? = null
)

data class SavingsDepositRequest(
    val amount: BigDecimal,
    val note: String? = null
)
