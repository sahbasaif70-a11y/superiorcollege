package com.a143.superiorcollege

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.forEach
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.ui.geometry.isEmpty
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import com.google.firebase.messaging.FirebaseMessaging
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Schedule
import androidx.core.content.getSystemService
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore

import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Book
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset

// Import specifically for LazyColumn items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.ArrowDropDown
// Ensure these are present for the TabRow logic
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.ui.graphics.StrokeCap


import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.filled.Logout


data class StudentMenuItem(
    val title: String,
    val icon: Int,
    val color: Color,
    val onClick: () -> Unit
)
// --- RESULT MODELS ---

data class AttendanceSummary(
    val studentName: String = "",
    val studentId: String = "",
    val status: String = "", // e.g., "PRESENT"
    val totalPresent: Int = 0,
    val totalAbsent: Int = 0,
    val rollNo: String = "",
    val section: String = "",
    val semester: String = ""
)

class StudentDashboardActivity : androidx.activity.ComponentActivity() {
    // 1. Add this at the top of your class
    // 1. Permission Launcher (Keep at class level)
    private val requestPermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            android.util.Log.d("FCM", "Notification permission granted")
        } else {
            android.util.Log.e("FCM", "Notification permission denied")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 2. Initialize the Notification Channel immediately
        createNotificationChannel()
        // CHECK IF OPENED FROM NOTIFICATION
        val startScreen = intent.getStringExtra("target_screen") ?: "Dashboard"

        // 3. Ask for Permission (Required for Android 13 & 14)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                // Pass the startScreen to your Dashboard
                StudentDashboardScreen(initialScreen = startScreen)
            }
        }
    }

    // MOVE THESE FUNCTIONS HERE (Outside of onCreate, inside the Class)
    private fun createNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val name = "College Notifications"
            val descriptionText = "Notifications regarding results and attendance"
            val importance = android.app.NotificationManager.IMPORTANCE_HIGH
            val channel =
                android.app.NotificationChannel("college_alerts", name, importance).apply {
                    description = descriptionText
                    enableLights(true)
                    enableVibration(true)
                }
            // Use this@StudentDashboardActivity to ensure context is clear
            val notificationManager =
                getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    // 2. Add this function inside the class
    private fun askNotificationPermission() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}




@Composable
fun StudentDashboardScreen(initialScreen: String = "Dashboard") {
    val context = LocalContext.current
    // 1. Firebase Instances
    val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
    val currentUser = auth.currentUser

    var finalResultUrl by remember { mutableStateOf<String?>(null) }
    var studentSubLevel by remember { mutableStateOf("") }
    // 2. States to hold Firebase data
    var studentName by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("Loading...") }
    var studentClass by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf("") }
    var studentShift by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf("") }
    var attendance by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("0%") }
    var cgpa by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("0.0") }

    var currentScreen by remember { mutableStateOf(initialScreen) }
    var studentRollNumber by remember { mutableStateOf("") }// Ideally fetch this from your Firebase user doc state

    // 3. Fetch Data from Firestore
    androidx.compose.runtime.LaunchedEffect(currentUser?.uid) {

        if (currentUser != null) {
            // --- ADD THIS HERE TO SEE IT IN LOGCAT ---
            // This is the "Subscription" that makes the device listen
            com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("students")
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        android.util.Log.d("FCM", "Student is now listening to topic: students")
                    }
                }
            db.collection("users").document(currentUser.uid).get()
                .addOnSuccessListener { document ->
                    if (document != null && document.exists()) {
                        studentName = document.getString("name") ?: "Student"
                        studentClass = document.getString("className") ?: "Not Assigned"
                        studentShift = document.getString("shift") ?: "Not Assigned"
// Dynamically fetch Roll Number and Semester from profile
                        studentRollNumber = document.getString("rollNumber") ?: ""
                        studentSubLevel = document.getString("subLevel") ?: ""

                        // --- ADD THIS LINE HERE ---
                        if (studentShift != "Not Assigned") {
                            val topicName = "shift_${studentShift.replace(" ", "_")}"
                            FirebaseMessaging.getInstance().subscribeToTopic(topicName)
                                .addOnSuccessListener {
                                    android.util.Log.d("FCM", "Subscribed to: $topicName")
                                }
                        }


                        // NEW: Fetch the PDF result link uploaded by Admin
                        finalResultUrl = document.getString("finalResultUrl")

                    }
                }
        }

    }


    // FIX: Define the list as a variable named studentModules
    val studentModules = listOf(
        StudentMenuItem("Attendance", R.drawable.ic_launcher_foreground, Color(0xFF4CAF50)) {
            currentScreen = "Attendance"
        },
        StudentMenuItem("Results", R.drawable.ic_launcher_foreground, Color(0xFF2196F3)) {
            currentScreen = "Results"

        },
        StudentMenuItem("Timetable", R.drawable.ic_launcher_foreground, Color(0xFFFF9800)) {
            currentScreen = "Timetable"
        },
       StudentMenuItem("Assignments", R.drawable.ic_launcher_foreground, Color(0xFFE91E63)) {
            currentScreen = "Assignments"
        },
        StudentMenuItem("Notices", R.drawable.ic_launcher_foreground, Color(0xFF673AB7)) {
            currentScreen = "Notices" // <--- ADD THIS
        },
        // 1. Inside studentModules list:
        StudentMenuItem("Library", R.drawable.ic_launcher_foreground, Color(0xFF009688)) {
            currentScreen = "Resources"
        },
        )

    // Wrap your existing dashboard Column in this when check:
    when (currentScreen) {
        "Results" -> {
            StudentResultsScreen(
                onBack = { currentScreen = "Dashboard" },
                studentClass = studentClass,
                studentRollNumber = studentRollNumber,
               subLevel = studentSubLevel // Pass the dynamic se
            )

        }
        // --- ADD THIS CASE HERE ---
        "Notices" -> {
            NotificationHistoryScreen(onBack = { currentScreen = "Dashboard" })
        }
        // --- ADD THIS CASE ---
        "Assignments" -> {
            StudentAssignmentScreen(
                studentClass = studentClass,
                studentLevel = studentSubLevel,
                onBack = { currentScreen = "Dashboard" }
            )
        }
        // 2. Inside the 'when (currentScreen)' block:
        "Resources" -> {
            StudentResourcesScreen(
                studentClass = studentClass,
                studentLevel = studentSubLevel,
                onBack = { currentScreen = "Dashboard" }
            )

        }

        "Timetable" -> {
            StudentTimetableScreen(
                studentClass = studentClass,
                studentLevel = studentSubLevel,
                studentShift = studentShift,
                onBack = { currentScreen = "Dashboard" }
            )
        }
        "Attendance" -> {
            StudentAttendanceScreen(
                studentClass = studentClass,
                onBack = { currentScreen = "Dashboard" }
            )
        }

        else -> {
            Column(modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8F9FA))) {
                // ... (Your existing StudentHeader, Stats Row, and Grid code)

                // 1. Student Custom Header
                StudentHeader(name = studentName, className = studentClass, shift = studentShift, subLevel = studentSubLevel, onLogout = {
                    auth.signOut()
                    context.startActivity(Intent(context, SignInActivity::class.java))
                })
                // --- BOARD RESULT BUTTON (Only shows if Admin uploaded a file) ---
                if (!finalResultUrl.isNullOrEmpty()) {
                    BoardResultButton(context, finalResultUrl!!)
                }

                Text("Academic Services", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.weight(1f)
                ){
                    items(studentModules.size) { index ->
                        StudentModuleCard(studentModules[index])
                    }
                }
            }
        }
    }
}

@Composable
fun BoardResultButton(context: android.content.Context, url: String) {
    Card(
        modifier = Modifier
            .padding(16.dp)
            .fillMaxWidth()
            .clickable {
                try {
                    // FIX 1: Use the 'url' parameter passed to the function, not 'finalResultUrl'
                    val pdfBrowserUrl = "https://docs.google.com/viewer?url=$url"

                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                        data = android.net.Uri.parse(pdfBrowserUrl)
                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    // FIX 2: Use 'context.startActivity', not 'kotlin.context'
                    context.startActivity(intent)
                } catch (e: Exception) {
                    android.widget.Toast.makeText(
                        context, // FIX 3: Use 'context' here as well
                        "Cannot open PDF: ${e.message}",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            },
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.PictureAsPdf, null, tint = Color(0xFFD32F2F))
            Spacer(Modifier.width(12.dp))
            Text("Download Official Board Result", fontWeight = FontWeight.Bold, color = Color(0xFFD32F2F))
        }
    }
}






@Composable
fun AcademicStatCard(label: String, value: String, color: Color, modifier: Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = label, fontSize = 12.sp, color = Color.Gray)
            Text(text = value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = color)
        }
    }
}
@Composable
fun StudentHeader(name: String, className: String, shift: String, subLevel: String, onLogout: () -> Unit) {
    val primaryTeal = Color(0xFF00695C)
    val accentTeal = Color(0xFF009688)
    val glassWhite = Color.White.copy(alpha = 0.15f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
    ) {
        // 1. Background Gradient with a subtle bottom curve
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = primaryTeal,
            shape = RoundedCornerShape(bottomStart = 40.dp, bottomEnd = 40.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(primaryTeal, accentTeal)
                        )
                    )
            )
        }

        // 2. Decorative Background Circles (Aesthetic Touch)
        Box(
            modifier = Modifier
                .size(150.dp)
                .offset(x = (-50).dp, y = (-30).dp)
                .background(glassWhite, CircleShape)
        )

        // 3. Main Content Row
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Profile Section with a "Double Border" Look
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(74.dp)
                        .background(glassWhite, CircleShape)
                        .padding(4.dp) // Outer border spacing
                        .clip(CircleShape)
                        .background(Color.White, CircleShape) // Inner solid border
                        .padding(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = primaryTeal,
                        modifier = Modifier.size(45.dp)
                    )
                }

                Spacer(modifier = Modifier.width(18.dp))

                // Name and Welcome Text
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Welcome back,",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.7f),
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // LOGOUT BUTTON
                IconButton(
                    onClick = onLogout,
                    modifier = Modifier.background(Color.White.copy(alpha = 0.2f), CircleShape)
                ) {
                    Icon(Icons.Default.Logout, contentDescription = "Logout", tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 4. Status and Info Pills (Aligned at the bottom of header)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InfoPill(text = "${className}-${subLevel}", icon = Icons.Default.School)
                InfoPill(text = shift, icon = Icons.Default.Schedule)

                Spacer(modifier = Modifier.weight(1f))

                // Active Status Indicator
                Surface(
                    color = Color(0xFF4CAF50).copy(alpha = 0.2f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, Color(0xFF81C784).copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier
                            .size(6.dp)
                            .background(Color(0xFF4CAF50), CircleShape))
                        Spacer(Modifier.width(6.dp))
                        Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

            }
        }
    }
}

@Composable
fun InfoPill(text: String, icon: ImageVector) {
    Surface(
        color = Color.White.copy(alpha = 0.2f),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
@Composable
fun StudentModuleCard(item: StudentMenuItem) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .clickable { item.onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(45.dp)
                    .background(item.color.copy(alpha = 0.1f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(painter = painterResource(id = item.icon), contentDescription = null, tint = item.color, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = item.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentResultsScreen(
                             onBack: () -> Unit,
                             studentClass: String,
                             studentRollNumber: String,
                             subLevel: String // Add this parameter
) {
    val context = LocalContext.current
    val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
    var midTermResult by remember { mutableStateOf<StudentMidResult?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isResultPublished by remember { mutableStateOf(false) }

    LaunchedEffect(studentRollNumber, subLevel, studentClass) {

        val uid = auth.currentUser?.uid // Define UID locally from the 'auth' instance
        // Wait until we actually have the data from the user profile
        if (studentClass.isBlank() || studentClass == "Not Assigned") return@LaunchedEffect

        isLoading = true

        // --- STEP 1: CHECK GLOBAL PUBLICATION STATUS ---
        db.collection("metadata").document("result_settings")
            .get()
            .addOnSuccessListener { settingsDoc ->
                // Dynamic key: matches "publish_BS IT" or "publish_ICS"
                val publishKey = "publish_${studentClass}_$subLevel"
                // This matches the "publish_$program" key used in the Admin Publication Screen
                isResultPublished = settingsDoc.getBoolean(publishKey) ?: false

                if (isResultPublished && uid != null) {
                    db.collection("mid_term_results")
                        .document(studentClass)
                        .collection(subLevel)
                        .document(uid)
                        .get()
                        .addOnSuccessListener { snapshot ->
                            if (snapshot.exists()) {
                                // 1. Manually parse the 'marks' array from Firestore
                                val rawMarks = snapshot.get("marks") as? List<Map<String, Any>> ?: emptyList()
                                val parsedMarks = rawMarks.map { map ->
                                    MarkEntry(
                                        // Use the key "subject" to match your Firestore data
                                        subjectName = map["subject"] as? String ?: "Unknown",
                                        obtainedMarks = map["obtainedMarks"]?.toString() ?: "0",
                                        totalMarks = map["totalMarks"]?.toString() ?: "0"
                                    )
                                }
                                // FIX: Create result object with all required fields
                                midTermResult = StudentMidResult(
                                    studentName = snapshot.getString("studentName") ?: "Student",
                                    rollNumber = snapshot.getString("rollNumber") ?: "",
                                    status = snapshot.getString("status") ?: "Active",
                                    marks = parsedMarks
                                )
                            }
                            isLoading = false
                        }

                        .addOnFailureListener {
                            isLoading = false
                        }
                } else {
                    isLoading = false
                }
            }
            .addOnFailureListener {
                isLoading = false
            }
    }


    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Academic Results") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier
            .padding(padding)
            .fillMaxSize()) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Color(0xFF00796B))
            } else if (!isResultPublished) {
                // --- ADDED THIS CASE ---
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.NotificationsOff, null, modifier = Modifier.size(64.dp), tint = Color.Gray)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Results Not Announced",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                    Text(
                        "The administration has not released the $studentClass results to the portal yet. Please check back later.",
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = Color.Gray
                    )
                }
            } else if (midTermResult == null) {
                Text("Result record not found.", modifier = Modifier.align(Alignment.Center))
            } else {
                Column(modifier = Modifier.padding(16.dp)) {
                    ResultCard(
                        result = midTermResult!!,
                        studentClass = studentClass,
                        studentSemester = subLevel
                    )
                }
            }
        }
    }
}
// ---- Result model in Student Dashboard -----
@Composable
fun ResultCard(
    result: StudentMidResult,
    studentClass: String,      // Added Parameter
    studentSemester: String
) {
    val primaryTeal = Color(0xFF00796B)
    val lightTeal = Color(0xFFE0F2F1)

    // Calculate totals for the summary section
    val totalObtained = result.marks.sumOf { it.obtainedMarks.toIntOrNull() ?: 0 }
    val totalPossible = result.marks.sumOf { it.totalMarks.toIntOrNull() ?: 0 }
    val percentage = if (totalPossible > 0) (totalObtained.toFloat() / totalPossible * 100) else 0f
    val isPass = percentage >= 40 // Adjust passing criteria as needed

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Column{
            // 1. Header Ribbon
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(primaryTeal)
                    .padding(vertical = 12.dp, horizontal = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MID-TERM PERFORMANCE",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        letterSpacing = 1.2.sp
                    )
                    // Status Pill
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = result.status.uppercase(),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(20.dp)) {
                // 2. Student Info Section
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(lightTeal, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AccountBox, null, tint = primaryTeal, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = result.studentName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Roll Number: ${result.rollNumber}| $studentClass ($studentSemester)",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Subject-wise Performance",
                    style = MaterialTheme.typography.labelMedium,
                    color = primaryTeal,
                    fontWeight = FontWeight.Bold
                )
                HorizontalDivider(Modifier.padding(vertical = 8.dp), thickness = 0.5.dp)

                // 3. Subject List (Table Style)
                result.marks.forEach { mark ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = mark.subjectName,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = mark.obtainedMarks,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = primaryTeal
                        )
                        Text(
                            text = " / ${mark.totalMarks}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }
                }
        // -------------------------------------------------------------

                Spacer(modifier = Modifier.height(16.dp))
                // 4. Summary Final Score Section
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = lightTeal.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ){
                        Column {
                            Text(
                                text = "AGGREGATE",
                                style = MaterialTheme.typography.labelSmall,
                                color = primaryTeal
                            )
                            Text(
                                text = "$totalObtained / $totalPossible",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                                color = primaryTeal
                            )
                        }
                        // Percentage Circle/Badge
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${"%.1f".format(percentage)}%",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Black,
                                color = if (isPass) Color(0xFF2E7D32) else Color(0xFFD32F2F)
                            )
                            Text(
                                text = if (isPass) "QUALIFIED" else "PROBATION",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isPass) Color(0xFF2E7D32) else Color(0xFFD32F2F)
                            )
                        }
                    }
                }
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class) // Add this annotation
@Composable
fun NotificationHistoryScreen(onBack: () -> Unit) {
    val db = com.google.firebase.Firebase.firestore
    val notifications = remember { mutableStateListOf<Map<String, Any>>() }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        db.collection("notifications")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)

            .addSnapshotListener { snapshot, _ ->
                notifications.clear()
                snapshot?.documents?.forEach { doc ->
                    val target = doc.getString("target") ?: "All"
                    // ONLY add notification if it is for Students or Everyone
                    if (target == "Students" || target == "All") {

                        // Add the document ID to the data so we can use it if needed
                        val data = doc.data?.toMutableMap() ?: mutableMapOf()
                        data["id"] = doc.id
                        notifications.add(data)
                    }
                }
                isLoading = false
            }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("College Notices", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color(0xFF00695C),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }

    ) { padding ->
        Box(modifier = Modifier
            .padding(padding)
            .fillMaxSize()
            .background(Color(0xFFF1F3F4))) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Color(0xFF00695C))
            } else if (notifications.isEmpty()) {
                Text("No notices available", modifier = Modifier.align(Alignment.Center), color = Color.Gray)
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp)) {
                    items(notifications) { data ->
                        NotificationHistoryCard(data)
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}


@Composable
fun NotificationHistoryCard(data: Map<String, Any>) {
    val priority = data["priority"]?.toString() ?: "MEDIUM"
    val priorityColor = when (priority) {
        "VERY_HIGH" -> Color(0xFFD32F2F)
        "HIGH" -> Color(0xFFF57C00)
        else -> Color(0xFF00796B)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(3.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Priority Indicator Circle
                Box(modifier = Modifier
                    .size(10.dp)
                    .background(priorityColor, CircleShape))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = data["title"]?.toString() ?: "No Title",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                // Priority Tag
                Surface(
                    color = priorityColor.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = priority,
                        color = priorityColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = data["message"]?.toString() ?: "",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.DarkGray,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Bottom Info (Target and Time)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "To: ${data["target"]?.toString()?.uppercase() ?: "ALL"}",
                    fontSize = 11.sp,
                    color = Color.Gray,
                    fontWeight = FontWeight.Medium
                )

                val timestamp = data["timestamp"] as? com.google.firebase.Timestamp
                val dateStr = timestamp?.toDate()?.let {
                    java.text.SimpleDateFormat("MMM dd, hh:mm a", java.util.Locale.getDefault()).format(it)
                } ?: ""

                Text(text = dateStr, fontSize = 11.sp, color = Color.LightGray)
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentAssignmentScreen(studentClass: String, studentLevel: String, onBack: () -> Unit) {
    val db = Firebase.firestore
    val assignments = remember { mutableStateListOf<Map<String, Any>>() }
    var isLoading by remember { mutableStateOf(true) }

    // Fetch assignments where className matches student's class
    LaunchedEffect(studentClass,  studentLevel) {
        if (studentClass.isNotEmpty()) {
            db.collection("assignments")
                .whereEqualTo("className", studentClass)
                .whereEqualTo("subLevel", studentLevel) // Added subLevel filter
                .addSnapshotListener { snapshot, _ ->
                    assignments.clear()
                    snapshot?.documents?.forEach { doc ->
                        val data = doc.data?.toMutableMap() ?: mutableMapOf()
                        data["id"] = doc.id
                        assignments.add(data)
                    }
                    isLoading = false
                }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("My Assignments", fontWeight = FontWeight.Bold)
                        Text("$studentClass ($studentLevel)", fontSize = 11.sp, color = Color.Gray)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier
            .padding(padding)
            .fillMaxSize()
            .background(Color(0xFFF8F9FA))) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Color(0xFFE91E63))
            } else if (assignments.isEmpty()) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // FIXED: Changed size = 64.dp to Modifier.size(64.dp)
                    Icon(
                        imageVector = Icons.Default.School,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = Color.LightGray
                    )
                    Text("No assignments for $studentClass", color = Color.Gray)
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp)) {
                    items(assignments) { data ->
                        AssignmentCard(data)
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun AssignmentCard(data: Map<String, Any>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = Color(0xFFE91E63).copy(alpha = 0.1f),
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground), // Replace with an assignment icon
                        contentDescription = null,
                        tint = Color(0xFFE91E63),
                        modifier = Modifier.padding(8.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = data["title"]?.toString() ?: "Untitled",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = data["subject"]?.toString() ?: "General",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = data["description"]?.toString() ?: "",
                fontSize = 14.sp,
                color = Color.DarkGray,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // FIXED: Changed size = 14.dp to Modifier.size(14.dp)
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = Color.Red
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Due: ${data["dueDate"]}",
                        fontSize = 12.sp,
                        color = Color.Red,
                        fontWeight = FontWeight.Medium
                    )
                }
                Text(
                    text = "By ${data["teacherName"]}",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentResourcesScreen(studentClass: String, studentLevel: String, onBack: () -> Unit) {
    val db = Firebase.firestore
    val resources = remember { mutableStateListOf<Map<String, Any>>() }
    var isLoading by remember { mutableStateOf(true) }
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(studentClass) {
        if (studentClass.isNotEmpty()) {
            db.collection("resources")
                .whereEqualTo("className", studentClass)
                .whereEqualTo("subLevel", studentLevel) // Added subLevel filter
                .addSnapshotListener { snapshot, _ ->
                    resources.clear()
                    snapshot?.documents?.forEach { doc ->
                        val data = doc.data?.toMutableMap() ?: mutableMapOf()
                        data["id"] = doc.id
                        resources.add(data)
                    }
                    isLoading = false
                }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                    Text("Study Material", fontWeight = FontWeight.Bold)
                    Text("$studentClass ($studentLevel)", fontSize = 11.sp, color = Color.Gray)
                }
                        },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier
            .padding(padding)
            .fillMaxSize()
            .background(Color(0xFFF1F3F4))) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Color(0xFF009688))
            } else if (resources.isEmpty()) {
                Text("No resources uploaded yet", modifier = Modifier.align(Alignment.Center), color = Color.Gray)
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp)) {
                    items(resources) { data ->
                        ResourceCard(data) { url ->
                            // Logic to open URL in browser/PDF viewer
                            try {
                                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                android.widget.Toast.makeText(context, "Cannot open link", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun ResourceCard(data: Map<String, Any>, onOpen: (String) -> Unit) {
    val category = data["category"]?.toString() ?: "PDF"
    val icon = when (category) {
        "Book" -> Icons.Default.Book
        "Image" -> Icons.Default.Image
        else -> Icons.Default.PictureAsPdf
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color(0xFF009688).copy(alpha = 0.1f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(50.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color(0xFF009688),
                    modifier = Modifier.padding(12.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = data["title"]?.toString() ?: "Untitled",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${data["subject"]} • $category",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
                Text(
                    text = "By ${data["teacherName"]}",
                    fontSize = 11.sp,
                    color = Color.LightGray
                )
            }

            IconButton(onClick = { onOpen(data["fileUrl"].toString()) }) {
                Icon(
                    imageVector = Icons.Default.OpenInNew,
                    contentDescription = "Open",
                    tint = Color(0xFF009688)
                )
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentTimetableScreen(studentClass: String, studentLevel: String, studentShift: String, onBack: () -> Unit) {
    val db = Firebase.firestore
    var selectedDay by remember { mutableStateOf("Monday") }
    val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

    // State to hold the fetched slots
    val timetableData = remember { mutableStateListOf<TimetableSlot>() }
    var isLoading by remember { mutableStateOf(true) }

    // Fetch timings from the config (the headers)
    var morningSlots by remember { mutableStateOf(listOf<String>()) }
    var eveningSlots by remember { mutableStateOf(listOf<String>()) }
    // Inside StudentTimetableScreen
    var isPublished by remember { mutableStateOf(false) }
    // 1. Sync Timings and Timetable Data
    // 1. Monitor the "Published" status
    LaunchedEffect(studentClass, studentLevel, studentShift) {
        db.collection("published_metadata")
            .document("${studentClass}_${studentLevel}_${studentShift}")
            .addSnapshotListener { snapshot, _ ->
                val live = snapshot?.getBoolean("isLive") ?: false
                isPublished = live

                // If the document doesn't exist or isn't live, stop loading
                if (!live) {
                    isLoading = false
                }
            }
    }

    // 2. Fetch Timings and Lectures ONLY when isPublished becomes true
    LaunchedEffect(isPublished, studentClass, studentLevel) {
        if (isPublished) {
            isLoading = true

            // Fetch the Time Config first
            db.collection("metadata").document("timetable_config")
                .get().addOnSuccessListener { snapshot ->
                    morningSlots = snapshot.get("morningSlots") as? List<String> ?: emptyList()
                    eveningSlots = snapshot.get("eveningSlots") as? List<String> ?: emptyList()

                    // After getting slots, fetch the actual lectures
                    db.collection("timetables")
                        .whereEqualTo("program", studentClass)
                        .whereEqualTo("subLevel", studentLevel)
                        .addSnapshotListener { snapshot, _ ->
                            timetableData.clear()
                            snapshot?.toObjects(TimetableSlot::class.java)?.let {
                                timetableData.addAll(it)
                            }
                            isLoading = false
                        }
                }.addOnFailureListener {
                    isLoading = false
                }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Class Timetable", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("$studentClass ($studentLevel)", fontSize = 12.sp, color = Color.Gray)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(Color.White)
        ) {
            // Day Selector
            ScrollableTabRow(
                selectedTabIndex = days.indexOf(selectedDay),
                containerColor = Color.White,
                contentColor = Color(0xFF009688),
                edgePadding = 16.dp
            ) {
                days.forEach { day ->
                    Tab(
                        selected = selectedDay == day,
                        onClick = { selectedDay = day },
                        text = { Text(day) }
                    )
                }
            }

            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF009688))
                }
            } else if (!isPublished) {
                // Show this if Admin hasn't clicked "Publish" yet
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Timetable is being prepared by Admin. Please check back later.",
                        color = Color.Gray, textAlign = TextAlign.Center)
                }
            } else {
                // Determine which slots to show based on the data found
                val isEvening = timetableData.any { it.timeSlot.contains("02:00") || it.timeSlot.contains("03:00") }
                val currentSlots = if (isEvening) eveningSlots else morningSlots

                if (timetableData.none { it.day == selectedDay }) {
                    EmptyTimetableUI(selectedDay)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(currentSlots) { slotTime ->
                            val lecture = timetableData.find {
                                it.day == selectedDay && it.timeSlot.trim().equals(slotTime.trim(), true)
                            }

                            if (slotTime.contains("Break", ignoreCase = true)) {
                                StudentBreakCard(slotTime)
                            } else {
                                StudentLectureCard(slotTime, lecture)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudentLectureCard(time: String, lecture: TimetableSlot?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (lecture == null) Color(0xFFF5F5F5) else Color.White
        ),
        elevation = CardDefaults.cardElevation(if (lecture == null) 0.dp else 2.dp),
        border = if (lecture == null) null else BorderStroke(1.dp, Color(0xFF009688).copy(0.1f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Time Section
            Column(modifier = Modifier.width(100.dp)) {
                Text(time.split(" to ").firstOrNull() ?: "", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(time.split(" to ").lastOrNull() ?: "", fontSize = 12.sp, color = Color.Gray)
            }

            // Divider
            Box(Modifier
                .width(1.dp)
                .height(40.dp)
                .background(Color.LightGray))
            Spacer(Modifier.width(16.dp))

            // Subject Section
            Column {
                if (lecture != null) {
                    val isFree = lecture.teacherId == "FREE_SLOT"
                    Text(
                        text = lecture.subjectName,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = if (isFree) Color(0xFF009688) else Color.Black
                    )
                    if (!isFree) {
                        Text(text = "Prof. ${lecture.teacherName}", fontSize = 13.sp, color = Color.Gray)
                    }
                } else {
                    Text("No Lecture", fontWeight = FontWeight.Medium, color = Color.LightGray)
                }
            }
        }
    }
}

@Composable
fun StudentBreakCard(time: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFE0F2F1)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Restaurant, null, tint = Color(0xFF009688))
            Spacer(Modifier.width(8.dp))
            Text("BREAK ($time)", fontWeight = FontWeight.Bold, color = Color(0xFF00695C))
        }
    }
}

@Composable
fun EmptyTimetableUI(day: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.EventNote, null, Modifier.size(64.dp), Color.LightGray)
            Text("Relax! No lectures on $day", fontWeight = FontWeight.Bold, color = Color.Gray)
        }
    }
}

// Helper to handle 1st, 2nd, 3rd, 4th...
fun getOrdinal(n: Int): String = when {
    n % 100 in 11..13 -> "th"
    n % 10 == 1 -> "st"
    n % 10 == 2 -> "nd"
    n % 10 == 3 -> "rd"
    else -> "th"
}
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun StudentAttendanceScreen(studentClass: String, onBack: () -> Unit) {
    val db = com.google.firebase.Firebase.firestore
    val userId = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""

    val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    var selectedMonthName by remember { mutableStateOf(months[java.util.Calendar.getInstance().get(java.util.Calendar.MONTH)]) }

    var monthlyRecord by remember { mutableStateOf(StudentMonthlyRecord()) }
    var isLoading by remember { mutableStateOf(true) }

    // Fetching Logic: Matches AdminAttendanceActivity monthly aggregation
    LaunchedEffect(selectedMonthName, studentClass) {
        if (userId.isEmpty() || studentClass.isEmpty()) return@LaunchedEffect

        isLoading = true
        val monthIndex = months.indexOf(selectedMonthName) + 1
        val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        val tempMap = mutableMapOf<Int, String>()
        var completedRequests = 0

        (1..31).forEach { day ->
            val dateKey = String.format("%d-%02d-%02d", year, monthIndex, day)

            // Path matches Admin: attendance -> {date} -> {program} -> {userId}
            db.collection("attendance")
                .document(dateKey)
                .collection(studentClass)
                .document(userId)
                .get()
                .addOnSuccessListener { doc ->
                    if (doc.exists()) {
                        val status = doc.getString("status") ?: ""
                        tempMap[day] = status
                    }
                    completedRequests++
                    if (completedRequests == 31) {
                        monthlyRecord = StudentMonthlyRecord(
                            statusMap = tempMap,
                            totalPresent = tempMap.values.count { it == "PRESENT" },
                            totalAbsent = tempMap.values.count { it == "ABSENT" },
                            totalLeave = tempMap.values.count { it == "LEAVE" }
                        )
                        isLoading = false
                    }
                }
                .addOnFailureListener {
                    completedRequests++
                    if (completedRequests == 31) isLoading = false
                }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Attendance Report", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF047F79), titleContentColor = Color.White, navigationIconContentColor = Color.White)
            )
        }
    ) { padding ->
        Column(modifier = Modifier
            .padding(padding)
            .fillMaxSize()
            .background(Color(0xFFF5F7F9))) {

            // 1. Month Selector
            MonthPicker(selectedMonthName, months) { selectedMonthName = it }

            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color(0xFF047F79)) }
            } else {
                Column(Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)) {

                    // 2. Statistics Row
                    AttendanceStatsRow(record = monthlyRecord,
                        selectedMonthName = selectedMonthName,
                        months = months
                    )

                    Spacer(Modifier.height(24.dp))
                    Text("Monthly Calendar Grid", fontWeight = FontWeight.Bold, color = Color.DarkGray)
                    Spacer(Modifier.height(12.dp))

                    // 3. Professional Grid View (Monthly Item)
                    AttendanceGrid(monthlyRecord.statusMap)

                    Spacer(Modifier.height(24.dp))
                    Text("Recent Daily Activity", fontWeight = FontWeight.Bold, color = Color.DarkGray)
                    Spacer(Modifier.height(12.dp))
// Filter out days with no status and sort by day descending
                    val activeDays = monthlyRecord.statusMap.filter { it.value.isNotEmpty() }
                    if (activeDays.isEmpty()) {
                        Text(
                            text = "No activity recorded for this month.",
                            fontSize = 13.sp,
                            color = Color.Gray,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }else {
                        // Use the sorted keys from our filtered map
                        activeDays.keys.sortedDescending().forEach { day ->
                            DailyRowItem(
                                day = day,
                                month = selectedMonthName,
                                status = activeDays[day] ?: ""
                            )
                        }
                    }

                }
            }
        }
    }
}

@Composable
fun AttendanceGrid(statusMap: Map<Int, String>) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .padding(12.dp),
        maxItemsInEachRow = 7,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        (1..31).forEach { day ->
            val status = statusMap[day]
            val color = when (status) {
                "PRESENT" -> Color(0xFF4CAF50)
                "ABSENT" -> Color(0xFFE91E63)
                "LEAVE" -> Color(0xFFFFC107)
                else -> Color(0xFFF0F0F0)
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(color),
                contentAlignment = Alignment.Center
            ) {
                Text(day.toString(), color = if (status != null) Color.White else Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun AttendanceStatsRow(
    record: StudentMonthlyRecord,
    selectedMonthName: String,
    months: List<String>
) {
    // LOGICAL CALCULATION:// totalDaysInMonth is 31 (based on your loop).
    // Percentage = (Days Present / Total Days in Month) * 100
    // 1. Get current month and year
    val calendar = java.util.Calendar.getInstance()
    val monthIndex = months.indexOf(selectedMonthName)
    val year = calendar.get(java.util.Calendar.YEAR)
    // 2. Logic to count total days excluding Sundays
    var totalWorkingDays = 0
    val daysInMonth = calendar.apply {
        set(year, monthIndex, 1)
    }.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)

    val checkCalendar = java.util.Calendar.getInstance()
    for (day in 1..daysInMonth) {
        checkCalendar.set(year, monthIndex, day)
        // Only count if it's NOT Sunday
        if (checkCalendar.get(java.util.Calendar.DAY_OF_WEEK) != java.util.Calendar.SUNDAY) {
            totalWorkingDays++
        }
    }
    // 3. Calculate Percentage based on Working Days
    val percentage = if (totalWorkingDays > 0) {
        ((record.totalPresent.toFloat() / totalWorkingDays) * 100).toInt().coerceAtMost(100)
    } else 0
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Percentage Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF047F79)),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(4.dp)
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(60.dp)) {
                    CircularProgressIndicator(
                        progress = percentage / 100f,
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.2f),
                        strokeWidth = 8.dp,
                        strokeCap = StrokeCap.Round
                    )
                    Text("$percentage%", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Spacer(Modifier.width(20.dp))
                Column {
                    Text("Monthly Attendance Rate", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                    Text(
                        text = if (percentage >= 75) "Good Standing" else "Below Criteria",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
            }
        }

        // Mini Stats Cards
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard("Present", record.totalPresent.toString(), Color(0xFF4CAF50), Modifier.weight(1f))
            StatCard("Absent", record.totalAbsent.toString(), Color(0xFFE91E63), Modifier.weight(1f))
            StatCard("Leave", record.totalLeave.toString(), Color(0xFFFFC107), Modifier.weight(1f))
        }
    }
}

@Composable
fun StatCard(label: String, value: String, color: Color, modifier: Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = color)
            Text(label, fontSize = 11.sp, color = Color.Gray)
        }
    }
}

@Composable
fun DailyRowItem(day: Int, month: String, status: String) {
    if (status.isEmpty()) return // Don't show empty days in recent activity

    val statusColor = when (status) {
        "PRESENT" -> Color(0xFF4CAF50)
        "ABSENT" -> Color(0xFFE91E63)
        "LEAVE" -> Color(0xFFFFC107)
        else -> Color.Gray
    }

    val statusIcon = when (status) {
        "PRESENT" -> Icons.Default.CheckCircle
        "ABSENT" -> Icons.Default.Cancel
        "LEAVE" -> Icons.Default.EventNote
        else -> Icons.Default.Help
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Date Badge
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .background(statusColor.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = day.toString(),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    color = statusColor
                )
                Text(
                    text = month.take(3).uppercase(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
            }

            Spacer(Modifier.width(16.dp))

            // Info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Daily Attendance Log",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                Text(
                    text = "Status updated by Faculty",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }

            // Status Badge
            Surface(
                color = statusColor.copy(alpha = 0.15f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = status,
                        color = statusColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
fun MonthPicker(selected: String, months: List<String>, onSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp)) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Month: $selected")
            Icon(Icons.Default.ArrowDropDown, null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            months.forEach { month ->
                DropdownMenuItem(text = { Text(month) }, onClick = { onSelected(month); expanded = false })
            }
        }
    }
}
data class StudentMonthlyRecord(
    val statusMap: Map<Int, String> = emptyMap(), // Day -> Status
    val totalPresent: Int = 0,val totalAbsent: Int = 0,
    val totalLeave: Int = 0
)