package com.spendly.app.ui.budgets

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.spendly.app.R
import com.spendly.app.data.model.AlertResponse
import com.spendly.app.databinding.ItemBudgetAlertBinding

/** B-03: one coloured row per alert (amber when close to the limit, red when exceeded). */
fun ViewGroup.showAlerts(alerts: List<AlertResponse>) {
    removeAllViews()
    val inflater = LayoutInflater.from(context)
    for (alert in alerts) {
        val row = ItemBudgetAlertBinding.inflate(inflater, this, false)
        val exceeded = alert.type == "EXCEEDED"
        row.alertRoot.setBackgroundResource(if (exceeded) R.drawable.bg_alert_exceeded else R.drawable.bg_alert_near)
        row.ivAlertIcon.setColorFilter(
            ContextCompat.getColor(context, if (exceeded) R.color.danger else R.color.chart_3)
        )
        row.tvAlertText.text = alert.message(context)
        addView(row.root)
    }
}

/** Used after an edit, where there is no confirmation screen to show the alerts on. */
fun showAlertDialog(
    context: Context,
    alerts: List<AlertResponse>,
    onViewBudgets: () -> Unit,
    onClosed: () -> Unit
) {
    MaterialAlertDialogBuilder(context)
        .setTitle(R.string.budget_alert_title)
        .setMessage(alerts.joinToString("\n\n") { it.message(context) })
        .setPositiveButton(android.R.string.ok) { _, _ -> onClosed() }
        .setNeutralButton(R.string.budget_alert_view) { _, _ -> onViewBudgets() }
        .setOnCancelListener { onClosed() }
        .show()
}
