package com.example.evpay.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.evpay.databinding.ItemExpenseBinding
import com.example.evpay.model.Expense
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ExpenseAdapter(
    private var expenses: List<Expense>,
    private val onLongClick: (Expense) -> Unit
) : RecyclerView.Adapter<ExpenseAdapter.ExpenseViewHolder>() {

    inner class ExpenseViewHolder(val binding: ItemExpenseBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ExpenseViewHolder {
        val binding = ItemExpenseBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ExpenseViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ExpenseViewHolder, position: Int) {
        val expense = expenses[position]
        val dateFormat = SimpleDateFormat("dd MMM HH:mm", Locale("tr"))
        val formattedDate = dateFormat.format(Date(expense.timestamp))

        holder.binding.tvExpenseTitle.text = expense.title
        holder.binding.tvExpenseAmount.text = String.format(Locale.getDefault(), "%.2f ₺", expense.amount)

        val splitText = if (expense.splitType == "EQUAL") "%50 Ortak" else "%100 Tam"
        holder.binding.tvExpenseDetails.text =
            "${expense.category} • Ödeyen: ${expense.paidByName} ($splitText) • $formattedDate"

        holder.itemView.setOnLongClickListener {
            onLongClick(expense)
            true
        }
    }

    override fun getItemCount(): Int = expenses.size

    fun updateList(newList: List<Expense>) {
        expenses = newList
        notifyDataSetChanged()
    }
}