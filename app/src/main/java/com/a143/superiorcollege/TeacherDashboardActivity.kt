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
import androidx.compose.foundation.horizontalScroll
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
import com.google.firebase.firestore.SetOptions
import kotlin.io.path.exists
import okhttp3.MediaType
import okhttp3.RequestBody
import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.Firebase
import kotlin.collections.putAll
import kotlin.collections.toMap
// For the Timetable (LazyColumn)
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items

// For the Dashboard Menu (LazyVerticalGrid)
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset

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

    var profileImageUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val profileLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri ->
        profileImageUri = uri
        // Logic to upload to Firebase Storage could go here
    }

    val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    // 1. Fetch Teacher Profile and Check Today's Attendance
    LaunchedEffect(auth.currentUser?.uid) {
        auth.currentUser?.uid?.let { uid ->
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
        // --- ADD THIS BRANCH ---
        "ExamMarks" -> {
            ExamMarksScreen(onBack = { currentScreen = "Dashboard" })
        }

        "Assignments" -> {
            TeacherAssignmentScreen(onBack = { currentScreen = "Dashboard" })
        }

        "UploadResources" -> TeacherResourceUploadScreen(onBack = { currentScreen = "Dashboard" })
        "Timetable" -> {
            TeacherMasterTimetableScreen(
                onBack = { currentScreen = "Dashboard" },
                onViewHistory = { sectionName: String -> // 1. Added explicit String type
                    selectedSection = sectionName        // 2. IMPORTANT: Save the section name here
                    currentScreen = "TimetableHistory"   // 3. Then navigate
                }
            )
        }
        "TimetableHistory" -> {
            TeacherTimetableHistoryScreen(
                assignedSections = selectedSection, // Or whichever state holds the section string
                onBack = { currentScreen = "Timetable" }
            )
        }

        else -> {

            // UI Theme: Indigo/Blue for Teachers
            val primaryColor = Color(0xFF303F9F)
            val secondaryColor = Color(0xFF3F51B5)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF5F5F5))
            ){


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
                ){
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row( modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically) {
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
                                    contentColor = if (hasMarkedToday) Color.White else Color(0xFF303F9F)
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
                                Text(if (hasMarkedToday) "Checked In" else "Check In",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold)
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
                            TeacherStatCardSmall("Status", if(hasMarkedToday) "Present" else "Pending", Modifier.weight(1f))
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
                    TeacherStatCard("Total Classes", "4", Modifier.weight(1f))
                    TeacherStatCard("Students", "180", Modifier.weight(1f))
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
                    TeacherModule("Messages", Icons.Default.Email, Color(0xFFE91E63)),
                    TeacherModule("Logout", Icons.Default.ExitToApp, Color(0xFF607D8B)),
                    TeacherModule("Upload Resources", Icons.Default.Upload, Color(0xFF3F51B5))
                )

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(teacherModules) { module ->
                        // Corrected TeacherCard call
                        TeacherCard(
                            module = module,
                            auth = auth,
                            context = context,
                            onModuleClick = {
                                when (module.title ) {
                                    "Attendance" -> currentScreen = "Attendance"
                                    "Exam Marks" ->{
                                        // Navigate to the Exam Marks entry screen
                                        currentScreen = "ExamMarks"
                                    }
                                    "Assignments" -> currentScreen = "Assignments" // Added this
                                    "Upload Resources" -> currentScreen = "UploadResources"
                                    "Timetable" -> currentScreen = "Timetable"

                                    // Add other modules as you implement them

                                }
                            }
                        )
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
                    context.startActivity(Intent(context, SignInActivity::class.java))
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 1. Selection States
    var selectedShift by remember { mutableStateOf("Morning") }
    var selectedClass by remember { mutableStateOf("") }
    var selectedSection by remember { mutableStateOf("A") }

    // just for test the monthly summary module in AdminAttendance Activity
    // --- ADD DATE PICKER STATES HERE ---
    val datePickerState = rememberDatePickerState()
    var showDatePicker by remember { mutableStateOf(false) }
    var selectedDateText by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())) }

    val morningClasses = listOf("FSc Pre-Medical", "FSc Pre-Engineering", "ICS", "FA", "BSc","FA IT","ADS")
    val eveningClasses = listOf("BS IT",  "BBA", "BS English", "BS Zoology", "BS Psycology")
    val currentClassList = if (selectedShift == "Morning") morningClasses else eveningClasses

    // 2. Attendance States
    val studentList = remember { mutableStateListOf<AttendanceRecord>() }
    var isLoading by remember { mutableStateOf(false) }
    var isListVisible by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mark Attendance", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
                }
            )
        },

        bottomBar = {
            Column(modifier = Modifier.background(Color.White)) { // Wrap in Column to stack

                if (isListVisible && studentList.isNotEmpty()) {
                Button(
                    onClick = {
                        globalSaveAttendance(
                            context = context,
                            className = selectedClass,
                            records = studentList.toList(),
                            date = selectedDateText // Update the function signature to accept this
                        )

                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF303F9F))
                ) {
                    Text("Submit Attendance for $selectedClass", color = Color.White)
                }

            }
                // Add the View Reports button below the Submit button

                OutlinedButton(
                    onClick = { OnViewAttendanceReportsClick() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF303F9F))
                ) {
                    Text("View Attendance Reports", color = Color(0xFF303F9F))
                }
           }
        }
    ) { padding ->
        Column(modifier = Modifier
            .padding(padding)
            .fillMaxSize()) {
            // FILTER SECTION
            Card(modifier = Modifier.padding(16.dp), elevation = CardDefaults.cardElevation(2.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Morning", "Evening").forEach { shift ->
                            FilterChip(
                                selected = selectedShift == shift,
                                onClick = { selectedShift = shift; selectedClass = ""; isListVisible = false },
                                label = { Text(shift) }
                            )
                        }
                    }

                    // Class Dropdown
                    var expanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                        OutlinedTextField(
                            value = selectedClass.ifEmpty { "Select Class" },
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            currentClassList.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item) },
                                    onClick = { selectedClass = item; expanded = false; isListVisible = false }
                                )
                            }

                        }
                    }
                    // ---- For Testing ----
                    // --- ADD DATE SELECTION BUTTON ---
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.DateRange, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Marking Date: $selectedDateText")
                    }

                    Button(
                        onClick = {

                            studentList.clear() // Clear existing list before loading new data
                            isLoading = true
                            isListVisible = true
                            db.collection("users")
                                .whereEqualTo("userType", "Student")
                                .whereEqualTo("shift", selectedShift)
                                .whereEqualTo("className", selectedClass)
                                .get()
                                .addOnSuccessListener { snapshot ->
                                    studentList.clear()
                                    val fetched = snapshot.documents.map { doc ->
                                        AttendanceRecord(
                                            studentId = doc.id,
                                           studentName = doc.getString("name") ?: "Unknown",
                                            rollNumber = doc.getString("rollNumber") ?: "-",
                                            status = "PRESENT"
                                        )
                                    }
                                    if (fetched.isEmpty()) {
                                        Toast.makeText(context, "No students found in $selectedClass ($selectedShift)", Toast.LENGTH_SHORT).show()
                                    }
                                    studentList.addAll(fetched)
                                    isLoading = false
                                }
                        },
                        enabled = selectedClass.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Load Student List")
                    }
                }
            }

            // STUDENT LIST
            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp))
            } else if (isListVisible) {
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
                    items(studentList) { student ->
                        AttendanceItem(student) { newStatus ->
                            val index = studentList.indexOf(student)
                            if (index != -1) studentList[index] = student.copy(status = newStatus)
                        }
                    }
                }
            }

        }

    }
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
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun AttendanceItem(student: AttendanceRecord, onStatusChange: (String) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(student.studentName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Roll No: ${student.rollNumber}", fontSize = 12.sp, color = Color.Gray)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceReportScreen(onBack: () -> Unit) {
    val db = com.google.firebase.Firebase.firestore
    val context = LocalContext.current

    // Default to today's date in yyyy-MM-dd format
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    var selectedDateText by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())) }
    var selectedClass by remember { mutableStateOf("") }
    val attendanceRecords = remember { mutableStateListOf<AttendanceRecord>() }
    var isLoading by remember { mutableStateOf(false) }

    val classes = listOf("FSc Pre-Medical", "ICS", "BS IT", "BSCS", "BBA") // Add your full list here

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Attendance Records") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier
            .padding(padding)
            .padding(16.dp)) {

            // 1. Filter Section
            Text("Filter by Class & Date", fontWeight = FontWeight.Bold, color = Color.Gray)

            var expanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                OutlinedTextField(
                    value = selectedClass.ifEmpty { "Select Class" },
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    classes.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(item) },
                            onClick = { selectedClass = item; expanded = false }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 2. THE VIEW BUTTON (Missing in your query)
            Button(
                onClick = {
                    if (selectedClass.isEmpty()) {
                        Toast.makeText(context, "Please select a class", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    isLoading = true
                    db.collection("attendance")
                        .document(selectedDateText)
                        .collection(selectedClass)
                        .get()
                        .addOnSuccessListener { snapshot ->
                            attendanceRecords.clear()
                            val fetched = snapshot.documents.map { doc ->
                                AttendanceRecord(
                                    studentId = doc.id,
                                    studentName = doc.getString("studentName") ?: "Unknown",
                                    rollNumber = doc.getString("rollNumber") ?: "-",
                                    status = doc.getString("status") ?: "PRESENT"
                                )
                            }
                            attendanceRecords.addAll(fetched)
                            isLoading = false
                            if (fetched.isEmpty()) Toast.makeText(context, "No records found", Toast.LENGTH_SHORT).show()
                        }
                        .addOnFailureListener {
                            isLoading = false
                            Toast.makeText(context, "Error fetching data", Toast.LENGTH_SHORT).show()
                        }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047F79))
            ) {
                Text("View Attendance Record")
            }

            Divider(modifier = Modifier.padding(vertical = 16.dp))

            // 3. Results List
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(attendanceRecords) { record ->
                        AttendanceReportItem(record)
                    }
                }
            }
        }
    }
}

@Composable
fun AttendanceReportItem(record: AttendanceRecord) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(record.studentName, fontWeight = FontWeight.Bold)
                Text("Roll No: ${record.rollNumber}", fontSize = 12.sp, color = Color.Gray)
            }
            Text(
                text = record.status,
                color = if (record.status == "PRESENT") Color(0xFF4CAF50) else Color.Red,
                fontWeight = FontWeight.Black
            )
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


    // Teacher's Assigned Data from Firestore
    val assignedSubjects = remember { mutableStateListOf<String>() }
    val assignedSections = remember { mutableStateListOf<String>() }

    // Selection States
    var selectedSection by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf("") }
    var selectedShift by remember { mutableStateOf("Morning") }
    var selectedClass by remember { mutableStateOf("") }
    var subjectName by remember { mutableStateOf("") }
    var totalMarks by remember { mutableStateOf("50") }

    // Students and Marks State
    val studentList = remember { mutableStateListOf<StudentMarkEntry>() }
    var isLoading by remember { mutableStateOf(false) }
    var isFetchingAssignments by remember { mutableStateOf(true) }


    // 1. Fetch Teacher Assignments on Load
    LaunchedEffect(Unit) {
        val uid = auth.currentUser?.uid
        if (uid != null) {
            db.collection("users").document(uid).get()
                .addOnSuccessListener { doc ->
                    val subjects = doc.get("assignedSubjects") as? List<String> ?: emptyList()
                    val sections = doc.get("assignedSections") as? List<String> ?: emptyList()
                    assignedSubjects.addAll(subjects)
                    assignedSections.addAll(sections)
                    isFetchingAssignments = false
                }
                .addOnFailureListener {
                    isFetchingAssignments = false
                    Toast.makeText(context, "Failed to load assignments", Toast.LENGTH_SHORT).show()
                }
        }
    }
    LaunchedEffect(selectedSection) {
        if (selectedSection.isNotEmpty()) {
            isLoading = true
            db.collection("users")
                .whereEqualTo("userType", "Student")
                .whereEqualTo("className", selectedSection) // Matches the assigned section name
                .get()
                .addOnSuccessListener { snapshot ->
                    studentList.clear()
                    val fetched = snapshot.documents.map { doc ->
                        StudentMarkEntry(
                            id = doc.id,
                            name = doc.getString("name") ?: "",
                            rollNo = doc.getString("rollNumber") ?: ""
                        )
                    }
                    studentList.addAll(fetched)
                    isLoading = false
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
                CircularProgressIndicator()
            }
        } else {
            Column(modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)) {

                // --- ASSIGNED SUBJECT DROPDOWN ---
                Text("Select Assigned Subject", style = MaterialTheme.typography.labelMedium)
                var subExpanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = subExpanded,
                    onExpandedChange = { subExpanded = it }) {
                    OutlinedTextField(
                        value = selectedSubject,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Subject") },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(subExpanded) }
                    )
                    ExposedDropdownMenu(
                        expanded = subExpanded,
                        onDismissRequest = { subExpanded = false }) {
                        assignedSubjects.forEach { sub ->
                            DropdownMenuItem(
                                text = { Text(sub) },
                                onClick = { selectedSubject = sub; subExpanded = false }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                // --- ASSIGNED SECTION DROPDOWN ---
                Text("Select Assigned Class/Section", style = MaterialTheme.typography.labelMedium)
                var secExpanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = secExpanded,
                    onExpandedChange = { secExpanded = it }) {
                    OutlinedTextField(
                        value = selectedSection,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Class") },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(secExpanded) }
                    )
                    ExposedDropdownMenu(
                        expanded = secExpanded,
                        onDismissRequest = { secExpanded = false }) {
                        assignedSections.forEach { sec ->
                            DropdownMenuItem(
                                text = { Text(sec) },
                                onClick = { selectedSection = sec; secExpanded = false }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // 3. Student Marks List
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(studentList) { student ->
                            MarkEntryRow(student)
                        }
                    }
                }


                // 4. Save Button
                Button(
                    onClick = {
                        if (selectedSubject.isEmpty() || selectedSection.isEmpty()) {
                            Toast.makeText(context, "Select Subject and Class", Toast.LENGTH_SHORT)
                                .show()
                            return@Button
                        }
                        saveMidTermMarks(
                            context,
                            selectedSection,
                            selectedSubject,
                            totalMarks,
                            studentList
                        )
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
    context: android.content.Context,
    className: String,
    subject: String,
    total: String,
    records: List<StudentMarkEntry>
) {
    val db = com.google.firebase.Firebase.firestore
    val batch = db.batch()

    records.forEach { record ->
        // Logic: Path uses className (Section) and a dynamic sub-collection
        // For simplicity, we use "MidTermResults" as the sub-collection
        val docRef = db.collection("mid_term_results")
            .document(className)
            .collection("records") // A generic sub-collection for all results
            .document(record.id)

        val markData = mapOf(
            "subjectName" to subject,
            "obtainedMarks" to (record.obtainedMarks.toIntOrNull() ?: 0),
            "totalMarks" to (total.toIntOrNull() ?: 50)
        )

        // Using set with Merge + arrayUnion is safer than update
        batch.set(docRef, mapOf(
            "marks" to FieldValue.arrayUnion(markData),
            "studentName" to record.name,
            "rollNumber" to record.rollNo,
            "status" to "Active"
        ), SetOptions.merge())
    }

    batch.commit().addOnSuccessListener {
        Toast.makeText(context, "Marks for $subject uploaded to $className!", Toast.LENGTH_LONG).show()
        // Optional: Reset fields or navigate back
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

// Data class for the entry UI
class StudentMarkEntry(
    val id: String,
    val name: String,
    val rollNo: String,
    initialMarks: String = ""
) {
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

    // Fetch Teacher's profile for names and assignments
    LaunchedEffect(Unit) {
        val uid = auth.currentUser?.uid
        if (uid != null) {
            db.collection("users").document(uid).get().addOnSuccessListener { doc ->
                val subjects = doc.get("assignedSubjects") as? List<String> ?: emptyList()
                val sections = doc.get("assignedSections") as? List<String> ?: emptyList()
                assignedSubjects.addAll(subjects)
                assignedSections.addAll(sections)
            }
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
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Assignment Details",
                style = MaterialTheme.typography.headlineSmall,
                color = Color(0xFF047F79)
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Assignment Title (e.g. Ch#1 Exercise)") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Instructions/Description") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )

            // Subject Dropdown
            var subExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = subExpanded,
                onExpandedChange = { subExpanded = it }) {
                OutlinedTextField(
                    value = selectedSubject,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Select Subject") },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(subExpanded) }
                )
                ExposedDropdownMenu(
                    expanded = subExpanded,
                    onDismissRequest = { subExpanded = false }) {
                    assignedSubjects.forEach { sub ->
                        DropdownMenuItem(
                            text = { Text(sub) },
                            onClick = { selectedSubject = sub; subExpanded = false })
                    }
                }
            }

            // Class/Section Dropdown
            var secExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = secExpanded,
                onExpandedChange = { secExpanded = it }) {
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
                ExposedDropdownMenu(
                    expanded = secExpanded,
                    onDismissRequest = { secExpanded = false }) {
                    assignedSections.forEach { sec ->
                        DropdownMenuItem(
                            text = { Text(sec) },
                            onClick = { selectedSection = sec; secExpanded = false })
                    }
                }
            }

            OutlinedTextField(
                value = dueDate,
                onValueChange = { dueDate = it },
                label = { Text("Due Date (e.g. 30 March 2026)") },
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = { Icon(Icons.Default.DateRange, null) }
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (title.isBlank() || selectedSubject.isBlank() || selectedSection.isBlank()) {
                        Toast.makeText(context, "Please fill all fields", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    isLoading = true
                    val assignment = Assignment(
                        title = title,
                        description = description,
                        subject = selectedSubject,
                        className = selectedSection,
                        dueDate = dueDate,
                        teacherName = auth.currentUser?.displayName ?: "Teacher"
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
    val timestamp: com.google.firebase.Timestamp = com.google.firebase.Timestamp.now()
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

    // Fetch Teacher's assigned subjects/sections from their profile
    LaunchedEffect(Unit) {
        auth.currentUser?.uid?.let { uid ->
            db.collection("users").document(uid).get().addOnSuccessListener { doc ->
                (doc.get("assignedSubjects") as? List<String>)?.let { assignedSubjects.addAll(it) }
                (doc.get("assignedSections") as? List<String>)?.let { assignedSections.addAll(it) }
            }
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

            // Subject Selector
            var subExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(expanded = subExpanded, onExpandedChange = { subExpanded = it }) {
                OutlinedTextField(
                    value = selectedSubject,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Subject") },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(subExpanded) }
                )
                ExposedDropdownMenu(expanded = subExpanded, onDismissRequest = { subExpanded = false }) {
                    assignedSubjects.forEach { sub ->
                        DropdownMenuItem(
                            text = { Text(sub) },
                            onClick = { selectedSubject = sub; subExpanded = false }
                        )
                    }
                }
            }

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
                            onClick = { selectedSection = sec; secExpanded = false }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (title.isBlank() || fileUrl.isBlank() || selectedSection.isBlank()) {
                        Toast.makeText(context, "Please complete all fields", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    isUploading = true

                    val resource = ResourceMaterial(
                        title = title,
                        subject = selectedSubject,
                        className = selectedSection,
                        category = selectedCategory,
                        fileUrl = fileUrl,
                        teacherName = auth.currentUser?.displayName ?: "Faculty Member"
                    )

                    db.collection("resources").add(resource)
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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                enabled = !isUploading,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF303F9F))
            ) {
                if (isUploading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                else Text("Upload to Portal")
            }
        }
    }
}
// --- MASTER TIMETABLE DATA MODELS ---
data class LectureSlot(
    val subject: String = "",
    val teacherName: String = "",
    val timeRange: String = "" // Added to make timing editable
)

data class DayTimetable(
    val day: String = "",
    val className: String = "",
    val lastUpdatedBy: String = "",
    val slots: Map<String, LectureSlot> = emptyMap()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherMasterTimetableScreen(
    onBack: () -> Unit,
    onViewHistory: (String) -> Unit // Add this parameter
     ) {
    val db = Firebase.firestore
    val auth = Firebase.auth
    val context = LocalContext.current

    var selectedSection by remember { mutableStateOf("") }
    var selectedDay by remember { mutableStateOf("Monday") }
    var isIncharge by remember { mutableStateOf(false) }
    var teacherFullName by remember { mutableStateOf("") }

    // List to store all sections the teacher is in charge of
    val assignedSectionsList = remember { mutableStateListOf<String>() }
    var sectionDropdownExpanded by remember { mutableStateOf(false) }

    // State for the 7 periods (including break)
    val slotsState = remember { mutableStateMapOf<String, LectureSlot>() }
    var isLoading by remember { mutableStateOf(false) }

    // Default timings to use if no data exists in Firestore
    val defaultTimings = listOf("08:30-09:15", "09:15-10:00", "10:00-10:45", "10:45-11:15", "11:15-12:00", "12:00-12:45", "12:45-01:30")

    // Logic: Verify if user is an Incharge
    LaunchedEffect(Unit) {
        auth.currentUser?.uid?.let { uid ->
            db.collection("users").document(uid).get().addOnSuccessListener { doc ->
                // Check if this teacher is an incharge
                isIncharge = doc.getBoolean("isClassIncharge") ?: false

                // 2. Access the Array "assignedSections" safely
                val sections = doc.get("assignedSections") as? List<String>
                // 3. Assign the first item of the array to your selectedSection String
                if (!sections.isNullOrEmpty()) {
                    assignedSectionsList.clear()
                    assignedSectionsList.addAll(sections)
                    // Default to the first one
                    if (selectedSection.isEmpty()) {
                        selectedSection = sections[0]
                    }
                }
                teacherFullName = doc.getString("name") ?: "Incharge"

                if (!isIncharge || selectedSection.isEmpty()) {
                    Toast.makeText(context, "Access Denied:  You are not assigned as a Class Incharge", Toast.LENGTH_LONG).show()
                    onBack()
                }
            }
        }
    }

    // 2. Fetch data whenever Day OR Section changes
    LaunchedEffect(selectedDay, selectedSection) {
        if (selectedSection.isNotEmpty()) {
            db.collection("global_timetables")
                .document("${selectedSection}_$selectedDay")
                .get()
                .addOnSuccessListener { doc ->
                    val data = doc.toObject(DayTimetable::class.java)
                    slotsState.clear()
                    if (data?.slots != null && data.slots.isNotEmpty()) {
                        slotsState.putAll(data.slots)
                    } else {
                        // Populate with default timings if new day/section
                        defaultTimings.forEachIndexed { index, time ->
                            val key = "Period_${index + 1}"
                            slotsState[key] = LectureSlot(timeRange = time)
                        }
                    }
                }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Master Class Planner", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } },
                actions = {
                    // ADD THIS ACTION BUTTON
                    IconButton(onClick =  { onViewHistory(selectedSection) }) {
                        Icon(
                            Icons.Default.History,
                            contentDescription = "View History",
                            tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color(0xFF303F9F),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(modifier = Modifier
            .padding(padding)
            .fillMaxSize()
            .background(Color(0xFFF8F9FA))) {
            // --- SECTION SELECTOR (New for Multiple Sections) ---
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(2.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = sectionDropdownExpanded,
                    onExpandedChange = { sectionDropdownExpanded = it },
                    modifier = Modifier.padding(8.dp)
                ) {
                    OutlinedTextField(
                        value = selectedSection,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Managing Section") },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(sectionDropdownExpanded) },
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF303F9F))
                    )
                    ExposedDropdownMenu(
                        expanded = sectionDropdownExpanded,
                        onDismissRequest = { sectionDropdownExpanded = false }
                    ) {
                        assignedSectionsList.forEach { section ->
                            DropdownMenuItem(
                                text = { Text(section) },
                                onClick = {
                                    selectedSection = section
                                    sectionDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Day Selector Tabs
            val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
            ScrollableTabRow(
                selectedTabIndex = days.indexOf(selectedDay),
                edgePadding = 16.dp,
                containerColor = Color.White,
                contentColor = Color(0xFF303F9F)
            ) {
                days.forEach { d -> Tab(selected = selectedDay == d, onClick = { selectedDay = d }, text = { Text(d) }) }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp)
            ) {
                // We use 7 items to account for the 6 periods + 1 break
                items(7) { index ->
                    val periodIdx = index + 1
                    val slotKey = "Period_$periodIdx"
                    val currentData = slotsState[slotKey] ?: LectureSlot()

                    if (index == 3) { // Tea Break Logic
                        BreakInputCard(
                            timeRange = currentData.timeRange,
                            onTimeChange = { slotsState[slotKey] = currentData.copy(timeRange = it) }
                        )
                    } else {
                        val displayNum = if (index > 3) index else periodIdx
                        PeriodInputCard(
                            periodNumber = displayNum,
                            timeRange = currentData.timeRange,
                            subject = currentData.subject,
                            teacher = currentData.teacherName,
                            onTimeChange = { slotsState[slotKey] = currentData.copy(timeRange = it) },
                            onSubjectChange = { slotsState[slotKey] = currentData.copy(subject = it) },
                            onTeacherChange = { slotsState[slotKey] = currentData.copy(teacherName = it) }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            Button(
                onClick = {
                        if (selectedSection.isEmpty()) return@Button
                        isLoading = true
                        val master = DayTimetable(selectedDay, selectedSection, teacherFullName, slotsState.toMap())


                    // 1. Update the Master Plan
                        db.collection("global_timetables")
                            .document("${selectedSection}_$selectedDay")
                            .set(master)
                            .addOnSuccessListener {
                                // 2. LOG THE HISTORY (New Logic)
                                val historyEntry = hashMapOf(
                                    "className" to selectedSection,
                                    "day" to selectedDay,
                                    "updatedBy" to teacherFullName,
                                    "timestamp" to com.google.firebase.Timestamp.now(),
                                    "action" to "Routine Updated",
                                    // ADD THIS LINE to save the lecture details into history
                                    "slots" to slotsState.toMap()
                                )
                                db.collection("timetable_history").add(historyEntry)

                                isLoading = false
                                Toast.makeText(context, "Monthly Routine Synced & Logged!", Toast.LENGTH_SHORT).show()

                                // 3. SEND NOTIFICATION ON SUCCESS
                                sendPushNotification(
                                    context = context,
                                    title = "Timetable Updated: $selectedSection",
                                    message = "The routine for $selectedDay has been updated by the Incharge.",
                                    target = selectedSection,
                                    priority = NotificationPriority.HIGH
                                )
                            }
                            .addOnFailureListener {
                                isLoading = false
                                Toast.makeText(context, "Failed to sync", Toast.LENGTH_SHORT).show()
                            }

                    },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF303F9F))
            ) {
                if (isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                else Text("SAVE MONTHLY PLAN")
            }
        }
    }
}
@Composable
fun PeriodInputCard(
    periodNumber: Int,
    timeRange: String,
    subject: String,
    teacher: String,
    onTimeChange: (String) -> Unit,
    onSubjectChange: (String) -> Unit,
    onTeacherChange: (String) -> Unit
){
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(40.dp)) {
                Text("$periodNumber", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = Color(0xFF303F9F))
                Text("Pd", fontSize = 10.sp, color = Color.Gray)
            }

            VerticalDivider(modifier = Modifier
                .padding(horizontal = 12.dp)
                .height(60.dp), thickness = 1.dp, color = Color.LightGray.copy(0.5f))

            Column(modifier = Modifier.weight(1f)) {
                // Editable Timing Field
                TextField(
                    value = timeRange,
                    onValueChange = onTimeChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    textStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF303F9F)),
                    colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
                )

                TextField(
                    value = subject,
                    onValueChange = onSubjectChange,
                    placeholder = { Text("Subject Name") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
                )
                TextField(
                    value = teacher,
                    onValueChange = onTeacherChange,
                    placeholder = { Text("Teacher Name") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
                )
            }
            // 2. DELETE/CLEAR BUTTON FOR FREE PERIOD
            IconButton(onClick = {
                onSubjectChange("")
                onTeacherChange("")
            }) {
                Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Period", tint = Color.Red.copy(alpha = 0.6f))
            }
        }
    }
}


@Composable
fun BreakInputCard(timeRange: String, onTimeChange: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF9C4))
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text("TEA BREAK: ", fontWeight = FontWeight.Bold, color = Color(0xFFFBC02D))
            BasicTextField(
                value = timeRange,
                onValueChange = onTimeChange,
                textStyle = TextStyle(fontWeight = FontWeight.Bold, color = Color(0xFFFBC02D))
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherTimetableHistoryScreen(assignedSections: String, onBack: () -> Unit) {
    val db = Firebase.firestore
    var selectedDay by remember { mutableStateOf("Monday") }
    val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

    // State to hold the day's routine (Using the same logic as Student screen)
    var dayRoutine by remember { mutableStateOf<DayTimetable?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(selectedDay, assignedSections) {
        if (assignedSections.isNotEmpty()) {
            isLoading = true

            // LOGIC: Fetch the latest history record for this class and day
            db.collection("global_timetables ")
                .whereEqualTo("className", assignedSections)
                .whereEqualTo("day", selectedDay)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(1)
                .addSnapshotListener { snapshot, e ->
                    if (e == null && snapshot != null && !snapshot.isEmpty) {
                        // Map the Firestore document to the DayTimetable object
                        dayRoutine = snapshot.documents[0].toObject(DayTimetable::class.java)
                    } else {
                        dayRoutine = null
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
                        Text("Class Routine History", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(assignedSections, fontSize = 12.sp, color = Color.Gray)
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
        Column(modifier = Modifier.padding(padding).fillMaxSize().background(Color(0xFFF1F3F4))) {

            // Day Selector (Tabs) - Same as Student Screen
            ScrollableTabRow(
                selectedTabIndex = days.indexOf(selectedDay),
                edgePadding = 16.dp,
                containerColor = Color.White,
                contentColor = Color(0xFF00695C),
                indicator = { tabPositions ->
                    if (days.indexOf(selectedDay) < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            // Use the extension function here
                            modifier = Modifier.tabIndicatorOffset(tabPositions[days.indexOf(selectedDay)]),
                            color = Color(0xFF00695C)
                        )
                    }
                }

            ) {
                days.forEach { day ->
                    Tab(
                        selected = selectedDay == day,
                        onClick = { selectedDay = day },
                        text = { Text(day, fontSize = 13.sp) }
                    )
                }
            }

            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF00695C))
                }
            } else if (dayRoutine == null || dayRoutine?.slots?.isEmpty() == true) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No history found for $selectedDay", color = Color.Gray)
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp)) {
                    item {
                        Text(
                            "Last Updated By: ${dayRoutine?.lastUpdatedBy ?: "Unknown"}",
                            fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    // Loop through 7 slots (Periods 1-3, Break, Periods 4-6)
                    items(7) { index ->
                        val periodNumber = index + 1
                        val slotKey = if (index == 3) "Tea_Break" else "Period_$periodNumber"
                        val lecture = dayRoutine?.slots?.get(slotKey)

                        if (index == 3) {
                            BreakCard(lecture?.timeRange ?: "10:45 - 11:15")
                        } else {
                            if (lecture != null && !lecture.subject.isNullOrBlank()) {
                                // Adjusting period number display to account for break
                                val displayNum = if (index > 3) index else periodNumber
                                StudentPeriodCard(number = displayNum, lecture = lecture)
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

