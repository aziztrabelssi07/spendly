package com.spendly.app.ui.budgets

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.spendly.app.R
import com.spendly.app.data.model.BudgetResponse
import com.spendly.app.databinding.ItemBudgetBinding
import com.spendly.app.ui.tickets.formatAmount
import kotlin.math.roundToInt

/** B-02: one card per budget; the bar turns amber from 90% and red once the budget is exceeded. */
class BudgetAdapter : ListAdapter<BudgetResponse, BudgetAdapter.Holder>(Diff) {

    class Holder(val binding: ItemBudgetBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemBudgetBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val budget = getItem(position)
        val context = holder.binding.root.context
        val code = budget.currencyCode

        holder.binding.tvCategory.text = budget.categoryName
        holder.binding.tvPeriod.text = periodLabel(context, budget.period)
        holder.binding.tvAmounts.text = context.getString(
            R.string.budget_spent_of, formatAmount(budget.spent, code), formatAmount(budget.threshold, code)
        )
        holder.binding.progressBar.progress = budget.percent.roundToInt().coerceIn(0, 100)

        val percent = budget.percent.roundToInt()
        val (colorRes, text) = when (budget.status) {
            "EXCEEDED" -> R.color.danger to context.getString(
                R.string.budget_status_exceeded, formatAmount(budget.remaining.negate(), code), percent
            )
            "NEAR" -> R.color.chart_3 to context.getString(R.string.budget_status_near, percent)
            else -> R.color.primary to context.getString(
                R.string.budget_status_ok, formatAmount(budget.remaining, code)
            )
        }
        val color = ContextCompat.getColor(context, colorRes)
        holder.binding.progressBar.progressTintList = ColorStateList.valueOf(color)
        holder.binding.tvStatus.text = text
        holder.binding.tvStatus.setTextColor(color)
        holder.binding.ivIcon.setImageResource(R.drawable.ic_account_balance_wallet)
    }

    private object Diff : DiffUtil.ItemCallback<BudgetResponse>() {
        override fun areItemsTheSame(a: BudgetResponse, b: BudgetResponse) = a.id == b.id
        override fun areContentsTheSame(a: BudgetResponse, b: BudgetResponse) = a == b
    }
}
