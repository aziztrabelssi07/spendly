package com.spendly.app.ui.savings

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.spendly.app.R
import com.spendly.app.data.model.SavingsGoalResponse
import com.spendly.app.databinding.ItemSavingsGoalBinding
import com.spendly.app.ui.tickets.formatAmount
import com.spendly.app.ui.tickets.toDisplay
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * One card per savings goal with progress, the monthly pace when a deadline is set, and quick
 * add / edit / delete actions. Tapping the card opens the goal history.
 */
class SavingsAdapter(
    private val onOpen: (SavingsGoalResponse) -> Unit,
    private val onDeposit: (SavingsGoalResponse) -> Unit,
    private val onEdit: (SavingsGoalResponse) -> Unit,
    private val onDelete: (SavingsGoalResponse) -> Unit
) : ListAdapter<SavingsGoalResponse, SavingsAdapter.Holder>(Diff) {

    class Holder(val binding: ItemSavingsGoalBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemSavingsGoalBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val goal = getItem(position)
        val binding = holder.binding
        val context = binding.root.context
        val currency = goal.currencyCode
        val deadline = goal.deadline

        binding.tvGoalName.text = goal.name
        binding.tvAmounts.text = context.getString(
            R.string.savings_saved_of,
            formatAmount(goal.savedAmount, currency),
            formatAmount(goal.targetAmount, currency)
        )
        binding.progressBar.progress = goal.percent.roundToInt().coerceIn(0, 100)

        val pace = goal.monthlyTarget
        val showPace = deadline != null && pace != null && goal.status != "COMPLETED"
        binding.tvPace.isVisible = showPace
        if (showPace) {
            binding.tvPace.text = context.getString(
                R.string.savings_monthly_target,
                formatAmount(pace!!, currency),
                LocalDate.parse(deadline!!).toDisplay()
            )
        }

        val (colorRes, text) = when {
            goal.status == "COMPLETED" ->
                R.color.primary to context.getString(R.string.savings_completed)
            deadline != null && goal.onTrack == true ->
                R.color.primary to context.getString(R.string.savings_on_track)
            deadline != null && goal.onTrack == false ->
                R.color.chart_6 to context.getString(
                    R.string.savings_behind,
                    formatAmount(goal.behindAmount ?: goal.remainingAmount, currency)
                )
            else -> R.color.chart_3 to context.getString(
                R.string.savings_remaining, formatAmount(goal.remainingAmount, currency)
            )
        }
        val color = ContextCompat.getColor(context, colorRes)
        binding.progressBar.progressTintList = ColorStateList.valueOf(color)
        binding.tvStatus.text = text
        binding.tvStatus.setTextColor(color)

        binding.root.setOnClickListener { onOpen(goal) }
        binding.btnDeposit.setOnClickListener { onDeposit(goal) }
        binding.btnEdit.setOnClickListener { onEdit(goal) }
        binding.btnDelete.setOnClickListener { onDelete(goal) }
    }

    private object Diff : DiffUtil.ItemCallback<SavingsGoalResponse>() {
        override fun areItemsTheSame(a: SavingsGoalResponse, b: SavingsGoalResponse) = a.id == b.id
        override fun areContentsTheSame(a: SavingsGoalResponse, b: SavingsGoalResponse) = a == b
    }
}
