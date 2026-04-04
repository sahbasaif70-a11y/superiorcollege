package com.a143.superiorcollege

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.forEach
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.isEmpty
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.size
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.a143.superiorcollege.ui.theme.SuperiorCollegeTheme
import com.google.firebase.firestore.firestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Represents a single student's attendance status for a class

// An enum for clear status representation
enum class AttendanceStatus {
    PRESENT, ABSENT, LEAVE
}



// 2. Define the Data Class (This is what fixes the 'studentName' error)
data class AttendanceRecord(
    val studentId: String = "",
    val studentName: String = "",
    val rollNumber: String = "",
    val status: String = "",
    val semester: String = "",
    val section: String = "",
    // Add these for the Monthly Summary view
    val totalPresent: Int = 0,
    val totalAbsent: Int = 0,
    val slotsFilled: Int = 0, // New field to track the 30 slots
    // Add this to store the monthly map: e.g., {"01": "PRESENT", "02": "ABSENT"}
    val statusMap: Map<String, String> = emptyMap()


)



class AdminAttendanceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SuperiorCollegeTheme {
                val navController = rememberNavController()
                NavHost(navController = navController, startDestination = "dashboard") {
                    composable("dashboard") {
                        AttendanceDashboardScreen(navController, onBackClick = { finish() })
                    }
                    composable("list/{program}/{semester}/{section}/{date}") { backStackEntry ->
                        val program = backStackEntry.arguments?.getString("program") ?: ""
                        val section = backStackEntry.arguments?.getString("section") ?: ""
                        val date = backStackEntry.arguments?.getString("date") ?: ""
                        val semester = backStackEntry.arguments?.getString("semester") ?: ""

                        // Open the List Screen with all 5 pieces of info
                        AttendanceListScreen( navController = navController,
                            program = program,
                            semester = semester,
                            section = section,
                            date = date)//semester, section

                    }
                    composable("reports") {
                        AttendanceReportsScreen(navController)
                    }

                }
            }
        }
    }
}



@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceDashboardScreen(navController: NavController, onBackClick: () -> Unit) {
    val context = LocalContext.current
    val db = com.google.firebase.Firebase.firestore
    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState()

    // --- TAB STATE ---
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Students", "Faculty")

    // --- SHARED STATES ---
    var selectedShift by remember { mutableStateOf("Morning") }
    var selectedProgram by remember { mutableStateOf("") }
    var selectedReportType by remember { mutableStateOf("Daily") } // Daily or Monthly
    var monthlyMonth by remember { mutableStateOf("January") }
    var selectedDateText by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())) }

    // --- FACULTY STATES ---
    var selectedFacultyReportType by remember { mutableStateOf("Daily") }
    val facultyRecords = remember { mutableStateListOf<AttendanceRecord>() }
    var selectedDept by remember { mutableStateOf("All Departments") }
    val departments = listOf("All Departments", "Computer Science", "Biology", "Mathematics", "Commerce")

    var showRegisterForm by remember { mutableStateOf(false) }

    val attendanceRecords = remember { mutableStateListOf<AttendanceRecord>() }
    var isLoading by remember { mutableStateOf(false) }

    // Constants
    val shifts = listOf("Morning", "Evening")
    val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    val morningPrograms = listOf("FSc Pre-Medical", "FSc Pre-Engineering", "ICS", "I.Com", "BSc", "ADS", "FA", "FA-IT")
    val eveningPrograms = listOf("BS IT", "BS English", "BS Zoology", "BS Psychology", "BBA")
    val currentPrograms = if (selectedShift == "Morning") morningPrograms else eveningPrograms
    // --- DATE PICKER DIALOG ---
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Attendance Management", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) { Icon(Icons.Default.ArrowBack, "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF047F79), titleContentColor = Color.White, navigationIconContentColor = Color.White)
            )
        }
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues).fillMaxSize()) {

            // 1. TABS
            TabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = Color.White,
                contentColor = Color(0xFF047F79)
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = { Text(title) }
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedTabIndex == 0) {
                    // --- STUDENT TAB ---
                    Text(
                        "Student Reports",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFF047F79)
                    )

                    // Report Type Dropdown
                    StatelessFilterDropdown(
                        label = "Report Type",
                        options = listOf("Daily", "Monthly"),
                        selectedText = selectedReportType
                    ) {
                        selectedReportType = it
                        attendanceRecords.clear() // Clear list when switching types
                    }

                    // Shift Selection
                    StatelessFilterDropdown(
                        label = "Shift",
                        options = shifts,
                        selectedText = selectedShift
                    ) {
                        selectedShift = it
                    }

                    // Program Selection
                    StatelessFilterDropdown(
                        label = "Program/Class",
                        options = currentPrograms,
                        selectedText = selectedProgram
                    ) {
                        selectedProgram = it
                    }

                    if (selectedReportType == "Daily") {
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.DateRange, null, Modifier.padding(end = 8.dp))
                            Text("Date: $selectedDateText")
                        }
                    } else {
                        StatelessFilterDropdown(
                            label = "Select Month",
                            options = months,
                            selectedText = monthlyMonth
                        ) {

                            monthlyMonth = it

                        }
                    }

                    Button(
                        onClick = {
                            // Trigger the fetching logic based on selectedReportType
                            // (Use the loop logic for daily data aggregation discussed previously)
                            isLoading = true
                            attendanceRecords.clear() // Reset UI
                            val db = com.google.firebase.Firebase.firestore
                            if (selectedReportType == "Daily") {
                                // --- DAILY LOGIC ---
                                // Path: attendance -> 2026-02-20 -> BS IT
                                db.collection("attendance")
                                    .document(selectedDateText)
                                    .collection(selectedProgram)
                                    .get()
                                    .addOnSuccessListener { snapshot ->
                                        val fetched =
                                            snapshot.toObjects(AttendanceRecord::class.java)
                                        attendanceRecords.addAll(fetched)
                                        isLoading = false
                                        if (fetched.isEmpty()) {
                                            Toast.makeText(
                                                context,
                                                "No records for this date",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                    .addOnFailureListener {
                                        isLoading = false
                                        Toast.makeText(context, "Fetch failed", Toast.LENGTH_SHORT)
                                            .show()
                                    }
                            } else {
                                if (selectedReportType == "Monthly") {
                                    val monthIndex = months.indexOf(monthlyMonth) + 1
                                    val year = java.util.Calendar.getInstance()
                                        .get(java.util.Calendar.YEAR)
                                    if (selectedProgram.isEmpty() || monthIndex == 0) {
                                        isLoading = false
                                        return@Button
                                    }
                                    attendanceRecords.clear()
                                    val tempMap = mutableMapOf<String, AttendanceRecord>()
                                    var completedRequests = 0

                                    // We check all 31 possible days
                                    (1..31).forEach { day ->
                                        val dateKey =
                                            String.format("%d-%02d-%02d", year, monthIndex, day)

                                        db.collection("attendance")
                                            .document(dateKey)
                                            .collection(selectedProgram)
                                            .get()
                                            .addOnSuccessListener { snapshot ->
                                                snapshot.documents.forEach { doc ->
                                                    val studentId = doc.id
                                                    val status = doc.getString("status") ?: ""
                                                    val name =
                                                        doc.getString("studentName") ?: "Unknown"
                                                    val roll = doc.getString("rollNumber") ?: "-"

                                                    val existingRecord =
                                                        tempMap[studentId] ?: AttendanceRecord(
                                                            studentId = studentId,
                                                            studentName = name,
                                                            rollNumber = roll
                                                        )
                                                    val updatedMap =
                                                        existingRecord.statusMap.toMutableMap()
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

                                } else {
                                    // DAILY REPORT LOGIC (Prevents showing empty list)
                                    db.collection("attendance")
                                        .document(selectedDateText)
                                        .collection(selectedProgram)
                                        .get()
                                        .addOnSuccessListener { snapshot ->
                                            attendanceRecords.clear()
                                            val fetched =
                                                snapshot.toObjects(AttendanceRecord::class.java)
                                            attendanceRecords.addAll(fetched)
                                            isLoading = false
                                        }
                                        .addOnFailureListener { isLoading = false }
                                }
                            }


                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047F79)),
                        enabled = selectedProgram.isNotEmpty()
                    ) {
                        Text("Generate Report")
                    }

                    // --- EXPORT BUTTONS ---
                    if (attendanceRecords.isNotEmpty()) {
                        Divider(modifier = Modifier.padding(vertical = 8.dp))

                        if (selectedReportType == "Monthly" && attendanceRecords.isNotEmpty()) {

                            val calendar = java.util.Calendar.getInstance()
                            val year = calendar.get(java.util.Calendar.YEAR)
                            val months = listOf(
                                "January",
                                "February",
                                "March",
                                "April",
                                "May",
                                "June",
                                "July",
                                "August",
                                "September",
                                "October",
                                "November",
                                "December"
                            )
                            val monthIdx = months.indexOf(monthlyMonth).takeIf { it != -1 } ?: 0

                            calendar.set(year, monthIdx, 1)
                            val daysInMonth =
                                calendar.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
                            // 1. Table Container with Horizontal Scroll
                            val horizontalScrollState = rememberScrollState()
                            // FIXED WIDTHS - Must be identical in Header and Body
                            val nameWidth = 140.dp
                            val rollWidth = 70.dp
                            val dayWidth = 45.dp
                            val totalWidth = 60.dp
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                elevation = CardDefaults.cardElevation(4.dp)
                            ) {
                                Column(
                                    modifier = Modifier.horizontalScroll(horizontalScrollState)
                                ) {
                                    // --- HEADER ROW (Student Info + 1..31 Dates) ---
                                    Row(modifier = Modifier.background(Color(0xFF047F79))) {
                                        TableCell(
                                            "Student Name",
                                            width = nameWidth,
                                            isHeader = true
                                        )
                                        TableCell("Roll No", width = rollWidth, isHeader = true)
                                        // Create columns for 30 days
                                        for (day in 1..daysInMonth) {
                                            calendar.set(year, monthIdx, day)
                                            val dayName = SimpleDateFormat(
                                                "EEE",
                                                java.util.Locale.getDefault()
                                            ).format(calendar.time)

                                            val isSunday =
                                                calendar.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.SUNDAY

                                            // Unified Column for Date + Day Name
                                            Box(
                                                modifier = Modifier.width(dayWidth).background(
                                                    if (isSunday) Color.Red.copy(alpha = 0.7f) else Color.Transparent
                                                )
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {

                                                    TableCell(
                                                        text = day.toString(),
                                                        width = dayWidth,
                                                        isHeader = true,
                                                        backgroundColor = if (isSunday) Color.Red.copy(
                                                            alpha = 0.8f
                                                        ) else Color.Transparent
                                                    )
                                                    TableCell(
                                                        text = dayName,
                                                        width = 45.dp,
                                                        isHeader = true,
                                                        fontSize = 9.sp,
                                                        backgroundColor = if (isSunday) Color.Red.copy(
                                                            alpha = 0.8f
                                                        ) else Color.Transparent
                                                    )
                                                }
                                            }
                                        }
                                        TableCell(
                                            "Total Present",
                                            width = 60.dp,
                                            isHeader = true
                                        )
                                    }
                                    // DATA ROWS
                                    LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                                        items(attendanceRecords) { student ->
                                            Row(
                                                modifier = Modifier.border(
                                                    0.5.dp,
                                                    Color.LightGray
                                                )
                                            ) {
                                                TableCell(
                                                    student.studentName,
                                                    width = nameWidth,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                TableCell(student.rollNumber, width = rollWidth)

                                                // Show attendance for each slot
                                                // Note: You'll need to store an array of statuses in your DB
                                                // for this to fill automatically. For now, we show summary logic.
                                                for (day in 1..daysInMonth) {
                                                    calendar.set(year, monthIdx, day)
                                                    val isSunday =
                                                        calendar.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.SUNDAY
                                                    // Format day as "01", "02" to match your Firebase keys
                                                    val dayKey = String.format("%02d", day)

                                                    // Get status from the student's map (Assumes you saved it as "days" map in globalSaveAttendance)
                                                    // If you haven't implemented the map yet, this defaults to "-"
                                                    val status = student.statusMap[dayKey] ?: ""

                                                    // Determine what to display and what color to use
                                                    val (displayText, displayColor) = when {
                                                        isSunday -> "SUN" to Color.Red
                                                        status == "PRESENT" -> "P" to Color(
                                                            0xFF2E7D32
                                                        ) // Green
                                                        status == "ABSENT" -> "A" to Color.Red
                                                        else -> "-" to Color.Gray
                                                    }
                                                    // ONLY ONE TableCell per day loop iteration
                                                    TableCell(
                                                        text = displayText,
                                                        width = dayWidth,
                                                        color = displayColor,
                                                        fontWeight = if (displayText == "P" || displayText == "A") FontWeight.ExtraBold else FontWeight.Normal,
                                                        backgroundColor = if (isSunday) Color.Red.copy(
                                                            alpha = 0.05f
                                                        ) else Color.Transparent
                                                    )

                                                }
                                                TableCell(
                                                    student.totalPresent.toString(),
                                                    width = totalWidth,
                                                    color = Color(0xFF047F79),
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }

                                        }
                                    }
                                }

                            }
                        } else {
                            // 2. Show the Daily List
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "Attendance List: $selectedDateText",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.Gray
                                )
                                // We use a Column here because the parent is already verticalScroll
                                attendanceRecords.forEach { record ->
                                    AttendanceItemCard(record)
                                }
                            }
                        }









                        Text("Export Options", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = {
                                    ExportUtils.exportToPdf(
                                        context,
                                        attendanceRecords.toList(),
                                        "Attendance_${selectedProgram}_$selectedDateText"
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(
                                        0xFFD32F2F
                                    )
                                )
                            ) {
                                Icon(Icons.Default.PictureAsPdf, null)
                                Spacer(Modifier.width(4.dp))
                                Text("PDF")
                            }
                            Button(
                                onClick = {
                                    ExportUtils.exportToExcel(
                                        context,
                                        attendanceRecords.toList(),
                                        "Attendance_${selectedProgram}_$selectedDateText",
                                        monthlyMonth
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(
                                        0xFF2E7D32
                                    )
                                )
                            ) {
                                Icon(Icons.Default.TableChart, null)
                                Spacer(Modifier.width(4.dp))
                                Text("Excel")
                            }
                        }
                    }

                    // Display Result Table (Grid logic) here...

                } else {
                    // --- FACULTY TAB ---
                    Text(
                        "Faculty Reports",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFF047F79)
                    )

                    // 1. Report Type
                    StatelessFilterDropdown(
                        label = "Report Type",
                        options = listOf("Daily", "Monthly"),
                        selectedText = selectedFacultyReportType
                    ) {
                        selectedFacultyReportType = it
                        facultyRecords.clear()
                    }

                    // 2. Department Selection
                    StatelessFilterDropdown(
                        label = "Department",
                        options = departments,
                        selectedText = selectedDept
                    ) {
                        selectedDept = it
                    }

                    // 3. Date/Month Selection
                    if (selectedFacultyReportType == "Daily") {
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.DateRange, null, Modifier.padding(end = 8.dp))
                            Text("Date: $selectedDateText")
                        }
                    } else {
                        StatelessFilterDropdown(
                            label = "Select Month",
                            options = months,
                            selectedText = monthlyMonth
                        ) {
                            monthlyMonth = it
                        }
                    }

                    // 4. Generate Faculty Report Button
                    // 4. Generate Faculty Report Button
                    Button(
                        onClick = {
                            isLoading = true
                            facultyRecords.clear()
                            val db = com.google.firebase.Firebase.firestore

                            if (selectedFacultyReportType == "Daily") {
                                db.collection("faculty_attendance").document(selectedDateText)
                                    .collection("records")
                                    .get()
                                    .addOnSuccessListener { snapshot ->
                                        val fetched =
                                            snapshot.toObjects(AttendanceRecord::class.java)
                                        val filtered =
                                            if (selectedDept == "All Departments") fetched
                                            else fetched.filter { it.semester == selectedDept }
                                        facultyRecords.addAll(filtered)
                                        isLoading = false
                                    }
                                    .addOnFailureListener { isLoading = false }
                            } else {
                                // --- FIXED MONTHLY LOGIC ---
                                val monthIndex = months.indexOf(monthlyMonth) + 1
                                val year =
                                    java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
                                var processedDays = 0
                                val tempMap = mutableMapOf<String, AttendanceRecord>()

                                (1..31).forEach { day ->
                                    val dateKey =
                                        String.format("%d-%02d-%02d", year, monthIndex, day)
                                    db.collection("faculty_attendance")
                                        .document(dateKey)
                                        .collection("records")
                                        .get()
                                        .addOnCompleteListener { task ->
                                            if (task.isSuccessful) {
                                                task.result?.documents?.forEach { doc ->
                                                    val id = doc.id
                                                    val name = doc.getString("studentName")
                                                        ?: doc.getString("name") ?: "Faculty"
                                                    val status = doc.getString("status") ?: ""
                                                    val dept = doc.getString("semester") ?: ""

                                                    if (selectedDept == "All Departments" || dept == selectedDept) {
                                                        val existing =
                                                            tempMap[id] ?: AttendanceRecord(
                                                                studentId = id,
                                                                studentName = name,
                                                                semester = dept
                                                            )
                                                        val updatedMap =
                                                            existing.statusMap.toMutableMap()
                                                        updatedMap[String.format("%02d", day)] =
                                                            status
                                                        tempMap[id] = existing.copy(
                                                            statusMap = updatedMap,
                                                            totalPresent = updatedMap.values.count { it == "PRESENT" }
                                                        )
                                                    }
                                                }
                                            }

                                            // Increment outside the document loop
                                            processedDays++
                                            if (processedDays == 31) {
                                                facultyRecords.addAll(tempMap.values.sortedBy { it.studentName })
                                                isLoading = false
                                            }
                                        }
                                }
                            }

                        },                         modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047F79))
                    ) {
                        Text(if (isLoading) "Loading..." else "Generate Faculty Report")
                    }
                    // --- 5. Display Faculty Results ---
                    if (facultyRecords.isNotEmpty()) {
                        if (selectedFacultyReportType == "Monthly") {
                            MonthlyAttendanceTable(facultyRecords, monthlyMonth)
                        } else {
                            facultyRecords.forEach { AttendanceItemCard(it) }
                        }
                    }
                } // This brace closes the Faculty block
            } // This brace closes the main Column
        } // This brace closes the Scaffold content lambda
    } // This brace closes the AttendanceReportsScreen function
}

    // --- SCREEN 2: Attendance List (FETCHING FROM FIREBASE) ---
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun AttendanceListScreen(
        navController: NavController,
        program: String,
        semester: String,
        section: String,
        date: String
    ) {
        val context = LocalContext.current
        val db = com.google.firebase.Firebase.firestore
        val attendanceRecords = remember { mutableStateListOf<AttendanceRecord>() }
        var isLoading by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            // Query path: attendance -> [Date] -> [Program] -> [Records]
            db.collection("attendance")
                .document(date)
                .collection(program)
               // .whereEqualTo("semester", semester)
               // .whereEqualTo("section", section)
                .get()
                .addOnSuccessListener { snapshot ->
                    attendanceRecords.clear()
                    val items = snapshot.toObjects(AttendanceRecord::class.java)
                    attendanceRecords.addAll(items)
                    isLoading = false
                }
                .addOnFailureListener { isLoading = false }
        }


        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("$program - $semester ($section)", fontSize = 16.sp) },
                    navigationIcon = {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                Icons.Default.ArrowBack,
                                "Back"
                            )
                        }
                    }
                )
            },
            // Move Submit Button here so it stays at the bottom
            bottomBar = {
                if (!isLoading && attendanceRecords.isNotEmpty()) {
                    Button(
                        onClick = {
                            globalSaveAttendance(
                                context = context,      // Passing the local context
                                className = program,    // Mapping your local 'program' variable to 'className'
                                records = attendanceRecords.toList(),
                                date = date
                            ) { success ->
                                if (success) {
                                    Toast.makeText(context, "Attendance Saved!", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047F79))
                    ) {
                        Text("Submit Changes")
                    }
                }
            }

        ) { paddingValues ->
            if (isLoading) {
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            } else if (attendanceRecords.isEmpty()) {
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { Text("No records found for this date.") }
            } else {
                LazyColumn(
                    modifier = Modifier.padding(paddingValues),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    items(attendanceRecords) { record ->
                        AttendanceItemCard(record)
                    }
                }
            }
        }

    }


    // --- SCREEN 3: Reports & Analytics ---
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun AttendanceReportsScreen(navController: NavController) {
        val context = LocalContext.current
        var selectedReportType by remember { mutableStateOf("Daily") }
        // Add local state for dropdowns inside this screen
        var dailyShift by remember { mutableStateOf("") }
        var monthlyShift by remember { mutableStateOf("") }
        var monthlyMonth by remember { mutableStateOf("") }
        var classShift by remember { mutableStateOf("") }
        var classSection by remember { mutableStateOf("") }
        var staffShift by remember { mutableStateOf("") }
        var staffDept by remember { mutableStateOf("") }
        var staffId by remember { mutableStateOf("") }
        var selectedProgram by remember { mutableStateOf("") }
        var selectedDateText by remember { mutableStateOf("Today") }
        // 1. DEFINE MONTHS HERE SO IT IS ACCESSIBLE EVERYWHERE IN THIS FUNCTION
        val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

        // --- ADD THESE STATES AT THE CARET ---
        val db = com.google.firebase.Firebase.firestore
        val attendanceRecords = remember { mutableStateListOf<AttendanceRecord>() }
        var isLoading by remember { mutableStateOf(false) }



        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Reports & Export", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { navController.popBackStack() })
                        { Icon(Icons.Default.ArrowBack, "Back") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFF047F79),
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White
                    )
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(16.dp)
                ) {
                    Text(
                        "Export As",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Button(
                            onClick = {  if (attendanceRecords.isNotEmpty()) {
                                ExportUtils.exportToPdf( context = context,
                                    records = attendanceRecords.toList(),
                                    fileName = "Attendance_${selectedProgram}_$monthlyMonth"
                                )
                            } else {
                                Toast.makeText(context, "No data to export", Toast.LENGTH_SHORT).show()
                            } },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Share, null)
                            Spacer(Modifier.width(8.dp))
                            Text("PDF")
                        }
                        Button(
                            onClick = {  if (attendanceRecords.isNotEmpty()) {
                                ExportUtils.exportToExcel(  context = context,
                                    records = attendanceRecords.toList(),
                                    fileName = "Attendance_${selectedProgram}_$monthlyMonth",
                                    monthName = monthlyMonth)
                            } else {
                                Toast.makeText(context, "No data to export", Toast.LENGTH_SHORT).show()
                            }
                                      },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.List, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Excel")
                        }
                    }
                }
            }
        ) { paddingValues ->
            // The Box/LazyColumn must be inside this block to access attendanceRecords

            Column(
                modifier = Modifier
                    .padding(paddingValues)
                    .fillMaxSize()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            )

            {
                Text(
                    "Select Report Type",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {


                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ReportTypeCard(
                            title = "Monthly Summary",
                            icon = Icons.Default.List,
                            isSelected = selectedReportType == "Monthly",
                            modifier = Modifier.weight(1f)
                        ) { selectedReportType = "Monthly" }


                        ReportTypeCard(
                            title = "Student-wise",
                            icon = Icons.Default.Person,
                            isSelected = selectedReportType == "Student",
                            modifier = Modifier.weight(1f)
                        ) { selectedReportType = "Student" }
                    }

                    // Second Row: Student and Class
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ReportTypeCard(
                            title = "Class-wise",
                            icon = Icons.Default.Home,
                            isSelected = selectedReportType == "Class",
                            modifier = Modifier.weight(1f)
                        ) { selectedReportType = "Class" }


                        ReportTypeCard(
                            title = "Staff Attendance",
                            icon = Icons.Default.AccountBox,
                            isSelected = selectedReportType == "Staff",
                            modifier = Modifier.weight(1f)
                        ) { selectedReportType = "Staff" }

                    }


                    Divider()
                    Text(
                        "Filter Data",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    when (selectedReportType) {
                        "Monthly" -> {
                            // 1. Define the missing variables for queryYear and monthString
                            val months = listOf(
                                "January",
                                "February",
                                "March",
                                "April",
                                "May",
                                "June",
                                "July",
                                "August",
                                "September",
                                "October",
                                "November",
                                "December"
                            )
                            val monthIndex = months.indexOf(monthlyMonth) + 1
                            val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
                            // Calculate calendar details for the UI
                            val calendar = java.util.Calendar.getInstance()
                            val monthIdxForCalendar =
                                months.indexOf(monthlyMonth).takeIf { it != -1 } ?: calendar.get(
                                    java.util.Calendar.MONTH
                                )
                            calendar.set(year, monthIdxForCalendar, 1)
                            val daysInMonth =
                                calendar.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)

                            // Define the programs lists to fix the unresolved reference errors
                            val morningPrograms = listOf(
                                "FSc Pre-Medical",
                                "FSc Pre-Engineering",
                                "ICS",
                                "I.Com",
                                "BSc",
                                "ADS",
                                "FA",
                                "FA-IT"
                            )
                            val eveningPrograms =
                                listOf("BS IT", "BS English", "BS Zoology", "BS Psychology", "BBA")


                            // 1. Shift Dropdown
                            StatelessFilterDropdown(
                                label = "Select Shift",
                                options = listOf("Morning", "Evening"),
                                selectedText = dailyShift,
                                onOptionSelected = { dailyShift = it }
                            )

                            // 2. Dropdowns for Month and Program Selection
                            StatelessFilterDropdown(
                                label = "Select Program",
                                options = if (dailyShift == "Morning") morningPrograms else eveningPrograms,
                                selectedText = selectedProgram,
                                onOptionSelected = { selectedProgram = it }
                            )

                            StatelessFilterDropdown(
                                label = "Select Month",
                                options = months,
                                selectedText = monthlyMonth,
                                onOptionSelected = { monthlyMonth = it }
                            )
                            Spacer(modifier = Modifier.height(8.dp))


// --- START OF MONTHLY TABLE UI ---
                            // This must be OUTSIDE the 'when' block but INSIDE the main Column

                            if (selectedReportType == "Monthly" && attendanceRecords.isNotEmpty()) {

                                val calendar = java.util.Calendar.getInstance()
                                val year = calendar.get(java.util.Calendar.YEAR)
                                val months = listOf(
                                    "January",
                                    "February",
                                    "March",
                                    "April",
                                    "May",
                                    "June",
                                    "July",
                                    "August",
                                    "September",
                                    "October",
                                    "November",
                                    "December"
                                )
                                val monthIdx = months.indexOf(monthlyMonth).takeIf { it != -1 } ?: 0

                                calendar.set(year, monthIdx, 1)
                                val daysInMonth =
                                    calendar.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)


                                // 1. Table Container with Horizontal Scroll
                                val horizontalScrollState = rememberScrollState()
                                // FIXED WIDTHS - Must be identical in Header and Body
                                val nameWidth = 140.dp
                                val rollWidth = 70.dp
                                val dayWidth = 45.dp
                                val totalWidth = 60.dp

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 16.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    elevation = CardDefaults.cardElevation(4.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.horizontalScroll(horizontalScrollState)
                                    ) {
                                        // --- HEADER ROW (Student Info + 1..31 Dates) ---
                                        Row(modifier = Modifier.background(Color(0xFF047F79))) {
                                            TableCell(
                                                "Student Name",
                                                width = nameWidth,
                                                isHeader = true
                                            )
                                            TableCell("Roll No", width = rollWidth, isHeader = true)
                                            // Create columns for 30 days
                                            for (day in 1..daysInMonth) {
                                                calendar.set(year, monthIdx, day)
                                                val dayName = SimpleDateFormat(
                                                    "EEE",
                                                    java.util.Locale.getDefault()
                                                ).format(calendar.time)

                                                val isSunday =
                                                    calendar.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.SUNDAY

                                                // Unified Column for Date + Day Name
                                                Box(
                                                    modifier = Modifier.width(dayWidth).background(
                                                        if (isSunday) Color.Red.copy(alpha = 0.7f) else Color.Transparent
                                                    )
                                                ) {
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {

                                                        TableCell(
                                                            text = day.toString(),
                                                            width = dayWidth,
                                                            isHeader = true,
                                                            backgroundColor = if (isSunday) Color.Red.copy(
                                                                alpha = 0.8f
                                                            ) else Color.Transparent
                                                        )
                                                        TableCell(
                                                            text = dayName,
                                                            width = 45.dp,
                                                            isHeader = true,
                                                            fontSize = 9.sp,
                                                            backgroundColor = if (isSunday) Color.Red.copy(
                                                                alpha = 0.8f
                                                            ) else Color.Transparent
                                                        )
                                                    }
                                                }
                                            }
                                            TableCell(
                                                "Total Present",
                                                width = 60.dp,
                                                isHeader = true
                                            )
                                        }

                                        // DATA ROWS
                                        LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                                            items(attendanceRecords) { student ->
                                                Row(
                                                    modifier = Modifier.border(
                                                        0.5.dp,
                                                        Color.LightGray
                                                    )
                                                ) {
                                                    TableCell(
                                                        student.studentName,
                                                        width = nameWidth,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    TableCell(student.rollNumber, width = rollWidth)


                                                    // Show attendance for each slot
                                                    // Note: You'll need to store an array of statuses in your DB
                                                    // for this to fill automatically. For now, we show summary logic.
                                                    for (day in 1..daysInMonth) {
                                                        calendar.set(year, monthIdx, day)
                                                        val isSunday =
                                                            calendar.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.SUNDAY
                                                        // Format day as "01", "02" to match your Firebase keys
                                                        val dayKey = String.format("%02d", day)

                                                        // Get status from the student's map (Assumes you saved it as "days" map in globalSaveAttendance)
                                                        // If you haven't implemented the map yet, this defaults to "-"
                                                        val status = student.statusMap[dayKey] ?: ""

                                                        // Determine what to display and what color to use
                                                        val (displayText, displayColor) = when {
                                                            isSunday -> "SUN" to Color.Red
                                                            status == "PRESENT" -> "P" to Color(
                                                                0xFF2E7D32
                                                            ) // Green
                                                            status == "ABSENT" -> "A" to Color.Red
                                                            else -> "-" to Color.Gray
                                                        }
                                                        // ONLY ONE TableCell per day loop iteration
                                                        TableCell(
                                                            text = displayText,
                                                            width = dayWidth,
                                                            color = displayColor,
                                                            fontWeight = if (displayText == "P" || displayText == "A") FontWeight.ExtraBold else FontWeight.Normal,
                                                            backgroundColor = if (isSunday) Color.Red.copy(
                                                                alpha = 0.05f
                                                            ) else Color.Transparent
                                                        )

                                                    }
                                                    TableCell(
                                                        student.totalPresent.toString(),
                                                        width = totalWidth,
                                                        color = Color(0xFF047F79),
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }

                                            }
                                        }
                                    }

                                }

                            }
                        }


                        "Class" -> {
                            Text(
                                "Select Shift",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.Gray
                            )
                            StatelessFilterDropdown(
                                label = "Select Shift", options = listOf("Morning", "Evening"),
                                selectedText = classShift, onOptionSelected = { classShift = it }
                            )
                            StatelessFilterDropdown(
                                label = "Select Class/Section",
                                options = listOf("BS-IT", "FSC-pre-medical", "ICS"),
                                selectedText = classSection,
                                onOptionSelected = { classSection = it }
                            )
                        }

                        "Staff" -> {
                            StatelessFilterDropdown(
                                label = "Shift Timing",
                                options = listOf("Morning Shift", "Evening Shift"),
                                selectedText = staffShift,
                                onOptionSelected = { staffShift = it }
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                StatelessFilterDropdown(
                                    label = "Department",
                                    options = listOf("BS IT", "BS Zoology", "BS English"),
                                    selectedText = staffDept,
                                    onOptionSelected = { staffDept = it }
                                )
                                OutlinedTextField(
                                    value = staffId,
                                    onValueChange = { staffId = it },
                                    label = { Text("Enter Staff ID (Optional)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    trailingIcon = { Icon(Icons.Default.Search, null) }
                                )
                            }
                        }
                    }
                    Button(
                        onClick = {
                            isLoading = true
                            val db = com.google.firebase.Firebase.firestore

                            if (selectedReportType == "Monthly") {
                                val monthIndex = months.indexOf(monthlyMonth) + 1
                                val year = java.util.Calendar.getInstance()
                                    .get(java.util.Calendar.YEAR)
                                if (selectedProgram.isEmpty() || monthIndex == 0) {
                                    isLoading = false
                                    return@Button
                                }
                                attendanceRecords.clear()
                                val tempMap = mutableMapOf<String, AttendanceRecord>()
                                var completedRequests = 0

                                // We check all 31 possible days
                                (1..31).forEach { day ->
                                    val dateKey =
                                        String.format("%d-%02d-%02d", year, monthIndex, day)

                                    db.collection("attendance")
                                        .document(dateKey)
                                        .collection(selectedProgram)
                                        .get()
                                        .addOnSuccessListener { snapshot ->
                                            snapshot.documents.forEach { doc ->
                                                val studentId = doc.id
                                                val status = doc.getString("status") ?: ""
                                                val name = doc.getString("studentName") ?: "Unknown"
                                                val roll = doc.getString("rollNumber") ?: "-"

                                                val existingRecord =
                                                    tempMap[studentId] ?: AttendanceRecord(
                                                        studentId = studentId,
                                                        studentName = name,
                                                        rollNumber = roll
                                                    )

                                                val updatedMap =
                                                    existingRecord.statusMap.toMutableMap()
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

                            } else {
                                // DAILY REPORT LOGIC (Prevents showing empty list)
                                db.collection("attendance")
                                    .document(selectedDateText)
                                    .collection(selectedProgram)
                                    .get()
                                    .addOnSuccessListener { snapshot ->
                                        attendanceRecords.clear()
                                        val fetched =
                                            snapshot.toObjects(AttendanceRecord::class.java)
                                        attendanceRecords.addAll(fetched)
                                        isLoading = false
                                    }
                                    .addOnFailureListener { isLoading = false }
                            }
                        }, // This closes the onClick lambda


                        modifier = Modifier
                            .fillMaxWidth(),
                        enabled = selectedProgram.isNotEmpty() // Enable only when a program is chosen
                    ) {
                        Text("Generate Report")
                    }
                    // --- DISPLAY THE FETCHED RECORDS ---

                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }
    }



// --- HELPER COMPONENTS (PRIVATE TO THIS FILE) ---

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun StatelessFilterDropdown(
        label: String,
        options: List<String>,
        selectedText: String,
        onOptionSelected: (String) -> Unit
    ) {
        var expanded by remember { mutableStateOf(false) }
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
            OutlinedTextField(
                value = selectedText, onValueChange = {}, readOnly = true, label = { Text(label) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = { onOptionSelected(option); expanded = false })
                }
            }
        }
    }

    @Composable
    private fun ReportTypeCard(
        title: String,
        icon: ImageVector,
        isSelected: Boolean,
        modifier: Modifier = Modifier,
        onClick: () -> Unit
    ) {
        Card(
            modifier = modifier
                .height(100.dp)
                .clickable { onClick() },
            border = BorderStroke(2.dp, if (isSelected) Color(0xFF047F79) else Color.Transparent),
            colors = CardDefaults.cardColors(
                containerColor = if (isSelected) Color(0xFF047F79).copy(alpha = 0.1f) else Color.White
            )
        ){
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(icon, null, tint = if (isSelected) Color(0xFF047F79) else Color.Gray)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = title,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) Color(0xFF047F79) else Color.Gray
                )
            }
        }
    }

    @Composable
    fun AttendanceItemCard(record: AttendanceRecord) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(2.dp)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(record.studentName, fontWeight = FontWeight.Bold)
                    Text(record.rollNumber, fontSize = 12.sp, color = Color.Gray)
                }
                Text(
                    text = record.status,
                    color = if (record.status == "PRESENT") Color(0xFF2E7D32) else Color.Red,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }

    @Composable
    private fun StatusChip(status: AttendanceStatus) {
        val (text, color) = when (status) {
            AttendanceStatus.PRESENT -> "Present" to Color(0xFF4CAF50)
            AttendanceStatus.ABSENT -> "Absent" to Color(0xFFF44336)
            AttendanceStatus.LEAVE -> "Leave" to Color(0xFFFF9800)
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(color.copy(alpha = 0.1f))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = text,
                color = color,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp
            )
        }
    }
@Composable
fun MonthlyAttendanceTable(records: List<AttendanceRecord>, selectedMonth: String) {
    val horizontalScrollState = rememberScrollState()
    val calendar = java.util.Calendar.getInstance()
    val year = 2026
    val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    val monthIdx = months.indexOf(selectedMonth).takeIf { it != -1 } ?: 0

    calendar.set(year, monthIdx, 1)
    val daysInMonth = calendar.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)

    val nameWidth = 140.dp
    val rollWidth = 70.dp
    val dayWidth = 45.dp
    val totalWidth = 80.dp

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(modifier = Modifier.horizontalScroll(horizontalScrollState)) {
            // HEADER ROW
            Row(modifier = Modifier.background(Color(0xFF047F79))) {
                TableCell("Name", width = nameWidth, isHeader = true)
                TableCell("ID/Roll", width = rollWidth, isHeader = true)
                for (day in 1..daysInMonth) {
                    calendar.set(year, monthIdx, day)
                    val dayName = SimpleDateFormat("EEE", java.util.Locale.getDefault()).format(calendar.time)
                    val isSunday = dayName == "Sun"

                    Box(modifier = Modifier.width(dayWidth).background(if (isSunday) Color.Red.copy(alpha = 0.7f) else Color.Transparent)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            TableCell(text = day.toString(), width = dayWidth, isHeader = true, backgroundColor = Color.Transparent)
                            Text(text = dayName, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                TableCell("Total P", width = totalWidth, isHeader = true)
            }
            // DATA ROWS
            records.forEach { person ->
                Row(modifier = Modifier.border(0.5.dp, Color.LightGray.copy(alpha = 0.5f))) {
                    TableCell(person.studentName, width = nameWidth, fontWeight = FontWeight.Bold)
                    TableCell(person.rollNumber.ifEmpty { person.studentId.take(5) }, width = rollWidth)

                    for (day in 1..daysInMonth) {
                        val dayKey = String.format("%02d", day)
                        val status = person.statusMap[dayKey] ?: ""

                        TableCell(
                            text = if (status == "PRESENT") "P" else if (status == "ABSENT") "A" else "-",
                            width = dayWidth,
                            color = if (status == "PRESENT") Color(0xFF2E7D32) else if (status == "ABSENT") Color.Red else Color.Gray,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TableCell(person.totalPresent.toString(), width = totalWidth, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

// ---table for grid representation in  Monthly reports summary---
@Composable
fun TableCell(
text: String,
width: androidx.compose.ui.unit.Dp,
isHeader: Boolean = false,
color: Color = Color.Unspecified,
backgroundColor: Color = Color.Transparent,
fontWeight: FontWeight = FontWeight.Normal,
fontSize: androidx.compose.ui.unit.TextUnit = 12.sp
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(if (isHeader) 40.dp else 50.dp)
            .background(backgroundColor)
            .border(0.5.dp, if (isHeader) Color.White.copy(alpha = 0.3f) else Color.LightGray)
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            // Header is always white, otherwise use the passed color
            color = if (isHeader) Color.White else color,
            fontWeight = if (isHeader) FontWeight.Bold else fontWeight,
            fontSize = fontSize,
            maxLines = 1
        )
    }
}