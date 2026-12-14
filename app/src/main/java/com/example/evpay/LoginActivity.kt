package com.example.evpay

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.evpay.databinding.ActivityLoginBinding
import com.example.evpay.model.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private var isRegisterMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        // Kullanıcı daha önce giriş yaptıysa doğrudan yönlendir
        if (auth.currentUser != null) {
            checkUserRoomAndRedirect(auth.currentUser!!.uid)
        }

        // Giriş / Kayıt modu geçişi
        binding.tvToggleMode.setOnClickListener {
            isRegisterMode = !isRegisterMode
            if (isRegisterMode) {
                binding.tilName.visibility = View.VISIBLE
                binding.btnAction.text = "Kayıt Ol"
                binding.tvToggleMode.text = "Zaten hesabın var mı? Giriş Yap"
            } else {
                binding.tilName.visibility = View.GONE
                binding.btnAction.text = "Giriş Yap"
                binding.tvToggleMode.text = "Hesabın yok mu? Kayıt Ol"
            }
        }

        // Ana aksiyon butonu
        binding.btnAction.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()
            val name = binding.etName.text.toString().trim()

            if (email.isEmpty() || password.length < 6) {
                Toast.makeText(this, "Geçerli bir e-posta ve en az 6 haneli şifre girin.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (isRegisterMode) {
                if (name.isEmpty()) {
                    Toast.makeText(this, "Lütfen adınızı girin.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                registerUser(name, email, password)
            } else {
                loginUser(email, password)
            }
        }
    }

    private fun registerUser(name: String, email: String, password: String) {
        binding.btnAction.isEnabled = false
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val uid = result.user!!.uid
                val newUser = User(uid = uid, name = name, email = email, roomId = "")

                // Kullanıcı profilini Firestore'a kaydet
                db.collection("users").document(uid).set(newUser)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Kayıt başarılı!", Toast.LENGTH_SHORT).show()
                        checkUserRoomAndRedirect(uid)
                    }
                    .addOnFailureListener { e ->
                        binding.btnAction.isEnabled = true
                        Toast.makeText(this, "Veritabanı hatası: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .addOnFailureListener { e ->
                binding.btnAction.isEnabled = true
                Toast.makeText(this, "Kayıt hatası: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun loginUser(email: String, password: String) {
        binding.btnAction.isEnabled = false
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                checkUserRoomAndRedirect(result.user!!.uid)
            }
            .addOnFailureListener { e ->
                binding.btnAction.isEnabled = true
                Toast.makeText(this, "Giriş başarısız: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun checkUserRoomAndRedirect(uid: String) {
        db.collection("users").document(uid).get()
            .addOnSuccessListener { document ->
                val roomId = document.getString("roomId") ?: ""
                if (roomId.isEmpty()) {
                    // Henüz bir eve bağlı değil -> Ev Kur / Katıl ekranına git
                    startActivity(Intent(this, RoomSetupActivity::class.java))
                } else {
                    // Zaten bir evi var -> Ana Ekrana git
                    startActivity(Intent(this, MainActivity::class.java))
                }
                finish()
            }
            .addOnFailureListener {
                binding.btnAction.isEnabled = true
                Toast.makeText(this, "Kullanıcı bilgisi alınamadı.", Toast.LENGTH_SHORT).show()
            }
    }
}