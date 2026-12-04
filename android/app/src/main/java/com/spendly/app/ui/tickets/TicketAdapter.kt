package com.spendly.app.ui.tickets

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.spendly.app.R
import com.spendly.app.data.model.TicketResponse
import com.spendly.app.databinding.ItemTicketBinding

class TicketAdapter(private val onClick: (TicketResponse) -> Unit) :
    ListAdapter<TicketResponse, TicketAdapter.Holder>(Diff) {

    class Holder(val binding: ItemTicketBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemTicketBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val ticket = getItem(position)
        val context = holder.binding.root.context
        // A long ticket shows how many parts it has (S-03)
        val parts = ticket.parts.size
        holder.binding.tvDate.text = if (parts > 1) {
            "${ticket.scanDateText()} · " + context.resources.getQuantityString(R.plurals.ticket_parts_count, parts, parts)
        } else {
            ticket.scanDateText()
        }
        holder.binding.tvStatus.bindStatus(ticket)
        holder.binding.root.setOnClickListener { onClick(ticket) }
    }

    private object Diff : DiffUtil.ItemCallback<TicketResponse>() {
        override fun areItemsTheSame(a: TicketResponse, b: TicketResponse) = a.id == b.id
        override fun areContentsTheSame(a: TicketResponse, b: TicketResponse) = a == b
    }
}