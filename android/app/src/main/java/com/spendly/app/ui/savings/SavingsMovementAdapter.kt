package com.spendly.app.ui.savings

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.spendly.app.R
import com.spendly.app.data.model.SavingsMovementResponse
import com.spendly.app.databinding.ItemSavingsMovementBinding
import com.spendly.app.ui.tickets.formatAmount
import com.spendly.app.ui.tickets.toDisplay
import java.time.LocalDate

/** One deposit or withdrawal row on the goal history. */
class SavingsMovementAdapter :
    ListAdapter<SavingsMovementResponse, SavingsMovementAdapter.Holder>(Diff) {

    class Holder(val binding: ItemSavingsMovementBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemSavingsMovementBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val movement = getItem(position)
        val binding = holder.binding
        val context = binding.root.context
        val isDeposit = movement.type == "DEPOSIT"
        val typeLabel = context.getString(
            if (isDeposit) R.string.savings_movement_deposit else R.string.savings_movement_withdraw
        )
        val date = runCatching { LocalDate.parse(movement.createdAt.take(10)).toDisplay() }
            .getOrDefault(movement.createdAt.take(10))

        val note = movement.note?.takeIf { it.isNotBlank() }
        binding.tvMovementTitle.text = note ?: typeLabel
        binding.tvMovementDate.text = if (note == null) date else context.getString(
            R.string.savings_movement_meta, typeLabel, date
        )

        val colorRes = if (isDeposit) R.color.primary else R.color.chart_6
        val color = ContextCompat.getColor(context, colorRes)
        binding.ivType.setImageResource(if (isDeposit) R.drawable.ic_add else R.drawable.ic_close)
        binding.ivType.imageTintList = ColorStateList.valueOf(color)
        binding.tvMovementAmount.setTextColor(color)
        binding.tvMovementAmount.text = if (isDeposit) {
            "+${formatAmount(movement.amount, null)}"
        } else {
            "-${formatAmount(movement.amount, null)}"
        }
    }

    private object Diff : DiffUtil.ItemCallback<SavingsMovementResponse>() {
        override fun areItemsTheSame(a: SavingsMovementResponse, b: SavingsMovementResponse) = a.id == b.id
        override fun areContentsTheSame(a: SavingsMovementResponse, b: SavingsMovementResponse) = a == b
    }
}
