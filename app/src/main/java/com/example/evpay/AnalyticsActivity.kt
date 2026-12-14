package com.example.evpay

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.evpay.databinding.ActivityAnalyticsBinding
import com.example.evpay.model.Expense
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Locale
import kotlin.math.roundToInt

class AnalyticsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAnalyticsBinding
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAnalyticsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        db = FirebaseFirestore.getInstance()
        val roomId = intent.getStringExtra("ROOM_ID") ?: ""
        if (roomId.isEmpty()) {
            finish()
            return
        }

        loadAnalytics(roomId)
    }

    private fun loadAnalytics(roomId: String) {
        db.collection("rooms").document(roomId).collection("expenses").get()
            .addOnSuccessListener { snapshot ->
                val expenses = snapshot.toObjects(Expense::class.java)
                calculateAndDisplay(expenses)
            }
    }

    private fun calculateAndDisplay(expenses: List<Expense>) {
        val total = expenses.sumOf { it.amount }
        binding.tvAnalyticsTotal.text = String.format(Locale.getDefault(), "Toplam İncelenen Harcama: %.2f ₺", total)

        if (total <= 0.0) {
            binding.tvMemberBreakdown.text = "Henüz analiz edilecek bir harcama bulunmuyor."
            return
        }

        val marketSum = expenses.filter { it.category == "Market" }.sumOf { it.amount }
        val billSum = expenses.filter { it.category == "Fatura" }.sumOf { it.amount }
        val rentSum = expenses.filter { it.category == "Kira" }.sumOf { it.amount }
        val otherSum = expenses.filter { it.category == "Diğer" }.sumOf { it.amount }

        val marketPct = ((marketSum / total) * 100).roundToInt()
        val billPct = ((billSum / total) * 100).roundToInt()
        val rentPct = ((rentSum / total) * 100).roundToInt()
        val otherPct = ((otherSum / total) * 100).roundToInt()

        binding.tvMarketStat.text = String.format(Locale.getDefault(), "Market: %.2f ₺ (%%%d)", marketSum, marketPct)
        binding.pbMarket.progress = marketPct

        binding.tvBillStat.text = String.format(Locale.getDefault(), "Fatura: %.2f ₺ (%%%d)", billSum, billPct)
        binding.pbBill.progress = billPct

        binding.tvRentStat.text = String.format(Locale.getDefault(), "Kira: %.2f ₺ (%%%d)", rentSum, rentPct)
        binding.pbRent.progress = rentPct

        binding.tvOtherStat.text = String.format(Locale.getDefault(), "Diğer: %.2f ₺ (%%%d)", otherSum, otherPct)
        binding.pbOther.progress = otherPct

        // Kişi bazlı toplam ödemeler
        val byPerson = expenses.groupBy { it.paidByName }
        val sb = StringBuilder()
        for ((name, list) in byPerson) {
            val personSum = list.sumOf { it.amount }
            val personPct = ((personSum / total) * 100).roundToInt()
            sb.append(String.format(Locale.getDefault(), "• %s: %.2f ₺ ödedi (Toplamın %%%d'i)\n", name, personSum, personPct))
        }
        binding.tvMemberBreakdown.text = sb.toString().trim()
    }
}