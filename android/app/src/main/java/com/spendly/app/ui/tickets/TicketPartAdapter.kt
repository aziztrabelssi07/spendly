package com.spendly.app.ui.tickets

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.spendly.app.R
import com.spendly.app.databinding.ItemTicketPartBinding

/** One row of the parts screen. [position] is 0-based; [count] lets the first/last arrows switch off. */
data class PartRow(val id: Long, val order: Int, val position: Int, val count: Int, val thumb: Bitmap?)

class TicketPartAdapter(
    private val onUp: (Long) -> Unit,
    private val onDown: (Long) -> Unit,
    private val onDelete: (Long) -> Unit
) : ListAdapter<PartRow, TicketPartAdapter.Holder>(Diff) {

    class Holder(val binding: ItemTicketPartBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemTicketPartBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val row = getItem(position)
        val b = holder.binding
        b.tvPartTitle.text = b.root.context.getString(R.string.parts_part_n, row.position + 1)
        b.ivThumb.setImageBitmap(row.thumb)

        // Arrows that cannot do anything are dimmed instead of hidden: the row keeps its shape
        val canUp = row.position > 0
        val canDown = row.position < row.count - 1
        b.btnUp.isEnabled = canUp
        b.btnUp.alpha = if (canUp) 1f else 0.3f
        b.btnDown.isEnabled = canDown
        b.btnDown.alpha = if (canDown) 1f else 0.3f

        b.btnUp.setOnClickListener { onUp(row.id) }
        b.btnDown.setOnClickListener { onDown(row.id) }
        b.btnDelete.setOnClickListener { onDelete(row.id) }
    }

    private object Diff : DiffUtil.ItemCallback<PartRow>() {
        override fun areItemsTheSame(a: PartRow, b: PartRow) = a.id == b.id
        override fun areContentsTheSame(a: PartRow, b: PartRow) = a == b
    }
}
