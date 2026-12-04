package com.spendly.app.ui.tickets

import android.content.res.ColorStateList
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.spendly.app.R
import com.spendly.app.data.model.TicketResponse
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

fun TicketResponse.statusLabel(): Int = when (extractionStatus) {
    "DRAFT" -> R.string.ticket_status_draft
    "DONE" -> R.string.ticket_status_done
    "FAILED" -> R.string.ticket_status_failed
    else -> R.string.ticket_status_in_progress
}

fun TicketResponse.scanDateText(): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
        .withLocale(Locale.getDefault())
        .withZone(ZoneId.systemDefault())
        .format(Instant.parse(scanDate))

/** Shows the status as a colored pill: text + background + text color. */
fun TextView.bindStatus(ticket: TicketResponse) {
    val (bg, fg) = when (ticket.extractionStatus) {
        "DONE" -> R.color.status_done_bg to R.color.status_done_fg
        "FAILED" -> R.color.status_failed_bg to R.color.status_failed_fg
        "DRAFT" -> R.color.status_pending_bg to R.color.status_pending_fg     // waiting for the user
        else -> R.color.status_progress_bg to R.color.status_progress_fg
    }
    setText(ticket.statusLabel())
    setBackgroundResource(R.drawable.bg_status_pill)
    backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, bg))
    setTextColor(ContextCompat.getColor(context, fg))
}