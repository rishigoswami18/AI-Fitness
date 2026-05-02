package com.aifitness.yoga

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aifitness.yoga.data.AppDatabase
import com.aifitness.yoga.data.Session
import com.aifitness.yoga.ui.theme.AIFitnessTheme
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = AppDatabase.getDatabase(application).sessionDao()
        
        setContent {
            AIFitnessTheme {
                val sessions by produceState<List<Session>>(initialValue = emptyList()) {
                    value = dao.getAllSessions()
                }
                
                var targetReps by remember { mutableStateOf(10) }
                var selectedExercise by remember { mutableStateOf("Squats") }
                
                HomeScreen(
                    sessions = sessions,
                    targetReps = targetReps,
                    selectedExercise = selectedExercise,
                    onExerciseSelect = { selectedExercise = it },
                    onTargetChange = { targetReps = it },
                    onStartClick = {
                        val intent = Intent(this, CameraActivity::class.java).apply {
                            putExtra("TARGET_REPS", targetReps)
                            putExtra("EXERCISE_TYPE", selectedExercise)
                        }
                        startActivity(intent)
                    },
                    onHistoryClick = {
                        startActivity(Intent(this, HistoryActivity::class.java))
                    }
                )
            }
        }
    }
}

data class Exercise(val name: String, val icon: String, val category: String, val isAvailable: Boolean = true)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    sessions: List<Session>,
    targetReps: Int,
    selectedExercise: String,
    onExerciseSelect: (String) -> Unit,
    onTargetChange: (Int) -> Unit,
    onStartClick: () -> Unit,
    onHistoryClick: () -> Unit
) {
    val exercises = listOf(
        Exercise("Squats", "🦵", "Strength"),
        Exercise("Yoga", "🧘", "Mindfulness"),
        Exercise("Pushups", "💪", "Strength"),
        Exercise("Plank", "🤸", "Core")
    )

    val totalCalories = sessions.sumOf { it.calories }
    val totalTime = sessions.sumOf { it.durationSeconds } / 60
    val totalVolume = sessions.sumOf { 
        if (it.exerciseType == "Plank" || it.exerciseType == "Yoga") it.repCount / 10 else it.repCount 
    }

    Scaffold(
        bottomBar = {
            BottomAppBar(
                containerColor = Color(0xFF1E1E1E),
                contentColor = Color.White
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onHistoryClick) {
                        Text("HISTORY", color = Color(0xFF03DAC5), fontWeight = FontWeight.Bold)
                    }
                    FloatingActionButton(
                        onClick = onStartClick,
                        containerColor = Color(0xFF03DAC5),
                        shape = CircleShape,
                        modifier = Modifier.offset(y = (-20).dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Start", tint = Color.Black)
                    }
                    TextButton(onClick = { /* Settings */ }) {
                        Text("PROFILE", color = Color.Gray, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF121212), Color.Black)))
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            // User Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Welcome back,", color = Color.Gray, fontSize = 14.sp)
                    Text("Iron Athlete ⚡", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF03DAC5).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("👤", fontSize = 24.sp)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Quick Stats Dashboard
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Calories", "$totalCalories", "kcal", Modifier.weight(1f))
                StatCard("Time", "$totalTime", "mins", Modifier.weight(1f))
                StatCard("Volume", "$totalVolume", "units", Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Workout Categories
            Text("WORKOUT CATEGORIES", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(exercises) { ex ->
                    ExerciseCard(ex, selectedExercise == ex.name) {
                        if (ex.isAvailable) onExerciseSelect(ex.name)
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Target Settings Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color(0xFF333333))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = Color(0xFF03DAC5).copy(alpha = 0.1f),
                            shape = CircleShape,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("🎯", fontSize = 20.sp)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        val goalType = if (selectedExercise == "Plank" || selectedExercise == "Yoga") "Seconds" else "Reps"
                        Text("Daily Goal: $selectedExercise", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    
                    Spacer(modifier = Modifier.height(20.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            val goalLabel = if (selectedExercise == "Plank" || selectedExercise == "Yoga") "Target Duration" else "Target Reps"
                            Text(goalLabel, color = Color.Gray, fontSize = 14.sp)
                            Text("To reach goal", color = Color.Gray.copy(0.6f), fontSize = 12.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (targetReps > 5) onTargetChange(targetReps - 5) },
                                modifier = Modifier.size(36.dp).background(Color(0xFF2C2C2C), CircleShape)
                            ) {
                                Text("-", color = Color.White, fontSize = 20.sp)
                            }
                            Text(
                                targetReps.toString(),
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            IconButton(
                                onClick = { onTargetChange(targetReps + 5) },
                                modifier = Modifier.size(36.dp).background(Color(0xFF03DAC5), CircleShape)
                            ) {
                                Text("+", color = Color.Black, fontSize = 20.sp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Daily Insights
            Text("DAILY INSIGHTS", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF03DAC5).copy(alpha = 0.05f)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(40.dp).background(Color(0xFF03DAC5), CircleShape), contentAlignment = Alignment.Center) {
                        Text("🔥", fontSize = 20.sp)
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        val streak = if (sessions.isNotEmpty()) "${sessions.size} Sessions Strong!" else "Start your first session!"
                        Text(streak, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Consistency leads to better health", color = Color.Gray, fontSize = 12.sp)
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))

            // Recent Activity
            if (sessions.isNotEmpty()) {
                Text("RECENT ACTIVITY", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))
                sessions.takeLast(3).reversed().forEach { session ->
                    RecentActivityCard(session)
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
            
            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentActivityCard(session: Session) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E).copy(alpha = 0.5f)),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, Color(0xFF333333))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(40.dp).background(Color(0xFF03DAC5).copy(0.1f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        when(session.exerciseType) {
                            "Pushups" -> "💪"
                            "Plank" -> "🤸"
                            "Yoga" -> "🧘"
                            else -> "🦵"
                        }, 
                        fontSize = 18.sp
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(session.exerciseType, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    val unit = if (session.exerciseType == "Plank" || session.exerciseType == "Yoga") "sec" else "reps"
                    Text("${session.repCount} $unit • ${session.durationSeconds}s", color = Color.Gray, fontSize = 12.sp)
                }
            }
            Text(
                SimpleDateFormat("MMM dd", Locale.getDefault()).format(Date(session.date)),
                color = Color.Gray,
                fontSize = 12.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatCard(label: String, value: String, unit: String, modifier: Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFF333333))
    ) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(unit, color = Color(0xFF03DAC5), fontSize = 10.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseCard(ex: Exercise, isSelected: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.width(130.dp).height(160.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Color(0xFF03DAC5) else Color(0xFF1E1E1E)
        ),
        shape = RoundedCornerShape(24.dp),
        border = if (isSelected) null else BorderStroke(1.dp, Color(0xFF333333))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .background(if (isSelected) Color.Black.copy(0.1f) else Color(0xFF2C2C2C), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(ex.icon, fontSize = 28.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    ex.name,
                    color = if (isSelected) Color.Black else Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    ex.category,
                    color = if (isSelected) Color.Black.copy(0.6f) else Color.Gray,
                    fontSize = 10.sp
                )
            }
            if (!ex.isAvailable) {
                Surface(
                    color = Color.Black.copy(0.4f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        "COMING SOON",
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        fontSize = 8.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
