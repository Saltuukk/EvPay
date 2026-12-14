package com.example.evpay

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.evpay.databinding.ActivityAddExpenseBinding
import com.example.evpay.model.Expense
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class AddExpenseActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddExpenseBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddExpenseBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        binding.btnSaveExpense.setOnClickListener {
            val title = binding.etTitle.text.toString().trim()
            val amountStr = binding.etAmount.text.toString().trim()

            if (title.isEmpty() || amountStr.isEmpty()) {
                Toast.makeText(this, "Lütfen başlık ve tutar girin.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val amount = amountStr.toDoubleOrNull()
            if (amount == null || amount <= 0) {
                Toast.makeText(this, "Geçerli bir tutar girin.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val category = when (binding.rgCategory.checkedRadioButtonId) {
                R.id.rbMarket -> "Market"
                R.id.rbBill -> "Fatura"
                R.id.rbRent -> "Kira"
                else -> "Diğer"
            }

            val splitType = if (binding.rbEqual.isChecked) "EQUAL" else "FULL"

            saveExpenseToFirestore(title, amount, category, splitType)
        }
    }

    private fun saveExpenseToFirestore(title: String, amount: Double, category: String, splitType: String) {
        val uid = auth.currentUser?.uid ?: return
        binding.btnSaveExpense.isEnabled = false

        // Önce kullanıcının adını ve bağlı olduğu roomId'yi çekelim
        db.collection("users").document(uid).get()
            .addOnSuccessListener { userDoc ->
                val userName = userDoc.getString("name") ?: "Bilinmeyen"
                val roomId = userDoc.getString("roomId") ?: ""

                if (roomId.isEmpty()) {
                    Toast.makeText(this, "Bir eve bağlı değilsiniz!", Toast.LENGTH_SHORT).show()
                    binding.btnSaveExpense.isEnabled = true
                    return@addOnSuccessListener
                }

                val expenseRef = db.collection("rooms").document(roomId)
                    .collection("expenses").document()

                val expense = Expense(
                    id = expenseRef.id,
                    title = title,
                    amount = amount,
                    category = category,
                    paidByUid = uid,
                    paidByName = userName,
                    splitType = splitType,
                    timestamp = System.currentTimeMillis()
                )

                expenseRef.set(expense)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Harcama eklendi!", Toast.LENGTH_SHORT).show()
                        finish() // Ana ekrana geri dön
                    }
                    .addOnFailureListener { e ->
                        binding.btnSaveExpense.isEnabled = true
                        Toast.makeText(this, "Kayıt hatası: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
            }
            .addOnFailureListener {
                binding.btnSaveExpense.isEnabled = true
                Toast.makeText(this, "Kullanıcı bilgisi alınamadı.", Toast.LENGTH_SHORT).show()
            }
    }
}