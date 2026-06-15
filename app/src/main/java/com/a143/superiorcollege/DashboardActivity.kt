package com.a143.superiorcollege

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.a143.superiorcollege.ui.theme.SuperiorCollegeTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import androidx.activity.compose.LocalActivity

class DashboardActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SuperiorCollegeTheme {
                DashboardScreen()
            }
        }
    }
}

// --- ALL FUNCTIONS MOVED OUTSIDE THE CLASS ---

@Composable
fun DashboardScreen() {
    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val currentUser = auth.currentUser

    // FIX: Use LocalActivity instead of casting LocalContext
    val activity = LocalActivity.current

    // --- ADD THIS HERE ---
    androidx.activity.compose.BackHandler {
        // This moves the app to the background (like pressing the Home button)
        // instead of closing/killing the activity.
        activity?.moveTaskToBack(true)
    }

    var userName by remember { mutableStateOf("") }
    var userRole by remember { mutableStateOf<String?>("") }
    var isLoading by remember { mutableStateOf(true) }

    // Fetch Role Logic
    LaunchedEffect(currentUser?.uid) {
        if (currentUser == null) {
            val intent = Intent(context, SignInActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            context.startActivity(intent)
        } else {
            db.collection("users").document(currentUser.uid).get()
                .addOnSuccessListener { document ->
                    if (document != null && document.exists()) {
                        // FIX: Trim and ignore case to prevent spelling errors
                        val role = document.getString("userType")?.trim()
                        userRole = role
                        if (role == null) {
                            Toast.makeText(
                                context,
                                "Error: userType field missing in DB",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                        else {
                            Toast.makeText(context, "Error: No Firestore document for this UID!", Toast.LENGTH_LONG).show()
                            userRole = "Error"
                        }

                    isLoading = false
                }
                .addOnFailureListener { e ->
                    isLoading = false
                    Toast.makeText(context, "Firebase Error: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    if (isLoading || userRole == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color(0xFF009587))
        }
    } else {
        when (userRole) {
            "Admin" -> {
                LaunchedEffect(Unit) {
                    val intent = Intent(context, AdminDashboardActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    context.startActivity(intent)
                }
            }
            "Student" -> {
                LaunchedEffect(Unit) {
                    val intent = Intent(context, StudentDashboardActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    context.startActivity(intent)
                }
            }
            "Teacher" -> {
                LaunchedEffect(Unit) {
                    val intent = Intent(context, TeacherDashboardActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    context.startActivity(intent)
                }
            }

            "Parent" -> {
                // REDIRECT TO THE NEW PARENT DASHBOARD ACTIVITY
                LaunchedEffect(Unit) {
                    val intent = Intent(context, ParentDashboardActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    context.startActivity(intent)
                }
            }
            else -> {
                // This shows if the role is 'Teacher', 'Parent', or 'Error'
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Role '$userRole' not recognized.", fontWeight = FontWeight.Bold)
                    Button(onClick = {
                        auth.signOut()
                        val intent = Intent(context, SignInActivity::class.java)
                        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        context.startActivity(intent)
                    }) {
                        Text("Logout & Fix Database")
                    }
                }
            }
        }
    }
}

@Composable
fun UserDashboardContent(name: String, userType: String, auth: FirebaseAuth, context: android.content.Context) {
    val headerColors = when (userType) {
        "Teacher" -> listOf(Color(0xFF1565C0), Color(0xFF42A5F5))
        "Parent" -> listOf(Color(0xFFE65100), Color(0xFFFF9800))
        else -> listOf(Color(0xFF009587), Color(0xFF00695C))
    }

    val currentMenu = when (userType) {
        "Teacher" -> listOf(
            DashboardItem("Mark Attendance", R.drawable.ic_launcher_foreground) {
                Toast.makeText(context, "Attendance Module", Toast.LENGTH_SHORT).show()
            },
            DashboardItem("Manage Results", R.drawable.ic_launcher_foreground) {
                Toast.makeText(context, "Results Module", Toast.LENGTH_SHORT).show()
            }
        )
        "Parent" -> listOf(
            DashboardItem("View Result", R.drawable.ic_launcher_foreground) {
                Toast.makeText(context, "Student Result Card", Toast.LENGTH_SHORT).show()
            },
            DashboardItem("Fee Status", R.drawable.ic_launcher_foreground) {
                Toast.makeText(context, "Fee Records", Toast.LENGTH_SHORT).show()
            }
        )
        else -> listOf(
            DashboardItem("Attendance", R.drawable.ic_launcher_foreground) {},
            DashboardItem("Syllabus", R.drawable.ic_launcher_foreground) {},
            DashboardItem("Timetable", R.drawable.ic_launcher_foreground) {},
            DashboardItem("Results", R.drawable.ic_launcher_foreground) {}
        )
    }

    Column(modifier = Modifier
        .fillMaxSize()
        .background(Color(0xFFF5F5F5))) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .background(
                    brush = Brush.verticalGradient(colors = headerColors),
                    shape = RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp)
                )
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_foreground),
                            contentDescription = null,
                            modifier = Modifier
                                .size(55.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Welcome $userType,", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                            Text(name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(onClick = {
                        auth.signOut()
                        context.startActivity(Intent(context, SignInActivity::class.java))
                        (context as? ComponentActivity)?.finish()
                    }) {
                        Icon(Icons.Default.Notifications, contentDescription = null, tint = Color.White)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("Your Dashboard", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(currentMenu) { item ->
                DashboardCard(item)
            }
        }
    }
}

@Composable
fun DashboardCard(item: DashboardItem) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clickable { item.onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(painter = painterResource(id = item.icon), contentDescription = null, tint = Color(0xFF009587), modifier = Modifier.size(35.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = item.title, fontWeight = FontWeight.Medium, fontSize = 14.sp)
        }
    }
}

data class DashboardItem(val title: String, val icon: Int, val onClick: () -> Unit)
