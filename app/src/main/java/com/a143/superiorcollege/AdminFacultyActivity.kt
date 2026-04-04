package com.a143.superiorcollege

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase

// --- Data Models for Class-Wise Subject Definition ---

data class SubjectDefinition(
    val id: String = "",
    val shift: String = "",         // Morning / Evening
    val program: String = "",       // ICS, BS IT, etc.
    val level: String = "",         // 1st Year, Semester 3, etc.
    val subjects: List<String> = emptyList()
)
data class FacultyMember(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val shift: String = "", // Morning / Evening / Both
    val assignedWorkload: List<WorkloadEntry> = emptyList()
)

data class WorkloadEntry(
    val subjectName: String = "",
    val program: String = "",
    val level: String = "",
    val section: String = ""
)

class AdminFacultyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // Renamed to focus on Subject Definition
            SubjectDefinitionScreen(onBackClick = { finish() })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectDefinitionScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val db = Firebase.firestore

    // Add a state to toggle between "Define Catalog" and "Assign Teachers"
    var currentSubTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf("Catalog", "Faculty")

    var selectedShift by remember { mutableStateOf("Morning") } // 1. Shift Selection
    var showAddDialog by remember { mutableStateOf(false) }

    val definitions = remember { mutableStateListOf<SubjectDefinition>() }
    var isLoading by remember { mutableStateOf(true) }

    // States for Teacher Assignment
    val facultyList = remember { mutableStateListOf<FacultyMember>() }
    var selectedTeacher by remember { mutableStateOf<FacultyMember?>(null) }

    // Fetch the defined class-wise subjects
    LaunchedEffect(currentSubTab, selectedShift) {
        isLoading = true // Start loading whenever tab or shift changes
        if (currentSubTab == 0) {
            // Fetch the defined class-wise subjects (Catalog)
            db.collection("academic_catalog")
                .whereEqualTo("shift", selectedShift)
                .addSnapshotListener { snapshot, _ ->
                    definitions.clear()
                    snapshot?.documents?.mapNotNull { doc ->
                        doc.toObject(SubjectDefinition::class.java)?.copy(id = doc.id)
                    }?.let { definitions.addAll(it) }
                    isLoading = false // Data fetched, stop loading
                }
        } else {
            // Fetch Faculty (Teacher Assignment)
            db.collection("users")
                .whereEqualTo("userType", "Teacher")
                .get()
                .addOnSuccessListener { snapshot ->
                    facultyList.clear()
                    snapshot.documents.mapNotNull {
                        it.toObject(FacultyMember::class.java)?.copy(id = it.id)
                    }.let { facultyList.addAll(it) }
                    isLoading = false // Data fetched, stop loading
                }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Define Class Subjects", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            Icons.Default.ArrowBackIosNew,
                            null
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                subTabs.forEachIndexed { index, title ->
                    NavigationBarItem(
                        selected = currentSubTab == index,
                        onClick = { currentSubTab = index },
                        label = { Text(title) },
                        icon = {
                            Icon(
                                if (index == 0) Icons.Default.MenuBook else Icons.Default.People,
                                null
                            )
                        }
                    )
                }
            }
        },
                // ADD THIS SECTION:
                floatingActionButton = {
            // Only show the FAB when on the "Catalog" tab
            if (currentSubTab == 0) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = Color(0xFF047F79)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Catalog", tint = Color.White)
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (currentSubTab == 0) {
                // 1. Shift Selection Model
                TabRow(selectedTabIndex = if (selectedShift == "Morning") 0 else 1) {
                    Tab(
                        selected = selectedShift == "Morning",
                        onClick = { selectedShift = "Morning" }) {
                        paddingText("Morning (Annual)")
                    }
                    Tab(
                        selected = selectedShift == "Evening",
                        onClick = { selectedShift = "Evening" }) {
                        paddingText("Evening (Semester)")
                    }
                }

                if (isLoading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFF047F79))
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        items(definitions) { item ->
                            ClassSubjectCard(item) {
                                db.collection("academic_catalog").document(item.id).delete()
                            }
                        }
                    }
                }
            } else {
                // --- NEW FACULTY ASSIGNMENT UI ---
                LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
                    items(facultyList) { teacher ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            onClick = { selectedTeacher = teacher }
                        ) {
                            ListItem(
                                headlineContent = { Text(teacher.name) },
                                supportingContent = {
                                    Text("${teacher.assignedWorkload.size} subjects assigned")
                                },
                                trailingContent = { Icon(Icons.Default.Add, null) }
                            )
                        }
                    }
                }
            }
        }
    }
        // Trigger the Assignment Dialog
        selectedTeacher?.let { teacher ->
            AssignSubjectToTeacherDialog(
                teacher = teacher,
                onDismiss = { selectedTeacher = null },
                onConfirm = { entry ->
                    // CALL THE SAVE LOGIC HERE
                    saveWorkloadToFirestore(db, teacher.id, entry) {
                        selectedTeacher = null
                        Toast.makeText(context, "Workload Assigned!", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }

        if (showAddDialog) {
            DefineSubjectDialog(
                shift = selectedShift,
                onDismiss = { showAddDialog = false },
                onSave = { newDefinition ->
                    db.collection("academic_catalog").add(newDefinition)
                        .addOnSuccessListener {
                            showAddDialog = false
                            Toast.makeText(context, "Subjects Defined!", Toast.LENGTH_SHORT).show()
                        }
                }
            )
        }
    }



@Composable
fun ClassSubjectCard(item: SubjectDefinition, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(item.program, fontWeight = FontWeight.Black, fontSize = 18.sp, color = Color(0xFF047F79))
                    Text(item.level, fontSize = 14.sp, color = Color.Gray)
                }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, null, tint = Color.Red) }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            // List of Defined Subjects
            item.subjects.forEach { subject ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Book, null, Modifier.size(14.dp), tint = Color.Gray)
                    Spacer(Modifier.width(8.dp))
                    Text(subject, fontSize = 14.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DefineSubjectDialog(
    shift: String,
    onDismiss: () -> Unit,
    onSave: (SubjectDefinition) -> Unit
) {
    var program by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("") }
    var currentSubject by remember { mutableStateOf("") }
    val subjectsList = remember { mutableStateListOf<String>() }

    // Logic: Morning programs vs Evening programs
    val programOptions = if (shift == "Morning")
        listOf("ICS", "FSc Pre-Medical", "FSc Pre-Engineering", "FA","ICS", "FA-IT", "BSc", "ADS")
    else
        listOf("BS IT", "BS English", "BS Psychology", "BBA", "BS Zoology")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Define Class & Subjects") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {

                Text("Shift: $shift", fontWeight = FontWeight.Bold, color = Color.Gray)

                // 2. Program Selection
                var expandedProg by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = expandedProg, onExpandedChange = { expandedProg = !expandedProg }) {
                    OutlinedTextField(
                        value = program, onValueChange = {}, readOnly = true,
                        label = { Text("Select Program") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expandedProg) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expandedProg, onDismissRequest = { expandedProg = false }) {
                        programOptions.forEach { p ->
                            DropdownMenuItem(text = { Text(p) }, onClick = { program = p; expandedProg = false })
                        }
                    }
                }

                // 3. Level (Semester/Year)
                OutlinedTextField(
                    value = level,
                    onValueChange = { level = it },
                    label = { Text(if(shift == "Morning") "Year (e.g. 1st Year)" else "Semester (e.g. Semester 4)") },
                    modifier = Modifier.fillMaxWidth()
                )

                // 4. Adding Subjects to this class
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = currentSubject,
                        onValueChange = { currentSubject = it },
                        label = { Text("Subject Name") },
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (currentSubject.isNotBlank()) {
                            subjectsList.add(currentSubject)
                            currentSubject = ""
                        }
                    }) { Icon(Icons.Default.AddCircle, null, tint = Color(0xFF047F79)) }
                }

                // Displaying temporary list of subjects
                subjectsList.forEach { s ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("• $s")
                        IconButton(modifier = Modifier.size(16.dp), onClick = { subjectsList.remove(s) }) {
                            Icon(Icons.Default.Close, null, tint = Color.Red)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(SubjectDefinition("", shift, program, level, subjectsList.toList()))
                },
                enabled = program.isNotEmpty() && level.isNotEmpty() && subjectsList.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047F79))
            ) { Text("Save Definition") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun paddingText(text: String) {
    Text(text, modifier = Modifier.padding(16.dp))
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignSubjectToTeacherDialog(
    teacher: FacultyMember,
    onDismiss: () -> Unit,
    onConfirm: (WorkloadEntry) -> Unit
) {
    val db = Firebase.firestore
    val catalog = remember { mutableStateListOf<SubjectDefinition>() }

    // Logic: If teacher is "Both", let Admin choose which catalog to pull from
    var activeShift by remember { mutableStateOf(if(teacher.shift == "Both") "Morning" else teacher.shift) }

    var selProgram by remember { mutableStateOf("") }
    var selLevel by remember { mutableStateOf("") }
    var selSubject by remember { mutableStateOf("") }


    // Fetch the Master Catalog based on Teacher's Shift
    LaunchedEffect(activeShift) {
        db.collection("academic_catalog")
            .whereEqualTo("shift", activeShift)
            .get()
            .addOnSuccessListener { snapshot ->
                catalog.clear()
                snapshot.documents.mapNotNull { it.toObject(SubjectDefinition::class.java) }
                    .let { catalog.addAll(it) }
            }
    }

    val availablePrograms = catalog.map { it.program }.distinct()
    val availableLevels = catalog.filter { it.program == selProgram }.map { it.level }.distinct()
    val availableSubjects = catalog.find { it.program == selProgram && it.level == selLevel }?.subjects ?: emptyList()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign Workload to ${teacher.name}") },
        text = {
            // Added vertical scroll to handle the list and inputs
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {

                // SHOW PREVIOUS ASSIGNMENTS
                Text("Assigned Subjects:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                if (teacher.assignedWorkload.isEmpty()) {
                    Text("No subjects assigned yet.", fontSize = 11.sp, color = Color.Gray)
                } else {
                    teacher.assignedWorkload.forEach { assigned ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5)),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        ) {
                            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Book, null, modifier = Modifier.size(16.dp), tint = Color(0xFF047F79))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(assigned.subjectName, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("${assigned.program} - ${assigned.level}", fontSize = 11.sp, color = Color.Gray)
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
// --- 2. SHIFT TOGGLE (ONLY FOR 'BOTH' TEACHERS) ---
                if (teacher.shift == "Both") {
                    Text("Select Catalog Shift:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Morning", "Evening").forEach { s ->
                            FilterChip(
                                selected = activeShift == s,
                                onClick = {
                                    activeShift = s
                                    // Reset selections when switching shifts to avoid data mismatch
                                    selProgram = ""; selLevel = ""; selSubject = ""
                                },
                                label = { Text(s) }
                            )
                        }
                    }
                }

                Text("Assign New Subject:", fontWeight = FontWeight.Bold, fontSize = 14.sp)

                // 1. Program Selection (From Catalog)
                DropdownSelector("Select Program", selProgram, availablePrograms) {
                    selProgram = it; selLevel = ""; selSubject = ""
                }

                // 2. Level Selection (From Catalog)
                DropdownSelector("Select Level", selLevel, availableLevels) {
                    selLevel = it; selSubject = ""
                }

                // 3. Subject Selection (From Catalog)
                DropdownSelector("Select Subject", selSubject, availableSubjects) {
                    selSubject = it
                }

            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(WorkloadEntry(selSubject, selProgram, selLevel )) },
                enabled = selSubject.isNotEmpty() && selProgram.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047F79))
            ) { Text("Assign Subject") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DropdownSelector(label: String, value: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(
            value = value, onValueChange = {}, readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { opt ->
                DropdownMenuItem(text = { Text(opt) }, onClick = { onSelect(opt); expanded = false })
            }
        }
    }
}

// Add this logic to handle the actual database update
fun saveWorkloadToFirestore(
    db: com.google.firebase.firestore.FirebaseFirestore,
    teacherId: String,
    entry: WorkloadEntry,
    onSuccess: () -> Unit
) {
    db.collection("users").document(teacherId)
        .update("assignedWorkload", com.google.firebase.firestore.FieldValue.arrayUnion(entry))
        .addOnSuccessListener {
            onSuccess()
        }
}