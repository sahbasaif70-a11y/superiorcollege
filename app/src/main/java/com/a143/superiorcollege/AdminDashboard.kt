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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.isEmpty


// --- DATA MODEL: Admin Dashboard Item ---
data class AdminDashboardItem(
    val title: String,
    val subtitle: String,
    val icon: Int,
    val backgroundColor: Color,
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

    // Fetch Metrics based on Selected Shift
    androidx.compose.runtime.LaunchedEffect(selectedShiftTab) {
        val currentShift = shiftOptions[selectedShiftTab]
        // 1. Student Count Query
        // 1. Student Count Query (Updated for Real-time Metadata)
        if (currentShift == "All") {
            // Fetch the global count from the metadata document
            val statsListener = db.collection("metadata").document("dashboard_stats")
                .addSnapshotListener { snapshot, _ ->
                    if (snapshot != null && snapshot.exists()) {
                        studentCount = (snapshot.getLong("studentCount") ?: 0).toString()
                    }
                }
        } else {
            // For specific shifts, we still query the collection

            // Real-time listener for specific shift
            val shiftListener = db.collection("users")
                .whereEqualTo("userType", "Student")
                .whereEqualTo("shift", currentShift)
                .addSnapshotListener { snapshot, _ ->
                    if (snapshot != null) {
                        studentCount = snapshot.size().toString()
                    }
                }
        }


        // 2. Faculty Count Query
        val facultyListener = db.collection("users")
            .whereEqualTo("userType", "Teacher")
            .let { query ->
                if (currentShift == "All") query else query.whereEqualTo("shift", currentShift)
            }
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) facultyCount = snapshot.size().toString()
            }

        // 3. Classes Count Query
        val classListener = db.collection("classes")
            .let { query ->
                if (currentShift == "All") query else query.whereEqualTo("shift", currentShift)
            }
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) classCount = snapshot.size().toString()
            }
    }


    // Define Menu Items
    val adminMenuItems = listOf(

        AdminDashboardItem(
            "User Management",
            "Students & Staff",
            R.drawable.ic_launcher_foreground,
            Color(0xFFE57373)
        ) {
            // Navigate to User Management
            val intent = Intent(context, UserManagementActivity::class.java)
            context.startActivity(intent)
        },
        AdminDashboardItem(
            "Attendance",
            "View & Export",
            R.drawable.ic_launcher_foreground,
            Color(0xFF81C784)
        ) {
            // Navigate to Attendance Module
            val intent = Intent(context, AdminAttendanceActivity::class.java)
            context.startActivity(intent)
        },
        AdminDashboardItem(
            "Results",
            "Publish & Edit",
            R.drawable.ic_launcher_foreground,
            Color(0xFF64B5F6)
        ) {
            val intent = Intent(context, AdminResultActivity::class.java)
            context.startActivity(intent)
        },
        AdminDashboardItem(
            "Notifications",
            "Send Alerts",
            R.drawable.ic_launcher_foreground,
            Color(0xFFFFB74D),
        ){
            val intent = Intent(context, AdminNotificationActivity::class.java)
            context.startActivity(intent)
        },

        AdminDashboardItem(
            "Faculty",
            "Manage Teachers",
            R.drawable.ic_launcher_foreground,
            Color(0xFF9575CD)
        ) {
            val intent = Intent(context, AdminFacultyActivity::class.java)
            context.startActivity(intent)
        },
        AdminDashboardItem(
            "Reports",
            "Generate Data",
            R.drawable.ic_launcher_foreground,
            Color(0xFF4DB6AC)
        ) {
            val intent = Intent(context, AdminReportActivity::class.java)
            context.startActivity(intent)
        }

    )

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
            MetricCard("Students", studentCount, Modifier.weight(1f))
            MetricCard("Faculty", facultyCount, Modifier.weight(1f))
            MetricCard("Classes", classCount, Modifier.weight(1f))
        }


        // 3. Grid Title
        Text(
            text = "Management Tools",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 20.dp, top = 10.dp, bottom = 10.dp)
        )

        // 4. Grid Layout
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(adminMenuItems) { item ->
                AdminDashboardCard(item = item)
            }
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
fun AdminDashboardCard(item: AdminDashboardItem) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = item.backgroundColor),
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clickable { item.onClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = item.icon),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column {
                Text(
                    text = item.title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    text = item.subtitle,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp
                )
            }
        }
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