package com.a143.superiorcollege


import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.layout.layout
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import android.widget.LinearLayout
import com.a143.superiorcollege.R

class SignInActivity : AppCompatActivity() {

    private lateinit var googleSignInClient: GoogleSignInClient
    private val RC_SIGN_IN = 9001 // Request code for sign in

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_signin)
// Inside onCreate
        val createAccountLink = findViewById<android.widget.TextView>(R.id.textViewCreateAccount)

        createAccountLink.setOnClickListener {
            val intent = Intent(this, GuestRegistrationActivity::class.java)
            startActivity(intent)
        }

        // --- 1. REGULAR EMAIL/PASSWORD LOGIN ---
        val loginBtn = findViewById<android.widget.Button>(R.id.button)
        val emailField = findViewById<android.widget.EditText>(R.id.editTextTextEmailAddress)
        val passField = findViewById<android.widget.EditText>(R.id.editTextNumberPassword)

        loginBtn.setOnClickListener {
            val email = emailField.text.toString().trim()
            val password = passField.text.toString().trim()

            if (email.isNotEmpty() && password.isNotEmpty()) {
                com.google.firebase.auth.FirebaseAuth.getInstance()
                    .signInWithEmailAndPassword(email, password)
                    .addOnSuccessListener {
                        // Success! Navigate to Dashboard
                        val intent = Intent(this, DashboardActivity::class.java)
                        startActivity(intent)
                        finish()
                    }

                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Login Failed: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
            } else {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
            }
        }

        // 1. Configure Google Sign-In
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken("467225739926-c59t1avlhjo3j6p4l4arprqs8aljd7p6.apps.googleusercontent.com") // This ID comes from google-services.json
            .requestEmail()
            .build()

        googleSignInClient = GoogleSignIn.getClient(this, gso)

        // 2. Find the Google Button and set Click Listener
        val googleBtn = findViewById<LinearLayout>(R.id.googleSignInButton)
        googleBtn.setOnClickListener {
            signInWithGoogle()
        }
    }

    private fun signInWithGoogle() {
        val signInIntent = googleSignInClient.signInIntent
        startActivityForResult(signInIntent, RC_SIGN_IN)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        // Result returned from launching the Intent from GoogleSignInApi.getSignInIntent(...);
        if (requestCode == RC_SIGN_IN) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            try {
                // Google Sign In was successful, now authenticate with Firebase
                val account = task.getResult(ApiException::class.java)!!

                // IMPORTANT: For Google login to work, you must link it to Firebase
                val credential = com.google.firebase.auth.GoogleAuthProvider.getCredential(account.idToken, null)
                com.google.firebase.auth.FirebaseAuth.getInstance().signInWithCredential(credential)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Welcome ${account.displayName}", Toast.LENGTH_SHORT).show()
                        val intent = Intent(this, DashboardActivity::class.java)
                        startActivity(intent)
                        finish()
                    }
                    .addOnFailureListener {
                        Toast.makeText(this, "Firebase Google Auth Failed", Toast.LENGTH_SHORT).show()
                    }


            } catch (e: ApiException) {
                Toast.makeText(this, "Google sign in failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }
}