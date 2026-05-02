package com.aifitness.yoga

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

class HistoryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = AppDatabase.getDatabase(application).sessionDao()

        setContent {
            AIFitnessTheme {
                val sessions by produceState<List<Session>>(initialValue = emptyList()) {
                    value = dao.getAllSessions()
                }

                val totalReps = sessions.sumOf { it.repCount }
                val avgAccuracy = if (sessions.isNotEmpty()) sessions.sumOf { it.accuracyScore } / sessions.size else 0
                val totalTime = sessions.sumOf { it.durationSeconds }

                HistoryScreen(
                    sessions = sessions,
                    totalReps = totalReps,
                    avgAccuracy = avgAccuracy,
                    totalTime = totalTime,
                    onBackClick = { finish() }
                )
            }
        }
    }
}

@Composable
fun WeeklyProgressChart(sessions: List<Session>) {
    val calendar = Calendar.getInstance()
    val days = listOf("S", "M", "T", "W", "T", "F", "S")
    
    // Initialize last 7 days map
    val last7Days = mutableMapOf<Int, Int>()
    for (i in 0..6) {
        val date = Calendar.getInstance()
        date.add(Calendar.DAY_OF_YEAR, -i)
        last7Days[date.get(Calendar.DAY_OF_YEAR)] = 0
    }

    sessions.forEach { session ->
        calendar.timeInMillis = session.date
        val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)
        if (last7Days.containsKey(dayOfYear)) {
            val increment = if (session.exerciseType == "Plank" || session.exerciseType == "Yoga") {
                session.repCount / 10 // Treat 10s of hold as 1 volume unit for consistency
            } else {
                session.repCount
            }
            last7Days[dayOfYear] = last7Days[dayOfYear]!! + increment
        }
    }

    val chartData = last7Days.toSortedMap().values.toList()
    val maxVal = (chartData.maxOrNull() ?: 1).coerceAtLeast(1)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, Color(0xFF333333))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text("Weekly Volume", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                chartData.forEachIndexed { index, value ->
                    val barHeight = (value.toFloat() / maxVal.toFloat()) * 100f
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .width(12.dp)
                                .height(barHeight.dp.coerceAtLeast(4.dp))
                                .background(
                                    if (value == maxVal && value > 0) Color(0xFF03DAC5) 
                                    else Color(0xFF03DAC5).copy(alpha = 0.3f),
                                    RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                                )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val dayLabel = days[(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -(6-index)) }.get(Calendar.DAY_OF_WEEK) - 1)]
                        Text(dayLabel, color = Color.Gray, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    sessions: List<Session>,
    totalReps: Int,
    avgAccuracy: Int,
    totalTime: Int,
    onBackClick: () -> Unit
) {
    val gradient = Brush.verticalGradient(
        colors = listOf(Color(0xFF1A1A1A), Color(0xFF000000))
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Performance Trends", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF1A1A1A))
            )
        },
        containerColor = Color.Transparent
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(gradient)
                .padding(paddingValues)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (sessions.isNotEmpty()) {
                    item {
                        PerformanceSummary(totalReps, avgAccuracy, totalTime)
                        Spacer(modifier = Modifier.height(16.dp))
                        WeeklyProgressChart(sessions)
                        Spacer(modifier = Modifier.height(24.dp))
                        Text(
                            "RECENT SESSIONS",
                            color = Color.Gray,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }

                if (sessions.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillParentMaxSize()
                                .padding(bottom = 100.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No sessions recorded yet.", color = Color.Gray)
                        }
                    }
                } else {
                    items(sessions) { session ->
                        SessionHistoryItem(session)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerformanceSummary(totalReps: Int, avgAccuracy: Int, totalTime: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF03DAC5).copy(alpha = 0.1f)),
        border = BorderStroke(1.dp, Color(0xFF03DAC5).copy(alpha = 0.3f)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SummaryStat("TOTAL REPS", totalReps.toString())
            SummaryStat("AVG ACC", "$avgAccuracy%")
            SummaryStat("TIME", "${totalTime / 60}m")
        }
    }
}

@Composable
fun SummaryStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionHistoryItem(session: Session) {
    val dateFormat = SimpleDateFormat("MMM dd, yyyy - HH:mm", Locale.getDefault())
    val dateString = dateFormat.format(Date(session.date))

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
        border = BorderStroke(1.dp, Color(0xFF333333)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateString,
                    color = Color.Gray,
                    fontSize = 12.sp
                )
                Surface(
                    color = Color(0xFF03DAC5).copy(alpha = 0.1f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${session.accuracyScore}% Acc",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        color = Color(0xFF03DAC5),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(session.exerciseType.uppercase(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    val unit = if (session.exerciseType == "Plank" || session.exerciseType == "Yoga") "Seconds" else "Reps"
                    Text("${session.repCount} $unit", color = Color.LightGray, fontSize = 14.sp)
                }
                
                Column(horizontalAlignment = Alignment.End) {
                    Text("DURATION", color = Color.Gray, fontSize = 10.sp)
                    Text("${session.durationSeconds}s", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
