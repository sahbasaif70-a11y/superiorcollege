package com.a143.superiorcollege

import android.net.Uri
import android.os.Bundle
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.TextStyle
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
    val totalObtained: Int = 0,
    val totalMarks: Int = 0,
    val percentage: Float = 0.0f,
    val status: String = "Pending",
    val marks: List<SubjectMark> = emptyList(),
    val finalResultUrl: String = "" // Add this for the Cloudinary PDF link


){
    // Helper functions to calculate totals dynamically if top-level fields are 0
    fun displayObtained(): Int = if (totalObtained > 0) totalObtained else marks.sumOf { it.obtainedMarks }
    fun displayTotal(): Int = if (totalMarks > 0) totalMarks else marks.sumOf { it.totalMarks }
}

data class SubjectMark(
    val subjectName: String = "",
    val obtainedMarks: Int = 0,
    val totalMarks: Int = 0,
    val grade: String = "" // Admin logic calculates this (A, B, C)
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
data class ExamResult(
    val studentName: String = "",
    val rollNumber: String = "",
    val marks: List<SubjectMark> = emptyList(),
    val finalResultUrl: String = "",  // Usually calculated on the fly, but check if admin sends it
    val status: String = "Pending",  // Added to track state

    val totalMarks: Int = 0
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
                    composable("structure_management") {
                        StructureManagementScreen(navController)
                    }
                    // FIXED ROUTE: Matches "submitted_marks_list/$selectedProgram"
                    composable(
                        route = "submitted_marks_list/{program}",
                        arguments = listOf(navArgument("program") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val program = backStackEntry.arguments?.getString("program") ?: ""
                        SubmittedMarksListScreen(
                            navController = navController,
                            program = program,
                            semester = ""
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
        ResultDashboardItem("Publication", "Publish results to Portals", Icons.Default.LockClock, Color(0xFFFFA726)),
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
                        "View & Upload" -> navController.navigate("structure_management")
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
fun StructureManagementScreen(navController: NavController) {
    val context = LocalContext.current
    val storage = com.google.firebase.Firebase.storage
    val db = com.google.firebase.Firebase.firestore
    var isUploading by remember { mutableStateOf(false) }

    // --- Business Logic Data ---
    val shifts = listOf("Morning (Intermediate/BSc)", "Evening (BS)")
    val morningPrograms =
        listOf("FSc Pre-Medical", "FSc Pre-Engineering", "ICS", "FA", "BSc", "FA-IT", "ADS")
    val eveningPrograms = listOf("BS Psychology", "BBA", "BS IT", "BS English", "BS Zoology")
    val annualYears = listOf("1st Year", "2nd Year")
    val semesterYears = listOf("1st", "2nd", "3rd", "4th", "5th", "6th", "7th", "8th")

    // --- State Management ---
    var academicYear by remember { mutableStateOf("2025") }
    var selectedShift by remember { mutableStateOf(shifts[1]) }
    var selectedProgram by remember { mutableStateOf("") }
    var selectedYearOrSemester by remember { mutableStateOf("") }
    var studentQuery by remember { mutableStateOf("") } // For searching student

    // --- Dynamic lists based on shift selection ---
    val currentPrograms =
        if (selectedShift.contains("Morning")) morningPrograms else eveningPrograms
    val currentYearSystem = if (selectedShift.contains("Morning")) annualYears else semesterYears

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
            /* StatelessFilterDropdown(
                label = if (selectedShift.contains("Morning")) "Year" else "Semester",
                options = currentYearSystem,
                selectedText = selectedYearOrSemester,
                onOptionSelected = { selectedYearOrSemester = it }
                )
            */

            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = {
                    if (selectedProgram.isNotEmpty() ) {
                        // Navigate to the list screen with the selected parameters
                        navController.navigate("submitted_marks_list/$selectedProgram")
                    } else {
                        Toast.makeText(
                            context,
                            "Please select Program and Semester",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047F79))
            ) {
                // --- REVISED Section 3: View MidTerm Results ---
                Icon(Icons.Default.Settings, contentDescription = null, tint = Color(0xFFF0F8F8))
                Spacer(Modifier.width(8.dp))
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




// Screen 3: Submitted Marks List(NEW)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmittedMarksListScreen(
    navController: NavController,
    program: String,
    semester: String
) {
    val db = Firebase.firestore
    val results = remember { mutableStateListOf<StudentMidResult>() }
    var isLoading by remember { mutableStateOf(true) }

    // Fetch data from Firebase
    LaunchedEffect(Unit) {
        // Path: mid_term_results -> BS IT -> Semester 1 -> Documents
        db.collection("mid_term_results")
            .document(program)
            .collection("records")
            .get()
            .addOnSuccessListener { snapshot ->
                results.clear()
                val fetched = snapshot.toObjects(StudentMidResult::class.java)
                results.addAll(fetched)
                isLoading = false
            }
            .addOnFailureListener {
                isLoading = false
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Mid-Term Results", style = MaterialTheme.typography.titleMedium)
                        Text("$program ", style = MaterialTheme.typography.bodySmall)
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
                Text("No results submitted yet for this selection.",
                    modifier = Modifier.align(Alignment.Center), color = Color.Gray)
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
            .padding(8.dp)
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(2.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row: Name, Roll No, Status
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(result.studentName, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Roll No: ${result.rollNumber}", color = Color.Gray, fontSize = 14.sp)
                }
                val statusColor = if (result.status == "Pass") Color(0xFF4CAF50) else Color(0xFFF44336)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(statusColor.copy(alpha = 0.1f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(result.status, color = statusColor, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(statusColor.copy(alpha = 0.1f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Divider(modifier = Modifier.padding(vertical = 12.dp))

            // Marks Table Header
            // Marks Table Header (Finished)
            Row(modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Subject", modifier = Modifier.weight(2f), fontWeight = FontWeight.Bold, color = Color.Gray, fontSize = 12.sp)
                Text("Obtained", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Color.Gray, fontSize = 12.sp)
                Text("Total", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Color.Gray, fontSize = 12.sp)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)

            // Marks List
            result.marks.forEach { mark ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(mark.subjectName, modifier = Modifier.weight(2f), fontSize = 14.sp)
                    Text("${mark.obtainedMarks}", modifier = Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("${mark.totalMarks}", modifier = Modifier.weight(1f), fontSize = 14.sp)
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // Footer Row: Total and Percentage
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Calculate totals dynamically from the marks list
                val totalObtained = result.marks.sumOf { it.obtainedMarks }
                val totalPossible = result.marks.sumOf { it.totalMarks }

                // Calculate percentage
                val percentage = if (totalPossible > 0) {
                    (totalObtained.toFloat() / totalPossible.toFloat()) * 100
                } else 0f
                Column {
                    Text(
                        text = "Total: $totalObtained / $totalPossible",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Aggregate Score",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )
                }

                Text(
                    text = "${"%.1f".format(percentage)}%",
                    color = if (percentage >= 40f) Color(0xFF2E7D32) else Color.Red,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp
                )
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
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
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
                HorizontalDivider()
            }
            items(allPrograms) { program ->
                PublicationToggleCard(program = program)
            }
        }


        Spacer(Modifier.height(16.dp))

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

fun syncResultsToParentPortal(db: com.google.firebase.firestore.FirebaseFirestore, program: String) {
    db.collection("users")
        .whereEqualTo("className", program)
        .get()
        .addOnSuccessListener { students ->
            for (studentDoc in students.documents) {
                val studentId = studentDoc.id
                db.collection("submitted_marks").document(studentId).get()
                    .addOnSuccessListener { marksDoc ->
                        if (marksDoc.exists()) {
                            val marksList = marksDoc.get("marks") as? List<Map<String, Any>> ?: emptyList()
                            val totalObtained = marksDoc.getLong("totalObtained")?.toInt() ?: 0
                            val totalMax = marksDoc.getLong("totalMarks")?.toInt() ?: 0
                            val percent = if (totalMax > 0) (totalObtained.toFloat() / totalMax * 100).toDouble() else 0.0

                            val parentResult = ParentExamResult(
                                marks = marksList,
                                studentName = marksDoc.getString("studentName") ?: "",
                                rollNumber = marksDoc.getString("rollNumber") ?: "",
                                totalMarks = totalMax,
                                obtainedMarks = totalObtained,
                                percentage = percent,
                                grade = when {
                                    percent >= 80 -> "A+"
                                    percent >= 70 -> "A"
                                    percent >= 60 -> "B"
                                    percent >= 50 -> "C"
                                    percent >= 40 -> "D"
                                    else -> "F"
                                }
                            )

                            // Save to nested path: mid_term_results -> records -> marks -> {studentId}
                            db.collection("mid_term_results")
                                .document("records")
                                .collection("marks")
                                .document(studentId)
                                .set(parentResult)
                        }
                    }
            }
        }
}


@Composable
fun PublicationToggleCard(program: String) {
    val db = Firebase.firestore
    var isPublished by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    val context = LocalContext.current
// Sync with Firestore state on load
    LaunchedEffect(program) {
        db.collection("metadata").document("result_settings")
            .get()
            .addOnSuccessListener { snapshot ->
                if (snapshot.exists()) {
                    // Check if the field "publish_BS IT" etc exists
                    isPublished = snapshot.getBoolean("publish_$program") ?: false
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
                Text(
                    text = program,
                    fontWeight = FontWeight.Bold,
                    color = if (isPublished) Color(0xFF2E7D32) else Color.Black
                )
                Text(
                    text = "Status: ${if (isPublished) "Live on Portal" else "Hidden"}",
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
                            .set(
                                mapOf("publish_$program" to checked),
                                com.google.firebase.firestore.SetOptions.merge()
                            ).addOnSuccessListener {
                                // 2. If turned ON, sync data to Parent Portal automatically
                                if (checked) {
                                    syncResultsToParentPortal(db, program)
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

