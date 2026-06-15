package com.a143.superiorcollege

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.copy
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
import androidx.compose.ui.text.style.TextAlign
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
    val subLevel: String = "",
    val section: String = "",
    val shift: String = "", // <--- ADD THIS LINE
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
    var selectedSection by remember { mutableStateOf("") }
    var classShift by remember { mutableStateOf("") }
    var classSection by remember { mutableStateOf("") }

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
    val morningPrograms = listOf("FSc Pre-Medical", "FSc Pre-Engineering", "ICS", "BSc", "ADS", "FA", "FA-IT")
    val eveningPrograms = listOf("BS IT", "BS English", "BS Zoology", "BS Psychology", "BBA")
    val currentPrograms = if (selectedShift == "Morning") morningPrograms else eveningPrograms
    val sections = remember(classShift) {
        if (classShift == "Evening") {
            listOf("Sem 1", "Sem 2", "Sem 3", "Sem 4", "Sem 5", "Sem 6", "Sem 7", "Sem 8")
        } else {
            listOf("1st Year", "2nd Year")
        }
    }
    // Auto-reset classSection if it doesn't match the current shift's options
    LaunchedEffect(classShift) {
        if (!sections.contains(classSection)) {
            classSection = sections.first()
        }
    }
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
        Column(modifier = Modifier
            .padding(paddingValues)
            .fillMaxSize()) {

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
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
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

                    // 2. Dropdowns for Month and Program Selection
                    StatelessFilterDropdown(
                        label = "Select Program",
                        options = if (selectedShift == "Morning") morningPrograms else eveningPrograms,
                        selectedText = selectedProgram,
                        onOptionSelected = { selectedProgram = it }
                    )

                    // 3. Dropdown for Sub-Level (Year/Semester)
                    StatelessFilterDropdown(
                        label = if (selectedShift == "Morning") "Select Academic Year" else "Select Semester",
                        options = remember(selectedShift) {
                            if (selectedShift == "Evening") {
                                listOf("Sem 1", "Sem 2", "Sem 3", "Sem 4", "Sem 5", "Sem 6", "Sem 7", "Sem 8")
                            } else {
                                listOf("1st Year", "2nd Year")
                            }
                        },
                        selectedText = classSection,
                        onOptionSelected = {
                            classSection = it
                            // Ensure classShift stays in sync with selectedShift for other queries
                            classShift = selectedShift }
                    )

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
                            if (selectedProgram.isEmpty()) {
                                Toast.makeText(context, "Please select a program", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            isLoading = true
                            attendanceRecords.clear() // Reset UI
                            val db = com.google.firebase.Firebase.firestore
                            if (selectedReportType == "Daily") {
                                // --- DAILY LOGIC ---
                                // Path: attendance -> 2026-02-20 -> BS IT
                                db.collection("attendance")
                                    .document(selectedDateText)
                                    .collection(selectedProgram)
                                    // ADDED: Filter by the section selected in the dropdown
                                    .whereEqualTo("subLevel", classSection)
                                    .get()
                                    .addOnSuccessListener { snapshot ->
                                        val fetched =
                                            snapshot.toObjects(AttendanceRecord::class.java)
                                        attendanceRecords.addAll(fetched)
                                        isLoading = false
                                        if (fetched.isEmpty()) {
                                            Toast.makeText(context, "No records for $classSection", Toast.LENGTH_SHORT).show()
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
                                            .whereEqualTo("subLevel", classSection)
                                            .get()
                                            .addOnSuccessListener { snapshot ->
                                                snapshot.documents.forEach { doc ->
                                                    val studentId = doc.id
                                                    // Map fields correctly from Firestore
                                                    val name = doc.getString("studentName") ?: "Unknown"
                                                    val roll = doc.getString("rollNumber") ?: "-"
                                                    val status = doc.getString("status") ?: ""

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

                            MonthlyAttendanceTable(
                                records = attendanceRecords,
                                selectedMonth = monthlyMonth
                            )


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

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "Faculty Reports",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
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

                        // Select Shift instead of Department
                        StatelessFilterDropdown(
                            label = "Select Faculty Shift",
                            options = listOf("Morning", "Evening", "Both"),
                            selectedText = selectedShift,
                            onOptionSelected = { selectedShift = it }
                        )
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
                                        // Map documents to objects and manually inject the ID
                                        val fetched = snapshot.documents.map { doc ->
                                            doc.toObject(AttendanceRecord::class.java)!!.copy(
                                                studentId = doc.id,
                                                // Ensure shift is read even if not in the object mapper
                                                shift = doc.getString("shift") ?: ""
                                            )
                                        }// Logic: Filter by 'shift' field instead of 'subLevel'
                                        val filtered = if (selectedShift == "Both") {
                                            fetched
                                        }
                                        else{
                                        // Show teachers specifically in this shift + those in 'Both'
                                        fetched.filter { it.shift == selectedShift || it.shift == "Both" }
                                    }
                                        facultyRecords.clear()
                                        facultyRecords.addAll(filtered.sortedBy { it.studentName })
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
                                    val dateKey = String.format("%d-%02d-%02d", year, monthIndex, day)
                                    db.collection("faculty_attendance")
                                        .document(dateKey)
                                        .collection("records")
                                        .get()
                                        .addOnCompleteListener { task ->
                                            if (task.isSuccessful) {
                                                task.result?.documents?.forEach { doc ->
                                                    val id = doc.id
                                                    // Map 'name' or 'studentName'
                                                    val name = doc.getString("studentName")
                                                        ?: doc.getString("name") ?: "Faculty"
                                                    val fShift = doc.getString("shift") ?: "" // Changed from semester to shift
                                                    val status = doc.getString("status") ?: ""

                                                    // Logic: Include if matches selected shift or teacher works 'Both'
                                                    if (selectedShift == "Both" || fShift == selectedShift || fShift == "Both") {
                                                        val id = doc.id
                                                        val name = doc.getString("name") ?: name
                                                        val status = doc.getString("status") ?: ""

                                                        val existing = tempMap[id] ?: AttendanceRecord(
                                                            studentId = id,
                                                            studentName = name,
                                                            shift = fShift // Store shift info
                                                        )
                                                        val updatedMap = existing.statusMap.toMutableMap()
                                                        updatedMap[String.format("%02d", day)] = status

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
                                                // Filter based on the selected Department/Section
                                                val finalRecords = if (selectedDept == "All Departments") {
                                                    tempMap.values.toList()
                                                } else {
                                                    tempMap.values.filter { it.subLevel == selectedDept }
                                                }

                                                facultyRecords.addAll(finalRecords.sortedBy { it.studentName })
                                                isLoading = false
                                            }
                                        }
                                }
                            }

                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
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
                .whereEqualTo("subLevel", section) // Added Section Filter (1st Year / Sem 1 etc)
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
                                subLevel = section,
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
fun MonthlyAttendanceTable(records: List<AttendanceRecord>, selectedMonth: String) {
    val horizontalScrollState = rememberScrollState()
    val calendar = java.util.Calendar.getInstance()
    val year = calendar.get(java.util.Calendar.YEAR)

    val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    val monthIdx = months.indexOf(selectedMonth).takeIf { it != -1 } ?: 0

    calendar.set(year, monthIdx, 1)
    val daysInMonth = calendar.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)

    // Pre-calculate Sunday flags
    val sundayFlags = (1..daysInMonth).map { day ->
        calendar.set(year, monthIdx, day)
        calendar.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.SUNDAY
    }

    // Standardized Widths
    val nameWidth = 120.dp
    val rollWidth = 80.dp
    val dayWidth = 40.dp
    val totalWidth = 70.dp
    val headerHeight = 60.dp // Single source of truth for header alignment

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(modifier = Modifier.horizontalScroll(horizontalScrollState)) {

            // --- 1. HEADER ROW (Properly structured) ---
            Row(modifier = Modifier.background(Color(0xFF047F79))) {
                TableCell("Name", width = nameWidth, isHeader = true, height = headerHeight)
                TableCell("ID/Roll", width = rollWidth, isHeader = true, height = headerHeight)

                for (day in 1..daysInMonth) {
                    calendar.set(year, monthIdx, day)
                    val dayName = SimpleDateFormat("EEE", Locale.getDefault()).format(calendar.time)
                    val isSunday = dayName == "Sun"

                    Box(
                        modifier = Modifier
                            .width(dayWidth)
                            .height(headerHeight)
                            .background(if (isSunday) Color.Red.copy(alpha = 0.8f) else Color.Transparent)
                            .border(0.5.dp, Color.White.copy(alpha = 0.3f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = day.toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(text = dayName, color = Color.White.copy(alpha = 0.8f), fontSize = 8.sp)
                        }
                    }
                }
                // Total column header must be OUTSIDE the day loop but INSIDE the Row
                TableCell("Total P", width = totalWidth, isHeader = true, height = headerHeight)
            }

            // --- 2. DATA ROWS (Properly structured) ---
            // This loop must be OUTSIDE the Header Row
            records.forEach { person ->
                Row(modifier = Modifier
                    .background(Color.White)
                    .height(45.dp)
                ) {
                    TableCell(person.studentName, width = nameWidth, fontWeight = FontWeight.Bold)
                    TableCell(person.rollNumber.ifEmpty { "-" }, width = rollWidth)

                    sundayFlags.forEachIndexed { index, isSunday ->
                        val dayKey = String.format("%02d", index + 1)
                        val status = person.statusMap[dayKey] ?: ""

                        if (isSunday) {
                            TableCell("SUN", width = dayWidth, color = Color.Red, backgroundColor = Color.Red.copy(alpha = 0.05f))
                        } else {
                            val statusColor = when (status.uppercase()) {
                                "PRESENT" -> Color(0xFF2E7D32)
                                "ABSENT" -> Color.Red
                                "LEAVE" -> Color(0xFFFF5722)
                                else -> Color.Gray
                            }
                            val displayText = when (status.uppercase()) {
                                "PRESENT" -> "P"
                                "ABSENT" -> "A"
                                "LEAVE" -> "L"
                                else -> "-"
                            }
                            TableCell(displayText, width = dayWidth, color = statusColor, fontWeight = FontWeight.Bold)
                        }
                    }
                    // Total column data must be at the end of every row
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
    fontSize: androidx.compose.ui.unit.TextUnit = 11.sp,
    height: androidx.compose.ui.unit.Dp = if (isHeader) 60.dp else 45.dp // Fixed height logic
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .background(backgroundColor)
            .border(
                width = 0.5.dp,
                color = if (isHeader) Color.White.copy(alpha = 0.3f) else Color.LightGray.copy(alpha = 0.5f)
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isHeader) Color.White else color,
            fontWeight = if (isHeader) FontWeight.Bold else fontWeight,
            fontSize = fontSize,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}