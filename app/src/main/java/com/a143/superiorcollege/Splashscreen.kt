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
            kotlinx.coroutines.delay(2000)
            val isCompleted = OnboardingPreferences.isOnboardingCompleted(this@Splashscreen).first()

            // 3. Decide where to go
            if (isCompleted) {
                // If done, {
                    // User has already done onboarding -> Go to Login Screen
                startActivity(Intent(this@Splashscreen, SignInActivity::class.java))
            } else {
                // If NOT done, go to Onboarding
                startActivity(Intent(this@Splashscreen, OnboardingActivity::class.java))
            }

            // 4. Close Splash
            finish()
        }
    }
}
