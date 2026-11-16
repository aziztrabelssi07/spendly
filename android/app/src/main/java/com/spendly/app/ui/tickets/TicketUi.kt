package com.spendly.app.ui.tickets

import com.spendly.app.R
import com.spendly.app.data.model.TicketResponse
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

fun TicketResponse.statusLabel(): Int = when (extractionStatus) {
    "DONE" -> R.string.ticket_status_done
    "FAILED" -> R.string.ticket_status_failed
    else -> R.string.ticket_status_in_progress
}

fun TicketResponse.scanDateText(): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
        .withLocale(Locale.getDefault())
        .withZone(ZoneId.systemDefault())
        .format(Instant.parse(scanDate))