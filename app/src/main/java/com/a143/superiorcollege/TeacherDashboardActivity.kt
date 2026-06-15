package com.a143.superiorcollege

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.forEach
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.*

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.a143.superiorcollege.ui.theme.SuperiorCollegeTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.firestore
import java.text.SimpleDateFormat
import java.util.*
import java.util.Locale
import java.util.Date
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.Firebase
// For the Timetable (LazyColumn)


// For the Dashboard Menu (LazyVerticalGrid)
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.ui.geometry.isEmpty
import androidx.compose.ui.text.input.KeyboardType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlin.collections.addAll
// ... rest of your imports
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.content.getSystemService


import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

class TeacherDashboardActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SuperiorCollegeTheme {
                TeacherDashboardScreen()
            }
        }
    }
}

@Composable
fun TeacherDashboardScreen() {
    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()
    val db = com.google.firebase.Firebase.firestore // FIX: Initialize db

    // TEACHER PROFILE STATE
    var teacherName by remember { mutableStateOf("") }
    var teacherDept by remember { mutableStateOf("") }
    var hasMarkedToday by remember { mutableStateOf(false) }
// ADD THIS LINE HERE:
    var selectedSection by remember { mutableStateOf("") }
    // 1. Functional States
    var totalClassesCount by remember { mutableStateOf(0) }
    var totalStudentsCount by remember { mutableStateOf(0) }


    var profileImageUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val profileLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri ->
        profileImageUri = uri
        // Logic to upload to Firebase Storage could go here
    }

    val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())


    // Fetch Teacher Stats Logic
    LaunchedEffect(Unit) {
        val uid = auth.currentUser?.uid ?: return@LaunchedEffect

        // Fetch Name and Department
        db.collection("users").document(uid).get().addOnSuccessListener { doc ->
            teacherName = doc.getString("name") ?: ""
            teacherDept = doc.getString("department") ?: "General"
        }


        // Check if already marked today
        db.collection("faculty_attendance").document(todayDate)
            .collection("records").document(uid).get()
            .addOnSuccessListener { doc ->
                hasMarkedToday = doc.exists()
            }
        db.collection("users").document(uid).addSnapshotListener { doc, _ ->
            doc?.let {
                teacherName = it.getString("name") ?: "Teacher"
                val rawClasses = it.getString("className") ?: ""

                // Parse Classes: "ICS (1st Year), BS IT (Sem 8)"
                val classList = if (rawClasses.isBlank()) emptyList() else rawClasses.split(", ")
                totalClassesCount = classList.size

                // Logic to count students belonging to these specific classes
                if (classList.isNotEmpty()) {
                    // We use a query for students where their class/level matches the teacher's list
                    // Since Firestore doesn't support complex OR queries easily for nested parsing,
                    // we count them per assigned class.
                    var aggregateStudentCount = 0
                    var queriesFinished = 0
                    classList.forEach { classPair ->
                        val prog = classPair.substringBefore(" (").trim()
                        val lvl = classPair.substringAfter("(").substringBefore(")").trim()

                        db.collection("users")
                            .whereEqualTo("userType", "Student")
                            .whereEqualTo("className", prog)
                            .whereEqualTo("subLevel", lvl)
                            .get()
                            .addOnSuccessListener { snapshot ->
                                aggregateStudentCount += snapshot.size()
                                queriesFinished++
                                // Update total when all class queries are done
                                if (queriesFinished == classList.size) {
                                    totalStudentsCount = aggregateStudentCount
                                }
                            }
                    }
                } else {
                    totalStudentsCount = 0
                }
            }
        }
    }
    // --- NOTIFICATION SUBSCRIPTION LOGIC ---
    val assignedClassesList = remember { mutableStateListOf<String>() }

    LaunchedEffect(Unit) {
        val uid = auth.currentUser?.uid ?: return@LaunchedEffect
        val messaging = com.google.firebase.messaging.FirebaseMessaging.getInstance()

        // 1. Subscribe to Global Faculty Topics
        messaging.subscribeToTopic("teachers")
            .addOnCompleteListener { task ->
                if (task.isSuccessful) android.util.Log.d("FCM", "Subscribed to teachers topic")
            }

        messaging.subscribeToTopic("all")
            .addOnCompleteListener { task ->
                if (task.isSuccessful) android.util.Log.d("FCM", "Subscribed to global topic")
            }

        // 2. Fetch Teacher Profile to subscribe to class-specific notifications
        db.collection("users").document(uid).get().addOnSuccessListener { doc ->
            val rawClasses = doc.getString("className") ?: ""
            if (rawClasses.isNotEmpty()) {
                assignedClassesList.clear()
                val classes = rawClasses.split(", ")
                assignedClassesList.addAll(classes)

                // Subscribe to each assigned class (e.g., "bs_it_sem_8")
                classes.forEach { cls ->
                    val safeTopic = cls.lowercase()
                        .replace(" ", "_")
                        .replace("(", "")
                        .replace(")", "")

                    messaging.subscribeToTopic(safeTopic)
                        .addOnCompleteListener { task ->
                            if (task.isSuccessful) android.util.Log.d("FCM", "Subscribed to class: $safeTopic")
                        }
                }
            }
        }
    }


    // NAVIGATION STATE
    var currentScreen by remember { mutableStateOf("Dashboard") }
    BackHandler(enabled = currentScreen != "Dashboard") {
        // Use BackHandler so the physical back button returns to dashboardBackHandler(enabled = currentScreen != "Dashboard") {
        currentScreen = "Dashboard"
    }


    when (currentScreen) {
        "Attendance" -> MarkAttendanceScreen(
            onBack = { currentScreen = "Dashboard" },
            OnViewAttendanceReportsClick = { currentScreen = "Reports" })//Report Screen Callback
        "Reports" -> AttendanceReportScreen(onBack = { currentScreen = "Dashboard" }) // Add this
        // FIX: Match these strings exactly with the Card Titles
        "Exam Marks" -> { // Added space to match UI
            ExamMarksScreen(onBack = { currentScreen = "Dashboard" })
        }

        "Assignments" -> {
            TeacherAssignmentScreen(onBack = { currentScreen = "Dashboard" })
        }

        "Upload Resources" -> { // Added space to match UI
            TeacherResourceUploadScreen(onBack = { currentScreen = "Dashboard" })
        }

        "Timetable" -> {
            TeacherMasterTimetableScreen(
                onBack = { currentScreen = "Dashboard" }
            )
        }
        "Notifications" -> {
            TeacherNotificationScreen(
                onBack = { currentScreen = "Dashboard" })
        }



        else -> {

            // UI Theme: Indigo/Blue for Teachers
            val primaryColor = Color(0xFF303F9F)
            val secondaryColor = Color(0xFF3F51B5)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF5F5F5))
            ) {


                // --- UPDATED HEADER WITH ATTENDANCE LOGIC ---
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight() // Let content define height naturally
                        .background(
                            Brush.verticalGradient(listOf(Color(0xFF303F9F), Color(0xFF3F51B5))),
                            RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
                        )
                        .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // --- PROFILE PICTURE ICON ---
                                Box(
                                    modifier = Modifier
                                        .size(70.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.2f))
                                        .clickable { profileLauncher.launch("image/*") },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (profileImageUri != null) {
                                        coil.compose.AsyncImage(
                                            model = profileImageUri,
                                            contentDescription = null,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }

                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        "Hello,",
                                        color = Color.White.copy(alpha = 0.7f),
                                        fontSize = 16.sp
                                    )
                                    Text(
                                        teacherName.ifEmpty { "Faculty Member" },
                                        color = Color.White,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            // --- ATTENDANCE TOGGLE BUTTON ---
                            Button(
                                onClick = {
                                    if (!hasMarkedToday) {
                                        val uid = auth.currentUser?.uid ?: ""
                                        // Call the utility function we designed for faculty
                                        saveFacultyAttendance(
                                            context = context,
                                            teacherId = uid,
                                            teacherName = teacherName,
                                            department = teacherDept, // Ensure this state exists
                                            status = "PRESENT",
                                            date = todayDate
                                        )
                                        hasMarkedToday = true
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (hasMarkedToday) Color(0xFF4CAF50) else Color.White,
                                    contentColor = if (hasMarkedToday) Color.White else Color(
                                        0xFF303F9F
                                    )
                                ),
                                shape = RoundedCornerShape(12.dp),
                                elevation = ButtonDefaults.buttonElevation(4.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(40.dp) // Smaller button

                            ) {
                                Icon(
                                    imageVector = if (hasMarkedToday) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (hasMarkedToday) "Checked In" else "Check In",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        // Metrics Row (Compact version for Header)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TeacherStatCardSmall("Date", todayDate, Modifier.weight(1f))
                            TeacherStatCardSmall(
                                "Status",
                                if (hasMarkedToday) "Present" else "Pending",
                                Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 2. Metrics (Quick View)
                Row(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TeacherStatCard(
                        "Assigned Classes",
                        totalClassesCount.toString(),
                        Modifier.weight(1f)
                    )
                    TeacherStatCard(
                        "Total Students",
                        totalStudentsCount.toString(),
                        Modifier.weight(1f)
                    )
                }

                // 3. Management Grid
                Text(
                    "Classroom Management",
                    modifier = Modifier.padding(start = 20.dp, bottom = 8.dp),
                    fontWeight = FontWeight.Bold,
                    color = Color.Gray
                )

                val teacherModules = listOf(
                    TeacherModule("Attendance", Icons.Default.CheckCircle, Color(0xFF4CAF50)),
                    TeacherModule("Exam Marks", Icons.Default.Assessment, Color(0xFF2196F3)),
                    TeacherModule("Assignments", Icons.Default.Assignment, Color(0xFFFF9800)),
                    TeacherModule("Timetable", Icons.Default.Event, Color(0xFF9C27B0)),
                    TeacherModule("Upload Resources", Icons.Default.Upload, Color(0xFF3F51B5)),
                    TeacherModule("Notifications", Icons.Default.Notifications, Color(0xFF4CAF50)),
                    TeacherModule("Logout", Icons.Default.ExitToApp, Color(0xFF607D8B))

                )

                // Inside TeacherDashboardScreen ...
// ... (States for teacherName, totalClassesCount, etc.)

                Scaffold { padding ->
                    // MAIN NAVIGATION LOGIC
                    when (currentScreen) {
                        "Attendance" -> {
                            MarkAttendanceScreen(
                                onBack = { currentScreen = "Dashboard" },
                                OnViewAttendanceReportsClick = {
                                    currentScreen = "AttendanceReports"
                                }
                            )
                        }

                        "AttendanceReports" -> {
                            AttendanceReportScreen(
                                onBack = { currentScreen = "Attendance" }
                            )
                        }

                        "ExamMarks" -> { /* Implement ExamMarksScreen */
                        }

                        "Assignments" -> {
                            TeacherAssignmentScreen(onBack = { currentScreen = "Dashboard" })
                        }

                        "UploadResources" -> {
                            TeacherResourceUploadScreen(onBack = { currentScreen = "Dashboard" })
                        }

                        "Timetable" -> {
                            TeacherMasterTimetableScreen(onBack = { currentScreen = "Dashboard" })
                        }
                        "Notifications" ->{
                            TeacherNotificationScreen(onBack = { currentScreen = "Dashboard" })
                        }

                        else -> {
                            // --- DASHBOARD CONTENT (The Grid) ---
                            Column(
                                modifier = Modifier.padding(padding).fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                // ... (Keep your existing Header and Stat Cards here) ...

                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    modifier = Modifier.height(500.dp), // Set a fixed height or use nested scroll logic
                                    contentPadding = PaddingValues(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    items(teacherModules) { module ->
                                        TeacherCard(
                                            module = module,
                                            auth = auth,
                                            context = context,
                                            onModuleClick = {
                                                // FIXED: Only update the state here!
                                                currentScreen = module.title
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


                // This closes the 'else'
@Composable
fun TeacherStatCardSmall(label: String, value: String, modifier: Modifier) {
    Card(
        modifier = modifier.height(65.dp), // Minimized height
        colors = CardDefaults.cardColors(
            containerColor = Color.White.copy(alpha = 0.15f) // Blends into header gradient
        ),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(label, fontSize = 10.sp, color = Color.White.copy(alpha = 0.7f))
            Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}


@Composable
fun TeacherStatCard(label: String, value: String, modifier: Modifier) {
    Card(
        modifier = modifier.height(100.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) { Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(label, fontSize = 12.sp, color = Color.Gray)
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)
    }
    }
}

@Composable
fun TeacherCard(module: TeacherModule, auth: FirebaseAuth, context: android.content.Context,   onModuleClick: () -> Unit) {
    Card(
        modifier = Modifier
            .height(120.dp)
            .clickable {
                if (module.title == "Logout") {
                    auth.signOut()
                    val intent = Intent(context, SignInActivity::class.java)
                    // CRITICAL: Clear the activity stack so they can't press 'Back' to return to dashboard
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    context.startActivity(intent)
                } else {
                    onModuleClick() // CALL THE LAMBDA HERE
                }
            },
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(module.icon, contentDescription = null, tint = module.color, modifier = Modifier.size(30.dp))
            Spacer(Modifier.height(8.dp))
            Text(module.title, fontWeight = FontWeight.Medium)
        }
    }
}

data class TeacherModule(
    val title: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val color: Color)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarkAttendanceScreen(onBack: () -> Unit,
                         OnViewAttendanceReportsClick: () -> Unit) {
    val db = com.google.firebase.Firebase.firestore
    val auth = com.google.firebase.Firebase.auth
    val context = LocalContext.current

    // --- 1. DATA MODELS & PARSING LOGIC ---
    data class TeacherAssignment(val program: String, val level: String)

    val assignedClasses = remember { mutableStateListOf<TeacherAssignment>() }

    // 2. Selection States
    var selectedClass by remember { mutableStateOf("") }
    var selectedSection by remember { mutableStateOf("") }

    // 3. Attendance States
    val studentList = remember { mutableStateListOf<AttendanceRecord>() }
    var isLoading by remember { mutableStateOf(false) }
    var isListVisible by remember { mutableStateOf(false) }

    // Date Picker States
    val datePickerState = rememberDatePickerState()
    var showDatePicker by remember { mutableStateOf(false) }
    var selectedDateText by remember {
        mutableStateOf(
            SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.getDefault()
            ).format(Date())
        )
    }

    // FETCH LOGIC
    LaunchedEffect(Unit) {
        val uid = auth.currentUser?.uid ?: return@LaunchedEffect
        db.collection("users").document(uid).get().addOnSuccessListener { doc ->
            // 1. Get the comma-separated strings from Firestore
            val classNamesString = doc.getString("className") ?: ""
            val subLevelsString = doc.getString("subLevel") ?: ""

            if (classNamesString.isNotEmpty() && subLevelsString.isNotEmpty()) {
                assignedClasses.clear()

                // Split both into lists
                val classes = classNamesString.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val levels = subLevelsString.split(",").map { it.trim() }.filter { it.isNotEmpty() }

                // Create assignments. Logic: Usually, a teacher is assigned
                // to specific combinations, but based on the UserManagement logic,
                // we allow any combination of their assigned programs and levels.
                classes.forEach { prog ->
                    levels.forEach { level ->
                        assignedClasses.add(TeacherAssignment(program = prog, level = level))
                    }
                }
            }
        }.addOnFailureListener {
            Toast.makeText(context, "Failed to load assignments", Toast.LENGTH_SHORT).show()
        }
    }
    // --- FIXED FETCHING LOGIC ---
    LaunchedEffect(selectedClass, selectedSection, selectedDateText) {
        if (selectedClass.isNotEmpty() && selectedSection.isNotEmpty()) {
            isLoading = true
            isListVisible = false // Hide list immediately to prevent showing old data while loading
            // CRITICAL: Clear the list at the start of every fetch to prevent duplicates
            studentList.clear()
            // Path: attendance -> yyyy-MM-dd -> Program -> StudentDocs
            db.collection("attendance")
                .document(selectedDateText)
                .collection(selectedClass)
                .whereEqualTo("subLevel", selectedSection) // Filter by section
                .get()
                .addOnSuccessListener { snapshot ->
                    if (snapshot != null && !snapshot.isEmpty) {
                        // CASE A: PREVIOUS PATTERN FOUND
                        // We use manual mapping to ensure status and subLevel are captured
                        val previousRecords = snapshot.documents.map { doc ->
                            AttendanceRecord(
                                studentId = doc.id,
                                studentName = doc.getString("studentName") ?: doc.getString("name") ?: "Unknown",
                                rollNumber = (doc.getString("rollNumber") ?: doc.getString("rollNo")) ?: "N/A",
                                status = doc.getString("status") ?: "PRESENT",
                                subLevel = doc.getString("subLevel") ?: selectedSection
                            )
                        }.sortedBy { it.rollNumber.padStart(5, '0') }

                        studentList.addAll(previousRecords)
                        isListVisible = true
                        isLoading = false
                        Toast.makeText(context, "Restored saved attendance", Toast.LENGTH_SHORT).show()
                    } else {

                        // CASE B: NO ATTENDANCE FOUND - Load fresh from users
                        db.collection("users")
                            .whereEqualTo("userType", "Student")
                            .whereEqualTo("className", selectedClass)
                            .whereEqualTo("subLevel", selectedSection)
                            .get()
                            .addOnSuccessListener { userSnapshot ->
                                for (doc in userSnapshot.documents) {
                                    studentList.add(
                                        AttendanceRecord(
                                            studentId = doc.id,
                                            studentName = doc.getString("name") ?: "Unknown",
                                            rollNumber = doc.getString("rollNo") ?: "N/A",
                                            status = "PRESENT",
                                            subLevel = selectedSection // CRITICAL: Assign section here!
                                        )
                                    )
                                }
                                // Use the SAME padding sort here
                                studentList.sortBy { it.rollNumber.padStart(5, '0') }

                                isListVisible = studentList.isNotEmpty()
                                if (studentList.isEmpty()) {
                                    Toast.makeText(context, "No students found", Toast.LENGTH_SHORT).show()
                                }
                                isLoading = false
                            }
                            .addOnFailureListener {
                                isLoading = false
                                Toast.makeText(context, "Error fetching students", Toast.LENGTH_SHORT).show()
                            }
                    }
                }
                .addOnFailureListener {
                    isLoading = false
                    Toast.makeText(context, "Database Error", Toast.LENGTH_SHORT).show()
                }
        } else {
            isListVisible = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mark Attendance", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
                },
                // ADDITION: Quick action to view reports in TopBar
                actions = {
                    IconButton(onClick = OnViewAttendanceReportsClick) {
                        Icon(
                            imageVector = Icons.Default.Assessment,
                            contentDescription = "View Reports",
                            tint = Color(0xFF303F9F)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },

        bottomBar = {
            // Ensure the subLevel is injected before saving
            val recordsToSave = studentList.map { it.copy(subLevel = selectedSection) }

            if (isListVisible && studentList.isNotEmpty()) {
                Surface(tonalElevation = 8.dp, shadowElevation = 8.dp) {
                    Column(modifier = Modifier.background(Color.White)) {
                        Button(

                            onClick = {
                                globalSaveAttendance(
                                    context = context,
                                    className = selectedClass,
                                    subLevel = selectedSection,
                                    records = recordsToSave,
                                    date = selectedDateText
                                )
                            },
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF303F9F))
                        ) {
                            Text("Submit Attendance for $selectedClass", color = Color.White)
                        }
                    }

                }
            }
        }
            ) { padding ->
                // The entire content is now a single LazyColumn
                LazyColumn(
                    modifier = Modifier
                        .padding(padding)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    item {
                        Card(
                            modifier = Modifier.padding(16.dp),
                            elevation = CardDefaults.cardElevation(4.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {

                                // --- AT THE CARET POSITION ---
                                Text(
                                    text = "Select From Your Assigned Classes",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFF303F9F),
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                                Text(
                                    text = "Step 1: Pick Program -> Step 2: Pick Year/Sem",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray
                                )
                                Spacer(modifier = Modifier.height(4.dp))


                                // CLASS DROPDOWN (Filtered by Teacher Assignments)
                                var classExpanded by remember { mutableStateOf(false) }
                                ExposedDropdownMenuBox(
                                    expanded = classExpanded,
                                    onExpandedChange = { classExpanded = !classExpanded }
                                ) {
                                    OutlinedTextField(
                                        value = selectedClass,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Select Program") },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(
                                                classExpanded
                                            )
                                        },
                                        modifier = Modifier.menuAnchor().fillMaxWidth()
                                    )
                                    ExposedDropdownMenu(
                                        expanded = classExpanded,
                                        onDismissRequest = { classExpanded = false }) {
                                        // Only show programs assigned to the teacher that match the shift
                                        val availablePrograms =
                                            assignedClasses.map { it.program }.distinct()
                                        availablePrograms.forEach { prog ->
                                            DropdownMenuItem(
                                                text = { Text(prog) },
                                                onClick = {
                                                    selectedClass = prog
                                                    selectedSection = "" // Reset section
                                                    classExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                // SECTION/LEVEL DROPDOWN (Filtered by selected Program)
                                var sectionExpanded by remember { mutableStateOf(false) }
                                ExposedDropdownMenuBox(
                                    expanded = sectionExpanded,
                                    onExpandedChange = { sectionExpanded = !sectionExpanded }
                                ) {
                                    OutlinedTextField(
                                        value = selectedSection,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Select Year/Semester") },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(
                                                sectionExpanded
                                            )
                                        },
                                        modifier = Modifier.menuAnchor().fillMaxWidth()
                                    )
                                    ExposedDropdownMenu(
                                        expanded = sectionExpanded,
                                        onDismissRequest = { sectionExpanded = false }) {
                                        val availableLevels =
                                            assignedClasses.filter { it.program == selectedClass }
                                                .map { it.level }
                                                .distinct()
                                        availableLevels.forEach { level ->
                                            DropdownMenuItem(
                                                text = { Text(level) },
                                                onClick = {
                                                    selectedSection = level
                                                    sectionExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }


                                // --- DATE PICKER FIELD ---
                                OutlinedButton(
                                    onClick = { showDatePicker = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, Color.LightGray)
                                ) {
                                    Icon(Icons.Default.DateRange, null, tint = Color(0xFF303F9F))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Date: $selectedDateText", color = Color.Black)
                                }


                                Button(
                                    onClick = {
                                        if (selectedClass.isEmpty() || selectedSection.isEmpty()) {
                                            Toast.makeText(
                                                context,
                                                "Select Class and Year/Semester",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            return@Button
                                        }

                                        isLoading = true
                                        isListVisible = true
                                        db.collection("users")
                                            .whereEqualTo("userType", "Student")
                                            .whereEqualTo(
                                                "className",
                                                selectedClass
                                            ) // CHANGED from "className" to "program"
                                            .whereEqualTo("subLevel", selectedSection)
                                            .get()
                                            .addOnSuccessListener { snapshot ->
                                                studentList.clear()
                                                // FIXED: Using AttendanceRecord class explicitly to avoid inference error
                                                val fetched = snapshot.documents.map { doc ->
                                                    AttendanceRecord(
                                                        studentId = doc.id,
                                                        studentName = doc.getString("name")
                                                            ?: "Unknown",
                                                        rollNumber = doc.getString("rollNumber")
                                                            ?: "-",
                                                        subLevel = selectedSection,
                                                        status = "PRESENT"
                                                    )
                                                }
                                                studentList.addAll(fetched)
                                                isLoading = false
                                            }
                                            .addOnFailureListener { e ->
                                                isLoading = false
                                                Toast.makeText(
                                                    context,
                                                    "Error: ${e.message}",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                    },
                                    enabled = selectedClass.isNotEmpty() && selectedSection.isNotEmpty(),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Load Student List")
                                }
                            }
                        }
                    }



                    // ITEM 2: The Professional List Header with Report Link

                    if (isListVisible) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "Student List",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Total: ${studentList.size}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray
                                )
                            }
                            // THIS IS THE CORE LOGIC: Contextual link to Reports
                            TextButton(
                                onClick = OnViewAttendanceReportsClick,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color(0xFF303F9F).copy(alpha = 0.2f))
                            ) {
                                Icon(Icons.Default.History, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("History / Reports", fontSize = 12.sp, color = Color(0xFF303F9F))
                            }
                        }
                    }

                // ITEM 3: The Actual Student Cards
                if (isLoading) {
                    item {
                        Box(
                            Modifier.fillMaxWidth().height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Color(0xFF303F9F))
                        }
                    }
                } else {
                    items(studentList) { student ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            ImprovedAttendanceItem(student) { newStatus ->
                                val index = studentList.indexOf(student)
                                if (index != -1) studentList[index] =
                                    student.copy(status = newStatus)
                            }
                        }
                    }
                }
            }
        }
    }


    // DatePickerDialog Logic remains same as original
    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                        selectedDateText = sdf.format(Date(millis))
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = datePickerState) }
    }
}


@Composable
fun ImprovedAttendanceItem(student: AttendanceRecord, onStatusChange: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(3.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Student Avatar Circle
            Box(
                modifier = Modifier
                    .size(45.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF303F9F).copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = student.studentName.take(1).uppercase(),
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF303F9F),
                    fontSize = 18.sp
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Student Info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.studentName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = "Roll: ${student.rollNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )
            }

            // Attendance Controls
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusButton("P", student.status == "PRESENT", Color(0xFF4CAF50)) { onStatusChange("PRESENT") }
                StatusButton("A", student.status == "ABSENT", Color(0xFFF44336)) { onStatusChange("ABSENT") }
                StatusButton("L", student.status == "LEAVE", Color(0xFFFF9800)) { onStatusChange("LEAVE") }
            }
        }
    }

}


@Composable
fun StatusButton(label: String, isSelected: Boolean, color: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .background(if (isSelected) color else Color.LightGray.copy(alpha = 0.3f), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (isSelected) Color.White else Color.Gray, fontWeight = FontWeight.Bold)
    }
}
data class TeacherAssignment(val program: String, val level: String)


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceReportScreen(onBack: () -> Unit) {
    val db = com.google.firebase.Firebase.firestore
    val auth = com.google.firebase.Firebase.auth
    val context = LocalContext.current


    // Selection States
    var selectedClassPair by remember { mutableStateOf("") } // e.g., "BS IT (Sem 8)"
    val teacherClasses = remember { mutableStateListOf<String>() }
    var monthlyMonth by remember { mutableStateOf("April") }
    val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    var selectedSection by remember { mutableStateOf("") }
    var selectedProgram by remember { mutableStateOf("") }
    // Fix: Explicitly specify <TeacherAssignment> and <AttendanceRecord>
    val assignedClasses = remember { mutableStateListOf<TeacherAssignment>() }

    val attendanceRecords = remember { mutableStateListOf<AttendanceRecord>() }
    var isLoading by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val uid = auth.currentUser?.uid ?: return@LaunchedEffect
        db.collection("users").document(uid).get().addOnSuccessListener { doc ->
            // 1. Get the comma-separated strings from Firestore
            val classNamesString = doc.getString("className") ?: ""
            val subLevelsString = doc.getString("subLevel") ?: ""

            if (classNamesString.isNotEmpty() && subLevelsString.isNotEmpty()) {
                assignedClasses.clear()

                // Split both into lists
                val classes = classNamesString.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val levels = subLevelsString.split(",").map { it.trim() }.filter { it.isNotEmpty() }

                // Create assignments. Logic: Usually, a teacher is assigned
                // to specific combinations, but based on the UserManagement logic,
                // we allow any combination of their assigned programs and levels.
                classes.forEach { prog ->
                    levels.forEach { level ->
                        assignedClasses.add(TeacherAssignment(program = prog, level = level))
                    }
                }

                // Initialize selection with first available
                if (assignedClasses.isNotEmpty()) {
                    selectedProgram = assignedClasses[0].program
                    selectedSection = assignedClasses[0].level
                }
            }
        }.addOnFailureListener {
            Toast.makeText(context, "Failed to load assignments", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Monthly Attendance", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } })
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp)) {

            // 3. Dropdown for Program (using assignedClasses)
            StatelessFilterDropdown(
                label = "Select Program",
                options = assignedClasses.map { it.program }.distinct(),
                selectedText = selectedProgram,
                onOptionSelected = {
                    selectedProgram = it
                    // Reset section to first available level of this program
                    selectedSection = assignedClasses.firstOrNull { it.program == selectedProgram }?.level ?: ""
                }
            )

            // 4. Dropdown for Sublevel (Filtered by selected program)
            val availableSections = assignedClasses
                .filter { it.program == selectedProgram }
                .map { it.level }
                .distinct()


            StatelessFilterDropdown(
                label = "Select Sublevel",
                options = availableSections,
                selectedText = selectedSection,
                onOptionSelected = { selectedSection = it }
            )


            StatelessFilterDropdown(
                label = "Select Month",
                options = months,
                selectedText = monthlyMonth,
                onOptionSelected = { monthlyMonth = it }
            )

            Button(
                onClick = {
                    if (selectedProgram.isEmpty() || selectedSection.isEmpty()) {
                        Toast.makeText(context, "Please select Class and Sublevel", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    isLoading = true
                    attendanceRecords.clear()

                    val tempMap = mutableMapOf<String, AttendanceRecord>()
                    var completedRequests = 0


                    val monthIndex = months.indexOf(monthlyMonth) + 1
                    val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)

                    // 31-Day Fetch Loop (Admin Pattern)
                    (1..31).forEach { day ->
                        val dateKey = String.format("%d-%02d-%02d", year, monthIndex, day)

                        db.collection("attendance")
                            .document(dateKey)
                            .collection(selectedProgram)
                            .whereEqualTo("subLevel", selectedSection)
                            .get()
                            .addOnSuccessListener { snapshot ->
                                snapshot.documents.forEach { doc ->
                                    val studentId = doc.id
                                    val status = doc.getString("status") ?: ""
                                    val name = doc.getString("studentName") ?: "Unknown"
                                    val roll = doc.getString("rollNumber") ?: "-"

                                    val existingRecord = tempMap[studentId] ?: AttendanceRecord(
                                        studentId = studentId,
                                        studentName = name,
                                        rollNumber = roll,
                                        statusMap = mutableMapOf()
                                    )

                                    val updatedMap = existingRecord.statusMap.toMutableMap()
                                    updatedMap[String.format("%02d", day)] = status

                                    tempMap[studentId] = existingRecord.copy(
                                        statusMap = updatedMap,
                                        totalPresent = updatedMap.values.count { it == "PRESENT" }
                                    )
                                }

                                completedRequests++
                                if (completedRequests == 31) {
                                    attendanceRecords.addAll(tempMap.values.sortedBy { it.rollNumber })
                                    isLoading = false
                                }
                            }
                            .addOnFailureListener {
                                completedRequests++
                                if (completedRequests == 31) isLoading = false
                            }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047F79))
            ) {
                Text("Generate Monthly Table")
            }

            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                // --- REUSING YOUR TABLE COMPONENT ---
                MonthlyAttendanceTable(records = attendanceRecords, selectedMonth = monthlyMonth)
            }
        }
    }
}

//  Exam Marks Module Implementation

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamMarksScreen(onBack: () -> Unit) {
    val db = com.google.firebase.Firebase.firestore
    val context = LocalContext.current
    val auth = com.google.firebase.Firebase.auth


    // Teacher's Assigned Data
    var teacherName by remember { mutableStateOf("") }
    val assignedSubjects = remember { mutableStateListOf<String>() }
    val assignedSubLevels = remember { mutableStateListOf<String>() }
    val assignedPrograms = remember { mutableStateListOf<String>() }
    var workload by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }

    // Selection States

    var selectedProgram by remember { mutableStateOf("") }
    var selectedSubLevel by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf("") }


    // Students and Marks State
    val studentList = remember { mutableStateListOf<StudentMarkEntry>() }
    var isLoading by remember { mutableStateOf(false) }
    var isFetchingAssignments by remember { mutableStateOf(true) }
// Add this with your other remember states
    var workloadList by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }

    // 1. Fetch Teacher Assignments on Load
    LaunchedEffect(Unit) {
        val uid = auth.currentUser?.uid ?: return@LaunchedEffect

        if (uid != null) {
            db.collection("users").document(uid).get().addOnSuccessListener { doc ->
                teacherName = doc.getString("name") ?: ""

                // NEW LOGIC: Fetch the 'assignedWorkload' list (List of Maps)
                val workload = doc.get("assignedWorkload") as? List<Map<String, Any>> ?: emptyList()
                workloadList = workload

                // Extract unique values from the list of objects
                val subjects = workload.mapNotNull { it["assignedSubject"] as? String }.distinct()
                val programs = workload.mapNotNull { it["program"] as? String }.distinct()
                val levels = workload.mapNotNull { it["level"] as? String }.distinct()



                assignedPrograms.clear()
                assignedSubLevels.clear()

                // Since these are strings in your User model, split them if they contain commas

                assignedSubjects.addAll(subjects)
                assignedPrograms.addAll(workload.mapNotNull { it["program"] as? String }.distinct())
                assignedSubLevels.addAll(workload.mapNotNull { it["level"] as? String }.distinct())


                isFetchingAssignments = false
            }

                .addOnFailureListener {
                    isFetchingAssignments = false
                    Toast.makeText(context, "Failed to load assignments", Toast.LENGTH_SHORT).show()
                }
        }
        }

    // 2. Fetch Students when filters change
    LaunchedEffect(selectedProgram, selectedSubLevel ) {
    if (selectedProgram.isNotEmpty() && selectedSubLevel.isNotEmpty() ) {
            isLoading = true
            db.collection("users")
                .whereEqualTo("userType", "Student")
                .whereEqualTo("className", selectedProgram)
                .whereEqualTo("subLevel", selectedSubLevel) // Added SubLevel filter
                .get()
                .addOnSuccessListener { snapshot ->
                    val fetched = snapshot.documents.map { doc ->
                        StudentMarkEntry(
                            id = doc.id,
                            name = doc.getString("name") ?: "Unknown",
                            rollNo = doc.getString("rollNumber") ?: "-"
                        )
                    }.sortedBy { it.rollNo } // Sorts sequence by Roll Number

                    studentList.clear()
                    studentList.addAll(fetched)
                    isLoading = false
                }
                .addOnFailureListener {
                    isLoading = false
                    Toast.makeText(context, "Error fetching students", Toast.LENGTH_SHORT).show()
                }
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mid-Term Marks Entry") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) }
                }
            )
        }
    ) { padding ->
        if (isFetchingAssignments) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF047F79))
            }
        } else {
            // REMOVED verticalScroll from here to allow LazyColumn below to work
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Text(
                    "Assigned Class Details",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF047F79)
                )
                Spacer(Modifier.height(8.dp))

                // Program Dropdown (Filters by Teacher's Assigned Programs)
                var progExpanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = progExpanded,
                    onExpandedChange = { progExpanded = it }) {
                    OutlinedTextField(
                        value = selectedProgram.ifEmpty { "Select Assigned Program" },
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(progExpanded) }
                    )
                    ExposedDropdownMenu(
                        expanded = progExpanded,
                        onDismissRequest = { progExpanded = false }) {
                        assignedPrograms.forEach { prog ->
                            DropdownMenuItem(
                                text = { Text(prog) },
                                onClick = { selectedProgram = prog; progExpanded = false })
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // --- SUB-LEVEL DROPDOWN (Year/Semester) ---
                var subLvlExpanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = subLvlExpanded,
                    onExpandedChange = { subLvlExpanded = it }) {
                    OutlinedTextField(
                        value = selectedSubLevel.ifEmpty { "Select Year/Sem" },
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(subLvlExpanded) }
                    )
                    ExposedDropdownMenu(
                        expanded = subLvlExpanded,
                        onDismissRequest = { subLvlExpanded = false }) {
                        assignedSubLevels.forEach { lvl ->
                            DropdownMenuItem(text = { Text(lvl) }, onClick = {
                                selectedSubLevel = lvl
                                subLvlExpanded = false
                            })
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                // Subject Dropdown (Teacher's Assigned Subjects)
                var subjExpanded by remember { mutableStateOf(false) }
               // NEW FILTER LOGIC:
                // Logic: Only show subjects that belong to the selected Program and Sub-Level
                val filteredSubjects = workloadList.filter {
                    it["program"] == selectedProgram && it["level"] == selectedSubLevel
                }.mapNotNull { it["assignedSubject"] as? String }.distinct()

                ExposedDropdownMenuBox(
                            expanded = subjExpanded,
                            onExpandedChange = {
                                if (selectedSubLevel.isNotEmpty()) subjExpanded = it
                            }
                        ) {
                            OutlinedTextField(
                                value = selectedSubject.ifEmpty { "Select Subject" },
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Subject") },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth(),
                                enabled = selectedSubLevel.isNotEmpty(), // Disable until class is selected
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(subjExpanded) }
                            )
                        ExposedDropdownMenu(
                            expanded = subjExpanded,
                            onDismissRequest = { subjExpanded = false }
                        ) {
                            if (filteredSubjects.isEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("No subjects for this selection", color = Color.Gray) },
                                    onClick = { subjExpanded = false }
                                )
                            } else {
                                filteredSubjects.forEach { sub ->
                                    DropdownMenuItem(
                                        text = { Text(sub) },
                                        onClick = { selectedSubject = sub; subjExpanded = false }
                                    )
                                }
                            }
                        }
                    }





            Spacer(Modifier.height(16.dp))
                // --- TOTAL MARKS INPUT ---
                var totalMarks by remember { mutableStateOf("100") } // Default to 100
                OutlinedTextField(
                    value = totalMarks,
                    onValueChange = { if (it.all { char -> char.isDigit() }) totalMarks = it },
                    label = { Text("Set Total Marks for this Subject") },
                    modifier = Modifier.fillMaxWidth(),
                    prefix = { Text("Total: ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF047F79),
                        focusedLabelColor = Color(0xFF047F79)
                    )
                )





                Spacer(Modifier.height(16.dp))
                HorizontalDivider()

                // Student List (Scrollable Area)
                Box(modifier = Modifier.weight(1f)) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Color(0xFF047F79))
                    } else if (studentList.isEmpty()) {
                        Text("Select Class & Level to load students", modifier = Modifier.align(Alignment.Center), color = Color.Gray)
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(studentList) { student ->
                                MarkEntryRow(student)
                            }
                        }
                    }
                }

                // 4. Save Button
                Button(
                    onClick = {
                        if (selectedSubject.isNotEmpty()) {
                            saveMidTermMarks(
                                db = db,
                                context = context,
                                students = studentList,
                                program = selectedProgram,
                                subLevel = selectedSubLevel,
                                subject = selectedSubject, // Passed from your existing state
                                totalMarks = totalMarks, // New Parameter
                                teacher = teacherName
                            )
                        } else {
                            val msg = if (selectedSubject.isEmpty()) "Select a subject" else "Define total marks"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = studentList.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3F51B5))
                ) {
                    Text("Upload Marks to Portal")
                }
            }
        }
    }
}
/*
* Saving Logic
* This is the function to handle the batch update to firestore.It creates
* and updates the result document for each student. */
fun saveMidTermMarks(
    db: com.google.firebase.firestore.FirebaseFirestore,
    context: android.content.Context,
    students: List<StudentMarkEntry>,
    program: String,
    subLevel: String,
    subject: String,
    totalMarks: String, // Added Parameter

    teacher: String
) {

    val batch = db.batch()

    students.forEach { student ->
        val docRef = db.collection("mid_term_results")
            .document(program)
            .collection(subLevel)
            .document(student.id)



        val markData = mapOf(
            "subject" to subject,
            "obtainedMarks" to student.obtainedMarks,
            "totalMarks" to totalMarks, // Saved as separate field
            "displayResult" to "${student.obtainedMarks}/$totalMarks", // Formatted for easy UI display
            "teacher" to teacher,
            "timestamp" to com.google.firebase.Timestamp.now()
        )
        batch.set(docRef, mapOf(
            "studentName" to student.name,
            "rollNumber" to student.rollNo,
            "marks" to com.google.firebase.firestore.FieldValue.arrayUnion(markData)
        ), com.google.firebase.firestore.SetOptions.merge())
    }


    batch.commit().addOnSuccessListener {
        Toast.makeText(context, "Marks uploaded successfully", Toast.LENGTH_SHORT).show()
    }.addOnFailureListener { e ->
        Toast.makeText(context, "Failed to upload: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun MarkEntryRow(student: StudentMarkEntry) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(student.name, fontWeight = FontWeight.Bold)
            Text("Roll: ${student.rollNo}", fontSize = 12.sp, color = Color.Gray)
        }
        OutlinedTextField(
            value = student.obtainedMarks,
            onValueChange = { student.obtainedMarks = it },
            label = { Text("Marks") },
            modifier = Modifier.width(80.dp),
            singleLine = true
        )
    }
}

// Updated Data class for the entry UI
class StudentMarkEntry(
    val id: String,
    val name: String,
    val rollNo: String,
    initialMarks: String = ""
) {
    // This allows student.obtainedMarks = newValue and triggers UI recomposition
    var obtainedMarks by mutableStateOf(initialMarks)
}
data class Assignment(
    val id: String = "",    val title: String = "",
    val description: String = "",
    val subject: String = "",
    val className: String = "", // Section/Class assigned to teacher
    val dueDate: String = "",
    val timestamp: com.google.firebase.Timestamp = com.google.firebase.Timestamp.now(),
    val teacherName: String = ""
)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherAssignmentScreen(onBack: () -> Unit) {
    val db = com.google.firebase.Firebase.firestore
    val auth = com.google.firebase.Firebase.auth
    val context = LocalContext.current

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf("") }
    var selectedSection by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf("") }

    val assignedSubjects = remember { mutableStateListOf<String>() }
    val assignedSections = remember { mutableStateListOf<String>() }
    var isLoading by remember { mutableStateOf(false) }
// We store the full maps here to know which subject belongs to which class
    val fullWorkload = remember { mutableStateListOf<Map<String, Any>>() }
// This list will update automatically whenever selectedSection changes
    val filteredSubjects = remember(selectedSection, fullWorkload.size) {
        if (selectedSection.isEmpty()) {
            emptyList<String>()
        } else {
            val prog = selectedSection.substringBefore(" (")
            val lvl = selectedSection.substringAfter("(").substringBefore(")")

            fullWorkload.filter {
                it["program"] == prog && it["level"] == lvl
            }.mapNotNull { it["assignedSubject"] as? String }.distinct()
        }
    }

    // Fetch Teacher's profile for names and assignments
    LaunchedEffect(Unit) {
        val uid = auth.currentUser?.uid ?: return@LaunchedEffect
        isLoading = true
        db.collection("users").document(uid).get().addOnSuccessListener { doc ->
            val workload = doc.get("assignedWorkload") as? List<Map<String, Any>> ?: emptyList()

            fullWorkload.clear()
                fullWorkload.addAll(workload)

                val sections = workload.mapNotNull {
                    val prog = it["program"] as? String ?: ""
                    val lvl = it["level"] as? String ?: ""
                    if (prog.isNotEmpty()) "$prog ($lvl)" else null
                }.distinct()


                assignedSections.clear()
                assignedSections.addAll(sections)
                isLoading = false
            }.addOnFailureListener {
                isLoading = false
                Toast.makeText(context, "Failed to load assignments", Toast.LENGTH_SHORT).show()
            }
        }


    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Post Assignment") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.Default.ArrowBack,
                            null
                        )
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
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Color(0xFF047F79))
            }

            Text(
                "Assignment Details",
                style = MaterialTheme.typography.titleLarge,
                color = Color(0xFF047F79),
                fontWeight = FontWeight.Bold
            )

            // Title Input
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Assignment Title") },
                placeholder = { Text("e.g. Chapter 1 Exercise") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Description Input
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Instructions") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                shape = RoundedCornerShape(12.dp)
            )



            // --- STEP 1: CLASS SELECTION ---
            var secExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = secExpanded,
                onExpandedChange = { secExpanded = it }
            ) {
                OutlinedTextField(
                    value = selectedSection,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Target Class & Semester") },
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(secExpanded) }
                )
                ExposedDropdownMenu(expanded = secExpanded, onDismissRequest = { secExpanded = false }) {
                    assignedSections.forEach { sec ->
                        DropdownMenuItem(
                            text = { Text(sec) },
                            onClick = {
                                selectedSection = sec
                                selectedSubject = "" // Reset subject when class changes
                                secExpanded = false
                            }
                        )
                    }
                }
            }
            // Subject Dropdown
            var subExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = subExpanded,
                onExpandedChange = { if(selectedSection.isNotEmpty()) subExpanded = it }
            ) {
                OutlinedTextField(
                    value = selectedSubject,
                    onValueChange = {},
                    readOnly = true,
                    enabled = selectedSection.isNotEmpty(), // Disable if no class selected
                    label = { Text(if(selectedSection.isEmpty()) "Select Class First" else "Subject") },
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(subExpanded) },
                    shape = RoundedCornerShape(12.dp)
                )
                ExposedDropdownMenu(expanded = subExpanded, onDismissRequest = { subExpanded = false }) {
                    filteredSubjects.forEach { sub ->
                        DropdownMenuItem(
                            text = { Text(sub) },
                            onClick = { selectedSubject = sub; subExpanded = false }
                        )
                    }
                }
            }

            // Due Date
            OutlinedTextField(
                value = dueDate,
                onValueChange = { dueDate = it },
                label = { Text("Due Date") },
                placeholder = { Text("e.g. 30 April 2026") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                trailingIcon = { Icon(Icons.Default.CalendarMonth, null) }
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    if (title.isBlank() || selectedSubject.isBlank() || selectedSection.isBlank()) {
                        Toast.makeText(context, "Please fill all fields", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    isLoading = true
                    // Extract sublevel for the database: "BS IT (Sem 8)" -> className: "BS IT", subLevel: "Sem 8"
                    val progName = selectedSection.substringBefore(" (")
                    val levelName = selectedSection.substringAfter("(").substringBefore(")")

                    val assignment = mapOf(
                        "title" to title,
                        "description" to description,
                        "subject" to selectedSubject,
                        "className" to progName,
                        "subLevel" to levelName, // Inclusion of subLevel logic
                        "dueDate" to dueDate,
                        "teacherName" to (auth.currentUser?.displayName ?: "Teacher"),
                        "teacherId" to (auth.currentUser?.uid ?: ""),
                        "timestamp" to com.google.firebase.Timestamp.now()
                    )

                    db.collection("assignments").add(assignment)
                        .addOnSuccessListener {
                            Toast.makeText(context, "Assignment Posted!", Toast.LENGTH_SHORT).show()
                            isLoading = false // Reset state
                            // --- TRIGGER NOTIFICATION MANUALLY ---
                            // Note: You need to copy your sendPushNotification function to the Teacher Activity
                            sendPushNotification(
                                context = context,
                                title = "New Assignment: $selectedSubject",
                                message = "Task: $title. Due: $dueDate",
                                target = selectedSection, // This sends it to the specific class topic
                                priority = NotificationPriority.HIGH
                            )
                            Toast.makeText(context, "Assignment Posted & Students Notified", Toast.LENGTH_SHORT).show()
                            onBack()

                        }
                        .addOnFailureListener {
                            isLoading = false
                            Toast.makeText(context, "Upload failed", Toast.LENGTH_SHORT).show()
                        }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047F79))
            ) {
                if (isLoading) CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                else Text("Broadcast Assignment")
            }
        }
    }
}
data class ResourceMaterial(
    val id: String = "",
    val title: String = "",
    val subject: String = "",
    val className: String = "",
    val category: String = "", // "Book", "PDF", "Notes", "Picture"
    val fileUrl: String = "",
    val description: String = "",
    val teacherName: String = "",
    val timestamp: Timestamp = Timestamp.now(),
    val subLevel: String
)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherResourceUploadScreen(onBack: () -> Unit) {
    val db = com.google.firebase.Firebase.firestore
    val auth = com.google.firebase.Firebase.auth
    val context = LocalContext.current

    // Form State
    var title by remember { mutableStateOf("") }
    var fileUrl by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("PDF") }
    var selectedSubject by remember { mutableStateOf("") }
    var selectedSection by remember { mutableStateOf("") }

    // Teacher Assignment Data
    val assignedSubjects = remember { mutableStateListOf<String>() }
    val assignedSections = remember { mutableStateListOf<String>() }
    var isUploading by remember { mutableStateOf(false) }
// We store the full maps here to know which subject belongs to which class
    val fullWorkload = remember { mutableStateListOf<Map<String, Any>>() }

    // This list will update automatically whenever selectedSection changes
    val filteredSubjects = remember(selectedSection, fullWorkload.size) {
        if (selectedSection.isEmpty()) {
            emptyList<String>()
        } else {
            val prog = selectedSection.substringBefore(" (")
            val lvl = selectedSection.substringAfter("(").substringBefore(")")

            fullWorkload.filter {
                it["program"] == prog && it["level"] == lvl
            }.mapNotNull { it["assignedSubject"] as? String }.distinct()
        }
    }
    // Fetch Teacher's assigned subjects/sections from their profile
    LaunchedEffect(Unit) {
        val uid = auth.currentUser?.uid ?: return@LaunchedEffect
        db.collection("users").document(uid).get().addOnSuccessListener { doc ->
            val workload = doc.get("assignedWorkload") as? List<Map<String, Any>> ?: emptyList()

            fullWorkload.clear()
            fullWorkload.addAll(workload)

            val sections = workload.mapNotNull {
                val prog = it["program"] as? String ?: ""
                val lvl = it["level"] as? String ?: ""
                if (prog.isNotEmpty()) "$prog ($lvl)" else null
            }.distinct()

            assignedSections.clear()
            assignedSections.addAll(sections)
        }
    }


    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Upload Study Material", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF303F9F),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("General Information", fontWeight = FontWeight.Bold, color = Color(0xFF303F9F))

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Resource Title (e.g. Physics Ch 5 Notes)") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = fileUrl,
                onValueChange = { fileUrl = it },
                label = { Text("File / Drive URL") },
                placeholder = { Text("Paste link here...") },
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = { Icon(Icons.Default.Link, null) }
            )

            Text("Category", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("PDF", "Book", "Notes", "Image").forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) },
                        leadingIcon = if (selectedCategory == cat) {
                            { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Text("Target Audience", fontWeight = FontWeight.Bold, color = Color(0xFF303F9F))



            // Section Selector
            var secExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(expanded = secExpanded, onExpandedChange = { secExpanded = it }) {
                OutlinedTextField(
                    value = selectedSection,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Target Class/Section") },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(secExpanded) }
                )
                ExposedDropdownMenu(expanded = secExpanded, onDismissRequest = { secExpanded = false }) {
                    assignedSections.forEach { sec ->
                        DropdownMenuItem(
                            text = { Text(sec) },
                            onClick = {
                                selectedSection = sec
                                selectedSubject = "" // Reset subject when class changes
                                secExpanded = false
                            }
                        )
                    }
                }
            }
            // Subject Selector
            var subExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(expanded = subExpanded, onExpandedChange = { subExpanded = it }) {
                OutlinedTextField(
                    value = selectedSubject,
                    onValueChange = {},
                    readOnly = true,
                    enabled = selectedSection.isNotEmpty(), // Disable if no class selected
                    label = { Text(if(selectedSection.isEmpty()) "Select Class First" else "Subject") },
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(subExpanded) },
                    shape = RoundedCornerShape(12.dp)
                )
                ExposedDropdownMenu(expanded = subExpanded, onDismissRequest = { subExpanded = false }) {
                    filteredSubjects.forEach { sub ->
                        DropdownMenuItem(
                            text = { Text(sub) },
                            onClick = { selectedSubject = sub; subExpanded = false }
                        )
                    }
                }
            }

            Button(
                onClick = {
                    if (title.isBlank() || fileUrl.isBlank() || selectedSection.isBlank()) {
                        Toast.makeText(context, "Please complete all fields", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    isUploading = true

                    // Split "BS IT (Sem 8)" into "BS IT" and "Sem 8"
                    val cleanClassName = selectedSection.substringBefore(" (")
                    val cleanSubLevel = selectedSection.substringAfter("(").substringBefore(")")

                    val resource = ResourceMaterial(
                        title = title,
                        subject = selectedSubject,
                        className = selectedSection,
                        subLevel = selectedSection,  // e.g., "Sem 1" <--- ADD THIS
                        category = selectedCategory,
                        fileUrl = fileUrl,
                        teacherName = auth.currentUser?.displayName ?: "Faculty Member"
                    )
                    // Add a server timestamp to the map for better sorting on student side
                    val resourceMap = hashMapOf(
                        "title" to title,
                        "subject" to selectedSubject,
                        "className" to cleanClassName,
                        "subLevel" to cleanSubLevel,
                        "category" to selectedCategory,
                        "fileUrl" to fileUrl,
                        "teacherName" to (auth.currentUser?.displayName ?: "Faculty Member"),
                        "teacherId" to (auth.currentUser?.uid ?: ""),
                        "timestamp" to com.google.firebase.Timestamp.now()
                    )


                    db.collection("resources").add(resourceMap)
                        .addOnSuccessListener {
                            isUploading = false
                            Toast.makeText(context, "Resource shared with students!", Toast.LENGTH_LONG).show()

                            // Send Push Notification to the Class
                            sendPushNotification(
                                context = context,
                                title = "New Material: $selectedSubject",
                                message = "A new $selectedCategory has been uploaded for your class.",
                                target = selectedSection,
                                priority = NotificationPriority.MEDIUM
                            )
                            onBack()
                        }
                        .addOnFailureListener {
                            isUploading = false
                            Toast.makeText(context, "Failed to upload", Toast.LENGTH_SHORT).show()
                        }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = !isUploading,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF303F9F))
            )  {
                if (isUploading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                else Text("Upload to Portal")
            }
        }
    }
}




@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherMasterTimetableScreen(
    onBack: () -> Unit
) {
    val db = Firebase.firestore
    val auth = Firebase.auth
    val context = LocalContext.current

    // 1. States
    var selectedDay by remember { mutableStateOf("Monday") }
    val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

    val mySlots = remember { mutableStateListOf<TimetableSlot>() }
    var morningSlots by remember { mutableStateOf(listOf<String>()) }
    var eveningSlots by remember { mutableStateOf(listOf<String>()) }
    var isLoading by remember { mutableStateOf(true) }

    // 2. Sync Dynamic Timings and Teacher's Specific Schedule
    LaunchedEffect(selectedDay) {
        val uid = auth.currentUser?.uid ?: return@LaunchedEffect
        isLoading = true

        // Fetch the Column Headers (Timings) from Config
        db.collection("metadata").document("timetable_config")
            .get().addOnSuccessListener { snapshot ->
                morningSlots = snapshot.get("morningSlots") as? List<String> ?: emptyList()
                eveningSlots = snapshot.get("eveningSlots") as? List<String> ?: emptyList()
            }

        // Fetch only lectures assigned to THIS teacher ID for the selected day
        db.collection("timetables")
            .whereEqualTo("teacherId", uid)
            .whereEqualTo("day", selectedDay)
            .addSnapshotListener { snapshot, _ ->
                mySlots.clear()
                snapshot?.toObjects(TimetableSlot::class.java)?.let {
                    mySlots.addAll(it)
                }
                isLoading = false
            }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("My Teaching Schedule", fontWeight = FontWeight.Bold)
                        Text("Personal Weekly Planner", fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f))
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color(0xFF303F9F),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(Color(0xFFF8F9FA))
        ) {
            // Day Selector (Tabs)
            ScrollableTabRow(
                selectedTabIndex = days.indexOf(selectedDay),
                containerColor = Color.White,
                contentColor = Color(0xFF303F9F),
                edgePadding = 16.dp
            ) {
                days.forEach { day ->
                    Tab(
                        selected = selectedDay == day,
                        onClick = { selectedDay = day },
                        text = { Text(day, fontWeight = FontWeight.Medium) }
                    )
                }
            }

            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF303F9F))
                }
            } else {
                if (mySlots.isEmpty()) {
                    EmptyScheduleUI(selectedDay)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Sort slots by time to keep the list organized
                        val sortedSlots = mySlots.sortedBy { it.timeSlot }

                        items(sortedSlots) { slot ->
                            TeacherTimelineCard(slot)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TeacherTimelineCard(slot: TimetableSlot) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Time Column
            Column(modifier = Modifier.width(90.dp)) {
                Text(
                    text = slot.timeSlot.split(" to ").firstOrNull() ?: "",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color(0xFF303F9F)
                )
                Text(
                    text = "to " + (slot.timeSlot.split(" to ").lastOrNull() ?: ""),
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }

            // Vertical Accent Divider
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(4.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF303F9F))
            )

            Spacer(Modifier.width(16.dp))

            // Class Info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = slot.subjectName,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = Color.Black
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Class, null, modifier = Modifier.size(14.dp), tint = Color.Gray)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${slot.program} - ${slot.subLevel}",
                        fontSize = 14.sp,
                        color = Color.DarkGray
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyScheduleUI(day: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.EventAvailable, null, Modifier.size(64.dp), Color.LightGray)
            Spacer(Modifier.height(8.dp))
            Text("No lectures scheduled for $day", color = Color.Gray)
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherNotificationScreen( onBack: () -> Unit) {
    val db = FirebaseFirestore.getInstance()
    val notifications = remember { mutableStateListOf<NotificationItem>() }
    var isLoading by remember { mutableStateOf(true) }
    val assignedClassesList = remember { mutableStateListOf<String>() }
    // --- NOTIFICATION CHANNEL LOGIC ---
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        // Use android.os.Build to avoid conflict with Icons.Filled.Build
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channelId = "college_alerts"
            val name = "College Alerts"
            val importance = android.app.NotificationManager.IMPORTANCE_HIGH
            val soundUri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)

            // Fix: Build AudioAttributes manually
            val audioAttributes = android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val channel = android.app.NotificationChannel(channelId, name, importance).apply {
                description = "Notifications for faculty"
                enableLights(true)
                enableVibration(true)
                setSound(soundUri, audioAttributes)
            }

            val notificationManager = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    // 1. Fetch Notifications and Subscribe to Topic
    LaunchedEffect(Unit) {
        // Subscribe to FCM Topic to receive background alerts
        com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("teachers")
        com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("all")

        // Real-time listener for the history list
        db.collection("notifications")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, _ ->
                notifications.clear()
                snapshot?.documents?.forEach { doc ->
                    val target = doc.getString("target") ?: "All"

                    // Filter Logic: Show if Global OR if Target matches Child's Class or SubLevel
                    if (target == "Teachers" || target == "All" || assignedClassesList.contains(target)) {
                        val item = doc.toObject(NotificationItem::class.java)?.copy(id = doc.id)
                        if (item != null) notifications.add(item)
                    }
                }
                isLoading = false
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("College Notifications", fontWeight = FontWeight.Bold) },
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
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Color(0xFF1C7269))
            } else if (notifications.isEmpty()) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.NotificationsNone, null, modifier = Modifier.size(64.dp), tint = Color.LightGray)
                    Text("No notifications yet", color = Color.Gray)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(notifications) { item ->
                        TeacherNotificationCard(item)
                    }
                }
            }
        }
    }
}
@Composable
fun TeacherNotificationCard(item: NotificationItem) {
    val dateFormatted = item.timestamp?.let {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(it.toDate())
    } ?: ""

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp)) {
            // Vertical Priority Indicator
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(50.dp)
                    .clip(CircleShape)
                    .background(if (item.priority == "High") Color.Red else Color(0xFF303F9F))
            )
            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    Text(text = dateFormatted, fontSize = 10.sp, color = Color.Gray)
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.DarkGray,
                    lineHeight = 20.sp
                )
            }
        }
    }
}






