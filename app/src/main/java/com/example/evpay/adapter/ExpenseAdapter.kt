package com.example.evpay.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.evpay.databinding.ItemExpenseBinding
import com.example.evpay.model.Expense
import java.util.Locale

class ExpenseAdapter(
    private var expenseList: List<Expense>,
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
        val expense = expenseList[position]
        holder.binding.tvExpenseTitle.text = expense.title
        holder.binding.tvExpenseAmount.text = String.format(Locale.getDefault(), "%.2f ₺", expense.amount)

        val splitText = if (expense.splitType == "EQUAL") "%50 Ortak" else "%100 Karşı Taraf"
        holder.binding.tvExpenseDetails.text = "${expense.category} • Ödeyen: ${expense.paidByName} ($splitText)"

        holder.itemView.setOnLongClickListener {
            onLongClick(expense)
            true
        }
    }

    override fun getItemCount(): Int = expenseList.size

    fun updateList(newList: List<Expense>) {
        expenseList = newList
        notifyDataSetChanged()
    }
}