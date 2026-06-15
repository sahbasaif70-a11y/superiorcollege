package com.a143.superiorcollege

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.a143.superiorcollege.ui.theme.SuperiorCollegeTheme
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.CircleShape

// 1. ADD THE MISSING MODELS HERE
enum class ReportType {
    PERFORMANCE_SUMMARY, ATTENDANCE_STATISTICS
}

data class ReportSummaryItem(
    val id: String = "",
    val title: String = "",
    val shift: String = "",
    val type: ReportType = ReportType.PERFORMANCE_SUMMARY,
    val syllabusCompletion: Int = 0,
    val averageAttendance: Int = 0,
    val passRatio: Double = 0.0,
    val isCritical: Boolean = false
)

class AdminReportActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SuperiorCollegeTheme {
                ReportManagementScreen(onBack = { finish() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportManagementScreen(onBack: () -> Unit) {
    // 1. SELECTION STATES (Matching UserManagement Logic)
    var selectedShiftTab by remember { mutableIntStateOf(0) } // 0: Morning, 1: Evening
    var selectedProgram by remember { mutableStateOf("All") }
    var selectedSubLevel by remember { mutableStateOf("All") }
    var showCharts by remember { mutableStateOf(false) }

    val reports = remember { mutableStateListOf<ReportSummaryItem>() }
    var isLoading by remember { mutableStateOf(true) }
    val db = Firebase.firestore

    // 2. PROGRAM LISTS (Strictly following your UserManagement logic)
    val morningPrograms = listOf("All", "FSc Pre-Medical", "FSc Pre-Engineering", "ICS", "FA", "ADS", "FA-IT")
    val eveningPrograms = listOf("All", "BS IT", "BS Psychology", "BBA", "BS English", "BS Zoology")

    val currentPrograms = if (selectedShiftTab == 0) morningPrograms else eveningPrograms
    val currentShift = if (selectedShiftTab == 0) "Morning" else "Evening"

    // 3. DATA FETCHING (Simulated to match the filters)
    LaunchedEffect(Unit) {
        // In reality, you'd fetch this from Firestore 'attendance' or 'reports'
        // For logic demonstration, we populate all combinations
        reports.clear()
        listOf("Morning", "Evening").forEach { shift ->
            val progs = if (shift == "Morning") morningPrograms else eveningPrograms
            progs.filter { it != "All" }.forEach { prog ->
                val levels = if (prog.startsWith("BS")) (1..8).map { "Sem $it" } else listOf("1st Year", "2nd Year")
                levels.forEach { level ->
                    reports.add(ReportSummaryItem(
                        id = "${shift}_${prog}_$level",
                        title = "$prog ($level)",
                        shift = shift,
                        syllabusCompletion = (40..95).random(),
                        averageAttendance = (60..98).random(),
                        passRatio = 0.6 + (Math.random() * 0.3),
                        isCritical = (0..10).random() > 8 // Randomly flag some as critical
                    ))
                }
            }
        }
        isLoading = false
    }

    // 4. STRICT FILTERING LOGIC
    val filteredReports = reports.filter { report ->
        val matchesShift = report.shift == currentShift
        val matchesProgram = if (selectedProgram == "All") true else report.title.contains(selectedProgram)
        val matchesSubLevel = if (selectedSubLevel == "All") true else report.title.contains(selectedSubLevel)
        matchesShift && matchesProgram && matchesSubLevel
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Campus Reports", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) } },
                actions = {
                    IconButton(onClick = { showCharts = !showCharts }) {
                        Icon(if (showCharts) Icons.Default.List else Icons.Default.BarChart, null, tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF047F79), titleContentColor = Color.White)
            )
        }
    ) { padding ->
        Column(modifier = Modifier
            .padding(padding)
            .fillMaxSize()
            .background(Color(0xFFF5F7F9))) {

            // LEVEL 1: SHIFT SELECTOR
            TabRow(selectedTabIndex = selectedShiftTab, containerColor = Color.White, contentColor = Color(0xFF047F79)) {
                listOf("Morning", "Evening").forEachIndexed { index, title ->
                    Tab(
                        selected = selectedShiftTab == index,
                        onClick = {
                            selectedShiftTab = index
                            selectedProgram = "All" // Reset sub-filters on tab change
                            selectedSubLevel = "All"
                        },
                        text = { Text(title, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            // LEVEL 2 & 3: SUB-FILTERS (Programs and Semesters)
            Column(modifier = Modifier
                .background(Color.White)
                .padding(bottom = 8.dp)) {
                // Program Chips
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(currentPrograms) { prog ->
                        FilterChip(
                            selected = selectedProgram == prog,
                            onClick = { selectedProgram = prog; selectedSubLevel = "All" },
                            label = { Text(prog) }
                        )
                    }
                }

                // Sub-Level Chips (Semesters/Years)
                if (selectedProgram != "All") {
                    val subLevels = if (selectedProgram.startsWith("BS"))
                        listOf("All") + (1..8).map { "Sem $it" }
                    else
                        listOf("All", "1st Year", "2nd Year")

                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(subLevels) { level ->
                            FilterChip(
                                selected = selectedSubLevel == level,
                                onClick = { selectedSubLevel = level },
                                label = { Text(level) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF047F79),
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }

            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Color(0xFF047F79))
            } else {
                if (showCharts) {
                    // --- Charts View ---
                    LazyColumn(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        item { ChartCard("Attendance Trend") { AttendanceAnalysisChart(filteredReports) } }
                        item { ChartCard("Syllabus Completion") { SyllabusCompletionChart(filteredReports) } }
                    }
                } else {
                    // --- List View ---
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(filteredReports) { report ->
                            ReportItemCard(report)
                        }
                    }
                }
            }
        }
    }
}

// 3. ADD MISSING UI COMPONENTS TO PREVENT "UNRESOLVED REFERENCE"
@Composable
fun ReportItemCard(report: ReportSummaryItem) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(report.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(report.shift, fontSize = 12.sp, color = Color.Gray)
                }
                if (report.isCritical) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = Color.Red)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AnalyticsMiniCard("Syllabus", "${report.syllabusCompletion}%", report.syllabusCompletion / 100f, Color(0xFF4CAF50), Modifier.weight(1f))
                AnalyticsMiniCard("Attendance", "${report.averageAttendance}%", report.averageAttendance / 100f, Color(0xFF2196F3), Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun AnalyticsMiniCard(label: String, value: String, progress: Float, color: Color, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(label, fontSize = 10.sp, color = Color.Gray)
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = color,
            trackColor = color.copy(alpha = 0.1f)
        )
        Text(value, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ChartCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.Gray)
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
fun EnrollmentChart(reports: List<ReportSummaryItem>) {
    val depts = reports.map { it.title.substringBefore(" ") }.distinct()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        depts.forEach { dept ->
            val count = (50..200).random()
            SimpleBar(label = dept, value = count.toString(), percentage = count / 200f, color = Color(0xFF047F79))
        }
    }
}

@Composable
fun AttendanceAnalysisChart(reports: List<ReportSummaryItem>) {
    val morningAvg = reports.filter { it.shift == "Morning" }.map { it.averageAttendance }.average().toInt()
    val eveningAvg = reports.filter { it.shift == "Evening" }.map { it.averageAttendance }.average().toInt()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SimpleBar("Morning Shift", "$morningAvg%", morningAvg / 100f, Color(0xFF2196F3))
        SimpleBar("Evening Shift", "$eveningAvg%", eveningAvg / 100f, Color(0xFFFF9800))
    }
}

@Composable
fun PerformanceGraph(reports: List<ReportSummaryItem>) {
    val avgPass = (reports.map { it.passRatio }.average() * 100).toInt()
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        CircularProgressIndicator(progress = { avgPass / 100f }, modifier = Modifier.size(60.dp), strokeWidth = 6.dp, color = Color(0xFF4CAF50))
        Spacer(Modifier.height(8.dp))
        Text("$avgPass% Overall Passing Rate", fontSize = 12.sp, color = Color.Gray)
    }
}

@Composable
fun SyllabusCompletionChart(reports: List<ReportSummaryItem>) {
    val topClasses = reports.sortedByDescending { it.syllabusCompletion }.take(4)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        topClasses.forEach { report ->
            SimpleBar(report.title, "${report.syllabusCompletion}%", report.syllabusCompletion / 100f, Color(0xFF673AB7))
        }
    }
}

@Composable
fun SimpleBar(label: String, value: String, percentage: Float, color: Color) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 12.sp)
            Text(value, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Box(modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.1f))) {
            Box(modifier = Modifier
                .fillMaxWidth(percentage)
                .fillMaxHeight()
                .background(color))
        }
    }
}