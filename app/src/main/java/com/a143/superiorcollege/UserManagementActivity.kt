package com.a143.superiorcollege

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.animation.core.copy
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.a143.superiorcollege.ui.theme.SuperiorCollegeTheme
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.firestore
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Phone
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale


data class User(
    val id: String = "",
    val name: String = "",
    val userType: String = "Student", // ADD THIS LINE
    val email: String = "",
    val status: String = "Active",
    val shift: String = "Morning" ,// Added shift
    val linkedChildName: String = "" ,// Added for Parent-Student linking
    val className: String = "", // Added for Class registration
    val subLevel: String = "", // Added for Class registration
    val profileImageUrl: String = "",
    // ADD THIS LINE - Must match the string used in AdminResultActivity exactly
    val finalResultUrl: String? = "",
    val description: String = "", // Add this
    val teacherSubject: String = "", // Add this for "Specialization"
    val assignedWorkload: List<WorkloadEntry> = emptyList(),
    val parentContact: String = "", // Added for Parent-Student linking
    val rollNumber: String = "" // Added for Student registration
)
class UserManagementActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SuperiorCollegeTheme {
                UserManagementScreen(onBackClick = { finish() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserManagementScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val db = com.google.firebase.Firebase.firestore

    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf("Students", "Faculty", "Parents")

    // --- FIREBASE DATA STATES ---
    val usersList = remember { mutableStateListOf<User>() }
    var showAddEditDialog by remember { mutableStateOf(false) }
    var userToEdit by remember { mutableStateOf<User?>(null) }
    var userToShowDetails by remember { mutableStateOf<User?>(null) }

    // New states for student sub-filtering
    var selectedStudentShift by remember { mutableStateOf("Morning") }
    var selectedStudentClass by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(false) }

    // 1. REAL-TIME LISTENER: Fetch users based on the selected tab
    // --- 1. REAL-TIME DATA FETCHING ---
    LaunchedEffect(Unit) {
        db.collection("users").addSnapshotListener { snapshot, error ->
            if (snapshot != null) {
                // FIX: Manually copy the document ID into the User object
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(User::class.java)?.copy(id = doc.id)
                }
                usersList.clear()
                usersList.addAll(list)
            }
        }
    }

    // --- 2. FILTER LOGIC (Defined here so it's accessible everywhere) ---
    val filteredList = usersList.filter { user ->
        val matchesSearch = user.name.contains(searchQuery, ignoreCase = true) ||
                user.teacherSubject.contains(searchQuery, ignoreCase = true) ||
                user.email.contains(searchQuery, ignoreCase = true) ||
                user.subLevel.contains(searchQuery, ignoreCase = true) // Allow searching by Section



        val matchesTab = when (selectedTab) {
            0 -> user.userType == "Student" &&
                    (selectedStudentClass == "All" || user.className == selectedStudentClass)
            1 -> user.userType == "Teacher" &&
                    (selectedStudentClass == "All" || user.className.contains(selectedStudentClass)) // Search teacher by program
            2 -> user.userType == "Parent" &&
                    (selectedStudentClass == "All" || user.className == selectedStudentClass)
            else -> true
        }



        val matchesStudentFilters = if (selectedTab == 0) {
            val shiftMatch = user.shift == selectedStudentShift
            val classMatch = if (selectedStudentClass == "All") true else user.className == selectedStudentClass

            // NEW: Filter by Section (subLevel) if the search query matches a section chip
            val sectionMatch = if (searchQuery.startsWith("Sem") || searchQuery.contains("Year")) {
                user.subLevel == searchQuery
            } else true

            shiftMatch && classMatch && sectionMatch
        } else true

        val sortedList by remember(usersList, selectedTab) {
            derivedStateOf {
                usersList.filter {
                    when (selectedTab) {
                        0 -> it.userType == "Student"
                        1 -> it.userType == "Teacher"
                        else -> it.userType == "Parent"
                    }
                }.sortedBy { it.name.lowercase() }
            }
        }
        matchesSearch && matchesTab && matchesStudentFilters
    }.sortedBy { it.name.lowercase() }

    Scaffold(
        // ... (Keep your existing TopAppBar and FloatingActionButton)
        topBar = {
            TopAppBar(
                title = { Text("User Management", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF047F79), titleContentColor = Color.White, navigationIconContentColor = Color.White)
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {

                // Determine initial role automatically based on selected tab
                val initialRole = when(selectedTab) {
                    0 -> "Student"
                    1 -> "Teacher"
                    2 -> "Parent"
                    else -> "Student"
                }
                userToEdit = User(userType = initialRole)
                showAddEditDialog = true
            },
                containerColor = Color(0xFF047F79)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add User", tint = Color.White)
            }
        }

    ) { paddingValues ->
        Column(modifier = Modifier
            .padding(paddingValues)
            .fillMaxSize()) {

            // Main Tabs (Students, Faculty, Staff, Parents)

            TabRow(selectedTabIndex = selectedTab, containerColor = Color.White, contentColor = Color(0xFF047F79)) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index
                            searchQuery = "" // Clear search on tab change
                        },
                        text = { Text(title) }
                    )
                }
            }
            // --- NEW: STUDENT SUB-FILTERS (Only shows on Student Tab) ---
            if (selectedTab == 0 || selectedTab == 1) {
                Column(modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF5F5F5))
                    .padding(8.dp)) {
                    // Shift Selector (Morning/Evening)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Morning", "Evening").forEach { shift ->
                            FilterChip(
                                selected = selectedStudentShift == shift,
                                onClick = {
                                    selectedStudentShift = shift; selectedStudentClass = "All"
                                },
                                label = { Text(shift) }
                            )
                        }
                    }
                    // 2. Program Selector
                    val programs = if (selectedStudentShift == "Morning")
                        listOf("All", "FSc Pre-Medical", "FSc Pre-Engineering", "ICS", "FA", "ADS", "FA-IT")
                    else
                        listOf("All", "BS IT", "BS Psychology", "BBA", "BS English", "BS Zoology")

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        items(programs) { prog ->
                            FilterChip(
                                selected = selectedStudentClass == prog,
                                onClick = { selectedStudentClass = prog },
                                label = { Text(prog) }
                            )
                        }
                    }
                    // 3. Year/Semester Selector (The logic you requested)
                    if (selectedStudentClass != "All") {
                        val subLevels = if (selectedStudentClass.startsWith("BS")) {
                            // 8 Semesters for BS Programs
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
                        } else {
                            // 2 Years for Annual Programs
                            listOf("1st Year", "2nd Year")
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            items(subLevels) { level ->

                                FilterChip(
                                    selected = searchQuery == level, // Using search to filter sublevels quickly
                                    onClick = { searchQuery = if (searchQuery == level) "" else level },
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
            }

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                placeholder = { Text("Search by name or email...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                shape = RoundedCornerShape(12.dp)
            )

            // --- USER LIST ---
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // FIX 1: Use filteredList instead of usersList
                // FIX 2: Use a more robust key to prevent the "temp_" crash
                items(items = filteredList,
                    // FIX: Unique key using ID or HashCode to prevent "temp_" crash
                    key = { it.id.ifEmpty { "temp_${it.hashCode()}" } }
                )
                { user ->
                    UserCard(
                        user = user,
                        onEditClick = {
                            userToEdit = user
                            showAddEditDialog = true
                        },
                        onDeleteClick = {
                            deleteUserLogic(db, user, context)
                        },
                        onStatusChangeClick = {
                            // Toggle Status in Firestore
                            val newStatus = if (user.status == "Active") "Inactive" else "Active"
                            db.collection("users").document(user.id).update("status", newStatus)
                        },
                        onClick = {
                            // Only open details if it's a Faculty member (or any role you prefer)
                            if (user.userType == "Teacher") {
                                userToShowDetails = user
                            }
                        }
                    )
                }
            }
        }
        if (showAddEditDialog) {
            AddEditUserDialog(
                user = userToEdit,
                onDismiss = { showAddEditDialog = false },
                onConfirm = { updatedUser, parentUser ->
                    val batch = db.batch()
                    // FIX: Use the existing ID from updatedUser if it's not empty
                    val userRef = if (updatedUser.id.isEmpty()) {
                        db.collection("users").document()
                    } else {
                        db.collection("users").document(updatedUser.id)
                    }

                    // Ensure the ID is stored inside the document fields
                    val userToSave = updatedUser.copy(id = userRef.id)
                    batch.set(userRef, userToSave)

                    parentUser?.let { parent ->
                        // FIX: For Parents, use the consistent "parent_" + studentId format
                        // to prevent duplicate parent cards during updates
                        val parentRef = db.collection("users").document("parent_${userRef.id}")
                        batch.set(parentRef, parent.copy(
                            id = parentRef.id,
                            className = updatedUser.className
                        ), com.google.firebase.firestore.SetOptions.merge()) // Use merge for safety
                    }


                    batch.commit().addOnSuccessListener {
                        showAddEditDialog = false
                        Toast.makeText(context, "Database Updated", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
        // Put this near where you show showAddEditDialog
        if (userToShowDetails != null) {
            FacultyDetailDialog(
                user = userToShowDetails!!,
                onDismiss = { userToShowDetails = null }
            )
        }
    }
}

private fun deleteUserLogic(db: com.google.firebase.firestore.FirebaseFirestore, user: User, context: android.content.Context) {
    // 1. If it's a student, find and delete the linked parent first
    if (user.userType == "Student") {
        db.collection("users")
            .whereEqualTo("userType", "Parent")
            .whereEqualTo("linkedChildName", user.name)
            .get()
            .addOnSuccessListener { parentSnapshot ->
                val batch = db.batch()
                val studentRef = db.collection("users").document(user.id)

                // Add student to the delete batch
                batch.delete(studentRef)

                // Add any found parents to the delete batch
                for (document in parentSnapshot.documents) {
                    batch.delete(document.reference)
                }

                // **THE FIX**: Also decrement the student count
                val statsRef = db.collection("metadata").document("dashboard_stats")
                batch.update(statsRef, "studentCount",
                    FieldValue.increment(-1))

                // Commit all changes (student delete, parent delete, count update) at once
                batch.commit().addOnSuccessListener {
                    Toast.makeText(context, "Student, Parent, and Count Updated", Toast.LENGTH_SHORT).show()
                }
            }
    } else {
        // 2. If it's not a student (Teacher/Staff), just delete the single user
        db.collection("users").document(user.id).delete()
            .addOnSuccessListener {
                Toast.makeText(context, "User Deleted", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(context, "Error deleting user", Toast.LENGTH_SHORT).show()
            }
    }
}


@Composable
fun FacultyDetailDialog(user: User, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = Color(0xFF047F79)) }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Large Profile Image
                AsyncImage(
                    model = user.profileImageUrl.ifEmpty { R.drawable.ic_launcher_foreground }, // Replace with your placeholder
                    contentDescription = null,
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .background(Color.LightGray),
                    contentScale = ContentScale.Crop
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(text = user.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(text = user.teacherSubject, style = MaterialTheme.typography.titleMedium, color = Color(0xFF047F79))

                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

                // Details Grid
                DetailRow("Email", user.email)
                DetailRow("Status", user.status)
                DetailRow("Shift", user.shift)
                if (user.description.isNotEmpty()) {
                    DetailRow("About", user.description)
                }
            }
        }
    )
}

@Composable
fun DetailRow(label: String, value: String) {
    Column(modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = Color.Gray)
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}





//--- DIALOG LOGIC ---

@Composable
fun UserCard(user: User,
             onStatusChangeClick: () -> Unit,
             onClick: () -> Unit, // <--- Add this
             onEditClick: () -> Unit,
             onDeleteClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp, horizontal = 8.dp)
            .clickable { onClick() }, // <--- Make the whole card clickable
        elevation = CardDefaults.cardElevation(4.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // --- PROFILE IMAGE / ICON SECTION ---
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        modifier = Modifier.size(50.dp),
                        shape = CircleShape,
                        color = Color(0xFF047F79).copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, Color(0xFF047F79).copy(alpha = 0.2f))
                    ) {
                        if (user.profileImageUrl.isNotEmpty()) {
                            coil.compose.AsyncImage(
                                model = user.profileImageUrl,
                                contentDescription = "Profile Picture",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                        } else {
                            // Fix: Use Icons.Filled.AccountCircle and close Surface immediately
                            Icon(
                                imageVector = if (user.userType == "Teacher") Icons.Filled.AccountCircle else Icons.Default.Person,
                                contentDescription = "User Icon",
                                tint = if (user.userType == "Teacher") Color(0xFF047F79) else Color.Gray,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    // SURFACE CLOSES HERE

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            user.name.uppercase(),
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp,
                            color = Color(0xFF047F79),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if(user.userType  == "Student" || user.userType == "Teacher") {
                            Text(user.email, fontSize = 12.sp, color = Color.Gray)
                        }
                        if (user.userType == "Parent" && user.linkedChildName.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Phone,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = Color.Gray
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = user.parentContact.ifEmpty { "No Contact" },
                                    fontSize = 12.sp,
                                    color = Color.Gray
                                )
                            }
                        }
                    }
                }

                // --- ACTION MENU (Three Dots) ---
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "Menu",
                            tint = Color.Gray
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            onClick = {
                                menuExpanded = false
                                onEditClick()
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Edit,
                                    null,
                                    tint = Color.Blue
                                )
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete User", color = Color.Red) },
                            onClick = {
                                menuExpanded = false
                                onDeleteClick()
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Delete,
                                    null,
                                    tint = Color.Red
                                )
                            }
                        )
                    }
                }
            }

            // --- ROLE SPECIFIC INFO ---
            if (user.userType == "Teacher") {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), thickness = 0.5.dp)

                // 1. Specialization
                Text(
                    text = "Specialization: ${user.teacherSubject}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF047F79)
                )
                // 2. All In-Charge Classes (Multi-selection string)
                Text(
                    text = "In-Charge: ${user.className} | ${user.subLevel}",
                    fontSize = 12.sp,
                    color = Color(0xFF047F79),
                    modifier = Modifier.padding(top = 2.dp)
                )
                // 3. Full Bio in a styled box
                if (user.description.isNotEmpty()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        color = Color(0xFFF5F5F5),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = user.description,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(8.dp),
                            color = Color.DarkGray
                        )
                    }
                }
            }


            if (user.userType == "Student") {
                Text(
                    text = "Roll No: ${user.rollNumber} |Program: ${user.className} |${user.subLevel} | ${user.shift}",
                    fontSize = 12.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (user.userType == "Parent" && user.linkedChildName.isNotEmpty()) {
                Text(
                    text = "Parent of: ${user.linkedChildName}" ,
                    fontSize = 12.sp,
                    color = Color(0xFF047F79),
                    style = androidx.compose.ui.text.TextStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic),
                    modifier = Modifier.padding(top = 4.dp)
                )
                // Added Child's Class for Admin clarity
                Text(
                    text = "Child Class: ${user.className} | ${user.subLevel}",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }

            if (user.status == "Inactive") {
                Text(
                    text = "• Inactive",
                    fontSize = 12.sp,
                    color = Color.Red,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditUserDialog(
    user: User?,
    onDismiss: () -> Unit,
    // Change: onConfirm now needs to handle potentially two users (Student and Parent)
    onConfirm: (User, User?) -> Unit
) {
    val db = com.google.firebase.Firebase.firestore

    val context = LocalContext.current
    var name by remember { mutableStateOf(user?.name ?: "") }
    var email by remember { mutableStateOf(user?.email ?: "") }
    var rollNumber by remember { mutableStateOf(user?.rollNumber ?: "") }
    var userType by remember { mutableStateOf(user?.userType ?: "Student") }
    // FIX: Initialize with shift, not status
    var shift by remember { mutableStateOf(user?.shift ?: "Morning") }
    var className by remember { mutableStateOf(user?.className ?: "BS IT") } // New State

    // NEW FIELDS FOR FACULTY
    var description by remember { mutableStateOf(user?.description ?: "") }
    var teacherSubject by remember { mutableStateOf(user?.teacherSubject ?: "") }

    // Parent Linking Fields
    var parentName by remember { mutableStateOf("") }
    var parentEmail by remember { mutableStateOf("") }
    var parentContact by remember { mutableStateOf( user?.parentContact ?: "") }

    var subLevel by remember { mutableStateOf(user?.subLevel ?: "") }

    // 1. Initialize the scroll state correctly
    val scrollState = rememberScrollState()

    // 1. Update the shifts list to include "Both"
    val shifts = listOf("Morning", "Evening", "Both")
    var profileImageUrl by remember { mutableStateOf(user?.profileImageUrl ?: "") }
    var isUploading by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        uri?.let {
            isUploading = true
            com.cloudinary.android.MediaManager.get().upload(it)
                .option("folder", "profile_pictures")
                .callback(object : com.cloudinary.android.callback.UploadCallback {
                    override fun onStart(requestId: String?) {}
                    override fun onProgress(requestId: String?, bytes: Long, totalBytes: Long) {}
                    override fun onSuccess(requestId: String?, resultData: Map<*, *>?) {
                        profileImageUrl = resultData?.get("secure_url")?.toString() ?: ""
                        isUploading = false
                    }
                    override fun onError(requestId: String?, error: com.cloudinary.android.callback.ErrorInfo?) {
                        isUploading = false
                        android.widget.Toast.makeText(context, "Upload Failed", android.widget.Toast.LENGTH_SHORT).show()
                    }
                    override fun onReschedule(requestId: String?, error: com.cloudinary.android.callback.ErrorInfo?) {}
                }).dispatch()
        }
    }




    var classesExpanded by remember { mutableStateOf(false) }
    // Define Programs based on Shift
    val morningPrograms = listOf("FSc Pre-Medical", "FSc Pre-Engineering", "ICS", "FA", "FA-IT", "BSc", "ADS")
    val eveningPrograms = listOf("BS IT", "BS English", "BS Psychology", "BS Zoology", "BBA")

    // 2. Update the availableClasses logic to handle the "Both" case
    val availableClasses = when (shift) {
        "Morning" -> morningPrograms
        "Evening" -> eveningPrograms
        "Both" -> morningPrograms + eveningPrograms // Combine both lists
        else -> morningPrograms
    }
    // 1. Define sublevels based on the selected shift
// If "Both" is selected, we combine both lists so they are all visible
    val subLevelOptions = when (shift) {
        "Morning" -> listOf("1st Year", "2nd Year")
        "Evening" -> listOf("Sem 1", "Sem 2", "Sem 3", "Sem 4", "Sem 5", "Sem 6", "Sem 7", "Sem 8")
        "Both" -> listOf("1st Year", "2nd Year", "Sem 1", "Sem 2", "Sem 3", "Sem 4", "Sem 5", "Sem 6", "Sem 7", "Sem 8")
        else -> emptyList()
    }


    // Automatically reset class if it doesn't exist in the new shift's list
    LaunchedEffect(shift) {
        if (!availableClasses.contains(className)) {
            className = availableClasses.first()
        }
        if (user == null && subLevel.isEmpty()) {
            className = if (availableClasses.isNotEmpty()) availableClasses.first() else "All"
            subLevel = ""
        }
    }
// FETCH PARENT INFO IF EDITING
    LaunchedEffect(user?.id) {
        if (user != null && user.id.isNotEmpty() && user.userType == "Student") {
            db.collection("users")
                .whereEqualTo("userType", "Parent")
                .whereEqualTo("linkedChildName", user.name)
                .get()
                .addOnSuccessListener { snapshot ->
                    if (snapshot != null && !snapshot.isEmpty) {
                        val parentDoc = snapshot.documents.first()
                        // Set local variables for the dialog fields
                        parentName = parentDoc.getString("name") ?: ""
                        parentEmail = parentDoc.getString("email") ?: ""
                    }
                }
                .addOnFailureListener { e ->
                    android.util.Log.e("Firestore", "Error fetching parent: ${e.message}")
                }
        }
    }
// Ensure that whenever the className (Program) changes,
// 2. Modified LaunchedEffect for className (Programs)
// We removed the code that resets subLevel = "" so your selections persist
    LaunchedEffect(className) {
        if (userType == "Student") {
            val isBS = className.startsWith("BS")
            if (isBS && !subLevel.startsWith("Sem")) {
                subLevel = "Sem 1"
            } else if (!isBS && subLevel.startsWith("Sem")) {
                subLevel = "1st Year"
            }
        }
        // Note: For Teachers, we do NOT force a reset here so multi-shift sections stay selected
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (user == null) "Register New $userType" else "Edit $userType") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(scrollState)
            ) {
                Text("$userType Details", fontWeight = FontWeight.Bold, color = Color(0xFF047F79))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (userType == "Parent") "Parent Full Name" else "Full Name") },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Default.Person, null) },
                    singleLine = true
                )

// If user is a Parent, show Contact field instead of Email
                if (userType == "Parent") {
                    OutlinedTextField(
                        value = parentContact,
                        onValueChange = { parentContact = it },
                        label = { Text("Parent Contact Number") },
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = { Icon(Icons.Default.Phone, null) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone
                        )
                    )
                }
                else {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address") },
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = { Icon(Icons.Default.Email, null) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Email
                        )
                    )
                }
                // Inside the Column in AddEditUserDialog (around line 775)
                if (userType == "Student") {
                    OutlinedTextField(
                        value = rollNumber,
                        onValueChange = { rollNumber = it },
                        label = { Text("Roll Number") },
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = { Icon(Icons.Default.School, null) } ,// Use School icon for roll no
                        singleLine = true
                    )
                }

                // --- FACULTY SPECIFIC FIELDS ---
                if (userType == "Teacher") {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Professional Details",
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF047F79)
                    )

                    OutlinedTextField(
                        value = teacherSubject,
                        onValueChange = { teacherSubject = it },
                        label = { Text("Subject Specialization ") },
                        modifier = Modifier.fillMaxWidth(),
                        isError = teacherSubject.isBlank()
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Assign Classes (In-Charge Of)*", fontSize = 12.sp, color = Color.Gray)

                    // MULTI-SELECT CHIP LOGIC
                    // This creates a flow of chips based on the available programs for the selected shift
                    androidx.compose.foundation.layout.FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    )
                    {
                        availableClasses.forEach { program ->
                            val isSelected = className.split(", ").contains(program)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    val currentList =
                                        if (className.isBlank()) mutableListOf<String>()
                                        else className.split(", ").toMutableList()

                                    if (isSelected) currentList.remove(program)
                                    else currentList.add(program)

                                    // Join back to a string: "ICS, BS IT"
                                    className = currentList.joinToString(", ")
                                },
                                label = { Text(program, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF047F79).copy(alpha = 0.1f),
                                    selectedLabelColor = Color(0xFF047F79)
                                )
                            )
                        }
                    }
                    if (className.isBlank()) {
                        Text(
                            "Please select at least one class",
                            color = Color.Red,
                            fontSize = 10.sp
                        )
                    }
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("About / Short Bio") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 5,
                        isError = description.isBlank()
                    )
                    // --- TEACHER IMAGE UPLOAD ---
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Faculty Profile Picture", fontSize = 12.sp, color = Color.Gray)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF1F8F7))
                            .clickable { launcher.launch("image/*") },
                        contentAlignment = Alignment.Center
                    )
                    {
                        if (isUploading) {
                            CircularProgressIndicator(color = Color(0xFF047F79))
                        } else if (profileImageUrl.isNotEmpty()) {
                            coil.compose.AsyncImage(
                                model = profileImageUrl,
                                contentDescription = "Profile Preview",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.CloudUpload, null, tint = Color(0xFF047F79))
                                Text(
                                    "Tap to select photo",
                                    fontSize = 12.sp,
                                    color = Color(0xFF047F79)
                                )
                            }
                        }
                    }
                }


                // Show Shift for Students and Teachers
                if (userType == "Student" || userType == "Teacher") {

                    Text("Select Batch Shift", fontSize = 12.sp, color = Color.Gray)

                    // Shift Selection Toggle
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Dynamic options: Students get 2, Teachers get 3
                        val shiftOptions = if (userType == "Teacher") listOf(
                            "Morning",
                            "Evening",
                            "Both"
                        ) else listOf("Morning", "Evening")

                        shiftOptions.forEach { option ->
                            FilterChip(
                                selected = shift == option,
                                onClick = {
                                    shift = option
                                    // Reset class if the current one isn't valid for the new shift
                                    // (Unless switching to "Both", which contains everything)
                                },
                                label = { Text(option) }
                            )
                        }
                    }
                    val isUniversity = shift == "Evening" || className.startsWith("BS")

                    // Auto-select first option if subLevel is invalid for current program type
                    LaunchedEffect(className, shift) {
                        // For Students: Enforce strict shift matching
                        if (userType == "Student") {
                            val validForStudent = if (className.startsWith("BS") || shift == "Evening") {
                                listOf("Sem 1", "Sem 2", "Sem 3", "Sem 4", "Sem 5", "Sem 6", "Sem 7", "Sem 8")
                            } else {
                                listOf("1st Year", "2nd Year")
                            }

                            // Only reset if the current subLevel is completely wrong for the student's program
                            if (subLevel.isNotEmpty() && !validForStudent.contains(subLevel)) {
                                subLevel = validForStudent.first()
                            }
                        }
                    }




                    Text(
                        text = if (userType == "Teacher") "Primary Teaching Section" else "Academic Section",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.Gray,
                        modifier = Modifier.padding(top = 8.dp)
                    )

                    // Use FlowRow or LazyRow for the chips
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        subLevelOptions.forEach { level ->
                            val isSelected = if (userType == "Teacher") {
                                subLevel.split(", ").contains(level)
                            } else {
                                subLevel == level
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = {  if (userType == "Teacher") {
                                    // MULTI-SELECT LOGIC FOR TEACHERS
                                    val currentList = if (subLevel.isBlank()) mutableListOf<String>()
                                    else subLevel.split(", ").toMutableList()
                                    if (isSelected) currentList.remove(level)
                                    else currentList.add(level)
                                    subLevel = currentList.joinToString(", ")
                                } else {
                                    // SINGLE-SELECT LOGIC FOR STUDENTS
                                    subLevel = level
                                }
                                },
                                label = { Text(level, fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF047F79),
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                }


                // --- DYNAMIC CLASS/PROGRAM SELECTION ---
                if (userType == "Student") {
                    Text(
                        text = if (shift == "Morning") "Intermediate/MSc Programs" else "University BS Programs",
                        fontSize = 12.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    ExposedDropdownMenuBox(
                        expanded = classesExpanded,
                        onExpandedChange = { classesExpanded = !classesExpanded }
                    ) {
                        OutlinedTextField(
                            value = className,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Assign Program/Class") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(
                                    expanded = classesExpanded
                                )
                            },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = classesExpanded,
                            onDismissRequest = { classesExpanded = false }
                        ) {
                            availableClasses.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = {
                                        className = option
                                        classesExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Guardian Information - Only for Students

                    Text(
                        "Guardian Information",
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF047F79)
                    )

                    OutlinedTextField(
                        value = parentName,
                        onValueChange = { parentName = it },
                        label = { Text("Parent Full Name") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = parentContact,
                        onValueChange = { parentContact = it },
                        label = { Text("Parent Contact Number") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone)
                    )
                }
            }

        },
        confirmButton = {
            Button(
                onClick = {
                    // 1. Get the existing ID if it exists, otherwise generate a new one (only for new users)
                    val existingId = user?.id ?: ""
                    val studentId = if (existingId.isNotEmpty()) existingId else db.collection("users").document().id

                    // credentials must be filled out to enter
                    val isMainUserValid = name.isNotBlank() && email.isNotBlank()
                    // Added strict faculty validation
                    val isFacultyValid = if (userType == "Teacher") {
                        teacherSubject.isNotBlank() && className.isNotBlank() && description.isNotBlank()
                    } else true

                    val isParentValid = if (userType == "Student") {
                        parentName.isNotBlank() && parentContact.isNotBlank()
                    } else true

                    if (isMainUserValid && isFacultyValid) {
                        val db = com.google.firebase.Firebase.firestore

                        // or emptyList() if this is a brand new teacher.
                        val currentWorkload = user?.assignedWorkload ?: emptyList()

                        val mainUser = User(
                            id = studentId,
                            name = name,
                            userType = userType,
                            email = email,
                            rollNumber = rollNumber,
                            parentContact = parentContact,
                            assignedWorkload = currentWorkload,
                            status = "Active",
                            shift = shift,
                            className = className,
                            subLevel = subLevel, // Make sure to add this to your User model
                            description = description, // Save description
                            teacherSubject = teacherSubject, // Save subject
                            profileImageUrl = profileImageUrl // Save the uploaded URL
                        )



                        var parentUser: User? = null
                        if (userType == "Student") {
                            // Use a consistent ID generation
                            val parentId = if (existingId.isNotEmpty()) "parent_$existingId"
                            else "parent_$studentId"
                            parentUser = User(
                                id = parentId,
                                name = parentName,
                                userType = "Parent",
                                parentContact = parentContact,
                                className = className,
                                assignedWorkload = emptyList(),
                                subLevel = subLevel, // Link parent to the same year/semester
                                status = "Active",
                                rollNumber = rollNumber,
                                linkedChildName = name,
                                shift = shift // Ensure parent shares the student's shift contex
                            )
                        }
                        onConfirm(mainUser, parentUser)
                    }
                },
                // STRICT VALIDATION: Save button is only enabled if all fields are filled
                enabled = name.isNotBlank() && email.isNotBlank() &&
                        (if (userType == "Student") parentName.isNotBlank() && parentContact.isNotBlank() else true) &&
                        (if (userType == "Teacher") teacherSubject.isNotBlank() && className.isNotBlank() && description.isNotBlank() else true)
            ) {
                Text(if (user == null) "Save & Link" else "Update $userType")

            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}