package com.spendly.app.ui.budgets

import android.content.Context
import com.spendly.app.R
import com.spendly.app.data.model.AlertResponse
import com.spendly.app.ui.tickets.formatAmount
import java.util.Locale

/** "Weekly", "Monthly", "Yearly" in the app language. */
fun periodLabel(context: Context, period: String): String = context.getString(
    when (period) {
        "WEEKLY" -> R.string.budget_period_weekly
        "YEARLY" -> R.string.budget_period_yearly
        else -> R.string.budget_period_monthly
    }
)

/**
 * B-03: the alert sentence, in the language of the app (which follows the user's language).
 * The category name comes already translated from the server.
 */
fun AlertResponse.message(context: Context): String = context.getString(
    if (type == "EXCEEDED") R.string.budget_alert_exceeded else R.string.budget_alert_near,
    categoryName,
    periodLabel(context, period).lowercase(Locale.getDefault()),
    formatAmount(spent, currencyCode),
    formatAmount(threshold, currencyCode)
)
