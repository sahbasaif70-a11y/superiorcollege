package com.a143.superiorcollege

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedFilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.google.firebase.Firebase
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore

class AdminTimetableActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    val navController = rememberNavController()
                    // Call the screen logic we developed
                    TimetableManagementScreen(navController = navController)
                }
            }
        }
    }
}
// Data Models for Timetable
data class TimetableSlot(
    val day: String = "",
    val timeSlot: String = "", // e.g., "02:00 to 02:50"
    val subjectName: String = "",
    val teacherName: String = "",
    val program: String = "",
    val subLevel: String = "",
    val teacherId: String = ""
)
data class AcademicDefinition(
    val id: String = "",
    val program: String = "",
    val level: String = "",
    val shift: String = "",
    val subjects: List<String> = emptyList()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableManagementScreen(navController: NavController) {
    val db = Firebase.firestore
    val context = LocalContext.current

    // 1. Selection States
    var selectedShift by remember { mutableStateOf("Morning") }
    val morningPrograms = listOf("FSc Pre-Medical", "FSc Pre-Engineering", "ICS", "FA", "ADS")
    val eveningPrograms = listOf("BS IT", "BS English", "BS Zoology", "BBA")

    val subLevels = if (selectedShift == "Morning") {
        listOf("1st Year", "2nd Year")
    } else {
        listOf("Sem 1", "Sem 2", "Sem 3", "Sem 4", "Sem 5", "Sem 6", "Sem 7", "Sem 8")
    }

    var selectedProgram by remember { mutableStateOf(if (selectedShift == "Morning") morningPrograms[0] else eveningPrograms[0]) }
    var selectedDay by remember { mutableStateOf("Monday") }
    var selectedSubLevel by remember { mutableStateOf(subLevels[0]) }

    // Replace hardcoded lists with dynamic states
    var morningSlots by remember { mutableStateOf(listOf("08:30 to 09:20", "09:20 to 10:10", "10:10 to 10:40 (Break)", "10:40 to 11:30")) }
    var eveningSlots by remember { mutableStateOf(listOf("02:00 to 02:50", "02:50 to 03:40", "03:40 to 04:10 (Break)", "04:10 to 05:00")) }

    var selectedTimeSlot by remember { mutableStateOf(if (selectedShift == "Morning") morningSlots[0] else eveningSlots[0]) }
    var selectedSubject by remember { mutableStateOf("") }
    var selectedTeacherName by remember { mutableStateOf("") }
    var selectedTeacherId by remember { mutableStateOf("") }

    // 3. Data Lists
    var workloadSubjects by remember { mutableStateOf(listOf<Map<String, String>>()) }
    var expandedSubject by remember { mutableStateOf(false) }
    val definitions = remember { mutableStateListOf<AcademicDefinition>() }
    val timetableData = remember { mutableStateListOf<TimetableSlot>() }
    // Move these to the top of TimetableManagementScreen
    var showTimingDialog by remember { mutableStateOf(false) }
    var editingTimeText by remember { mutableStateOf("") }
    // --- SYNC DATA ---

    // Fetch Catalog Data
    LaunchedEffect(selectedShift) {
        db.collection("academic_catalog")
            .whereEqualTo("shift", selectedShift)
            .addSnapshotListener { snapshot, _ ->
                definitions.clear()
                snapshot?.toObjects(AcademicDefinition::class.java)?.let { definitions.addAll(it) }
            }
    }

    // Updated Sync Logic: Fetching assigned subjects from the 'users' collection
    LaunchedEffect(selectedProgram, selectedSubLevel, selectedShift) {
        db.collection("users")
            .whereEqualTo("userType", "Teacher")
            .addSnapshotListener { snapshot, _ ->
                val list = mutableListOf<Map<String, String>>()
                snapshot?.documents?.forEach { doc ->
                    val teacherName = doc.getString("name") ?: doc.id
                    val teacherId = doc.id
                    // Get the array shown in your screenshot
                    val workload = doc.get("assignedWorkload") as? List<Map<String, Any>>

                    workload?.forEach { entry ->
                        val prog = entry["program"] as? String
                        val lvl = entry["level"] as? String
                        val shift = entry["shift"] as? String
                        val subj = entry["assignedSubject"] as? String // Matches your screenshot key

                        // Only add if it matches our current UI selection
                        if (prog == selectedProgram && lvl == selectedSubLevel && shift == selectedShift) {
                            list.add(mapOf(
                                "subject" to (subj ?: ""),
                                "teacher" to teacherName,
                                "teacherId" to teacherId
                            ))
                        }
                    }
                }
                workloadSubjects = list
            }
    }

    // Fetch Timetable Data
    LaunchedEffect(Unit) {
        db.collection("metadata").document("timetable_config")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    val mSlots = snapshot.get("morningSlots") as? List<String>
                    val eSlots = snapshot.get("eveningSlots") as? List<String>
                    if (!mSlots.isNullOrEmpty()) morningSlots = mSlots
                    if (!eSlots.isNullOrEmpty()) eveningSlots = eSlots
                }
            }
    }
    // --- ADD THIS TO FETCH THE ACTUAL LECTURES ---
    LaunchedEffect(Unit) {
        db.collection("timetables").addSnapshotListener { snapshot, error ->
            if (error != null) return@addSnapshotListener
            snapshot?.let {
                val list = it.toObjects(TimetableSlot::class.java)
                timetableData.clear()
                timetableData.addAll(list)
            }
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Manage Timetable") },
            actions = {
                // ADD THIS BUTTON
                IconButton(onClick = {
                    // We'll define these states below
                    editingTimeText = (if(selectedShift == "Morning") morningSlots else eveningSlots).joinToString(", ")
                    showTimingDialog = true
                }) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color(0xFF047F79))
                }
            }
        )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // --- SECTION 1: SHIFT & PROGRAM SELECTION ---
            Card(modifier = Modifier.padding(16.dp)) {

                Column(modifier = Modifier.padding(16.dp)) {
                    Text("1. Shift & Program Selection", fontWeight = FontWeight.Bold, color = Color(0xFF047F79))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Morning", "Evening").forEach { shift ->
                            FilterChip(
                                selected = selectedShift == shift,
                                onClick = {
                                    selectedShift = shift
                                    selectedProgram = if (shift == "Morning") morningPrograms[0] else eveningPrograms[0]
                                    selectedSubLevel = if (shift == "Morning") "1st Year" else "Sem 1"
                                    selectedTimeSlot = if (shift == "Morning") morningSlots[0] else eveningSlots[0]
                                },
                                label = { Text(shift) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (showTimingDialog) {
                        AlertDialog(
                            onDismissRequest = { showTimingDialog = false },
                            title = { Text("Edit $selectedShift Timings") },
                            text = {
                                Column {
                                    Text("Enter slots separated by commas:", fontSize = 12.sp)
                                    OutlinedTextField(
                                        value = editingTimeText,
                                        onValueChange = { editingTimeText = it },
                                        placeholder = { Text("08:00 to 09:00, 09:00 to 10:00...") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text("Note: Changing these will change the Grid columns.", color = Color.Red, fontSize = 10.sp)
                                }
                            },
                            confirmButton = {
                                Button(onClick = {
                                    val newSlots = editingTimeText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                    val field = if (selectedShift == "Morning") "morningSlots" else "eveningSlots"

                                    db.collection("metadata").document("timetable_config")
                                        .set(mapOf(field to newSlots), SetOptions.merge())

                                    showTimingDialog = false
                                }) { Text("Save Timings") }
                            }
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val currentList = if (selectedShift == "Morning") morningPrograms else eveningPrograms
                        items(currentList) { prog ->
                            ElevatedFilterChip(
                                selected = selectedProgram == prog,
                                onClick = { selectedProgram = prog },
                                label = { Text(prog) }
                            )
                        }
                    }
                }
            }

            // --- SECTION 2: SLOT DETAILS ---
            Card(modifier = Modifier.padding(horizontal = 16.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("2. Slot Details", fontWeight = FontWeight.Bold)

                    Text("Select Day:", style = MaterialTheme.typography.bodySmall)
                    val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(days) { day ->
                            SuggestionChip(
                                onClick = { selectedDay = day },
                                label = { Text(day) },
                                colors = if (selectedDay == day) SuggestionChipDefaults.suggestionChipColors(containerColor = Color(0xFF047F79), labelColor = Color.White)
                                else SuggestionChipDefaults.suggestionChipColors()
                            )
                        }
                    }

                    Text("Select Section/Semester:", style = MaterialTheme.typography.bodySmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(subLevels) { level ->
                            SuggestionChip(
                                onClick = { selectedSubLevel = level },
                                label = { Text(level) },
                                colors = if (selectedSubLevel == level) SuggestionChipDefaults.suggestionChipColors(containerColor = Color(0xFF047F79), labelColor = Color.White)
                                else SuggestionChipDefaults.suggestionChipColors()
                            )
                        }
                    }

                    Text("Time Slot (Manual Edit):", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = selectedTimeSlot,
                        onValueChange = { selectedTimeSlot = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { selectedTimeSlot = "" }) { Icon(Icons.Default.Clear, "Clear") }
                        }
                    )
                    // Quick-Suggestion Row (Optional: Still gives ideas but doesn't lock the user)
                    Text("Suggestions for $selectedShift:", fontSize = 10.sp, color = Color.Gray)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        val suggestions = if(selectedShift == "Morning")
                            listOf("08:30 to 09:20", "09:20 to 10:10", "10:10 to 11:00")
                        else
                            listOf("02:00 to 02:50", "02:50 to 03:40", "04:10 to 05:00")

                        items(suggestions) { suggestion ->
                            AssistChip(
                                onClick = { selectedTimeSlot = suggestion },
                                label = { Text(suggestion, fontSize = 10.sp) }
                            )
                        }
                    }
                }
            }

            // --- SECTION 3: SUBJECT SELECTOR ---
            Card(modifier = Modifier.padding(16.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("3. Assign Subject", fontWeight = FontWeight.Bold)
                    Box {
                        OutlinedButton(
                            onClick = { expandedSubject = true },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = selectedProgram.isNotEmpty() && selectedSubLevel.isNotEmpty()
                        ) {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text(if (selectedSubject.isEmpty()) "Select Assigned Subject" else "$selectedSubject ($selectedTeacherName)")
                                Icon(Icons.Default.ArrowDropDown, null)
                            }
                        }

                        DropdownMenu(expanded = expandedSubject, onDismissRequest = { expandedSubject = false }, modifier = Modifier.fillMaxWidth(0.9f)) {
                            val currentCatalogEntry = definitions.find { it.program == selectedProgram && it.level == selectedSubLevel }
                            currentCatalogEntry?.subjects?.forEach { catalogSubject ->
                                val workload = workloadSubjects.find { it["subject"] == catalogSubject }
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(catalogSubject, fontWeight = FontWeight.Bold)
                                            if (workload != null) {
                                                Text("Teacher: ${workload["teacher"]}",
                                                    fontSize = 11.sp, color = Color.Gray)
                                            } else {
                                                Text("Not assigned to any faculty yet",
                                                    fontSize = 11.sp, color = Color.Red)
                                            }
                                        }
                                    },
                                    onClick = {
                                        if (workload != null) {
                                            selectedSubject = catalogSubject
                                            selectedTeacherName = workload["teacher"] ?: ""
                                            selectedTeacherId = workload["teacherId"] ?: ""
                                            expandedSubject = false
                                        } else {
                                            Toast.makeText(context, "Assign teacher in Faculty Tab first", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                            }
                            // --- NEW: NO LECTURE OPTION ---
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            DropdownMenuItem(
                                text = {
                                    Text("CUSTOM NOTE (Break/Meeting/Free)",
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF047F79))
                                },
                                leadingIcon = { Icon(Icons.Default.Block, null, tint = Color.Gray) },
                                onClick = {
                                    // When this is clicked, we clear the subject/teacher
                                    // but keep the TimeSlot so the admin can type a custom reason
                                    selectedSubject = ""
                                    selectedTeacherName = "N/A"
                                    selectedTeacherId = "FREE_SLOT" // Unique ID to avoid teacher conflicts
                                    Toast.makeText(context, "Type your reason in the Subject field", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                    // --- ADD A MANUAL SUBJECT/NOTE FIELD ---
                    // This allows typing "Break" or "Physics Lab" manually
                    OutlinedTextField(
                        value = selectedSubject,
                        onValueChange = { selectedSubject = it },
                        label = { Text("Subject or Special Note (e.g. BREAK)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Enter text manually...") }
                    )
                    Button(
                        onClick = {
                            if (selectedSubject.isEmpty() || selectedTimeSlot.isEmpty()) {
                                Toast.makeText(context, "Fill all details", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            // Check if the current selection is a manual note (no teacher assigned)
                            // If teacherId was never set by the dropdown, we treat it as a FREE_SLOT
                            // IMPORTANT: Trim strings to avoid hidden space errors in the Grid
                            val cleanTimeSlot = selectedTimeSlot.trim()
                            val finalTeacherId = if (selectedTeacherId.isEmpty()) "FREE_SLOT" else selectedTeacherId
                            val finalTeacherName = if (selectedTeacherName.isEmpty() || finalTeacherId == "FREE_SLOT") "N/A" else selectedTeacherName

                            // Conflict Check
                            val conflict = timetableData.find {
                                it.day == selectedDay &&
                                        it.timeSlot.trim().equals(cleanTimeSlot, ignoreCase = true) &&
                                        ( (finalTeacherId != "FREE_SLOT" && it.teacherId == finalTeacherId) ||
                                                (it.program == selectedProgram && it.subLevel == selectedSubLevel) )
                            }

                            if (conflict != null) {
                                val msg = if (conflict.teacherId == finalTeacherId && finalTeacherId != "FREE_SLOT")
                                    "Teacher busy in ${conflict.program}" else "This class already has a slot at this time"
                                Toast.makeText(context, "CONFLICT: $msg", Toast.LENGTH_LONG).show()
                            } else {

                                // CLEAN DATA BEFORE SAVING
                                val newSlot = TimetableSlot(
                                    day = selectedDay.trim(),
                                    timeSlot = cleanTimeSlot, // Used the trimmed version from above
                                    subjectName = selectedSubject.trim(),
                                    teacherName = finalTeacherName.trim(),
                                    program = selectedProgram.trim(),
                                    subLevel = selectedSubLevel.trim(),
                                    teacherId = finalTeacherId.trim()
                                )

                                db.collection("timetables")
                                    .add(newSlot)
                                    .addOnSuccessListener {
                                        Toast.makeText(context, "Saved Successfully", Toast.LENGTH_SHORT).show()
                                        // Reset fields
                                        selectedSubject = ""
                                        selectedTeacherId = ""
                                        selectedTeacherName = ""
                                    }
                                    .addOnFailureListener { e ->
                                        Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047F79))
                    ) {
                        Text("Add to Timetable Grid")
                    }
                }
            }

            // --- SECTION 4: WEEKLY PREVIEW GRID ---
            Text("Weekly Preview: $selectedProgram ($selectedSubLevel)",
                modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold, color = Color(0xFF047F79))

            Box(Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)) {
                Column {
                    val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
                    val gridSlots = if (selectedShift == "Morning") morningSlots else eveningSlots

                    // Header Row
                    Row(Modifier.background(Color(0xFF009688))) {
                        TableCell("Day", 100.dp, color = Color(0xFF009688))
                        gridSlots.forEach { slot ->
                            TableCell(slot, 140.dp, color = Color(0xFF009688))
                        }
                    }

                    // Data Rows
                    days.forEach { day ->
                        Row {
                            TableCell(day, 100.dp, color = Color(0xFF009688))
                            gridSlots.forEach { slot ->
                                // THE FIX: Ensure we find the lecture by Day, Time, Program, and SubLevel
                                val lecture = timetableData.find {
                                    it.day.trim().equals(day.trim(), ignoreCase = true) &&
                                            it.timeSlot.trim().equals(slot.trim(), ignoreCase = true) &&
                                            it.program.trim().equals(selectedProgram.trim(), ignoreCase = true) &&
                                            it.subLevel.trim().equals(selectedSubLevel.trim(), ignoreCase = true)
                                }
                                if (lecture == null && slot.contains(
                                        "(Break)",
                                        ignoreCase = true
                                    )
                                ) {
                                    // Automatically show "BREAK" in the grid even if database is empty
                                    LectureCell(
                                        TimetableSlot(
                                            subjectName = "BREAK",
                                            teacherId = "FREE_SLOT"
                                        ), 140.dp
                                    )
                                } else {
                                    // Call the helper to display it
                                    LectureCell(lecture, 140.dp)
                                }
                            }
                        }
                    }
                }
            }
            // --- SECTION 5: PUBLISH CONTROL ---
            Card(
                modifier = Modifier.padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE0F2F1)),
                border = BorderStroke(1.dp, Color(0xFF009688))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = Color(0xFF009688))
                        Spacer(Modifier.width(8.dp))
                        Text("Publish Timetable", fontWeight = FontWeight.Bold, color = Color(0xFF009688))
                    }
                    Text(
                        "Once published, this schedule for $selectedProgram ($selectedSubLevel) will be live for all students and assigned teachers.",
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    Button(
                        onClick = {
                            // Logic: Create a 'published_status' document so Student/Teacher apps know it's ready
                            val publishData = mapOf(
                                "program" to selectedProgram,
                                "subLevel" to selectedSubLevel,
                                "shift" to selectedShift,
                                "lastUpdated" to com.google.firebase.Timestamp.now(),
                                "isLive" to true
                            )

                            db.collection("published_metadata")
                                .document("${selectedProgram}_${selectedSubLevel}_${selectedShift}")
                                .set(publishData)
                                .addOnSuccessListener {
                                    Toast.makeText(context, "Timetable Published Successfully!", Toast.LENGTH_LONG).show()
                                }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF009688))
                    ) {
                        Text("Publish to Students & Teachers", color = Color.White)
                    }
                }
            }
            Spacer(Modifier.height(50.dp))
        }
    }
}

// Ensure these Helper Composables are defined in your file
@Composable
fun TableCell(text: String, width: Dp, color: Color = Color.White) {
    // Check if this is a themed cell (Day or Time)
    val isThemed = color == Color(0xFF009688)
    Box(Modifier
        .size(width, 60.dp)
        .border(0.5.dp, Color.Black)
        .background(color)
        .padding(4.dp), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            // Apply Bold and White if it's the themed color
            fontWeight = FontWeight.Bold,
            color = if (isThemed) Color.White else Color.Black
        )
    }
}

@Composable
fun LectureCell(lecture: TimetableSlot?, width: Dp) {
    Box(
        Modifier
            .size(width, 60.dp)
            .border(0.5.dp, Color.Black)
            .background(if (lecture?.teacherId == "FREE_SLOT") Color(0xFFE0F2F1) else Color.White)
            .padding(4.dp),
        contentAlignment = Alignment.Center) {
        if (lecture != null) {
            // Logic to check if it's a special note
            val isSpecial = lecture.teacherId == "FREE_SLOT" ||
                    lecture.subjectName.contains("BREAK", ignoreCase = true) ||
                    lecture.subjectName.contains("FREE", ignoreCase = true)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = lecture.subjectName,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = if (isSpecial) Color(0xFFD90E25) else Color.Black
                )
                if (!isSpecial && lecture.teacherName != "N/A") {
                    Text(
                        text = lecture.teacherName,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = Color(0xFF047F79)
                    )
                }
            }
        } else {
            Text("-", color = Color.LightGray, fontSize = 10.sp)
        }
    }
}
