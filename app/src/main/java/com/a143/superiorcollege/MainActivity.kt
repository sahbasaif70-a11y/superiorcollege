package com.a143.superiorcollege

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.a143.superiorcollege.ui.theme.SuperiorCollegeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 1. REMOVE installSplashScreen() - You are using a separate activity for this
        // 2. REMOVE all the data store logic - The Splash activity handles the check now

        setContent {
            SuperiorCollegeTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // Just show the home screen.
                    // The logic to decide "Home vs Onboarding" happened before we got here.
                    HomeScreen()
                }
            }
        }
    }
}

@Composable
fun HomeScreen() {
    Surface(modifier = Modifier.fillMaxSize()) {
        Text("Home Screen - You have finished onboarding!")
    }
}
