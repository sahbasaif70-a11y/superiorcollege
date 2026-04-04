package com.a143.superiorcollege

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.a143.superiorcollege.ui.theme.SuperiorCollegeTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.mutableIntStateOf
// To this (Adding explicit imports for the 'by' delegate)
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextStyle
import kotlin.io.path.exists
import kotlin.text.uppercase
import android.net.Uri
import androidx.compose.ui.platform.LocalContext

class ParentDashboardActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SuperiorCollegeTheme {
                ParentDashboardScreen()
            }
        }
    }
}

@Composable
fun ParentDashboardScreen() {
    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val currentUser = auth.currentUser

    var currentScreen by remember { mutableStateOf("Dashboard") }
    var parentName by remember { mutableStateOf("Loading...") }
    var childName by remember { mutableStateOf("...") }
    var childId by remember { mutableStateOf("") }
    var childClass by remember { mutableStateOf("") }
    var feeStatus by remember { mutableStateOf("...") }

    LaunchedEffect(currentUser?.uid) {
        currentUser?.uid?.let { uid ->
            db.collection("users").document(uid).get().addOnSuccessListener { doc ->
                parentName = doc.getString("name") ?: "Parent"
                // Mapping from your screenshot:
                childName = doc.getString("linkedChildName") ?: "Student"
                childClass = doc.getString("className") ?: ""
                feeStatus = doc.getString("feeStatus") ?: "Pending"
                // IMPORTANT: Your screenshot does not show a 'childId' field.
                // If the Parent doc doesn't have the Child's UID, the attendance fetch will fail.
                // Ensure you have a field named "childId" in this document in Firestore.
                childId = doc.getString("childId") ?: ""
            }
        }
    }

    // PROFESSIONAL NAVIGATION: Mutually Exclusive Screens
    when (currentScreen) {
        "Attendance" -> {
            ParentAttendanceScreen(
                childId = childId,
                childClass = childClass,
                childName = childName,
                onBack = { currentScreen = "Dashboard" }
            )
        }
        "Exam Report" -> {
            ParentExamReportScreen(
                childId = childId,
                childName = childName,
                studentClass = childClass,
                onBack = { currentScreen = "Dashboard" }
            )
        }
        "Dashboard" -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFFDFDFD))
            ) {
                // 1. Parent Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFFE65100), Color(0xFFFF9800))
                            ),
                            shape = RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp)
                        )
                        .padding(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Guardian Portal", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
                            Text("Hello, $parentName", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = {
                            auth.signOut()
                            context.startActivity(Intent(context, SignInActivity::class.java))
                        }) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = Color.White)
                        }
                    }
                }

                // 2. Child Summary Card
                Card(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(2.dp)
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ChildCare, contentDescription = null, tint = Color(0xFFE65100))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Student: $childName", fontWeight = FontWeight.Bold)
                            Text("Fee Status: $feeStatus", color = if (feeStatus == "Paid") Color.Green else Color.Red, fontSize = 12.sp)
                        }
                    }
                }

                // 3. Modules Grid
                val parentModules = listOf(
                    ParentModule("Attendance", Icons.Default.DateRange, Color(0xFF4CAF50)),
                    ParentModule("Exam Report", Icons.Default.BarChart, Color(0xFF2196F3)),
                    ParentModule("Fee History", Icons.Default.Payments, Color(0xFFFFC107)),
                    ParentModule("Contact College", Icons.Default.SupportAgent, Color(0xFF9C27B0))
                )

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(parentModules) { module ->
                        ParentCard(module) {
                            when (module.title) {
                                "Attendance" -> currentScreen = "Attendance"
                                "Exam Report" -> currentScreen = "Exam Report"
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ParentCard(module: ParentModule, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .height(110.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(module.icon, contentDescription = null, tint = module.color)
            Spacer(Modifier.height(8.dp))
            Text(module.title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}

data class ParentModule(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val color: Color)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ParentAttendanceScreen(childId: String, childClass: String, childName: String, onBack: () -> Unit) {
    val db = FirebaseFirestore.getInstance()
    val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    var selectedMonthName by remember { mutableStateOf(months[Calendar.getInstance().get(Calendar.MONTH)]) }
    var monthlyRecord by remember { mutableStateOf(ParentMonthlyRecord()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(selectedMonthName, childId, childClass) {
        if (childId.isEmpty() || childClass.isEmpty()) {
            isLoading = false
            return@LaunchedEffect
        }

        isLoading = true
        val monthIndex = months.indexOf(selectedMonthName) + 1
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val tempMap = mutableMapOf<Int, String>()
        var completedRequests = 0

        (1..31).forEach { day ->
            val dateKey = String.format("%d-%02d-%02d", year, monthIndex, day)
            db.collection("attendance").document(dateKey).collection(childClass).document(childId)
                .get().addOnSuccessListener { doc ->
                    if (doc.exists()) tempMap[day] = doc.getString("status") ?: ""
                    completedRequests++
                    if (completedRequests == 31) {
                        monthlyRecord = ParentMonthlyRecord(
                            statusMap = tempMap,
                            totalPresent = tempMap.values.count { it == "PRESENT" },
                            totalAbsent = tempMap.values.count { it == "ABSENT" },
                            totalLeave = tempMap.values.count { it == "LEAVE" }
                        )
                        isLoading = false
                    }
                }.addOnFailureListener {
                    completedRequests++
                    if (completedRequests == 31) isLoading = false
                }
        }
    }

    Scaffold(
        containerColor = Color(0xFFF4F7FD),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Attendance Analytics", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                        Text(childName, fontSize = 20.sp, color = Color.Blue, fontWeight = FontWeight.ExtraBold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBackIosNew, null, modifier = Modifier.size(20.dp))
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { padding ->
        Column(modifier = Modifier
            .padding(padding)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())) {

            // 1. UNIQUE MONTH PICKER (Horizontal Pill)
            MonthSelectorPill(selectedMonthName, months) { selectedMonthName = it }

            if (isLoading) {
                Box(Modifier
                    .fillMaxWidth()
                    .height(400.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFFE65100), strokeCap = StrokeCap.Round)
                }
            } else {
                // 2. HERO PERCENTAGE CARD (Modern Minimalist)
                HeroAttendanceCard(monthlyRecord, selectedMonthName, months)

                // 3. STATS CHIPS
                AttendanceStatChips(monthlyRecord)
                // 4. MODERN CALENDAR GRID (Neumorphic/Tile Style)
                Text(
                    "Monthly Snapshot",
                    modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 10.dp),
                    fontWeight = FontWeight.Black, color = Color.Black, fontSize = 16.sp
                )
                ModernCalendarGrid(monthlyRecord.statusMap)


              // 5. NEW: PROFESSIONAL DAILY TIMELINE
                Text(
                    "Recent Activity",
                    modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 10.dp),
                    fontWeight = FontWeight.Black, color = Color.Black, fontSize = 16.sp
                )
                val activeDays = monthlyRecord.statusMap.filter { it.value.isNotEmpty() }
                if (activeDays.isEmpty()) {
                    Text(
                        "No activity recorded for this month.",
                        modifier = Modifier.padding(20.dp),
                        color = Color.Gray, fontSize = 13.sp
                    )
                } else {
                    activeDays.keys.sortedDescending().forEach { day ->
                        ModernDailyItem(day, selectedMonthName, activeDays[day] ?: "")
                    }
                }

                Spacer(modifier = Modifier.height(30.dp))
            }
        }
    }
}
@Composable
fun HeroAttendanceCard(record: ParentMonthlyRecord, month: String, months: List<String>) {
    val calendar = Calendar.getInstance()
    val monthIndex = months.indexOf(month)
    val year = calendar.get(Calendar.YEAR)
    var workingDays = 0
    calendar.set(year, monthIndex, 1)
    val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    for (day in 1..daysInMonth) {
        calendar.set(year, monthIndex, day)
        if (calendar.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY) workingDays++
    }
    val percentage = if (workingDays > 0) ((record.totalPresent.toFloat() / workingDays) * 100).toInt().coerceAtMost(100) else 0

    Box(modifier = Modifier
        .padding(20.dp)
        .fillMaxWidth()
        .height(160.dp)) {
        // Gradient Background
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF1A1C1E) // Dark Modern Slate
        ) {
            Row(
                modifier = Modifier.padding(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Total Performance", color = Color.White.copy(0.6f), fontSize = 14.sp)
                    Text(
                        if (percentage >= 75) "Excellent" else "Attention Needed",
                        color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${record.totalPresent} out of $workingDays days present",
                        color = Color.White.copy(0.8f), fontSize = 12.sp
                    )
                } // Large Circular Progress
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { percentage / 100f },
                        modifier = Modifier.size(85.dp),
                        color = if (percentage >= 75) Color(0xFF00C853) else Color(0xFFFF5252),
                        strokeWidth = 10.dp,
                        strokeCap = StrokeCap.Round,
                        trackColor = Color.White.copy(0.1f)
                    )
                    Text("$percentage%", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
        }
    }
}
@Composable
fun AttendanceStatChips(record: ParentMonthlyRecord) {
    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatChip("Present", record.totalPresent, Color(0xFFE8F5E9), Color(0xFF2E7D32), Modifier.weight(1f))
        StatChip("Absent", record.totalAbsent, Color(0xFFFFEBEE), Color(0xFFC62828), Modifier.weight(1f))
        StatChip("Leave", record.totalLeave, Color(0xFFFFF3E0), Color(0xFFEF6C00), Modifier.weight(1f))
    }
}
@Composable
fun StatChip(label: String, count: Int, bgColor: Color, textColor: Color, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = bgColor
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(count.toString(), fontWeight = FontWeight.Black, fontSize = 20.sp, color = textColor)
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor.copy(0.7f))
        }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModernCalendarGrid(statusMap: Map<Int, String>) {
    Surface(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        shadowElevation = 1.dp
    ) {
        FlowRow(
            modifier = Modifier.padding(20.dp),
            maxItemsInEachRow = 7,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ){
            (1..31).forEach { day ->
                val status = statusMap[day]
                val color = when (status) {
                    "PRESENT" -> Color(0xFF00C853)
                    "ABSENT" -> Color(0xFFFF5252)
                    "LEAVE" -> Color(0xFFFFAB00)
                    else -> Color(0xFFF1F3F4)
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(
                            color = if (status != null) color else Color.Transparent,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .border(
                            width = if (status == null) 1.dp else 0.dp,
                            color = Color.LightGray.copy(0.5f),
                            shape = RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        day.toString(),
                        color = if (status != null) Color.White else Color.Gray,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
@Composable
fun MonthSelectorPill(selected: String, months: List<String>, onSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
        Surface(
            onClick = { expanded = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(55.dp),
            shape = CircleShape,
            color = Color.White,
            border = BorderStroke(1.dp, Color.LightGray.copy(0.4f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Viewing: $selected", fontWeight = FontWeight.Bold, color = Color.Black)
                Icon(Icons.Default.UnfoldMore, null, tint = Color.Gray)
            }
        }
        DropdownMenu(
                expanded = expanded,
        onDismissRequest = { expanded = false },
        modifier = Modifier
            .background(Color.White)
            .fillMaxWidth(0.85f)
        ) {
        months.forEach { month ->
            DropdownMenuItem(
                text = { Text(month, fontWeight = FontWeight.Medium) },
                onClick = { onSelected(month); expanded = false }
            )
        }
    }

    }
}
@Composable
fun ModernDailyItem(day: Int, month: String, status: String) {
    val statusColor = when (status) {
        "PRESENT" -> Color(0xFF00C853)
        "ABSENT" -> Color(0xFFFF5252)
        "LEAVE" -> Color(0xFFFFAB00)
        else -> Color.Gray
    }

    Card(
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(statusColor, CircleShape)
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("$day $month", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("Status updated by Faculty", fontSize = 11.sp, color = Color.Gray)
            }
            Surface(
                color = statusColor.copy(0.1f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    status,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    color = statusColor,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp
                )
            }
        }
    }
}
data class ParentMonthlyRecord(
    val statusMap: Map<Int, String> = emptyMap(),
    val totalPresent: Int = 0,
    val totalAbsent: Int = 0,
    val totalLeave: Int = 0
)
// --- EXAM REPORT MODELS ---


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParentExamReportScreen(
    childId: String,
    childName: String,
    studentClass: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val db = FirebaseFirestore.getInstance()

    // State to track which tab is selected (0 for Mid, 1 for Final)
    var selectedTab by remember { mutableIntStateOf(0) } // 0 for MidTerm, 1 for Final
    val tabs = listOf("Mid Term", "Final Result")

    var resultData by remember { mutableStateOf<ExamResult?>(null) }
    var isPublished by remember { mutableStateOf(false) } // Strict Logic: Visibility Check
    var isLoading by remember { mutableStateOf(true) }

    // Logic to open PDF


    LaunchedEffect(selectedTab, childId, studentClass) {
        if (childId.isEmpty() || studentClass.isBlank()) return@LaunchedEffect
        isLoading = true

        // 1. CHECK PUBLICATION (The Gatekeeper logic from Student Dashboard)
        // 1. STRICT LOGIC: Check if Admin has published results for this specific class
        db.collection("metadata").document("result_settings")
            .addSnapshotListener { settingsSnapshot, _ ->
                val publishKey = "publish_$studentClass"
                val published = settingsSnapshot?.getBoolean(publishKey) ?: false
                isPublished = published


                if (isPublished) {
                    // 2. PATH LOGIC: Switch between Mid and Final collections
                    val collectionName =
                        if (selectedTab == 0) "mid_term_results" else "final_results"

                    // The path must match: root/ClassName/records/studentId
                    db.collection(collectionName)
                        .document(studentClass)
                        .collection("records")
                        .document(childId)
                        .addSnapshotListener { snapshot, error ->
                            if (snapshot != null && snapshot.exists()) {
                                try {
                                    resultData = snapshot.toObject(ExamResult::class.java)
                                } catch (e: Exception) {
                                    resultData = null
                                }
                            } else {
                                resultData = null
                            }
                            isLoading = false
                        }
                } else {
                    resultData = null
                    isLoading = false
                }
            }
    }

    Scaffold(
        containerColor = Color(0xFFF4F7FD),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "Academic Performance",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp
                    )
                },

                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBackIosNew, null, modifier = Modifier.size(20.dp))
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.White)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            // 1. Tab Selector
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.White,
                contentColor = Color(0xFF2196F3)

            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            when {
                isLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFF2196F3))
                    }
                } // FIX 2: Handle the "Not Published" state specifically
                !isPublished -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "Results for $studentClass are not live yet.",
                            color = Color.Gray
                        )
                    }
                }


                resultData == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No record found for $childName.", color = Color.Gray)
                    }
                }

                else -> {
                    // 1. Extract data from the state
                    val data = resultData!!

                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        // --- LARGE BOLD STUDENT NAME ---
                        Text(
                            text = data.studentName.uppercase(),
                            style = TextStyle(
                                fontWeight = FontWeight.Black,
                                fontSize = 26.sp,
                                letterSpacing = 1.5.sp,
                                color = Color(0xFF2196F3)
                            ),
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                        Text(
                            text = "Roll Number: ${data.rollNumber}",
                            fontSize = 14.sp,
                            color = Color.Gray,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )

                        // 2. Logic: If Final Result Tab AND PDF exists, show Download Button
                        // STRICT LOGIC: ONLY show MidTerm Card/Rows if selectedTab is 0
                        if (selectedTab == 0) {
                            val totalObtained = data.marks.sumOf { it.obtainedMarks }
                            val totalPossible = data.marks.sumOf { it.totalMarks }
                            val percentage =
                                if (totalPossible > 0) (totalObtained * 100 / totalPossible) else 0

                            // FIX: Place the ResultHeaderCard directly here (not inside another Row/Card)
                            ResultHeaderCard(
                                obtained = totalObtained,
                                total = totalPossible,
                                percent = percentage
                            )
                            Spacer(Modifier.height(24.dp))

                            Text(
                                "Subject Wise Breakdown",
                                fontWeight = FontWeight.Bold,
                                color = Color.Gray,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )

                            // FIX: Use your SubjectResultRow composable for a cleaner look
                            data.marks.forEach { mark ->
                                SubjectResultRow(mark = mark)
                            }
                        }

                    }
                    // FINAL RESULT TAB LOGIC: Show PDF card only
                    if (selectedTab == 1) {
                        if (data.finalResultUrl.isNotEmpty()) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color(
                                        0xFFE3F2FD
                                    )
                                ),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.Default.PictureAsPdf,
                                        null,
                                        tint = Color(0xFFD32F2F),
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Text(
                                        "Final Examination Result Card",
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    Button(
                                        onClick = {
                                            val intent = Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse(data.finalResultUrl)
                                            )
                                            context.startActivity(intent)
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("VIEW / DOWNLOAD PDF")
                                    }
                                }
                            }
                        } else {
                            Text(
                                "Final result PDF has not been uploaded yet.",
                                color = Color.Gray
                            )
                        }


                    }
                }
            }
        }
    }
}


@Composable
fun ResultHeaderCard(obtained: Int, total: Int, percent: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2196F3))
    ) {
        Row(modifier = Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { percent / 100f },
                    modifier = Modifier.size(80.dp),
                    color = Color.White,
                    strokeWidth = 8.dp,
                    trackColor = Color.White.copy(0.2f),
                    strokeCap = StrokeCap.Round
                )
                Text("$percent%", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(20.dp))
            Column {
                Text("Obtained Marks", color = Color.White.copy(0.7f), fontSize = 12.sp)
                Text("$obtained / $total", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
                Text("Status: Passed", color = Color.White.copy(0.9f), fontSize = 14.sp)
            }
        }
    }
}

@Composable
fun SubjectResultRow(mark: SubjectMark) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(mark.subjectName, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("Total: ${mark.totalMarks}", fontSize = 11.sp, color = Color.Gray)
            }
            Text(
                text = "${mark.obtainedMarks}",
                color = if (mark.obtainedMarks >= (mark.totalMarks * 0.4)) Color(0xFF2E7D32) else Color.Red,
                fontWeight = FontWeight.Black,
                fontSize = 18.sp
            )
        }
    }
}
