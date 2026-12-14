package com.example.evpay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.evpay.adapter.ExpenseAdapter
import com.example.evpay.databinding.ActivityMainBinding
import com.example.evpay.model.Expense
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var expenseAdapter: ExpenseAdapter

    private var currentRoomId: String = ""
    private var currentInviteCode: String = ""
    private var expensesListener: ListenerRegistration? = null
    private val memberNames = mutableMapOf<String, String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val currentUser = auth.currentUser
        if (currentUser == null) {
            goToLogin()
            return
        }

        setupRecyclerView()
        setupButtons()
        loadUserAndRoomData(currentUser.uid)
    }

    private fun setupRecyclerView() {
        expenseAdapter = ExpenseAdapter(emptyList()) { expenseToDelete ->
            confirmDeleteExpense(expenseToDelete)
        }
        binding.rvExpenses.layoutManager = LinearLayoutManager(this)
        binding.rvExpenses.adapter = expenseAdapter
    }

    private fun setupButtons() {
        binding.fabAddExpense.setOnClickListener {
            startActivity(Intent(this, AddExpenseActivity::class.java))
        }

        binding.btnShoppingList.setOnClickListener {
            val intent = Intent(this, ShoppingListActivity::class.java)
            intent.putExtra("ROOM_ID", currentRoomId)
            startActivity(intent)
        }

        binding.btnBills.setOnClickListener {
            val intent = Intent(this, BillsActivity::class.java)
            intent.putExtra("ROOM_ID", currentRoomId)
            startActivity(intent)
        }

        binding.btnAnalytics.setOnClickListener {
            val intent = Intent(this, AnalyticsActivity::class.java)
            intent.putExtra("ROOM_ID", currentRoomId)
            startActivity(intent)
        }

        binding.tvInviteCode.setOnClickListener {
            if (currentInviteCode.isNotEmpty()) {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = ClipData.newPlainText("Davet Kodu", currentInviteCode)
                clipboard.setPrimaryClip(clip)
                Toast.makeText(this, "Davet kodu kopyalandı: $currentInviteCode", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnSettleUp.setOnClickListener {
            confirmSettleUp()
        }

        binding.btnLogout.setOnClickListener {
            auth.signOut()
            goToLogin()
        }
    }

    private fun loadUserAndRoomData(uid: String) {
        db.collection("users").document(uid).get()
            .addOnSuccessListener { userDoc ->
                val roomId = userDoc.getString("roomId") ?: ""
                if (roomId.isEmpty()) {
                    startActivity(Intent(this, RoomSetupActivity::class.java))
                    finish()
                    return@addOnSuccessListener
                }
                currentRoomId = roomId
                listenRoomDetails(roomId)
            }
    }

    private fun listenRoomDetails(roomId: String) {
        db.collection("rooms").document(roomId)
            .addSnapshotListener { roomDoc, _ ->
                if (roomDoc != null && roomDoc.exists()) {
                    val roomName = roomDoc.getString("roomName") ?: "Evim"
                    currentInviteCode = roomDoc.getString("inviteCode") ?: ""
                    val rawMembers = roomDoc.get("members") as? List<String> ?: emptyList()
                    val members = rawMembers.distinct()

                    binding.tvRoomName.text = roomName
                    binding.tvInviteCode.text = "Davet Kodu: $currentInviteCode (Kopyalamak için dokun)"

                    fetchMemberNamesAndListenExpenses(roomId, members)
                }
            }
    }

    private fun fetchMemberNamesAndListenExpenses(roomId: String, members: List<String>) {
        if (members.isEmpty()) return

        var completedCount = 0
        for (memberUid in members) {
            db.collection("users").document(memberUid).get()
                .addOnCompleteListener { task ->
                    if (task.isSuccessful && task.result != null) {
                        memberNames[memberUid] = task.result.getString("name") ?: "Üye"
                    } else {
                        memberNames[memberUid] = "Üye"
                    }
                    completedCount++
                    if (completedCount == members.size) {
                        listenExpenses(roomId, members)
                    }
                }
        }
    }

    private fun listenExpenses(roomId: String, members: List<String>) {
        expensesListener?.remove()
        expensesListener = db.collection("rooms").document(roomId)
            .collection("expenses")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshots, _ ->
                if (snapshots != null) {
                    val list = snapshots.toObjects(Expense::class.java)
                    for (e in list) {
                        if (e.paidByUid.isNotEmpty() && e.paidByName.isNotEmpty()) {
                            memberNames[e.paidByUid] = e.paidByName
                        }
                    }
                    expenseAdapter.updateList(list)
                    calculateBalance(list, members)
                }
            }
    }

    private fun calculateBalance(expenses: List<Expense>, members: List<String>) {
        var totalSpent = 0.0
        for (e in expenses) totalSpent += e.amount

        binding.tvTotalSpent.text = String.format(Locale.getDefault(), "Toplam Ev Harcaması: %.2f ₺", totalSpent)

        if (members.size < 2) {
            binding.tvBalanceStatus.text = "Ev arkadaşının davet koduyla katılması bekleniyor..."
            return
        }

        // Harcama yapan tüm benzersiz kişileri veya son 2 aktif üyeyi baz al
        val activeUids = (members + expenses.map { it.paidByUid }.filter { it.isNotEmpty() }).distinct()
        val user1 = activeUids.first()
        val user2 = activeUids.last { it != user1 }

        var user1Net = 0.0 // Pozitifse user2, user1'e borçludur

        for (expense in expenses) {
            val owedShare = if (expense.splitType == "EQUAL") expense.amount / 2.0 else expense.amount
            if (expense.paidByUid == user1) {
                user1Net += owedShare
            } else if (expense.paidByUid == user2) {
                user1Net -= owedShare
            }
        }

        val name1 = memberNames[user1] ?: "Kişi 1"
        val name2 = memberNames[user2] ?: "Kişi 2"

        binding.tvBalanceStatus.text = when {
            user1Net > 0.5 -> String.format(Locale.getDefault(), "%s, %s'e %.2f ₺ borçlu", name2, name1, user1Net)
            user1Net < -0.5 -> String.format(Locale.getDefault(), "%s, %s'e %.2f ₺ borçlu", name1, name2, -user1Net)
            else -> "Hesaplar eşit! Kimsenin borcu yok."
        }
    }

    private fun confirmDeleteExpense(expense: Expense) {
        AlertDialog.Builder(this)
            .setTitle("Harcamayı Sil")
            .setMessage("'${expense.title}' (${expense.amount} ₺) harcamasını silmek istiyor musun?")
            .setPositiveButton("Sil") { _, _ ->
                db.collection("rooms").document(currentRoomId)
                    .collection("expenses").document(expense.id).delete()
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun confirmSettleUp() {
        if (currentRoomId.isEmpty()) return
        AlertDialog.Builder(this)
            .setTitle("Hesaplaş ve Sıfırla")
            .setMessage("Tüm mevcut harcamalar silinip bakiye 0.00 ₺ olarak sıfırlanacak. Onaylıyor musun?")
            .setPositiveButton("Evet, Sıfırla") { _, _ ->
                db.collection("rooms").document(currentRoomId).collection("expenses").get()
                    .addOnSuccessListener { snapshot ->
                        val batch = db.batch()
                        for (doc in snapshot.documents) {
                            batch.delete(doc.reference)
                        }
                        batch.commit().addOnSuccessListener {
                            Toast.makeText(this, "Hesaplar sıfırlandı!", Toast.LENGTH_SHORT).show()
                        }
                    }
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun goToLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        expensesListener?.remove()
    }
}