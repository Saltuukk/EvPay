package com.example.evpay

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.evpay.databinding.ActivityRoomSetupBinding
import com.example.evpay.model.Room
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class RoomSetupActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRoomSetupBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRoomSetupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        // Yeni Ev Oluşturma
        binding.btnCreateRoom.setOnClickListener {
            val roomName = binding.etRoomName.text.toString().trim()
            if (roomName.isEmpty()) {
                Toast.makeText(this, "Lütfen bir ev adı girin.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            createRoom(roomName)
        }

        // Davet Kodu ile Mevcut Eve Katılma
        binding.btnJoinRoom.setOnClickListener {
            val code = binding.etInviteCode.text.toString().trim().uppercase()
            if (code.length != 6) {
                Toast.makeText(this, "Lütfen 6 haneli davet kodunu girin.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            joinRoomByCode(code)
        }

        // Çıkış yapma
        binding.tvLogout.setOnClickListener {
            auth.signOut()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }

    private fun createRoom(roomName: String) {
        val uid = auth.currentUser?.uid ?: return
        binding.btnCreateRoom.isEnabled = false

        val roomRef = db.collection("rooms").document()
        val inviteCode = generateInviteCode()

        val newRoom = Room(
            roomId = roomRef.id,
            roomName = roomName,
            inviteCode = inviteCode,
            members = listOf(uid)
        )

        roomRef.set(newRoom)
            .addOnSuccessListener {
                // Kullanıcının profilindeki roomId alanını güncelle
                db.collection("users").document(uid).update("roomId", roomRef.id)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Ev oluşturuldu! Kod: $inviteCode", Toast.LENGTH_LONG).show()
                        goToMainActivity()
                    }
            }
            .addOnFailureListener { e ->
                binding.btnCreateRoom.isEnabled = true
                Toast.makeText(this, "Hata: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun joinRoomByCode(code: String) {
        val uid = auth.currentUser?.uid ?: return
        binding.btnJoinRoom.isEnabled = false

        db.collection("rooms")
            .whereEqualTo("inviteCode", code)
            .get()
            .addOnSuccessListener { querySnapshot ->
                if (querySnapshot.isEmpty) {
                    binding.btnJoinRoom.isEnabled = true
                    Toast.makeText(this, "Bu koda ait bir ev bulunamadı!", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }

                val roomDoc = querySnapshot.documents[0]
                val roomId = roomDoc.id

                // Kullanıcıyı evin üyeler listesine ekle
                db.collection("rooms").document(roomId)
                    .update("members", FieldValue.arrayUnion(uid))
                    .addOnSuccessListener {
                        // Kullanıcının kendi profiline de roomId'yi kaydet
                        db.collection("users").document(uid).update("roomId", roomId)
                            .addOnSuccessListener {
                                Toast.makeText(this, "Eve başarıyla katıldın!", Toast.LENGTH_SHORT).show()
                                goToMainActivity()
                            }
                    }
            }
            .addOnFailureListener { e ->
                binding.btnJoinRoom.isEnabled = true
                Toast.makeText(this, "Bağlantı hatası: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // Karışıklığı önlemek için O, 0, I, 1 hariç
        return (1..6).map { chars.random() }.joinToString("")
    }

    private fun goToMainActivity() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}