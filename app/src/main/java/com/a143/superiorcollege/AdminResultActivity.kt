package com.a143.superiorcollege

import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.copy
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.forEach
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.a143.superiorcollege.ui.theme.SuperiorCollegeTheme
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.isEmpty
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.google.firebase.Firebase
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import com.google.firebase.storage.storage


// --- DATA CLASSES FOR THIS MODULE ---
// This should ideally be in ResultModels.kt but is placed here to ensure no errors.
// If you get a "Redeclaration" error, delete this and add `import com.a143.superiorcollege.ResultDashboardItem`
data class StudentMidResult(
    val studentName: String = "",
    val rollNumber: String = "",
    val totalMarks: Int = 0,
    val status: String = "Pending",
    val marks: List<MarkEntry> = emptyList(),// Must match the array in Firestore
    val finalResultUrl: String = "" // Add this for the Cloudinary PDF link
){
    // FIX: Explicit toIntOrNull() resolves Overload Resolution Ambiguity
    val totalObtained: Int get() = marks.sumOf { it.obtainedMarks.toIntOrNull() ?: 0 }
    val totalMax: Int get() = marks.sumOf { it.totalMarks.toIntOrNull() ?: 0 }

    val percentage: Float get() = if (totalMax > 0) (totalObtained.toFloat() / totalMax.toFloat()) * 100 else 0f
}
data class MarkEntry(
    val subject: String = "",
    val subjectName: String = "0",
    val obtainedMarks: String = "0",
    val totalMarks: String = ""
)


data class ResultDashboardItem(
    val title: String,
    val description: String, // Added this field to match your UI usage
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val color: androidx.compose.ui.graphics.Color
)

data class StudentGradeRecord(
    val rollNumber: String,
    val name: String,
    val marks: Double?, // Null means incomplete
    val totalMarks: Double = 100.0,
    val isDuplicate: Boolean = false
) {
    // Auto-calculate Pass/Fail and GPA
    val percentage: Double = marks?.let { (it / totalMarks) * 100 } ?: 0.0
    val isPass: Boolean = percentage >= 50.0 // passing criteria
    val gpa: Double = when {
        percentage >= 80 -> 4.0
        percentage >= 70 -> 3.5
        percentage >= 60 -> 3.0
        percentage >= 50 -> 2.5
        else -> 0.0
    }
}
// Data models aligned with Teacher and Admin Modules
data class ExamResult(
    val studentName: String = "",
    val rollNumber: String = "",
    val finalResultUrl: String = "",
    val marks: List<SubjectMark> = emptyList()
)

// Data Models matching the Teacher/Admin Logic
data class SubjectMark(
    val subject: String = "",        // Matches "subject" key from Teacher Module
    val obtainedMarks: String = "0", // Stored as String
    val totalMarks: String = "0"     // Stored as String
)




class AdminResultActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SuperiorCollegeTheme {
                val navController = rememberNavController()
                // Inside AdminResultActivity : ComponentActivity()
                NavHost(navController = navController, startDestination = "result_dashboard") {composable("result_dashboard") {
                    ResultDashboardScreen(navController, onBackClick = { finish() })
                }
                    composable("Admin-result") {
                        AdminResultScreen(navController)
                    }
                    // FIXED ROUTE: Matches "submitted_marks_list/$selectedProgram"
                    composable(
                        route = "submitted_marks_list/{program}/{subLevel}",
                        arguments = listOf(
                            navArgument("program") { type = NavType.StringType },
                            navArgument("subLevel") { type = NavType.StringType }
                        )
                    ) { backStackEntry ->
                        val program = backStackEntry.arguments?.getString("program") ?: ""
                        val subLevel = backStackEntry.arguments?.getString("subLevel") ?: ""
                        SubmittedMarksListScreen(
                            navController = navController,
                            program = program,
                            subLevel = subLevel,
                        )
                    }

                    composable ("result_publication") {
                        ResultPublicationScreen(navController)
                    }

                }
            }
        }
    }
}

// --- SCREEN 1: Result Dashboard ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultDashboardScreen(navController: NavController, onBackClick: () -> Unit) {
    val dashboardItems = listOf(
        ResultDashboardItem("View & Upload", "View Mids & Upload Finals", Icons.Default.AccountTree, Color(0xFF29B6F6)),
        ResultDashboardItem("Publication", "Publish results to Portals", Icons.Default.LockClock, Color(0xFFFFA726))
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Result Management", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) { Icon(Icons.Default.ArrowBack, "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF047F79),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { paddingValues ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(dashboardItems) { item ->
                ResultDashboardCard(item = item, onClick = {
                    when (item.title) {
                        "View & Upload" -> navController.navigate("Admin-result")
                         "Publication" -> navController.navigate("result_publication")
                        else -> Toast.makeText(navController.context, "${item.title} Clicked", Toast.LENGTH_SHORT).show()
                    }
                })
            }
        }
    }
}

// --- SCREEN 2: Structure Management (CORRECTED LOGIC) ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminResultScreen(navController: NavController) {
    val context = LocalContext.current
    val storage = com.google.firebase.Firebase.storage
    val db = com.google.firebase.Firebase.firestore
    var isUploading by remember { mutableStateOf(false) }

    // --- Business Logic Data ---
    val shifts = listOf("Morning (Intermediate/BSc)", "Evening (BS)")
    val morningPrograms =
        listOf("FSc Pre-Medical", "FSc Pre-Engineering", "ICS", "FA", "BSc", "FA-IT", "ADS")
    val eveningPrograms = listOf("BS Psychology", "BBA", "BS IT", "BS English", "BS Zoology")
    var selectedSubLevel by remember { mutableStateOf("") } // Task 2: Sub-level state

    // --- State Management ---
    var academicYear by remember { mutableStateOf("2025") }
    var selectedShift by remember { mutableStateOf(shifts[1]) }
    var selectedProgram by remember { mutableStateOf("") }
    var selectedYearOrSemester by remember { mutableStateOf("") }
    var studentQuery by remember { mutableStateOf("") } // For searching student
    // Dynamic sections based on shift
    val sections = remember(selectedShift) {
        if (selectedShift.contains("Evening")) {
            listOf("Sem 1", "Sem 2", "Sem 3", "Sem 4", "Sem 5", "Sem 6", "Sem 7", "Sem 8")
        } else {
            listOf("1st Year", "2nd Year")
        }
    }
    var selectedSection by remember { mutableStateOf(sections.first()) }
     // Sync section when shift changes
    LaunchedEffect(selectedShift) {
        if (!sections.contains(selectedSection)) {
            selectedSection = sections.first()
        }
    }
    // --- Dynamic lists based on shift selection ---
    val currentPrograms =
        if (selectedShift.contains("Morning")) morningPrograms else eveningPrograms

    LaunchedEffect(selectedShift) {
        selectedProgram = ""
        selectedYearOrSemester = ""
        academicYear = if (selectedShift.contains("Morning")) {
            java.util.Calendar.getInstance().get(java.util.Calendar.YEAR).toString()
        } else {
            val startYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            "${startYear}-${startYear + 4}"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("View & Upload Results", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF047F79), titleContentColor = Color.White, navigationIconContentColor = Color.White)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section 1: Select the context (Year, Shift, Program)
            Text(
                "Select Program",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            StatelessFilterDropdown(
                label = "Shift",
                options = shifts,
                selectedText = selectedShift
            ) { selectedShift = it }
            StatelessFilterDropdown(
                label = "Program",
                options = currentPrograms,
                selectedText = selectedProgram
            ) { selectedProgram = it }


            // 3. Sub-Level Selection (Task 2: Dynamic Year/Semester)
            if (selectedProgram.isNotEmpty()) {
                val subLevels =  if (selectedShift.contains("Evening")) {
                    listOf("Sem 1", "Sem 2", "Sem 3", "Sem 4", "Sem 5", "Sem 6", "Sem 7", "Sem 8")
                } else {
                    listOf("1st Year", "2nd Year")
                }
                Text(if (selectedShift.contains("Morning"))  "Select Year" else "Select Semester", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(subLevels) { level ->
                        FilterChip(
                            selected = selectedSubLevel == level,
                            onClick = { selectedSubLevel = level },
                            label = { Text(level) }
                        )
                    }
                }
            }
            Button(
                onClick = {
                    if (selectedProgram.isNotEmpty() ) {
                        // Navigate to the list screen with the selected parameters
                        navController.navigate("submitted_marks_list/$selectedProgram/$selectedSubLevel")
                    } else {
                        val errorMsg = if (selectedShift.contains("Morning")) "Select Program and Year" else "Select Program and Semester"
                        Toast.makeText(context, errorMsg, Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047F79))
            ) {
                // --- REVISED Section 3: View MidTerm Results ---
                Icon(Icons.Default.Settings, contentDescription = null, tint = Color(0xFFF0F8F8))

                Text(
                    "View Mid-Term Results",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // --- REVISED Section 2: Final Result Upload ---
            Text(
                "Upload Final Board/University Result",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = studentQuery,
                onValueChange = { studentQuery = it },
                label = { Text("Enter Student Roll Number") },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true
            )

            val launcher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent()
            ) { uri: Uri? ->
                uri?.let { fileUri ->
                    if (studentQuery.isBlank()) {
                        Toast.makeText(context, "Enter Roll Number first", Toast.LENGTH_SHORT)
                            .show()
                        return@let
                    }
                    isUploading = true
                    // Inside your StructureManagementScreen launcher block:
                    uploadToCloudinary(
                        context = context,      // The Context from LocalContext.current
                        fileUri = fileUri,      // The Uri from the picker
                        rollNumber = studentQuery.trim(),
                        onComplete = { success ->
                            isUploading = false
                            if (success) studentQuery = "" // Clear search on success
                        }
                    )// Note: isUploading should be set to false inside the onSuccess/onError of uploadToCloudinary

                }

            }

        // --- 2. THE UPLOAD BUTTON ---
        // This MUST stay inside the Column to use align(Alignment.End)
        Button(
                    modifier = Modifier.align(Alignment.End),
                    onClick = { launcher.launch("application/pdf") }, // Opens file picker for PDF
                    enabled = !isUploading && studentQuery.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047F79))
                ) {
                    if (isUploading) {
                        // FIX: Correct Material 3 CircularProgressIndicator parameters
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            Icons.Default.FileUpload,
                            null,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text("Upload Board Result (PDF)")
                    }
                }

                // --- SEARCH STATUS (Logic for Section 2) ---
                if (studentQuery.isNotBlank()) {
                    Text(
                        text = "Files will be linked to student matching: $studentQuery",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF047F79)
                    )
                }


            // Add some bottom padding for scroll
            Spacer(Modifier.height(24.dp))

        }
    }
}

private fun linkFinalResultToStudent(
    context: android.content.Context,
    db: com.google.firebase.firestore.FirebaseFirestore,
    resultUrl: String, // Changed from Uri to String
    rollNumber: String,
    onComplete: (Boolean) -> Unit
) {
    // 1. First, find the Student UID using the Roll Number
    db.collection("users")
        .whereEqualTo("rollNumber", rollNumber)
        .whereEqualTo("userType", "Student")
        .get()
        .addOnSuccessListener { querySnapshot ->
            if (querySnapshot.isEmpty) {
                Toast.makeText(context, "No student found with Roll: $rollNumber", Toast.LENGTH_LONG).show()
                onComplete(false)
                return@addOnSuccessListener
            }

            val studentDoc = querySnapshot.documents.first()
            val studentUid = studentDoc.id
            val studentName = studentDoc.getString("name") ?: "Student"


            val batch = db.batch()

            // 3. Update User Profile (For Student Dashboard Button)
            val userRef = db.collection("users").document(studentUid)
            batch.update(userRef, "finalResultUrl", resultUrl)

            // 4. Update final_results Collection (For Parent Dashboard List)
            val resultRef = db.collection("final_results").document(studentUid)
            batch.set(resultRef, mapOf(
                "studentName" to studentName,
                "rollNumber" to rollNumber,
                "finalResultUrl" to resultUrl,
                "status" to "Announced",
                "timestamp" to com.google.firebase.Timestamp.now()
            ), SetOptions.merge())

            batch.commit().addOnSuccessListener {
                Toast.makeText(context, "Result linked to $studentName", Toast.LENGTH_SHORT).show()
                onComplete(true)
            }.addOnFailureListener {
                onComplete(false)
            }
        }
        .addOnFailureListener {
            Toast.makeText(context, "Search failed", Toast.LENGTH_SHORT).show()
            onComplete(false)
        }
}


// Screen 3: Submitted Marks List(NEW)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmittedMarksListScreen(
    navController: NavController,
    program: String,
    subLevel: String
) {
    val db = Firebase.firestore
    val results = remember { mutableStateListOf<StudentMidResult>() }
    var isLoading by remember { mutableStateOf(true) }

    // Fetch data from Firebase
    LaunchedEffect(program, subLevel) {
        isLoading = true
        // Path: mid_term_results -> BS IT -> Semester 1 -> Documents
        db.collection("mid_term_results")
            .document(program)
            .collection(subLevel) // FIXED: Changed from "records" to the actual section name
            .get()
            .addOnSuccessListener { snapshot ->
                results.clear()
                val fetched = snapshot.toObjects(StudentMidResult::class.java)
                results.addAll(fetched)
                isLoading = false
            }
            .addOnFailureListener { e->
                isLoading = false
                Log.e("FirestoreError", "Error: ${e.message}")
            }
    }
    // UI Logic to show message if list is empty
    if (!isLoading && results.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No results found for $program - $subLevel")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Mid-Term Results", style = MaterialTheme.typography.titleMedium)
                        Text("$program - $subLevel", style = MaterialTheme.typography.bodySmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF047F79),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { paddingValues ->
        Box(modifier = Modifier
            .padding(paddingValues)
            .fillMaxSize()) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Color(0xFF047F79))
            } else if (results.isEmpty()) {
                // --- TASK 1 FIX: Show message instead of blank screen ---
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = Color.Gray)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Marks are not yet submitted by the teacher for $program - $subLevel.",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.Gray
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(results) { result ->
                        StudentResultCard(result)
                    }
                }
            }
        }
    }
}
// --HELPER COMPONENTS ---
@Composable
private fun StudentResultCard(result: StudentMidResult) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(2.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header: Name and Roll No
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(result.studentName, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Roll No: ${result.rollNumber}", color = Color.Gray, fontSize = 14.sp)
                }
            }


            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), thickness = 0.5.dp)

            // Marks Table Header
            Row(modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp)) {
                Text("Subject", modifier = Modifier.weight(2f), fontWeight = FontWeight.Bold, color = Color.Gray, fontSize = 12.sp)
                Text("Obtained", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = Color.Gray, fontSize = 12.sp)
                Text("Total", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, textAlign = TextAlign.End, color = Color.Gray, fontSize = 12.sp)
            }
            // Loop through marks list
            result.marks.forEach { mark ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Use 'mark.subject' to match the teacher's upload key
                    Text(mark.subject, modifier = Modifier.weight(2f), fontSize = 14.sp)
                    Text(mark.obtainedMarks, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(mark.totalMarks, modifier = Modifier.weight(1f), textAlign = TextAlign.End, fontSize = 14.sp)
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // Footer: Calculation Logic
            // FIX: Explicit toIntOrNull() call resolves the Overload Resolution Ambiguity
            val totalObtained = result.marks.sumOf { it.obtainedMarks.toIntOrNull() ?: 0 }
            val totalPossible = result.marks.sumOf { it.totalMarks.toIntOrNull() ?: 0 }

            val percentage = if (totalPossible > 0) {
                (totalObtained.toFloat() / totalPossible.toFloat()) * 100
            } else 0f

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Total: $totalObtained / $totalPossible",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color(0xFF047F79)
                    )
                    Text("Aggregate Score", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                }

                // Percentage Badge
                Surface(
                    color = (if (percentage >= 40f) Color(0xFFE8F5E9) else Color(0xFFFFEBEE)),
                    shape = RoundedCornerShape(8.dp)
                ){
                    Text(
                        text = "${"%.1f".format(percentage)}%",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        color = if (percentage >= 40f) Color(0xFF2E7D32) else Color.Red,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp
                    )
                }
            }
        }
    }
}



// --- HELPER COMPONENTS (DEFINED AT TOP-LEVEL) ---

@Composable
private fun ResultDashboardCard(item: ResultDashboardItem, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),

        colors = CardDefaults.cardColors(containerColor = item.color.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(item.color),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.title,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            Column {
                Text(text = item.title, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = item.color)
                Text(text = item.description, fontSize = 13.sp, color = Color.Gray)
            }
        }
    }
}





@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultPublicationScreen(navController: NavController) {
    val db = Firebase.firestore
    val context = LocalContext.current
    // In a real app, you'd fetch classes from Firestore. For simplicity:
    // We fetch the list of programs you defined earlier
    val morningPrograms =
        listOf("FSc Pre-Medical", "FSc Pre-Engineering", "ICS", "FA", "BSc", "FA-IT", "ADS")
    val eveningPrograms = listOf("BS Psychology", "BBA", "BS IT", "BS English", "BS Zoology")
    val allPrograms = morningPrograms + eveningPrograms

    var selectedShift by remember { mutableStateOf("Evening (BS)") }
    var selectedProgram by remember { mutableStateOf("") }
    var isPublishing by remember { mutableStateOf(false) }

    // Logic for Sub-Levels (The fix for your Year/Semester issue)
    val subLevels = if (selectedShift == "Morning") {
        listOf("1st Year", "2nd Year")
    } else {
        listOf(
            "Sem 1",
            "Sem 2",
            "Sem 3",
            "Sem 4",
            "Sem 5",
            "Sem 6",
            "Sem 7",
            "Sem 8"
        )
    }

    val currentPrograms = if (selectedShift == "Morning") morningPrograms else eveningPrograms


    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Publish Portal", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() })
                    {
                        Icon(Icons.Default.ArrowBack, "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF047F79),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        // FIX: Use Column with verticalScroll instead of nested LazyColumns
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

                Text(
                    "Result Visibility Control",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color(0xFF047F79),
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    "Switching a program 'ON' allows Students and Parents to view their Mid-Term marks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                // 1. Shift Selection
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Morning", "Evening").forEach { shift ->
                        FilterChip(
                            selected = selectedShift == shift,
                            onClick = {
                                selectedShift = shift
                                selectedProgram = "" // Reset program on shift change
                            },
                            label = { Text(shift) }
                        )
                    }
                }
                // 2. Program Selection
                Text(
                    "Select Program",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    items(currentPrograms) { prog ->
                        FilterChip(
                            selected = selectedProgram == prog,
                            onClick = { selectedProgram = prog },
                            label = { Text(prog) }
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // 3. Sub-Level List (Toggles)
            if (selectedProgram.isNotEmpty()) {
                Text(
                    "Publishing for $selectedProgram",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                // List the toggles for each Year or Semester
                subLevels.forEach { level ->
                    PublicationToggleCard(program = selectedProgram, subLevel = level)
                }
            } else {
                Box(modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp), contentAlignment = Alignment.Center) {
                    Text("Please select a program to see years/semesters", color = Color.Gray)
                }
            }

        }
    }
}

// --- TOP LEVEL FUNCTIONS ---

// --- Add this data class at the top level (outside any function) ---
data class ParentExamResult(
    val marks: List<Map<String, Any>> = emptyList(),
    val studentName: String = "",
    val rollNumber: String = "",
    val totalMarks: Int = 0,
    val obtainedMarks: Int = 0,
    val percentage: Double = 0.0,
    val grade: String = "",
    val status: String = "Result Declared"
)

fun syncResultsToParentPortal(db: com.google.firebase.firestore.FirebaseFirestore, program: String, subLevel: String) {
    db.collection("mid_term_results")
        .document(program)
        .collection(subLevel)
        .get()
        .addOnSuccessListener { snapshot ->
            for (doc in snapshot.documents) {
                val marksList = doc.get("marks") as? List<Map<String, Any>> ?: emptyList()

                // FIX: Use toIntOrNull() because Teacher module saves marks as Strings
                val totalObtained = marksList.sumOf { (it["obtainedMarks"]?.toString())?.toIntOrNull() ?: 0 }
                val totalMax = marksList.sumOf { (it["totalMarks"]?.toString())?.toIntOrNull() ?: 0 }
                val percent = if (totalMax > 0) (totalObtained.toFloat() / totalMax * 100).toDouble() else 0.0


                // Update the same document with calculated totals so Parent/Student don't have to calculate on the fly
                db.collection("mid_term_results")
                    .document(program)
                    .collection(subLevel)
                    .document(doc.id)
                    .update(mapOf(
                        "totalObtained" to totalObtained,
                        "totalMax" to totalMax,
                        "percentage" to percent,
                        "status" to "Result Declared"
                    ))
            }
        }
}



@Composable
fun PublicationToggleCard(program: String, subLevel: String) {
    val db = Firebase.firestore
    var isPublished by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    val context = LocalContext.current
    // Unique key for this specific combination: e.g., "publish_ICS_1st Year"
    val settingKey = "publish_${program}_${subLevel}"

// Sync with Firestore state on load
    LaunchedEffect(program, subLevel) {
        isLoading = true
        db.collection("metadata").document("result_settings")
            .get()
            .addOnSuccessListener { snapshot ->
                if (snapshot.exists()) {
                    // Check if the field "publish_BS IT" etc exists
                    isPublished = snapshot.getBoolean(settingKey) ?: false
                }
                isLoading = false
            }
            .addOnFailureListener { isLoading = false }
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isPublished) Color(0xFFE8F5E9) else Color(0xFFF5F5F5)
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = subLevel, fontWeight = FontWeight.Bold)
                Text(
                    text = if (isPublished) "Status: Visible to Students & Parents" else "Status: Hidden",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isPublished) Color(0xFF2E7D32) else Color.Gray
                )
                Text(
                    text = " ${ if (isPublished) "Live on Portal" else "Publish to Portal"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isPublished) Color(0xFF2E7D32) else Color.Gray
                )
            }

            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            } else {
                Switch(
                    checked = isPublished,
                    onCheckedChange = { checked ->
                        isPublished = checked
                        // Update the global flag in Firestore
                        // We use program here because that is the name of the parameter passed to this function
                        db.collection("metadata").document("result_settings")
                            .set(mapOf(settingKey to checked), SetOptions.merge())
                            .addOnSuccessListener {
                                // 2. If turned ON, sync data to Parent Portal automatically
                                if (checked) {
                                    syncResultsToParentPortal(db, program, subLevel)
                                }
                            }
                            .addOnFailureListener {
                                isPublished = !checked // Revert UI if network fails
                                Toast.makeText(context, "Update failed", Toast.LENGTH_SHORT).show()

                            }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(0xFF047F79)
                    )
                )
            }
        }
    }
}








// --- FULL CORRECTED UPLOAD LOGIC ---

fun uploadToCloudinary(
    context: android.content.Context,
    fileUri: Uri,
    rollNumber: String,
    onComplete: (Boolean) -> Unit
) {
    val db = com.google.firebase.Firebase.firestore

    com.cloudinary.android.MediaManager.get().upload(fileUri)
        .option("resource_type", "raw") // Essential for PDF support
        .option("folder", "student_results")
        .option("public_id", "result_${rollNumber}_${System.currentTimeMillis()}")
        .option("type", "upload")
        .callback(object : com.cloudinary.android.callback.UploadCallback {

            override fun onStart(requestId: String?) {}

            override fun onProgress(requestId: String?, bytes: Long, totalBytes: Long) {}

            override fun onSuccess(requestId: String?, resultData: Map<*, *>?) {
                val finalPdfUrl = resultData?.get("secure_url")?.toString() ?: ""

                if (finalPdfUrl.isEmpty()) {
                    Toast.makeText(context, "Failed to get URL from Cloudinary", Toast.LENGTH_SHORT).show()
                    onComplete(false)
                    return
                }

                // STEP 1: Find the student by Roll Number
                db.collection("users")
                    .whereEqualTo("rollNumber", rollNumber)
                    .get()
                    .addOnSuccessListener { snapshot ->
                        val doc = snapshot.documents.firstOrNull()

                        if (doc != null) {
                            val studentId = doc.id
                            val studentName = doc.getString("name") ?: "Unknown Student"
                            val studentClass = doc.getString("className") ?: ""

                            if (studentClass.isEmpty()) {
                                Toast.makeText(context, "Student has no class assigned!", Toast.LENGTH_SHORT).show()
                                onComplete(false)
                                return@addOnSuccessListener
                            }
                            // STEP 2: Update Student Profile (For Student App)
                            doc.reference.update("finalResultUrl", finalPdfUrl)

                            // STEP 3: Update Parent Portal Record (Matches Parent Screen Logic)
                            // We use the flattened path: final_results -> records -> marks -> {studentId}
                            val parentUpdate = mapOf(
                                "studentName" to studentName,
                                "rollNumber" to rollNumber,
                                "finalResultUrl" to finalPdfUrl,
                                "status" to "Final Result Announced",
                                "marks" to emptyList<Map<String, Any>>() // Placeholder for structure
                            )

                            // CORRECTED PATH: Parent Dashboard filters by studentClass
                            db.collection("final_results")
                                .document(studentClass) // Use dynamic class name here
                                .collection("records")  // Standard collection name
                                .document(studentId)    // Student UID
                                .set(parentUpdate, com.google.firebase.firestore.SetOptions.merge())
                                .addOnSuccessListener {
                                    Toast.makeText(context, "Published to Student & Parent Portals!", Toast.LENGTH_SHORT).show()
                                    onComplete(true)
                                }
                                .addOnFailureListener {
                                    Toast.makeText(context, "Parent Portal Sync Failed", Toast.LENGTH_SHORT).show()
                                    onComplete(false)
                                }
                        } else {
                            Toast.makeText(context, "Roll Number $rollNumber not found!", Toast.LENGTH_SHORT).show()
                            onComplete(false)
                        }
                    }
                    .addOnFailureListener {
                        Toast.makeText(context, "Database error: ${it.message}", Toast.LENGTH_SHORT).show()
                        onComplete(false)
                    }
            }

            override fun onError(requestId: String?, error: com.cloudinary.android.callback.ErrorInfo?) {
                Toast.makeText(context, "Upload Failed: ${error?.description}", Toast.LENGTH_SHORT).show()
                onComplete(false)
            }

            override fun onReschedule(requestId: String?, error: com.cloudinary.android.callback.ErrorInfo?) {}
        }).dispatch()
}

