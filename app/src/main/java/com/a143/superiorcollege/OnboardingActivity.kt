package com.a143.superiorcollege

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.lifecycleScope
import com.a143.superiorcollege.ui.theme.SuperiorCollegeTheme
import kotlinx.coroutines.launch

class OnboardingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SuperiorCollegeTheme {

                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = Color.Transparent
                    ) {
                        // Define your pages
                        val pages = listOf(
                            OnboardingPage(
                                "Welcome to Superior College App",
                                "Your all-in-one platform for academics, announcements," +
                                        " and campus services—designed to keep you connected.",
                                foregroundimage = R.drawable.college_students,
                                backgroundimage = R.drawable.img_3
                            ),
                            OnboardingPage(
                                "Manage Your Academics",
                                "Access your courses, schedules, assignments, and exam" +
                                        " information anytime, anywhere.",
                                R.drawable.attendance,
                                backgroundimage = R.drawable.img_7
                            ),
                            OnboardingPage(
                                "Never Miss an Update",
                                "Receive important announcements, notices, and alerts" +
                                        " directly from the college administration.",
                                R.drawable.course_app,
                                backgroundimage = R.drawable.img_8
                            )
                        )

                        OnboardingPager(
                            pages = pages,
                            onFinish = {
                                // 1. Save that onboarding is done
                                lifecycleScope.launch {
                                    // COMMENT THIS LINE OUT FOR TESTING:
                                     OnboardingPreferences.setOnboardingCompleted(this@OnboardingActivity)

                                    // 2. Navigate to your Main Screen (EditViewImageview or MainActivity)
                                    startActivity(
                                        Intent(
                                            this@OnboardingActivity,
                                            SignInActivity::class.java
                                        )
                                    )

                                    // 3. Close this activity
                                    finish()
                                }
                            }

                        )
                    }
                }
            }
        }
    }

