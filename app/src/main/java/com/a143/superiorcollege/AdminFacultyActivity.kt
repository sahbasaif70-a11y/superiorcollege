package com.a143.superiorcollege

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.forEach
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.filled.*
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage

// --- Data Models for Class-Wise Subject Definition ---

// Professional Color Palette
val PrimaryColor = Color(0xFF006064) // Deep Teal
val SecondaryColor = Color(0xFF26A69A) // Muted Mint
val BackgroundColor = Color(0xFFF8FAFB) // Soft Off-White
val SurfaceColor = Color.White
val AccentGray = Color(0xFF78909C)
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
    val teacherSubject: String = "", // Added this to fix 'teacherSubject' error
    val email: String = "",
    val shift: String = "", // Morning / Evening / Both
    val profileImageUrl: String = "", // <--- ADD THIS LINE
    val assignedWorkload: List<WorkloadEntry> = emptyList()
)

data class WorkloadEntry(
    val shift: String = "",
    val program: String = "",
    val assignedSubject: String = "",
    val level: String = "",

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
    val subTabs = listOf("Academics", "Faculty")

    var selectedShift by remember { mutableStateOf("Morning") } // 1. Shift Selection
    var showAddDialog by remember { mutableStateOf(false) }

    val definitions = remember { mutableStateListOf<SubjectDefinition>() }
    var isLoading by remember { mutableStateOf(true) }
    // Inside SubjectDefinitionScreen
    var editingDefinition by remember { mutableStateOf<SubjectDefinition?>(null) }


    // States for Teacher Assignment
    val facultyList = remember { mutableStateListOf<FacultyMember>() }
    var selectedTeacher by remember { mutableStateOf<FacultyMember?>(null) }

    // Fetch the defined class-wise subjects
    LaunchedEffect(currentSubTab, selectedShift) {
        // 1. INSTANT WIPE: This prevents ghost data from the previous tab/shift
        definitions.clear()
        facultyList.clear()
        // 2. Start Loading State
        isLoading = true

        if (currentSubTab == 0) {

            // Fetch the defined class-wise subjects (Catalog)
            db.collection("academic_catalog")
                .whereEqualTo("shift", selectedShift)
                .addSnapshotListener { snapshot, _ ->
                    definitions.clear()
                    snapshot?.documents?.mapNotNull { doc ->
                        // STRICT LOGIC: Capture the Document ID manually
                        val item = doc.toObject(SubjectDefinition::class.java)
                        item?.copy(id = doc.id)
                    }?.let { definitions.addAll(it) }
                    isLoading = false // Data fetched, stop loading
                }
        } else {
            // Fetch Faculty (Teacher Assignment)
            db.collection("users")
                .whereEqualTo("userType", "Teacher")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        isLoading = false
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val teachers = snapshot.documents.mapNotNull { doc ->
                            // Map the document and ensure ID is preserved
                            doc.toObject(FacultyMember::class.java)?.copy(id = doc.id)
                        }
                        facultyList.clear()
                        facultyList.addAll(teachers)
                        isLoading = false // Data fetched, stop loading
                    }
                }
        }
    }

    Scaffold(
        containerColor = BackgroundColor,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Define & Assign Subjects",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = PrimaryColor
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBackIos,
                            null,
                            tint = PrimaryColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceColor)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = SurfaceColor, tonalElevation = 8.dp) {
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
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = PrimaryColor,
                            indicatorColor = Color(0xFFE0F2F1)
                        )
                    )
                }
            }
        },
        // ADD THIS SECTION:
        floatingActionButton = {
            // Only show the FAB when on the "Catalog" tab
            if (currentSubTab == 0) {
                ExtendedFloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = PrimaryColor,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    icon = { Icon(Icons.Default.Add, null) },
                    text = { Text("New Class") }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            // Modern Tab Selector
            // --- FIX: Wrap Shift Selector in condition ---
            if (currentSubTab == 0) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = SurfaceColor,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .padding(12.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        ShiftPill(selectedShift == "Morning", "Morning") {
                            selectedShift = "Morning"
                        }
                        Spacer(Modifier.width(12.dp))
                        ShiftPill(selectedShift == "Evening", "Evening") {
                            selectedShift = "Evening"
                        }
                    }
                }
            }

                if (isLoading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFF047F79))
                    }
                } else {
                    // This handles the transition between Catalog and Faculty
                    AnimatedContent(targetState = currentSubTab, label = "tabTransition") { tab ->
                        if (tab == 0) {
                            CatalogList(
                                definitions.filter { it.shift == selectedShift }, // Filter by shift
                                onEdit = { editingDefinition = it },
                                onDelete = { id ->
                                    db.collection("academic_catalog").document(id).delete()
                                })
                        } else {
                            FacultyList(facultyList, onAssign = { selectedTeacher = it })
                        }
                    }
                }

        }

// --- Dialogs ---
        if (showAddDialog || editingDefinition != null) {
            DefineSubjectDialog(
                shift = selectedShift,
                editDefinition = editingDefinition,
                onDismiss = { showAddDialog = false; editingDefinition = null },
                onSave = { newDef ->
                    val collection = db.collection("academic_catalog")
                    if (newDef.id.isNotEmpty()) {
                        collection.document(newDef.id).set(newDef)
                    } else {
                        val ref = collection.document()
                        ref.set(newDef.copy(id = ref.id))
                    }
                    showAddDialog = false
                    editingDefinition = null
                }
            )
        }

        // Trigger the Assignment Dialog
        selectedTeacher?.let { teacher ->
            AssignSubjectToTeacherDialog(
                teacher = teacher,
                onDismiss = { selectedTeacher = null },
                // ... inside selectedTeacher?.let { teacher ->
                onConfirm = { entry ->
                    saveWorkloadToFirestore(db, teacher.id, entry) {
                        selectedTeacher = null
                    }
                },
                // Add a remove callback to your Dialog if you view current subjects there
                onRemove = { entryToRemove: WorkloadEntry -> // Explicitly define type here
                    db.collection("users").document(teacher.id)
                        .update("assignedWorkload", FieldValue.arrayRemove(entryToRemove))
                        .addOnSuccessListener {
                            Toast.makeText(context, "Subject Removed", Toast.LENGTH_SHORT).show()
                        }
                }
            )
        }
    }
}

@Composable
fun ShiftPill(selected: Boolean, text: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onClick() },
        color = if (selected) PrimaryColor else Color(0xFFECEFF1),
        shape = CircleShape
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            color = if (selected) Color.White else AccentGray,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
    }
}
@Composable
fun CatalogList(definitions: List<SubjectDefinition>, onEdit: (SubjectDefinition) -> Unit, onDelete: (String) -> Unit) {
    if (definitions.isEmpty()) {
        EmptyState(Icons.Default.CloudOff, "No classes defined yet.")
    } else {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(definitions) { item ->
                ClassSubjectCard(item, onEdit = { onEdit(item) }, onDelete = { onDelete(item.id) })
            }
        }
    }
}
@Composable
fun FacultyList(list: List<FacultyMember>, onAssign: (FacultyMember) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(list) { teacher ->
            // Use the TeacherItem function you already defined below
            TeacherItem(teacher = teacher, onAssign = { onAssign(teacher) })
        }
    }
}


@Composable
fun ClassSubjectCard(item: SubjectDefinition, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SurfaceColor),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(item.program, fontWeight = FontWeight.Black, fontSize = 18.sp, color = Color(0xFF047F79))
                    Text(item.level, fontSize = 14.sp, color = Color.Gray)
                }
                Row {
                    IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, null, tint = SecondaryColor, modifier = Modifier.size(20.dp)) }
                    IconButton(onClick = onDelete) { Icon(Icons.Default.DeleteOutline, null, tint = Color(0xFFEF5350), modifier = Modifier.size(20.dp)) }
                }
            }
            Spacer(Modifier.height(12.dp))
            // FlowRow-like layout for subjects using LazyRow
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(item.subjects) { subject ->
                    Surface(
                        color = Color(0xFFF1F8F7),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color(0xFFB2DFDB))
                    ) {
                        Text(
                            text = subject,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryColor
                        )
                    }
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
    editDefinition: SubjectDefinition? = null, // New Parameter
    onSave: (SubjectDefinition) -> Unit
) {
    // KEYED REMEMBER: This ensures states reset when editDefinition changes
    var program by remember(editDefinition) {
        mutableStateOf(editDefinition?.program ?: "")
    }
    var level by remember(editDefinition) {
        mutableStateOf(editDefinition?.level ?: "")
    }
    var currentSubject by remember { mutableStateOf("") }
    // KEYED REMEMBER for the list
    val subjectsList = remember(editDefinition) {
        mutableStateListOf<String>().apply {
            editDefinition?.subjects?.let { addAll(it) }
        }
    }


    // Logic: Morning programs vs Evening programs
    val programOptions = if (shift == "Morning")
        listOf("FSc Pre-Medical", "FSc Pre-Engineering", "FA", "ICS", "FA-IT", "BSc", "ADS")
    else
        listOf("BS IT", "BS English", "BS Psychology", "BBA", "BS Zoology")

    // --- TASK: SUB-LEVEL LOGIC (Years vs Semesters) ---
    val levelOptions = if (shift == "Morning") {
        listOf("1st Year", "2nd Year")
    } else {
        listOf("Sem 1",
            "Sem 2",
            "Sem 3",
            "Sem 4",
            "Sem 5",
            "Sem 6",
            "Sem 7",
            "Sem 8")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        SubjectDefinition(
                            editDefinition?.id ?: "",
                            shift = shift,
                            program = program,
                            level = level,
                            subjects = subjectsList.toList()
                        )
                    )
                },
                enabled = program.isNotEmpty() && level.isNotEmpty() && subjectsList.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryColor),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(if (editDefinition == null) "Save Definition" else "Update Definition")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = AccentGray) } },
        title = {
            Text(
                if (editDefinition == null) "Configure Class" else "Edit Class",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                var expandedProg by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = expandedProg,
                    onExpandedChange = { expandedProg = !expandedProg }) {
                    OutlinedTextField(
                        value = program, onValueChange = {}, readOnly = true,
                        label = { Text("Program") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expandedProg) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    ExposedDropdownMenu(
                        expanded = expandedProg,
                        onDismissRequest = { expandedProg = false }) {
                        programOptions.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p) },
                                onClick = { program = p; expandedProg = false })
                        }
                    }
                }
                // 2. FIXED: Level/Sub-Level Dropdown (No longer hardcoded text field)
                var expandedLevel by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = expandedLevel, onExpandedChange = { expandedLevel = it }) {
                    OutlinedTextField(
                        value = level, onValueChange = {}, readOnly = true,
                        label = { Text(if (shift == "Morning") "Select Year" else "Select Semester") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expandedLevel) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    ExposedDropdownMenu(expanded = expandedLevel, onDismissRequest = { expandedLevel = false }) {
                        levelOptions.forEach { l ->
                            DropdownMenuItem(text = { Text(l) }, onClick = { level = l; expandedLevel = false })
                        }
                    }
                }

                // 3. Subject Add Section (Remains same)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = currentSubject, onValueChange = { currentSubject = it },
                        label = { Text("Add Subject") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (currentSubject.isNotBlank()) {
                                subjectsList.add(currentSubject.trim()); currentSubject = ""
                            }
                        },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = Color(
                                0xFFE0F2F1
                            )
                        )
                    ) { Icon(Icons.Default.AddCircle, null, tint = PrimaryColor) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    subjectsList.forEach { s ->
                        Surface(color = Color(0xFFF5F5F5), shape = RoundedCornerShape(8.dp)) {
                            Row(
                                Modifier
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(s, fontSize = 12.sp)
                                IconButton(
                                    onClick = { subjectsList.remove(s) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        null,
                                        tint = Color.Red,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        containerColor = SurfaceColor,
        shape = RoundedCornerShape(24.dp)
    )
}
@Composable
fun TeacherItem(teacher: FacultyMember, onAssign: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Updated AsyncImage to handle the missing placeholder error
            AsyncImage(
                model = teacher.profileImageUrl.ifEmpty {
                    // Use a system default icon if you don't have a custom drawable
                    "https://cdn-icons-png.flaticon.com/512/149/149071.png"
                },
                contentDescription = "Profile Picture",
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(Color.LightGray),
                contentScale = ContentScale.Crop
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(text = teacher.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(text = teacher.teacherSubject, color = Color.Gray, fontSize = 12.sp)
            }

            IconButton(onClick = onAssign) {
                Icon(Icons.Default.Add, contentDescription = "Assign", tint = Color(0xFF047F79))
            }
        }
    }
}

@Composable
fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, modifier = Modifier.size(64.dp), tint = Color(0xFFCFD8DC))
        Spacer(Modifier.height(16.dp))
        Text(text, color = AccentGray, fontWeight = FontWeight.Medium)
    }
}


@Composable
fun paddingText(text: String) {
    Text(text, modifier = Modifier.padding(vertical = 8.dp), fontWeight = FontWeight.Bold, fontSize = 14.sp)
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignSubjectToTeacherDialog(
    teacher: FacultyMember,
    onDismiss: () -> Unit,
    onConfirm: (WorkloadEntry) -> Unit,
    onRemove: (WorkloadEntry) -> Unit // ADD THIS LINE
) {
    val db = Firebase.firestore
    val catalog = remember { mutableStateListOf<SubjectDefinition>() }

    // Logic: If teacher is "Both", let Admin choose which catalog to pull from
    var activeShift by remember { mutableStateOf(if(teacher.shift == "Both") "Morning" else teacher.shift) }

    var selProgram by remember { mutableStateOf("") }
    var selLevel by remember { mutableStateOf("") }
    var selSubject by remember { mutableStateOf("") }
// 1. Add a specific loading state for the catalog
    var isCatalogLoading by remember { mutableStateOf(false) }
// 2. Updated Logic: Use DisposableEffect to handle onDispose
    DisposableEffect(activeShift) {
        isCatalogLoading = true
        catalog.clear() // Clear immediately to avoid "ghost data"
        val listener = db.collection("academic_catalog")
            .whereEqualTo("shift", activeShift)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    isCatalogLoading = false
                    return@addSnapshotListener
                }
                snapshot?.let {
                    val newCatalog = it.documents.mapNotNull { doc ->
                        doc.toObject(SubjectDefinition::class.java)
                    }
                    // 2. Update list and stop loading
                    catalog.clear()
                    catalog.addAll(newCatalog)
                    isCatalogLoading = false
                }
            }
        // Clean up the listener when activeShift changes or dialog closes
        onDispose {
            listener.remove()
        }
    }

    // 2. Updated Logic: Use addSnapshotListener and clear list immediately


    val availablePrograms = catalog.map { it.program }.distinct()
    // 1. Add this at the top of your Dialog function
    var isProcessing by remember { mutableStateOf(false) }

    // Updated Logic: availableLevels is now filtered by the selected program
    val availableLevels = catalog.filter { it.program == selProgram }.map { it.level }.distinct() .sorted() // Optional: keeps 1st Year before 2nd Year
    // Updated Logic: availableSubjects filters by both program AND sublevel
    val availableSubjects = catalog.find { it.program == selProgram && it.level == selLevel }?.subjects ?: emptyList()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceColor,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Assign Workload to ${teacher.name}",fontWeight = FontWeight.Bold, color = PrimaryColor) },
        text = {
            // Added vertical scroll to handle the list and inputs
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                // --- 1. PREVIEW EXISTING ASSIGNMENTS ---
                if (teacher.assignedWorkload.isNotEmpty()) {
                    Text("Current Assignments:", style = MaterialTheme.typography.labelMedium, color = PrimaryColor)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        teacher.assignedWorkload.forEach { work ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            )
                            {
                                Text(
                                    "• ${work.assignedSubject} (${work.program} - ${work.level})",
                                    fontSize = 11.sp,
                                    color = Color.DarkGray,
                                    modifier = Modifier.weight(1f) // Takes up remaining space
                                )
                                // THE REMOVE BUTTON
                                IconButton(
                                    onClick = { onRemove(work) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove Subject",
                                        tint = Color.Red,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                }
                //     1. Shift Selector (Only visible if teacher works 'Both' shifts)
                if (teacher.shift == "Both") {
                    Text("Select Catalog Shift", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Morning", "Evening").forEach { s ->
                            FilterChip(
                                selected = activeShift == s,
                                onClick = {
                                    activeShift = s
                                    // Reset selections immediately so they don't point to old catalog items
                                    selProgram = ""
                                    selLevel = ""
                                    selSubject = ""
                                },
                                label = { Text(s) }
                            )
                        }
                    }
                }
                // 2. Program Selection
                paddingText("Program")
                var progExp by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = progExp, onExpandedChange = { progExp = it }) {
                    OutlinedTextField(
                        value = if (isCatalogLoading) "Loading..." else selProgram,
                        onValueChange = {}, readOnly = true,
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        trailingIcon = {
                            if (isCatalogLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            else ExposedDropdownMenuDefaults.TrailingIcon(progExp)
                        },
                        placeholder = { Text("Select Program") }
                    )
                    ExposedDropdownMenu(
                        expanded = progExp && !isCatalogLoading, // Don't open if loading
                        onDismissRequest = { progExp = false }) {
                        availablePrograms.forEach { p ->
                            DropdownMenuItem(text = { Text(p) }, onClick = {
                                selProgram = p
                                selLevel = "" // Reset level and subject when program changes
                                selSubject = ""
                                progExp = false
                            })
                        }
                    }
                }
                // 3. Sub-Level Selection (Dynamic Year/Semester based on catalog)
                paddingText(if (activeShift == "Morning") "Year" else "Semester")
                var lvlExp by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = lvlExp, onExpandedChange = { lvlExp = it }) {
                    OutlinedTextField(
                        value = selLevel, onValueChange = {}, readOnly = true,
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        enabled = selProgram.isNotEmpty(),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(lvlExp) },
                        placeholder = { Text("Select Level") }
                    )
                    ExposedDropdownMenu(expanded = lvlExp, onDismissRequest = { lvlExp = false }) {
                        availableLevels.forEach { l ->
                            DropdownMenuItem(text = { Text(l) }, onClick = {
                                selLevel = l
                                selSubject = "" // Reset subject when level changes
                                lvlExp = false
                            })
                        }
                    }
                }
                // 4. Subject Selection
                paddingText("Subject")
                var subExp by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = subExp, onExpandedChange = { subExp = it }) {
                    OutlinedTextField(
                        value = selSubject, onValueChange = {}, readOnly = true,
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        enabled = selLevel.isNotEmpty(),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(subExp) },
                        placeholder = { Text("Select Subject") }
                    )
                    ExposedDropdownMenu(expanded = subExp, onDismissRequest = { subExp = false }) {
                        availableSubjects.forEach { s ->
                            DropdownMenuItem(text = { Text(s) }, onClick = {
                                selSubject = s
                                subExp = false
                            })

                        }
                    }
                }
            }
        },
        confirmButton = {
            val context = LocalContext.current // Get context for Toast
            Button(
                onClick = {
                    if (isProcessing) return@Button // Prevent double clicks
                    isProcessing = true // Start loading feedback

                    val newEntry = WorkloadEntry(
                        shift = activeShift,
                        program = selProgram,
                        level = selLevel,
                        assignedSubject = selSubject
                    )

                    // --- CONFLICT CHECK LOGIC ---
                    db.collection("users")
                        .whereEqualTo("userType", "Teacher")
                        .get()
                        .addOnSuccessListener { snapshot ->
                            var alreadyAssignedTo: String? = null

                            for (document in snapshot.documents) {
                                // Extract the workload array from each teacher
                                val workload = document.get("assignedWorkload") as? List<Map<String, Any>>

                                // Check if any entry in their workload matches our new selection
                                val hasConflict = workload?.any {
                                    it["program"] == selProgram &&
                                            it["level"] == selLevel &&
                                            it["assignedSubject"] == selSubject &&
                                            it["shift"] == activeShift
                                } ?: false
                                if (hasConflict) {
                                    alreadyAssignedTo = document.getString("name") ?: "Another Teacher"
                                    break
                                }
                            }

                            if (alreadyAssignedTo != null) {
                                isProcessing = false // Stop loading to show error
                                // ❌ Conflict found: Show Toast
                                Toast.makeText(
                                    context,
                                    "Subject already booked with $alreadyAssignedTo",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                // ✅ No conflict: Proceed with assignment
                                onConfirm(newEntry)
                            }
                        }
                        .addOnFailureListener {
                            isProcessing = false
                            Toast.makeText(context, "Error checking availability", Toast.LENGTH_SHORT).show()
                        }
                },
                enabled = selProgram.isNotEmpty() && selLevel.isNotEmpty() && selSubject.isNotEmpty() ,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryColor)
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Assign Subject")
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}


@Composable
fun TeacherWorkloadTags(teacher: FacultyMember, onRemove: (WorkloadEntry) -> Unit) {    androidx.compose.foundation.layout.FlowRow(
    modifier = Modifier.padding(8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp)
) {
    teacher.assignedWorkload.forEach { entry ->
        InputChip(
            selected = true,
            onClick = { },
            label = {
                Text("${entry.assignedSubject} (${entry.level})", fontSize = 10.sp)
            },
            trailingIcon = {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Remove",
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { onRemove(entry) },
                    tint = Color.Red
                )
            },
            colors = InputChipDefaults.inputChipColors(
                selectedContainerColor = Color(0xFFF1F8F7)
            )
        )
    }
}
}

// Global logic same as your requirements
fun saveWorkloadToFirestore(
    db: FirebaseFirestore,
    teacherId: String,
    newEntry: WorkloadEntry,
    onSuccess: () -> Unit
){
    // 1. First, check if ANY teacher already has this subject for this specific class
    db.collection("users")
        .whereEqualTo("userType", "Teacher")
        .get()
        .addOnSuccessListener { snapshot ->
            var existingTeacherName = ""

            for (doc in snapshot.documents) {
                val workload = doc.get("assignedWorkload") as? List<Map<String, Any>> ?: emptyList()
                val conflict = workload.any {
                    it["assignedSubject"] == newEntry.assignedSubject &&
                            it["program"] == newEntry.program &&
                            it["level"] == newEntry.level
                }
                if (conflict && doc.id != teacherId) {
                    existingTeacherName = doc.getString("name") ?: "Another Teacher"
                    break
                }
            }

            if (existingTeacherName.isNotEmpty()) {
                // SUBJECT ALREADY TAKEN
                onSuccess() // Close dialog
                // Note: You should ideally pass a context to show a Toast here
            } else {
                // 2. No conflict, proceed to update the selected teacher
                db.collection("users").document(teacherId)
                    .update("assignedWorkload", FieldValue.arrayUnion(newEntry))
                    .addOnSuccessListener { onSuccess() }
            }
        }
}