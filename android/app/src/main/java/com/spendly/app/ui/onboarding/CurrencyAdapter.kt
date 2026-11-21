package com.spendly.app.ui.onboarding

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.spendly.app.R
import com.spendly.app.data.model.CurrencyResponse
import com.spendly.app.databinding.ItemCurrencyBinding

/** The currency cards of the setup screen: one tap selects, the selected card is highlighted. */
class CurrencyAdapter(private val onClick: (CurrencyResponse) -> Unit) :
    RecyclerView.Adapter<CurrencyAdapter.Holder>() {

    class Holder(val binding: ItemCurrencyBinding) : RecyclerView.ViewHolder(binding.root)

    private var items: List<CurrencyResponse> = emptyList()
    private var selectedCode: String? = null

    fun submit(newItems: List<CurrencyResponse>, selected: String?) {
        items = newItems
        selectedCode = selected
        notifyDataSetChanged()      // the list is short (a few currencies): no need for a diff
    }

    override fun getItemCount() = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemCurrencyBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val currency = items[position]
        val b = holder.binding
        val context = b.root.context
        val selected = currency.code == selectedCode

        b.tvSymbol.text = currency.symbol
        b.tvCode.text = currency.code
        b.tvName.text = currency.name
        b.ivCheck.isVisible = selected

        b.card.setCardBackgroundColor(
            ContextCompat.getColor(context, if (selected) R.color.surface_container else R.color.surface)
        )
        b.card.strokeWidth = if (selected) (2 * context.resources.displayMetrics.density).toInt() else 0
        b.tvSymbol.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(context, if (selected) R.color.primary else R.color.surface_container)
        )
        b.tvSymbol.setTextColor(
            ContextCompat.getColor(context, if (selected) R.color.white else R.color.text_primary)
        )
        b.tvCode.setTextColor(
            ContextCompat.getColor(context, if (selected) R.color.primary else R.color.text_primary)
        )
        b.card.setOnClickListener { onClick(currency) }
    }
}
