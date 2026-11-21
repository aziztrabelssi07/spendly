package com.spendly.app.ui.language

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.ImageViewCompat
import androidx.recyclerview.widget.RecyclerView
import com.spendly.app.R
import com.spendly.app.data.model.LanguageResponse
import com.spendly.app.databinding.ItemLanguageBinding

/** The language rows of the setup screen. Each language is shown in its own writing. */
class LanguageAdapter(private val onClick: (LanguageResponse) -> Unit) :
    RecyclerView.Adapter<LanguageAdapter.Holder>() {

    class Holder(val binding: ItemLanguageBinding) : RecyclerView.ViewHolder(binding.root)

    private var items: List<LanguageResponse> = emptyList()
    private var selectedCode: String? = null

    fun submit(newItems: List<LanguageResponse>, selected: String?) {
        items = newItems
        selectedCode = selected
        notifyDataSetChanged()
    }

    override fun getItemCount() = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemLanguageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val language = items[position]
        val b = holder.binding
        val context = b.root.context
        val selected = language.code == selectedCode

        b.tvBadge.text = language.code.uppercase()
        b.tvNative.text = language.nativeName
        b.tvName.text = language.name
        b.tvRtl.isVisible = language.rtl

        b.card.setCardBackgroundColor(
            ContextCompat.getColor(context, if (selected) R.color.surface_container_low else R.color.surface)
        )
        b.card.strokeWidth = if (selected) (2 * context.resources.displayMetrics.density).toInt() else 0
        b.tvBadge.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(context, if (selected) R.color.primary else R.color.surface_container)
        )
        b.tvBadge.setTextColor(
            ContextCompat.getColor(context, if (selected) R.color.white else R.color.text_primary)
        )
        b.ivCheck.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(context, if (selected) R.color.primary else R.color.surface_container)
        )
        ImageViewCompat.setImageTintList(
            b.ivCheck,
            ColorStateList.valueOf(
                if (selected) ContextCompat.getColor(context, R.color.white)
                else ContextCompat.getColor(context, android.R.color.transparent)
            )
        )
        b.card.setOnClickListener { onClick(language) }
    }
}
