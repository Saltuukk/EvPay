package com.example.evpay

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
    private val timeoutHandler = Handler(Looper.getMainLooper())
    private var timeoutRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        auth.currentUser?.let { user ->
            setLoadingState(true)
            checkUserRoomAndRedirect(user.uid)
        }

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

    private fun setLoadingState(isLoading: Boolean) {
        timeoutRunnable?.let { timeoutHandler.removeCallbacks(it) }
        binding.btnAction.isEnabled = !isLoading
        binding.btnAction.text = when {
            isLoading -> "Bağlanıyor..."
            isRegisterMode -> "Kayıt Ol"
            else -> "Giriş Yap"
        }

        if (isLoading) {
            timeoutRunnable = Runnable {
                if (!isFinishing && !binding.btnAction.isEnabled) {
                    setLoadingState(false)
                    Toast.makeText(
                        this,
                        "Sunucu yanıt vermedi. İnternet bağlantını kontrol edip tekrar dene.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            timeoutHandler.postDelayed(timeoutRunnable!!, 12000) // 12 saniye zaman aşımı
        }
    }

    private fun registerUser(name: String, email: String, password: String) {
        setLoadingState(true)
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val uid = result.user?.uid
                if (uid == null) {
                    setLoadingState(false)
                    Toast.makeText(this, "Kullanıcı kimliği oluşturulamadı.", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }
                val newUser = User(uid = uid, name = name, email = email, roomId = "")

                db.collection("users").document(uid).set(newUser)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Kayıt başarılı!", Toast.LENGTH_SHORT).show()
                        checkUserRoomAndRedirect(uid)
                    }
                    .addOnFailureListener { e ->
                        setLoadingState(false)
                        Toast.makeText(this, "Veritabanı hatası: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
            }
            .addOnFailureListener { e ->
                setLoadingState(false)
                Toast.makeText(this, "Kayıt hatası: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
    }

    private fun loginUser(email: String, password: String) {
        setLoadingState(true)
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val uid = result.user?.uid
                if (uid != null) {
                    checkUserRoomAndRedirect(uid)
                } else {
                    setLoadingState(false)
                }
            }
            .addOnFailureListener { e ->
                setLoadingState(false)
                Toast.makeText(this, "Giriş başarısız: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
    }

    private fun checkUserRoomAndRedirect(uid: String) {
        db.collection("users").document(uid).get()
            .addOnSuccessListener { document ->
                timeoutRunnable?.let { timeoutHandler.removeCallbacks(it) }
                val roomId = document.getString("roomId") ?: ""
                if (roomId.isEmpty()) {
                    startActivity(Intent(this, RoomSetupActivity::class.java))
                } else {
                    startActivity(Intent(this, MainActivity::class.java))
                }
                finish()
            }
            .addOnFailureListener { e ->
                setLoadingState(false)
                Toast.makeText(this, "Profil okunamadı: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
    }

    override fun onDestroy() {
        super.onDestroy()
        timeoutRunnable?.let { timeoutHandler.removeCallbacks(it) }
    }
}