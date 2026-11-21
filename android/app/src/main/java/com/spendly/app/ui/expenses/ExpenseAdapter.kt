package com.spendly.app.ui.expenses

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.spendly.app.R
import com.spendly.app.data.model.ExpenseSummaryResponse
import com.spendly.app.databinding.ItemExpenseBinding
import com.spendly.app.databinding.ItemExpenseSectionBinding
import com.spendly.app.ui.tickets.formatAmount
import com.spendly.app.ui.tickets.toDisplay
import java.time.LocalDate
import java.util.Locale

class ExpenseAdapter(private val onClick: (ExpenseSummaryResponse) -> Unit) :
    ListAdapter<ExpenseAdapter.Item, RecyclerView.ViewHolder>(Diff) {

    sealed interface Item {
        data class Section(val title: String, val date: String, val total: String) : Item
        data class Expense(val expense: ExpenseSummaryResponse) : Item
    }

    class SectionHolder(val binding: ItemExpenseSectionBinding) : RecyclerView.ViewHolder(binding.root)

    class Holder(val binding: ItemExpenseBinding) : RecyclerView.ViewHolder(binding.root)

    override fun getItemViewType(position: Int) = when (getItem(position)) {
        is Item.Section -> 0
        is Item.Expense -> 1
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == 0) {
            SectionHolder(ItemExpenseSectionBinding.inflate(inflater, parent, false))
        } else {
            Holder(ItemExpenseBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is Item.Section -> (holder as SectionHolder).binding.apply {
                tvSectionTitle.text = item.title
                tvSectionDate.text = item.date
                tvSectionTotal.text = item.total
            }
            is Item.Expense -> (holder as Holder).bind(item.expense)
        }
    }

    private fun Holder.bind(expense: ExpenseSummaryResponse) {
        val context = binding.root.context
        binding.tvMerchant.text =
            expense.merchant ?: context.getString(R.string.expense_merchant_unknown)
        val date = expense.date?.let { LocalDate.parse(it).toDisplay() }
            ?: context.getString(R.string.expense_date_missing)
        binding.tvMeta.text = listOfNotNull(date, expense.categoryName).joinToString(" · ")
        val amount = expense.totalAmount
            ?.let { formatAmount(it, expense.currencyCode) }.orEmpty()
        binding.tvAmount.text = if (amount.isEmpty()) amount else context.getString(R.string.expense_amount_negative, amount)
        binding.tvStatus.text = if (expense.inconsistent) {
            context.getString(R.string.expense_inconsistent_short)
        } else {
            context.getString(R.string.verified)
        }
        binding.tvPayment.text = context.getString(
            R.string.receipt_attached_category,
            expense.categoryCode.orEmpty().ifEmpty { context.getString(R.string.common_not_available) }
        )
        binding.ivCategoryIcon.setImageResource(categoryIcon(expense.categoryCode))

        // The chevron expands the HTML-style detail drawer; the card still opens details.
        binding.detailDrawer.isVisible = false
        binding.ivExpand.rotation = 0f
        binding.ivExpand.setOnClickListener {
            val expanded = !binding.detailDrawer.isVisible
            binding.detailDrawer.isVisible = expanded
            binding.ivExpand.rotation = if (expanded) 180f else 0f
        }
        binding.tvDetailCategory.text = context.getString(
            R.string.category_label_value,
            expense.categoryName.orEmpty().ifEmpty { context.getString(R.string.common_not_available) }
        )
        binding.tvDetailAudit.text = if (expense.inconsistent) {
            context.getString(R.string.expense_inconsistent_short)
        } else {
            context.getString(R.string.sum_verified_receipt_attached)
        }
        binding.btnOpenDetails.setOnClickListener { onClick(expense) }
        binding.root.setOnClickListener { onClick(expense) }
    }

    private fun categoryIcon(code: String?) = when (code?.uppercase(Locale.getDefault())) {
        "FOOD", "DINING", "CAFE", "COFFEE", "RESTAURANT" -> R.drawable.ic_restaurant
        "GROCERY", "GROCERIES", "MARKET" -> R.drawable.ic_shopping_cart
        "TRANSPORT", "TRANSPORTATION", "TAXI", "FUEL" -> R.drawable.ic_directions_subway
        "SHOPPING", "RETAIL" -> R.drawable.ic_shopping_bag
        "SUBSCRIPTION", "SUBSCRIPTIONS", "BILLS" -> R.drawable.ic_sync_saved_locally
        else -> R.drawable.ic_receipt_long
    }

    private object Diff : DiffUtil.ItemCallback<Item>() {
        override fun areItemsTheSame(a: Item, b: Item) = when {
            a is Item.Section && b is Item.Section -> a.title == b.title
            a is Item.Expense && b is Item.Expense -> a.expense.id == b.expense.id
            else -> false
        }

        override fun areContentsTheSame(a: Item, b: Item) = a == b
    }
}
