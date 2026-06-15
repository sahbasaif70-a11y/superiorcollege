package com.a143.superiorcollege

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import com.a143.superiorcollege.ui.theme.SuperiorCollegeTheme
import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.Timestamp
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import okhttp3.MediaType.Companion.toMediaType
import java.util.Collections

// --- HELPER MODELS ---
enum class NotificationPriority { MEDIUM, HIGH, VERY_HIGH }

data class NotificationLog(
    val id: String,
    val title: String,
    val message: String,
    val shift: String,
    val target: String,
    val timestamp: String,
    val priority: NotificationPriority
)

class AdminNotificationActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SuperiorCollegeTheme {
                // Fixed braces here
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AdminNotificationScreen(onBack = { finish() })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminNotificationScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val db = Firebase.firestore

    // --- ADD THIS BLOCK HERE ---
    val requestPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (!isGranted) {
            Toast.makeText(context, "Notifications are disabled. You won't see alerts!", Toast.LENGTH_LONG).show()
        }
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    // ----------------------------
    var isSending by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    // Selection States
    var selectedShift by remember { mutableStateOf("All Shifts") }
    var selectedTarget by remember { mutableStateOf("Students") }
    var selectedPriority by remember { mutableStateOf(NotificationPriority.MEDIUM) }

    val shifts = listOf("All Shifts", "Morning (Inter/BSc)", "Evening (BS)")
    val targets = listOf("Students", "Teachers", "Parents", "All")

    val notificationHistory = remember { mutableStateListOf<NotificationLog>() }
    // Real-time Fetch History
    LaunchedEffect(Unit) {
        db.collection("notifications")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, _ ->
                notificationHistory.clear()
                snapshot?.documents?.forEach { doc ->
                    val priorityStr = doc.getString("priority") ?: "MEDIUM"
                    val log = NotificationLog(
                        id = doc.id,
                        title = doc.getString("title") ?: "",
                        message = doc.getString("message") ?: "",
                        shift = doc.getString("shift") ?: "All",
                        target = doc.getString("target") ?: "All",
                        timestamp = doc.getTimestamp("timestamp")?.toDate()?.toString() ?: "N/A",
                        priority = NotificationPriority.valueOf(priorityStr)
                    )
                    notificationHistory.add(log)
                }
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notification Center", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF047F79),
                    titleContentColor = Color.White
                )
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
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(4.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Compose New Alert", fontWeight = FontWeight.Bold, color = Color(0xFF047F79))

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Notification Title") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Message Body") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3
                    )

                    // Shift & Audience Row
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.weight(1f)) {
                            var expAud by remember { mutableStateOf(false) }
                            ExposedDropdownMenuBox(expanded = expAud, onExpandedChange = { expAud = !expAud }) {
                                OutlinedTextField(
                                    value = selectedTarget, onValueChange = {}, readOnly = true,
                                    label = { Text("Audience") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expAud) },
                                    modifier = Modifier
                                        .menuAnchor()
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(expAud, { expAud = false }) {
                                    targets.forEach { t -> DropdownMenuItem(text = { Text(t) }, onClick = { selectedTarget = t; expAud = false }) }
                                }
                            }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            var expShift by remember { mutableStateOf(false) }
                            ExposedDropdownMenuBox(expanded = expShift, onExpandedChange = { expShift = !expShift }) {
                                OutlinedTextField(
                                    value = selectedShift, onValueChange = {}, readOnly = true,
                                    label = { Text("Shift") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expShift) },
                                    modifier = Modifier
                                        .menuAnchor()
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(expShift, { expShift = false }) {
                                    shifts.forEach { s -> DropdownMenuItem(text = { Text(s) }, onClick = { selectedShift = s; expShift = false }) }
                                }
                            }
                        }
                    }




                    Button(
                        onClick = {
                            if (title.isNotEmpty() && message.isNotEmpty()) {
                                // 1. Update local UI list
                                notificationHistory.add(0, NotificationLog(
                                    System.currentTimeMillis().toString(),
                                    title, message, selectedShift, selectedTarget, "Just Now", selectedPriority
                                ))
                                isSending = true
                                // 2. Firebase Cloud Update
                                val notificationData = hashMapOf(
                                    "title" to title,
                                    "message" to message,
                                    "target" to selectedTarget,
                                    "shift" to selectedShift,
                                    "priority" to selectedPriority.name,
                                    "timestamp" to Timestamp.now()
                                )

                                // Fixed: using the 'db' variable defined above
                                db.collection("notifications").add(notificationData)
                                    .addOnSuccessListener {
                                        Toast.makeText(context, "Broadcast Saved to Cloud", Toast.LENGTH_SHORT).show()
                                        // FIX: Pass 'context' first, then title, message, and target
                                        sendPushNotification(context, title, message, selectedTarget, selectedPriority)

                                        // Reset fields
                                        title = ""
                                        message = ""
                                        isSending = false
                                        // Optional: Add a success message
                                        Toast.makeText(context, "Broadcast sent successfully!", Toast.LENGTH_SHORT).show()
                            }
                                    .addOnFailureListener { e ->
                                        Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                            }
                        },
                        enabled = !isSending,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047F79))
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Send Notification to $selectedTarget")
                    }
                }
            }

            Text("Recent Broadcasts", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            notificationHistory.forEach { log -> NotificationHistoryCard(log)
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
fun PriorityOption(label: String, color: Color, isSelected: Boolean, onSelect: () -> Unit) {
    FilterChip(
        selected = isSelected,
        onClick = onSelect,
        label = { Text(label, fontSize = 12.sp) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = color.copy(alpha = 0.2f),
            selectedLabelColor = color
        ),
        border = FilterChipDefaults.filterChipBorder(
            borderColor = if (isSelected) color else Color.Gray,
            borderWidth = if (isSelected) 2.dp else 1.dp,
            enabled = true,
            selected = isSelected
        )
    )
}

@Composable
fun NotificationHistoryCard(log: NotificationLog) {
    val borderColor = when (log.priority) {
        NotificationPriority.VERY_HIGH -> Color.Red
        NotificationPriority.HIGH -> Color(0xFFFF9800)
        NotificationPriority.MEDIUM -> Color(0xFF4CAF50)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.5.dp, borderColor),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(log.title, fontWeight = FontWeight.Bold, color = borderColor)
                Text(log.timestamp, fontSize = 10.sp, color = Color.Gray)
            }
            Text(log.message, fontSize = 14.sp, modifier = Modifier.padding(vertical = 4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { Text(log.shift, fontSize = 10.sp) })
                AssistChip(onClick = {}, label = { Text(log.target, fontSize = 10.sp) })
            }
        }
    }
}


fun sendPushNotification(
    context: Context,
    title: String,
    message: String,
    target: String,
    priority: NotificationPriority // Added parameter
     ) {
    // IMPORTANT: Topics in FCM must be lowercase and contain no spaces
    val topic = target.lowercase().trim()

    // Map your enum to FCM specific values
    val (fcmAndroidPriority, fcmNotificationPriority) = when (priority) {
        NotificationPriority.VERY_HIGH -> "high" to "PRIORITY_MAX"
        NotificationPriority.HIGH -> "high" to "PRIORITY_HIGH"
        NotificationPriority.MEDIUM -> "normal" to "PRIORITY_DEFAULT"
    }
    Thread {
        try {
            // 1. Read JSON from Assets
            val inputStream = context.assets.open("service-account.json")
            val credentials = com.google.auth.oauth2.GoogleCredentials.fromStream(inputStream)
                .createScoped(listOf("https://www.googleapis.com/auth/firebase.messaging"))

            // 2. Refresh/Get the Access Token
            credentials.refreshIfExpired()
            val accessToken = credentials.accessToken.tokenValue

            // 3. Construct the FCM V1 JSON Payload (Must have the "message" wrapper)
            val json = """
            {
              "message": {
                "topic": "$topic",
                "notification": {
                  "title": "$title",
                  "body": "$message"
                },
                "android": {
                    "priority": "$fcmAndroidPriority",
                  "notification": {
                    "channel_id": "college_alerts",
                    "notification_priority": "$fcmNotificationPriority",
                     "sound": "default",
                    "image": "https://your-college-logo-url.png"
                  }
                }
              }
            }
            """.trimIndent()

            // 4. Send the Request to FCM V1 API
            val client = okhttp3.OkHttpClient()
            // Modern extension function for MediaType
            val mediaType = "application/json; charset=utf-8".toMediaType()

            // Modern syntax for RequestBody.create
            val body = okhttp3.RequestBody.create(mediaType, json)

            val request = okhttp3.Request.Builder()
                .url("https://fcm.googleapis.com/v1/projects/superiorcollege-70c3e552/messages:send")
                .post(body)
                .addHeader("Authorization", "Bearer $accessToken")
                .build()

            // execute().use ensures the response is closed properly
            client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string()

                // --- INTEGRATED LOGGING HERE ---
                val logTag = if (target.contains("Teacher", ignoreCase = true)) "FCM_TEACHER" else "FCM_V1"
                android.util.Log.d(logTag, "Status: ${response.code} | Body: $responseBody")

                // Show toast on Main Thread if successful
                if (response.isSuccessful) {
                    (context as? android.app.Activity)?.runOnUiThread {
                        Toast.makeText(context, "Push Alert Sent!", Toast.LENGTH_SHORT).show()

                    }
                }
            }

        } catch (e: Exception) {
            android.util.Log.e("FCM_V1_ERROR", "Error: ${e.message}")
            e.printStackTrace()
        }
    }.start()
}

