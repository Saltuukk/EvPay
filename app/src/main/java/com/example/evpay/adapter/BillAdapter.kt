package com.example.evpay.adapter

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.evpay.databinding.ItemBillBinding
import com.example.evpay.model.Bill
import java.util.Locale

class BillAdapter(
    private var bills: List<Bill>,
    private val onPayClick: (Bill) -> Unit,
    private val onLongClick: (Bill) -> Unit
) : RecyclerView.Adapter<BillAdapter.BillViewHolder>() {

    inner class BillViewHolder(val binding: ItemBillBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BillViewHolder {
        val binding = ItemBillBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return BillViewHolder(binding)
    }

    override fun onBindViewHolder(holder: BillViewHolder, position: Int) {
        val bill = bills[position]
        holder.binding.tvBillTitle.text = bill.title
        holder.binding.tvBillDue.text = String.format(
            Locale.getDefault(), "Son Ödeme: %s • %.2f ₺", bill.dueDay, bill.amount
        )

        if (bill.isPaid) {
            holder.binding.tvBillStatus.text = "✓ Ödendi (${bill.paidByName})"
            holder.binding.tvBillStatus.setTextColor(Color.parseColor("#059669"))
            holder.binding.btnPayBill.visibility = View.GONE
        } else {
            holder.binding.tvBillStatus.text = "⏳ Ödeme Bekliyor"
            holder.binding.tvBillStatus.setTextColor(Color.parseColor("#DC2626"))
            holder.binding.btnPayBill.visibility = View.VISIBLE
        }

        holder.binding.btnPayBill.setOnClickListener {
            onPayClick(bill)
        }

        holder.itemView.setOnLongClickListener {
            onLongClick(bill)
            true
        }
    }

    override fun getItemCount(): Int = bills.size

    fun updateList(newList: List<Bill>) {
        bills = newList
        notifyDataSetChanged()
    }
}