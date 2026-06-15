package com.a143.superiorcollege

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.animation.AnimationUtils
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@SuppressLint("CustomSplashScreen")
class Splashscreen : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_splashscreen)

        val logo = findViewById<ImageView>(R.id.imageView7)
        val text1 = findViewById<TextView>(R.id.textView)
        val text2 = findViewById<TextView>(R.id.textView2)

        val fadeIn = AnimationUtils.loadAnimation(this, R.anim.fade_in)

        // Apply animation
        logo.startAnimation(fadeIn)
        text1.startAnimation(fadeIn)
        text2.startAnimation(fadeIn)

        // Use a coroutine instead of Handler to wait for both the Animation AND DataStore
        lifecycleScope.launch {
            // ADD THIS TEMPORARY LINE FOR TESTING:
            // This forces the "completed" status to false every time the splash screen runs
           // OnboardingPreferences.setOnboardingCompleted(this@Splashscreen)
            // 2. Check if onboarding is completed
            // .first() grabs the current true/false value immediately
            kotlinx.coroutines.delay(3000)
            val auth = FirebaseAuth.getInstance()
            val currentUser = auth.currentUser

            // Check if this specific session has already seen the Info Screen
            // We use a separate preference key for "InfoSeen"
            val hasSeenInfo = OnboardingPreferences.isInfoScreenSeen(this@Splashscreen).first()

            val intent = when {
                // LOGIC 1: Registered User
                currentUser != null -> {
                    if (hasSeenInfo) {
                        // Already seen Info -> Go to Dashboard
                        Intent(this@Splashscreen, DashboardActivity::class.java)
                    } else {
                        // Logged in but first time after login -> Show Info
                        Intent(this@Splashscreen, CollegeInfoActivity::class.java)
                    }
                }
                // LOGIC 2: Onboarding check for brand new installs
                !OnboardingPreferences.isOnboardingCompleted(this@Splashscreen).first() -> {
                    Intent(this@Splashscreen, OnboardingActivity::class.java)
                }
                // LOGIC 3: Guest / Not Logged In
                else -> {
                    // Guest users always go to Info screen first if they haven't seen it
                    if (hasSeenInfo) {
                        Intent(this@Splashscreen, SignInActivity::class.java)
                    } else {
                        Intent(this@Splashscreen, CollegeInfoActivity::class.java)
                    }
                }
            }
            // Clear backstack so Back button doesn't return to Splash
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }
    }
}
