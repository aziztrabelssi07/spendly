package com.spendly.app.ui.tickets

import android.content.res.ColorStateList
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.spendly.app.R
import com.spendly.app.data.model.ExpenseResponse
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** 12.500 -> "12.5" would look odd, so we keep at least 2 decimals: "12.50 TND". */
fun formatAmount(value: BigDecimal, currencyCode: String?): String {
    var v = value.setScale(3, RoundingMode.HALF_UP).stripTrailingZeros()
    if (v.scale() < 2) v = v.setScale(2)
    val text = v.toPlainString()
    return if (currencyCode.isNullOrBlank()) text else "$text $currencyCode"
}

/** A date in the phone's language, for example "14 Nov 2026". */
fun LocalDate.toDisplay(): String =
    format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))

fun ExpenseResponse.dateText(): String? = date?.let { LocalDate.parse(it).toDisplay() }

/** Shows PENDING (amber) or VALIDATED (green) as a small colored pill. */
fun TextView.bindExpenseStatus(status: String) {
    val validated = status == "VALIDATED"
    val (bg, fg) = if (validated) {
        R.color.status_done_bg to R.color.status_done_fg
    } else {
        R.color.status_pending_bg to R.color.status_pending_fg
    }
    setText(if (validated) R.string.expense_status_validated else R.string.expense_status_pending)
    setBackgroundResource(R.drawable.bg_status_pill)
    backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, bg))
    setTextColor(ContextCompat.getColor(context, fg))
}
