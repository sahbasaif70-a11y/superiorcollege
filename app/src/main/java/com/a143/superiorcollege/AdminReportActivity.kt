package com.a143.superiorcollege

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset

// --- REPORT DATA MODELS ---

enum class ReportType {
    PERFORMANCE_SUMMARY, MERIT_LIST, TEACHER_ANALYTICS, ATTENDANCE_STATISTICS
}

data class ReportSummaryItem(
    val id: String = "",
    val title: String = "",
    val shift: String = "",
    val dateGenerated: String = "",
    val type: ReportType = ReportType.PERFORMANCE_SUMMARY,
    val description: String = "",
    val syllabusCompletion: Int = 0,
    val averageAttendance: Int = 0,
    val passRatio: Double = 0.0
)

data class MeritStudent(
    val rank: Int,
    val name: String,
    val rollNumber: String,
    val marks: String,
    val percentage: String,
    val attendance: String,
    val status: String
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
    var selectedShiftTab by remember { mutableIntStateOf(0) }
    var showDetailedDialog by remember { mutableStateOf(false) }
    var activeReportTitle by remember { mutableStateOf("") }

    val db = Firebase.firestore
    val reports = remember { mutableStateListOf<ReportSummaryItem>() }
    var isLoading by remember { mutableStateOf(true) }

    // Fetch reports from Firestore
    LaunchedEffect(Unit) {
        db.collection("reports")
            .addSnapshotListener { value, error ->
                isLoading = false
                if (error == null && value != null) {
                    reports.clear()
                    for (doc in value.documents) {
                        val report = doc.toObject(ReportSummaryItem::class.java)?.copy(id = doc.id)
                        if (report != null) reports.add(report)
                    }
                }
            }
    }

    val filteredReports = when (selectedShiftTab) {
        1 -> reports.filter { it.shift == "Morning" }
        2 -> reports.filter { it.shift == "Evening" }
        else -> reports
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Quality Assurance Reports", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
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
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .background(Color(0xFFF5F7F9))
        ) {
            // Shift Selector Tabs
            TabRow(
                selectedTabIndex = selectedShiftTab,
                containerColor = Color.White,
                contentColor = Color(0xFF047F79),
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedShiftTab]),
                        color = Color(0xFF047F79)
                    )
                }
            ) {
                listOf("All", "Morning", "Evening").forEachIndexed { index, title ->
                    Tab(
                        selected = selectedShiftTab == index,
                        onClick = { selectedShiftTab = index },
                        text = { Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
                    )
                }
            }

            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF047F79))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(filteredReports) { report ->
                        ReportItemCard(
                            report = report,
                            onView = {
                                activeReportTitle = report.title
                                showDetailedDialog = true
                            }
                        )
                    }
                }
            }
        }

        if (showDetailedDialog) {
            DetailedAnalysisDialog(
                title = activeReportTitle,
                onDismiss = { showDetailedDialog = false }
            )
        }
    }
}

@Composable
fun ReportItemCard(report: ReportSummaryItem, onView: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        elevation = CardDefaults.cardElevation(4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header: Title and Shift Badge
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = report.type.name.replace("_", " "),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF047F79)
                    )
                    Text(
                        text = report.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color.Black
                    )
                }
                Surface(
                    color = if (report.shift == "Morning") Color(0xFFFFECB3) else Color(0xFFE1F5FE),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = report.shift,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Analytics Section
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AnalyticsMiniCard(
                    label = "Syllabus",
                    value = "${report.syllabusCompletion}%",
                    progress = report.syllabusCompletion / 100f,
                    color = Color(0xFF4CAF50),
                    modifier = Modifier.weight(1f)
                )
                AnalyticsMiniCard(
                    label = "Attendance",
                    value = "${report.averageAttendance}%",
                    progress = report.averageAttendance / 100f,
                    color = Color(0xFF2196F3),
                    modifier = Modifier.weight(1f)
                )
                AnalyticsMiniCard(
                    label = "Passing",
                    value = "${(report.passRatio * 100).toInt()}%",
                    progress = report.passRatio.toFloat(),
                    color = Color(0xFFFF9800),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray)
            Spacer(modifier = Modifier.height(12.dp))

            // Footer: Date and Action Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DateRange, null, modifier = Modifier.size(14.dp), tint = Color.Gray)
                    Text(
                        text = " ${report.dateGenerated}",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }

                Button(
                    onClick = onView,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047F79)),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp)
                ) {
                    Text("Analyze Data", fontSize = 12.sp)
                    Icon(Icons.Default.ChevronRight, null, Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
fun AnalyticsMiniCard(label: String, value: String, progress: Float, color: Color, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
        Text(label, fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(4.dp))
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape),
            color = color,
            trackColor = color.copy(alpha = 0.2f)
        )
    }
}

@Composable
fun DetailedAnalysisDialog(title: String, onDismiss: () -> Unit) {
    // Dummy Data - In real app, fetch this from Firestore based on report ID
    val students = listOf(
        MeritStudent(1, "Sahba Saif", "BSIT-07", "385/400", "96%", "98%", "Pass"),
        MeritStudent(2, "Muteeba Almas", "BSCS-02", "372/400", "93%", "95%", "Pass"),
        MeritStudent(3, "Ali Khan", "FSc-102", "180/400", "45%", "60%", "Fail"),
        MeritStudent(4, "Zainab Bibi", "ADS-09", "310/400", "77%", "82%", "Pass"),
        MeritStudent(5, "Umar Akram", "BSIT-12", "150/400", "37%", "40%", "Fail")
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Detailed Student Performance", fontSize = 12.sp, color = Color.Gray)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Table Header
                Surface(
                    color = Color(0xFFF1F3F4),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(8.dp)) {
                        Text("Student Name", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f), fontSize = 12.sp)
                        Text("Attn", fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.7f), fontSize = 12.sp)
                        Text("Status", fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.8f), fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.heightIn(max = 400.dp)) {
                    items(students) { student ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.5f)) {
                                Text(student.name, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                Text(student.rollNumber, fontSize = 11.sp, color = Color.Gray)
                            }
                            Text("${student.attendance}", modifier = Modifier.weight(0.7f), fontSize = 12.sp)

                            Surface(
                                color = if (student.status == "Pass") Color(0xFFE8F5E9) else Color(0xFFFFEBEE),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.weight(0.8f)
                            ) {
                                Text(
                                    text = student.status,
                                    modifier = Modifier.padding(vertical = 2.dp),
                                    fontSize = 11.sp,
                                    color = if (student.status == "Pass") Color(0xFF2E7D32) else Color(0xFFC62828),
                                    fontWeight = FontWeight.Bold,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFEEEEEE))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = Color(0xFF047F79), fontWeight = FontWeight.Bold)
            }
        },
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.White
    )
}