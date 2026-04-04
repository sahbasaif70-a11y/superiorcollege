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
    val className: String = "Not Assigned", // Added for Class registration
    val profileImageUrl: String = "",
    // ADD THIS LINE - Must match the string used in AdminResultActivity exactly
    val finalResultUrl: String? = "",
    val description: String = "", // Add this
    val teacherSubject: String = "", // Add this for "Specialization"
    // ... other fields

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
                val list = snapshot.toObjects(User::class.java)
                usersList.clear()
                usersList.addAll(list)
            }
        }
    }

    // --- 2. FILTER LOGIC (Defined here so it's accessible everywhere) ---
    val filteredList = usersList.filter { user ->
        val matchesSearch = user.name.contains(searchQuery, ignoreCase = true) ||
                user.teacherSubject.contains(searchQuery, ignoreCase = true)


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
            shiftMatch && classMatch
        } else true

        matchesSearch && matchesTab && matchesStudentFilters
    }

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
                                onClick = { selectedStudentShift = shift; selectedStudentClass = "All" },
                                label = { Text(shift) }
                            )
                        }
                    }
                    // Class Selector (Scrollable Row)
                    val currentClasses = if (selectedStudentShift == "Morning")
                        listOf("All", "FSc Pre-Medical", "FSc Pre-Engineering", "ICS", "FA","BSc","ADS","FA-IT")
                    else
                        listOf("All", "BS IT", "BS Psychology", "BBA", "BS English","BS Zoology")

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        items(currentClasses) { className ->
                            AssistChip(
                                onClick = { selectedStudentClass = className },
                                label = { Text(className) },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = if (selectedStudentClass == className) Color(0xFF047F79) else Color.White,
                                    labelColor = if (selectedStudentClass == className) Color.White else Color.Black
                                )
                            )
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
                )  { user ->
                    UserCard(
                        user = user,
                        onEditClick = {
                            userToEdit = user
                            showAddEditDialog = true
                        },
                        onStatusChangeClick = {
                            // Toggle Status in Firestore
                            val newStatus = if (user.status == "Active") "Inactive" else "Active"
                            db.collection("users").document(user.id).update("status", newStatus)
                        },
                        onDeleteClick = {
                            deleteUserLogic(db, user, context)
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
                    val userRef = if (updatedUser.id.isEmpty()) db.collection("users").document()
                    else db.collection("users").document(updatedUser.id)

                    batch.set(userRef, updatedUser.copy(id = userRef.id))

                    parentUser?.let {
                        val parentRef = db.collection("users").document()
                        // LOGIC: Automatically assign Student's class to Parent's record
                        batch.set(parentRef, it.copy(
                            id = parentRef.id,
                            className = updatedUser.className // Child's class synced to parent
                        ))
                    }

                    batch.commit().addOnSuccessListener {
                        showAddEditDialog = false
                        Toast.makeText(context, "Database Updated", Toast.LENGTH_SHORT).show()
                    }
                }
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








    //--- DIALOG LOGIC ---

@Composable
fun UserCard(user: User,
             onStatusChangeClick: () -> Unit,
             onEditClick: () -> Unit,
             onDeleteClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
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
                        Text(user.email, fontSize = 12.sp, color = Color.Gray)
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
                    text = "In-Charge: ${user.className}",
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
                    text = "Program: ${user.className} | ${user.shift}",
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
                    text = "Child Class: ${user.className}",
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
    val context = LocalContext.current
    var name by remember { mutableStateOf(user?.name ?: "") }
    var email by remember { mutableStateOf(user?.email ?: "") }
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
    // Automatically reset class if it doesn't exist in the new shift's list
    LaunchedEffect(shift) {
        if (!availableClasses.contains(className)) {
            className = availableClasses.first()
        }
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
                    label = { Text("$userType Full Name") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("$userType Email") },
                    modifier = Modifier.fillMaxWidth()
                )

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
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = classesExpanded) },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = classesExpanded,
                                onDismissRequest = { classesExpanded = false }) {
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
                        if (userType == "Student") {
                            Spacer(modifier = Modifier.height(16.dp))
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
                                value = parentEmail,
                                onValueChange = { parentEmail = it },
                                label = { Text("Parent Email") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    // credentials must be filled out to enter
                    val isMainUserValid = name.isNotBlank() && email.isNotBlank()
                    // Added strict faculty validation
                    val isFacultyValid = if (userType == "Teacher") {
                        teacherSubject.isNotBlank() && className.isNotBlank() && description.isNotBlank()
                    } else true

                    val isParentValid = if (userType == "Student") {
                        parentName.isNotBlank() && parentEmail.isNotBlank()
                    } else true

                    if (isMainUserValid && isFacultyValid && isParentValid) {
                        val db = com.google.firebase.Firebase.firestore
                        val studentId = user?.id?.ifEmpty { null } ?: db.collection("users").document().id

                        val mainUser = User(
                            id = studentId,
                            name = name,
                            userType = userType,
                            email = email,
                            status = "Active",
                            shift = shift,
                            className = className,
                            description = description, // Save description
                            teacherSubject = teacherSubject, // Save subject
                         profileImageUrl = profileImageUrl // Save the uploaded URL
                        )



                        var parentUser: User? = null
                        if (userType == "Student") {
                            val parentId = db.collection("users").document().id
                            parentUser = User(
                                id = parentId,
                                name = parentName,
                                userType = "Parent",
                                email = parentEmail,
                                className = className,
                                status = "Active",
                                linkedChildName = name
                            )
                        }
                        onConfirm(mainUser, parentUser)
                    }
                },
                // STRICT VALIDATION: Save button is only enabled if all fields are filled
                enabled = name.isNotBlank() && email.isNotBlank() &&
                        (if (userType == "Student") parentName.isNotBlank() && parentEmail.isNotBlank() else true) &&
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