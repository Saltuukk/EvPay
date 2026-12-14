package com.example.evpay

import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.evpay.adapter.ShoppingAdapter
import com.example.evpay.databinding.ActivityShoppingListBinding
import com.example.evpay.model.Expense
import com.example.evpay.model.ShoppingItem
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class ShoppingListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityShoppingListBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var adapter: ShoppingAdapter

    private var roomId: String = ""
    private var currentUserName: String = "Üye"
    private var currentItems: List<ShoppingItem> = emptyList()
    private var listener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityShoppingListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()
        roomId = intent.getStringExtra("ROOM_ID") ?: ""

        if (roomId.isEmpty()) {
            finish()
            return
        }

        setupRecyclerView()
        loadUserName()
        listenShoppingItems()

        binding.btnAddItem.setOnClickListener {
            val title = binding.etNewItem.text.toString().trim()
            if (title.isEmpty()) return@setOnClickListener
            addShoppingItem(title)
        }

        binding.btnConvertToExpense.setOnClickListener {
            convertBoughtItemsToExpense()
        }
    }

    private fun setupRecyclerView() {
        adapter = ShoppingAdapter(
            items = emptyList(),
            onCheckChanged = { item, isChecked ->
                db.collection("rooms").document(roomId)
                    .collection("shopping_list").document(item.id)
                    .update("isBought", isChecked)
            },
            onDeleteClick = { item ->
                db.collection("rooms").document(roomId)
                    .collection("shopping_list").document(item.id)
                    .delete()
            }
        )
        binding.rvShoppingList.layoutManager = LinearLayoutManager(this)
        binding.rvShoppingList.adapter = adapter
    }

    private fun loadUserName() {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid).get().addOnSuccessListener { doc ->
            currentUserName = doc.getString("name") ?: "Üye"
        }
    }

    private fun listenShoppingItems() {
        listener = db.collection("rooms").document(roomId)
            .collection("shopping_list")
            .addSnapshotListener { snapshots, _ ->
                if (snapshots != null) {
                    val list = snapshots.toObjects(ShoppingItem::class.java)
                        .sortedBy { it.isBought } // Alınmayanlar üstte, alınanlar altta
                    currentItems = list
                    adapter.updateList(list)
                }
            }
    }

    private fun addShoppingItem(title: String) {
        val docRef = db.collection("rooms").document(roomId)
            .collection("shopping_list").document()

        val item = ShoppingItem(
            id = docRef.id,
            title = title,
            addedByName = currentUserName,
            isBought = false
        )

        docRef.set(item).addOnSuccessListener {
            binding.etNewItem.text?.clear()
        }
    }

    private fun convertBoughtItemsToExpense() {
        val boughtItems = currentItems.filter { it.isBought }
        if (boughtItems.isEmpty()) {
            Toast.makeText(this, "Önce listeden alınan ürünleri işaretleyin!", Toast.LENGTH_SHORT).show()
            return
        }

        val input = EditText(this).apply {
            hint = "Toplam Fiş Tutarı (Örn: 320.50)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setPadding(48, 32, 48, 32)
        }

        val summaryNames = boughtItems.joinToString(", ") { it.title }

        AlertDialog.Builder(this)
            .setTitle("Harcamaya Dönüştür (${boughtItems.size} Ürün)")
            .setMessage("Alınanlar: $summaryNames\n\nBu alışverişin toplam tutarını girin (Eşit %50 bölüşüm olarak eklenecek):")
            .setView(input)
            .setPositiveButton("Kaydet ve Listeyi Temizle") { _, _ ->
                val amount = input.text.toString().toDoubleOrNull()
                if (amount == null || amount <= 0) {
                    Toast.makeText(this, "Geçerli bir tutar girin.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val uid = auth.currentUser?.uid ?: return@setPositiveButton
                val expenseRef = db.collection("rooms").document(roomId)
                    .collection("expenses").document()

                val newExpense = Expense(
                    id = expenseRef.id,
                    title = "Market ($summaryNames)",
                    amount = amount,
                    category = "Market",
                    paidByUid = uid,
                    paidByName = currentUserName,
                    splitType = "EQUAL",
                    timestamp = System.currentTimeMillis()
                )

                val batch = db.batch()
                batch.set(expenseRef, newExpense)
                for (item in boughtItems) {
                    val itemRef = db.collection("rooms").document(roomId)
                        .collection("shopping_list").document(item.id)
                    batch.delete(itemRef)
                }

                batch.commit().addOnSuccessListener {
                    Toast.makeText(this, "Harcamalara eklendi ve liste temizlendi!", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        listener?.remove()
    }
}