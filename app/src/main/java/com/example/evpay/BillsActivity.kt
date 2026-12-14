package com.example.evpay

import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.evpay.adapter.BillAdapter
import com.example.evpay.databinding.ActivityBillsBinding
import com.example.evpay.model.Bill
import com.example.evpay.model.Expense
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class BillsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBillsBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var adapter: BillAdapter

    private var roomId: String = ""
    private var currentUserName: String = "Üye"
    private var listener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBillsBinding.inflate(layoutInflater)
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
        listenBills()

        binding.btnAddBill.setOnClickListener { showAddBillDialog() }
        binding.btnResetMonth.setOnClickListener { resetAllBillsForNewMonth() }
    }

    private fun setupRecyclerView() {
        adapter = BillAdapter(
            bills = emptyList(),
            onPayClick = { bill -> payBill(bill) },
            onLongClick = { bill -> deleteBill(bill) }
        )
        binding.rvBills.layoutManager = LinearLayoutManager(this)
        binding.rvBills.adapter = adapter
    }

    private fun loadUserName() {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid).get().addOnSuccessListener { doc ->
            currentUserName = doc.getString("name") ?: "Üye"
        }
    }

    private fun listenBills() {
        listener = db.collection("rooms").document(roomId).collection("bills")
            .addSnapshotListener { snapshots, _ ->
                if (snapshots != null) {
                    val list = snapshots.toObjects(Bill::class.java).sortedBy { it.isPaid }
                    adapter.updateList(list)
                }
            }
    }

    private fun showAddBillDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 16)
        }
        val etTitle = EditText(this).apply { hint = "Fatura Adı (Örn: Elektrik, İnternet)" }
        val etAmount = EditText(this).apply {
            hint = "Tahmini / Sabit Tutar (TL)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val etDue = EditText(this).apply { hint = "Son Ödeme Günü (Örn: Her ayın 15'i)" }

        layout.addView(etTitle)
        layout.addView(etAmount)
        layout.addView(etDue)

        AlertDialog.Builder(this)
            .setTitle("Yeni Düzenli Fatura")
            .setView(layout)
            .setPositiveButton("Kaydet") { _, _ ->
                val title = etTitle.text.toString().trim()
                val amount = etAmount.text.toString().toDoubleOrNull() ?: 0.0
                val due = etDue.text.toString().trim().ifEmpty { "Belirtilmedi" }

                if (title.isEmpty() || amount <= 0) {
                    Toast.makeText(this, "Geçerli bir ad ve tutar girin.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val ref = db.collection("rooms").document(roomId).collection("bills").document()
                val bill = Bill(id = ref.id, title = title, amount = amount, dueDay = due, isPaid = false)
                ref.set(bill)
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun payBill(bill: Bill) {
        val uid = auth.currentUser?.uid ?: return

        AlertDialog.Builder(this)
            .setTitle("Faturayı Öde")
            .setMessage("'${bill.title}' (${bill.amount} ₺) ödendi olarak işaretlenip ortak harcamalara eklensin mi?")
            .setPositiveButton("Evet, Ödedim") { _, _ ->
                val batch = db.batch()

                val billRef = db.collection("rooms").document(roomId).collection("bills").document(bill.id)
                batch.update(billRef, mapOf("isPaid" to true, "paidByName" to currentUserName))

                val expenseRef = db.collection("rooms").document(roomId).collection("expenses").document()
                val expense = Expense(
                    id = expenseRef.id,
                    title = "${bill.title} (Fatura)",
                    amount = bill.amount,
                    category = "Fatura",
                    paidByUid = uid,
                    paidByName = currentUserName,
                    splitType = "EQUAL",
                    timestamp = System.currentTimeMillis()
                )
                batch.set(expenseRef, expense)

                batch.commit().addOnSuccessListener {
                    Toast.makeText(this, "Fatura ödendi ve ortak bakiyeye eklendi!", Toast.LENGTH_SHORT).show()
                }
                batch.commit()
                    .addOnSuccessListener {
                        Toast.makeText(this, "Fatura ödendi ve ortak bakiyeye eklendi!", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Hata: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun resetAllBillsForNewMonth() {
        db.collection("rooms").document(roomId).collection("bills").get()
            .addOnSuccessListener { snapshot ->
                val batch = db.batch()
                for (doc in snapshot.documents) {
                    batch.update(doc.reference, mapOf("isPaid" to false, "paidByName" to ""))
                }
                batch.commit().addOnSuccessListener {
                    Toast.makeText(this, "Tüm faturalar yeni ay için sıfırlandı.", Toast.LENGTH_SHORT).show()
                }
            }
    }

    private fun deleteBill(bill: Bill) {
        AlertDialog.Builder(this)
            .setTitle("Faturayı Sil")
            .setMessage("'${bill.title}' faturasını listeden kaldırmak istiyor musun?")
            .setPositiveButton("Sil") { _, _ ->
                db.collection("rooms").document(roomId).collection("bills").document(bill.id).delete()
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        listener?.remove()
    }
}