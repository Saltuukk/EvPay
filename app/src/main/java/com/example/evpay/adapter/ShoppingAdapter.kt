package com.example.evpay.adapter

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.evpay.databinding.ItemShoppingBinding
import com.example.evpay.model.ShoppingItem

class ShoppingAdapter(
    private var items: List<ShoppingItem>,
    private val onCheckChanged: (ShoppingItem, Boolean) -> Unit,
    private val onDeleteClick: (ShoppingItem) -> Unit
) : RecyclerView.Adapter<ShoppingAdapter.ShoppingViewHolder>() {

    inner class ShoppingViewHolder(val binding: ItemShoppingBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ShoppingViewHolder {
        val binding = ItemShoppingBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ShoppingViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ShoppingViewHolder, position: Int) {
        val item = items[position]

        // Önceki listener'ı sıfırla ki scroll yaparken yanlış tetiklenmesin
        holder.binding.cbBought.setOnCheckedChangeListener(null)

        holder.binding.tvItemTitle.text = item.title
        holder.binding.tvAddedBy.text = "Ekleyen: ${item.addedByName}"
        holder.binding.cbBought.isChecked = item.isBought

        // Alındıysa üzerini çiz
        if (item.isBought) {
            holder.binding.tvItemTitle.paintFlags =
                holder.binding.tvItemTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            holder.binding.tvItemTitle.alpha = 0.5f
        } else {
            holder.binding.tvItemTitle.paintFlags =
                holder.binding.tvItemTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            holder.binding.tvItemTitle.alpha = 1.0f
        }

        holder.binding.cbBought.setOnCheckedChangeListener { _, isChecked ->
            onCheckChanged(item, isChecked)
        }

        holder.binding.btnDeleteItem.setOnClickListener {
            onDeleteClick(item)
        }
    }

    override fun getItemCount(): Int = items.size

    fun updateList(newList: List<ShoppingItem>) {
        items = newList
        notifyDataSetChanged()
    }
}