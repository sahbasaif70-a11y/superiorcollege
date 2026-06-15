package com.a143.superiorcollege

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.a143.superiorcollege.ui.theme.SuperiorCollegeTheme
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
// ... other imports
import androidx.lifecycle.lifecycleScope // Ensure this is imported
import kotlinx.coroutines.launch
import com.google.firebase.auth.FirebaseAuth

class CollegeInfoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SuperiorCollegeTheme {
                CollegeInfoScreen(onProceed = {
                    // Start a coroutine to save the preference
                    lifecycleScope.launch {
                        // 1. Mark the Info Screen as seen
                        OnboardingPreferences.setInfoScreenSeen(this@CollegeInfoActivity)

                        // 2. Determine where to go next based on session
                        val currentUser = FirebaseAuth.getInstance().currentUser
                        val destination = if (currentUser != null) {
                            DashboardActivity::class.java
                        } else {
                            SignInActivity::class.java
                        }

                        val intent = Intent(this@CollegeInfoActivity, destination)
                        // Clear backstack so they can't "back" into info screen
                        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        startActivity(intent)
                        finish()
                    }
                })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollegeInfoScreen(onProceed: () -> Unit) {
    val db = Firebase.firestore
    val events = remember { mutableStateListOf<CollegeEvent>() }

    // Academic Data
    val morningPrograms = listOf("FSc Pre-Medical", "FSc Pre-Engineering", "ICS", "FA", "ICOM", "FA IT", "BSC")
    val eveningPrograms = listOf("BS IT", "BS English", "BBA", "BS Psychology", "BS Zoology", "MLT")

    LaunchedEffect(Unit) {
        db.collection("college_events")
            .orderBy("date")
            .limit(4)
            .get()
            .addOnSuccessListener { snapshot ->
                val list = snapshot.toObjects(CollegeEvent::class.java)
                events.clear()
                events.addAll(list)
                // Add placeholders if we have fewer than 4 events in Firebase
                if (events.size < 4) {
                    val placeholdersNeeded = 4 - events.size
                    repeat(placeholdersNeeded) { i ->
                        events.add(CollegeEvent(
                            title = "Upcoming Campus Event",
                            date = "Check Back Soon",
                            description = "Stay tuned for our upcoming sports gala, educational workshops, and cultural fests.",
                            imageUrl = "" // Placeholder UI will handle empty URL
                        ))
                    }
                }
            }
    }

    Scaffold(

    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(Color(0xFFF8F9FA))
                .verticalScroll(rememberScrollState())
        ) {
            // --- MODERN HEADER WITH ACADEMIC INFO ---
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .clip(RoundedCornerShape(bottomStart = 40.dp, bottomEnd = 40.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF047F79),
                                Color(0xFF002D26)
                            )
                        )
                    )
            ) {

                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(modifier = Modifier.size(60.dp), shape = CircleShape, color = Color.White.copy(alpha = 0.2f)) {
                        Icon(Icons.Default.School, null, tint = Color.White, modifier = Modifier.padding(14.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("SUPERIOR COLLEGE", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Text("A Leading Hub for Academic Excellence", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, textAlign = TextAlign.Center)



                    // --- THE SMALL HEADER BUTTON ---
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = onProceed,
                        modifier = Modifier.height(42.dp),
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF047F79)),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                    ) {
                        Text("Get Started", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.padding(start = 8.dp).size(16.dp))
                    }

                    Spacer(Modifier.height(24.dp))
                    // Programs Summary in Header
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        HeaderStat(count = "20+", label = "Expert Faculty")
                        HeaderStat(count = "15+", label = "Degree Programs")
                        HeaderStat(count = "5k+", label = "Successful Alumni")
                    }
                }
            }



            // --- PROGRAMS SECTION (DROPDOWNS) ---
            SectionHeader("Academic Admissions", Icons.Default.MenuBook)

            ProgramDropdownCard(
                title = "Intermediate & BSC",
                shift = "Morning Shift",
                programs = morningPrograms,
                icon = Icons.Default.WbSunny,
                color = Color(0xFFFFA000)
            )

            ProgramDropdownCard(
                title = "University & BS Degrees",
                shift = "Evening Shift",
                programs = eveningPrograms,
                icon = Icons.Default.NightsStay,
                color = Color(0xFF303F9F)
            )
            // --- NEW EVENTS DROPDOWN SECTION (MOVED DOWN) ---
            SectionHeader("College Highlights", Icons.Default.AutoAwesome)

// Logic for the Events Dropdown
            var eventsExpanded by remember { mutableStateOf(false) }

            Card(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .clickable { eventsExpanded = !eventsExpanded },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, if (eventsExpanded) Color(0xFF047F79).copy(alpha = 0.6f) else Color.LightGray.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(modifier = Modifier.size(42.dp), shape = RoundedCornerShape(12.dp), color = Color(0xFF047F79).copy(alpha = 0.15f)) {
                            Icon(Icons.Default.Celebration, null, modifier = Modifier.padding(10.dp), tint = Color(0xFF047F79))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Campus Events", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Color.Black)
                            Text("View latest highlights", fontSize = 12.sp, color = Color.Gray)
                        }
                        Icon(
                            if (eventsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = Color.Gray
                        )
                    }

                    AnimatedVisibility(
                        visible = eventsExpanded,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(
                            modifier = Modifier.padding(top = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            events.forEach { event ->
                                ModernEventCard(event)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

@Composable
fun HeaderStat(count: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(count, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
    }
}

@Composable
fun SectionHeader(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(
        modifier = Modifier.padding(16.dp, 24.dp, 16.dp, 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color(0xFF047F79), modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
    }
}

@Composable
fun ModernEventCard(event: CollegeEvent) {
    Card(
        modifier = Modifier.fillMaxWidth(), // Changed from fixed width to fillMaxWidth
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.2f))
    ) {
        Column {
            if (event.imageUrl.isNotEmpty()) {
                AsyncImage(
                    model = event.imageUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .height(180.dp)
                        .fillMaxWidth(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(modifier = Modifier
                    .height(150.dp)
                    .fillMaxWidth()
                    .background(Color(0xFFE0F2F1)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Celebration, null, tint = Color(0xFF047F79), modifier = Modifier.size(40.dp))
                }
            }
            Column(modifier = Modifier.padding(16.dp)) {
                // FIXED TITLE COLOR FOR VISIBILITY
                Text(event.title, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = Color(0xFF004D40), maxLines = 1,overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(event.description, fontSize = 14.sp, color = Color.Gray, maxLines = 3, overflow = TextOverflow.Ellipsis,  lineHeight = 18.sp,)
                Spacer(Modifier.height(16.dp))
                Surface(color = Color(0xFFF1F8F7), shape = RoundedCornerShape(8.dp)) {
                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.EventNote, null, modifier = Modifier.size(12.dp), tint = Color(0xFF047F79))
                        Text(event.date, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF047F79), modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun ProgramDropdownCard(title: String, shift: String, programs: List<String>, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, if (expanded) color.copy(alpha = 0.6f) else Color.LightGray.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(modifier = Modifier.size(42.dp), shape = RoundedCornerShape(12.dp), color = color.copy(alpha = 0.15f)) {
                    Icon(icon, null, modifier = Modifier.padding(10.dp), tint = color)
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Color.Black)
                    Text(shift, fontSize = 12.sp, color = Color.Gray)
                }
                Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null, tint = Color.Gray)
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    Divider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.4f))
                    Spacer(Modifier.height(12.dp))
                    programs.forEach { prog ->
                        Row(modifier = Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.FiberManualRecord, null, tint = color, modifier = Modifier.size(8.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(prog, fontSize = 14.sp, color = Color.DarkGray, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

data class CollegeEvent(
    val title: String = "",
    val date: String = "",
    val imageUrl: String = "",
    val description: String = ""
)