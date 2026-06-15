package com.a143.superiorcollege

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material.icons.filled.Person
// imports for admin header image
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import coil.compose.AsyncImage // You will need to add the Coil dependency
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.isEmpty
import androidx.compose.ui.graphics.vector.ImageVector
import com.google.firebase.firestore.AggregateSource
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.FactCheck // Correct import for FactCheck
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.foundation.layout.Box


enum class BentoSize {
    SMALL,  // 2 columns wide, 110dp high
    WIDE,   // 4 columns wide, 110dp high
    LARGE,  // 4 columns wide, 160dp high
    TALL    // 2 columns wide, 232dp high (spans two rows)
}
// --- DATA MODEL: Admin Dashboard Item ---
data class AdminDashboardItem(
    val title: String,
    val icon: ImageVector, // Changed to ImageVector for modern look
    val color: Color,
    val size: BentoSize = BentoSize.SMALL,
    val onClick: () -> Unit
)

// --- MAIN SCREEN: Admin Dashboard ---
@Composable
fun AdminDashboardScreen() {
    val context = LocalContext.current
    // Initialize Firebase to fetch real-time metrics
    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()

    // --- NEW: State for Shift Filtering ---
    var selectedShiftTab by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableIntStateOf(
            0
        )
    }
    val shiftOptions = listOf("All", "Morning", "Evening")

    var classCount by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("...") }
    var studentCount by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(
            "..."
        )
    }
    var facultyCount by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(
            "..."
        )
    }

    // Inside AdminDashboardScreen Composable
    DisposableEffect(selectedShiftTab) {
        val currentShift = shiftOptions[selectedShiftTab]
        // 1. Student Count Query (Updated for Real-time Metadata)
        // Base query for students
        val studentQuery = if (currentShift == "All") {
            db.collection("users").whereEqualTo("userType", "Student")
        } else {
            db.collection("users")
                .whereEqualTo("userType", "Student")
                .whereEqualTo("shift", currentShift)
        }

        // 1. Fetch Student Count using Server-Side Aggregation (Cheaper & More Accurate)
        studentQuery.count().get(AggregateSource.SERVER).addOnSuccessListener { snapshot ->
            studentCount = snapshot.count.toString()
        }.addOnFailureListener {
            studentCount = "0"
        }

        val facultyQuery = when (currentShift) {
            "All" -> {
                db.collection("users").whereEqualTo("userType", "Teacher")
            }
            "Morning" -> {
                // Includes Teachers assigned to 'Morning' AND those assigned to 'Both'
                db.collection("users")
                    .whereEqualTo("userType", "Teacher")
                    .whereIn("shift", listOf("Morning", "Both"))
            }
            else -> { // Evening
                // Includes Teachers assigned to 'Evening' AND those assigned to 'Both'
                db.collection("users")
                    .whereEqualTo("userType", "Teacher")
                    .whereIn("shift", listOf("Evening", "Both"))
            }
        }
        val facultyListener = facultyQuery.addSnapshotListener { snapshot, _ ->
            facultyCount = snapshot?.size()?.toString() ?: "0"
        }


        // 3. Class/Program Count Logic (Fetching from your Academic Catalog)
        val classQuery = when (currentShift) {
            "All" -> db.collection("academic_catalog")
            else -> db.collection("academic_catalog").whereEqualTo("shift", currentShift)
        }
        val classListener = classQuery.addSnapshotListener { snapshot, _ ->
            // Counts how many distinct programs are defined for this shift
            classCount = snapshot?.size()?.toString() ?: "0"
        }

        onDispose {
            facultyListener.remove()
            classListener.remove()
        }
    }


    val adminMenuItems = listOf(
        AdminDashboardItem(
            "User Management",
            Icons.Default.People, Color(0xFFE57373),
            size = BentoSize.WIDE // Hero Card
        ) {
            context.startActivity(Intent(context, UserManagementActivity::class.java))
        },
        AdminDashboardItem("Attendance",   Icons.AutoMirrored.Filled.FactCheck, Color(0xFF81C784), size = BentoSize.SMALL) {

        // Navigate to Attendance Module
            val intent = Intent(context, AdminAttendanceActivity::class.java)
            context.startActivity(intent)
        },
        AdminDashboardItem(
            "Results",
            Icons.Default.Grade, Color(0xFF64B5F6),
            size = BentoSize.SMALL
        ) {
            val intent = Intent(context, AdminResultActivity::class.java)
            context.startActivity(intent)
        },

        // Inside AdminDashboard.kt -> AdminDashboardScreen -> adminMenuItems list
        AdminDashboardItem(
            "Timetable",
            Icons.Default.CalendarMonth, Color(0xFF047F79),
            size = BentoSize.WIDE // Wide divider card
        )  {
            val intent = Intent(context, AdminTimetableActivity::class.java)
            context.startActivity(intent)
        },


        AdminDashboardItem(
            "Workload",
            Icons.Default.Work, Color(0xFF9575CD),
            size = BentoSize.SMALL
        )  {
            val intent = Intent(context, AdminFacultyActivity::class.java)
            context.startActivity(intent)
        },
        AdminDashboardItem(
            "Reports",
            Icons.Default.Notifications, Color(0xFFFFB74D),
            size = BentoSize.SMALL
        ){
            val intent = Intent(context, AdminReportActivity::class.java)
            context.startActivity(intent)
        },

    )
    // --- WRAP EVERYTHING IN A BOX ---
    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF0F2F5)) // Light background
    ) {
        // 1. Header
        AdminHeader()

        // --- NEW: Shift Selector Tabs ---
        TabRow(
            selectedTabIndex = selectedShiftTab,
            containerColor = Color.Transparent,
            contentColor = Color(0xFF047F79),
            divider = {},
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    Modifier.tabIndicatorOffset(tabPositions[selectedShiftTab]),
                    color = Color(0xFF047F79)
                )
            }
        ) {
            shiftOptions.forEachIndexed { index, title ->
                Tab(
                    selected = selectedShiftTab == index,
                    onClick = { selectedShiftTab = index },
                    text = { Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                )
            }
        }

        // 2. Key Metrics Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            MetricCard("Student", studentCount, Modifier.weight(1f))
            MetricCard("Faculty", facultyCount, Modifier.weight(1f))
            MetricCard("Program", classCount, Modifier.weight(1f))
        }


        // 3. Grid Title
        Text(
            text = "Management Tools",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 20.dp, top = 10.dp, bottom = 10.dp)
        )

        // Inside AdminDashboardScreen, replace your LazyVerticalGrid with this:
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.weight(1f), // Adjust height or use a nested scroll logic
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = adminMenuItems,
                span = { item ->
                    val spanCount = when (item.size) {
                        BentoSize.LARGE, BentoSize.WIDE -> 4 // Full width
                        BentoSize.SMALL -> 2 // Half width
                        else -> 2 // Default to 2 columns
                    }
                    GridItemSpan(spanCount)
                }
            ) { item ->
                AdminBentoCard(item)
            }
        }
    }
        // --- THE FLOATING BUTTON (Now aligned correctly inside the parent Box) ---

        FloatingActionButton(
            onClick = {
                // Replace with your actual Notification Activity class
                val intent = Intent(context, AdminNotificationActivity::class.java)
                context.startActivity(intent)
            },
            containerColor = Color(0xFF047F79), // Superior Green
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd) // THIS WILL NOW WORK
                .padding(24.dp)
                .size(56.dp)
        )
        {
            Icon(
                imageVector = Icons.Default.NotificationsActive,
                contentDescription = "Open Notifications"
            )
        }
    }

}




// --- HELPER COMPONENTS ---

@Composable
fun AdminHeader(){
    val context = LocalContext.current
    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
    val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    //1. State for Profile Picture
    var profileImageUri by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf<Uri?>(null)
    }
    // 2. Image Picker Launcher
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        profileImageUri = uri
        // Logic to upload 'uri' to Firebase Storage would go here
    }
    // 3. Fetch existing image URL from Firestore (Optional)
    LaunchedEffect(currentUser?.uid) {
        currentUser?.uid?.let { uid ->
            db.collection("users").document(uid).get().addOnSuccessListener { doc ->
                val url = doc.getString("profilePic")
                if (url != null) profileImageUri = Uri.parse(url)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF047F79), Color(0xFF07AF9F)) // Teal Gradient
                ),
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        )
        {

            // TOP ROW: Profile Pic and Logout
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {

                // --- PROFILE PICTURE SECTION ---
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f))
                        .clickable { launcher.launch("image/*") }, // Click to change
                    contentAlignment = Alignment.Center
                ) {
                    if (profileImageUri != null) {
                        AsyncImage(
                            model = profileImageUri,
                            contentDescription = "Profile Picture",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(35.dp)
                        )
                    }
                }
                // Logout Button
                IconButton(onClick = {

                    auth.signOut()
                    val intent = Intent(context, SignInActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    context.startActivity(intent)
                }) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Logout",
                        tint = Color.White
                    )
                }
            }
            // WELCOME TEXT
            Column {
                Text(
                    text = "Welcome Admin",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Superior College Management",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 14.sp
                )
            }
        }
    }
}



@Composable
fun MetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)

    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(text = title, color = Color.Gray, fontSize = 14.sp)
            Text(
                text = value,
                color = Color.Black,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }

}


@Composable
fun AdminBentoCard(item: AdminDashboardItem) {
    val isFullWidth = item.size == BentoSize.LARGE || item.size == BentoSize.WIDE

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(
                when (item.size) {
                    BentoSize.LARGE -> 160.dp
                    BentoSize.TALL -> 232.dp
                    else -> 115.dp // Increased slightly from 110 for better fit
                }
            )
            .clickable { item.onClick() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isFullWidth) item.color.copy(alpha = 0.08f) else Color.White
        ),
        border = if (!isFullWidth) BorderStroke(1.dp, Color(0xFFEEEEEE)) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = if (isFullWidth) 0.dp else 1.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Decorative background circle for Large cards
            if (isFullWidth) {
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .align(Alignment.BottomEnd)
                        .offset(x = 40.dp, y = 40.dp)
                        .background(item.color.copy(alpha = 0.1f), CircleShape)
                )
            }

            if (isFullWidth) {
                // Horizontal Layout for WIDE/LARGE
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BentoIconBox(item.icon, item.color)
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(item.title, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Color.Black)
                         }
                }
            } else {
                // Vertical Layout for SMALL/TALL
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    BentoIconBox(item.icon, item.color)
                    Column {
                        Text(
                            item.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp, // Slightly smaller font
                            color = Color.Black,
                            lineHeight = 18.sp
                        )

                    }
                }
            }
        }
    }
}

@Composable
fun BentoIconBox(icon: ImageVector, color: Color) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .background(color.copy(alpha = 0.15f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(24.dp)
        )
    }
}
@Composable
fun TeacherRegistrationScreen() {
    val context = LocalContext.current
    val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()

    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Register New Teacher", fontSize = 24.sp, fontWeight = FontWeight.Bold)

        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email Address") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password") }, modifier = Modifier.fillMaxWidth())

        // Department Dropdown or TextField
        OutlinedTextField(value = department, onValueChange = { department = it }, label = { Text("Department (e.g. BS IT)") }, modifier = Modifier.fillMaxWidth())

        Button(
            onClick = {
                if (name.isEmpty() || email.isEmpty() || password.isEmpty()) {
                    Toast.makeText(context, "Please fill all fields", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                isLoading = true

                // 1. Create User in Firebase Auth
                auth.createUserWithEmailAndPassword(email, password)
                    .addOnSuccessListener { result ->
                        val uid = result.user?.uid ?: ""

                        // 2. Save Teacher Details to 'users' collection
                        val teacherData = mapOf(
                            "uid" to uid,
                            "name" to name,
                            "email" to email,
                            "department" to department,
                            "userType" to "Teacher", // Crucial for Dashboard access
                            "createdAt" to com.google.firebase.Timestamp.now()
                        )

                        db.collection("users").document(uid).set(teacherData)
                            .addOnSuccessListener {
                                isLoading = false
                                Toast.makeText(context, "Teacher Registered!", Toast.LENGTH_SHORT).show()
                                // Clear fields
                                name = ""; email = ""; password = ""; department = ""
                            }
                    }
                    .addOnFailureListener {
                        isLoading = false
                        Toast.makeText(context, "Error: ${it.message}", Toast.LENGTH_LONG).show()
                    }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading
        ) {
            if (isLoading) CircularProgressIndicator(color = Color.White) else Text("Register Teacher")
        }
    }
}
// --- USER MANAGEMENT LOGIC ---

fun deleteUser(userId: String, onComplete: () -> Unit) {
    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()

    // This removes the user's data from Firestore
    db.collection("users").document(userId).delete()
        .addOnSuccessListener {
            onComplete()
        }
}