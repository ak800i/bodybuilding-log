package io.github.ak800i.bodybuildinglog.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.ak800i.bblog.core.analytics.Analytics
import io.github.ak800i.bblog.core.training.TrainingLogic
import io.github.ak800i.bodybuildinglog.ui.Fmt
import io.github.ak800i.bodybuildinglog.ui.LocalSettings
import io.github.ak800i.bodybuildinglog.ui.Routes
import io.github.ak800i.bodybuildinglog.ui.components.AppTopBar
import io.github.ak800i.bodybuildinglog.ui.components.ColorDot
import io.github.ak800i.bodybuildinglog.ui.components.LoadingBox
import io.github.ak800i.bodybuildinglog.ui.components.SectionCard
import io.github.ak800i.bodybuildinglog.ui.components.StatTile
import io.github.ak800i.bodybuildinglog.ui.components.TileGrid
import io.github.ak800i.bodybuildinglog.ui.components.toColor
import io.github.ak800i.bodybuildinglog.ui.openTab
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

private data class WeekStats(val workouts: Int, val lastWeekWorkouts: Int, val volume: Double, val sets: Int, val seconds: Long, val streak: Int)

@Composable
fun HomeScreen(nav: NavController) {
    val data = rememberData()
    val settings = LocalSettings.current
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            AppTopBar("Bodybuilding Log", scrollBehavior = scroll, actions = {
                IconButton(onClick = { nav.navigate(Routes.SETTINGS) }) { Icon(Icons.Filled.Settings, "Settings") }
            })
        },
    ) { padding ->
        if (data == null) {
            LoadingBox(Modifier.padding(padding))
            return@Scaffold
        }
        val week by rememberComputed(data, settings.formula, settings.excludeWarmups) {
            val zone = ZoneId.systemDefault()
            val a = Analytics(data, zone, settings.formula, settings.excludeWarmups)
            val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val from = monday.atStartOfDay(zone).toInstant().toEpochMilli()
            val lastFrom = monday.minusWeeks(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val o = a.overview(from, null)
            WeekStats(o.workouts, a.sessionsIn(lastFrom, from - 1).size, o.totalVolume, o.totalSets, o.totalDurationSeconds, a.overview().currentStreakWeeks)
        }
        val active = data.sessions.lastOrNull { !it.finished }
        val finished = remember(data) { data.sessions.filter { it.finished }.sortedByDescending { it.startTime } }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                if (active != null) {
                    val sets = data.sets.count { it.sessionId == active.id }
                    ActiveWorkoutCard(active.title, active.startTime, sets) { nav.navigate(Routes.WORKOUT) }
                } else {
                    StartCard(onStart = { nav.navigate(Routes.START) }, onRoutines = { nav.navigate(Routes.ROUTINES) })
                }
            }
            if (finished.isEmpty()) {
                item {
                    SectionCard(title = "Switching from Bodybuilding Workout Log?") {
                        Text(
                            "Import the backup (bbworkoutlog.db) or CSV export from the original app to bring over your exercises, routines, workouts and measurements.",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = { nav.navigate(Routes.DATA) }) {
                            Icon(Icons.Filled.FileUpload, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Import data")
                        }
                    }
                }
            }
            week?.let { w ->
                if (finished.isNotEmpty()) item {
                    SectionCard(
                        title = "This week",
                        subtitle = if (w.streak > 0) "${w.streak} week streak" else "Train this week to start a streak",
                        action = { if (w.streak > 0) Icon(Icons.Filled.LocalFireDepartment, null, tint = MaterialTheme.colorScheme.primary) },
                    ) {
                        TileGrid(listOf(
                            { m -> StatTile("Workouts", "${w.workouts}", m, sub = "last week ${w.lastWeekWorkouts}", icon = Icons.Filled.FitnessCenter) },
                            { m -> StatTile("Volume", Fmt.volume(w.volume, settings.weightUnit), m, icon = Icons.Filled.BarChart) },
                            { m -> StatTile("Sets", Fmt.int(w.sets), m, icon = Icons.AutoMirrored.Filled.ListAlt) },
                            { m -> StatTile("Time", Fmt.duration(w.seconds), m, icon = Icons.Filled.Timer) },
                        ))
                    }
                }
            }
            if (settings.lastWorkoutsCount > 0 && finished.isNotEmpty()) {
                item {
                    SectionCard(
                        title = "Last workouts",
                        action = { TextButton(onClick = { nav.openTab(Routes.HISTORY) }) { Text("History") } },
                        contentPadding = PaddingValues(start = 0.dp, end = 0.dp, top = 16.dp, bottom = 8.dp),
                    ) {
                        val today = LocalDate.now()
                        val bodyParts = data.bodyParts.associateBy { it.id }
                        val exercises = data.exercises.associateBy { it.id }
                        finished.take(settings.lastWorkoutsCount).forEach { s ->
                            val sets = data.sets.filter { it.sessionId == s.id }
                            val colors = sets.map { it.exerciseId }.distinct().mapNotNull { exercises[it]?.bodyPartId }.distinct().mapNotNull { bodyParts[it]?.color }
                            Row(
                                Modifier.fillMaxWidth().clickable { nav.navigate(Routes.session(s.id)) }.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${TrainingLogic.relativeDay(Fmt.date(s.startTime), today).replaceFirstChar { it.uppercase() }}: ${s.title}",
                                        style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${Fmt.dateMed(s.startTime)} · ${Fmt.duration(s.durationSeconds)} · ${Fmt.volume(sets.sumOf { it.volume }, settings.weightUnit)}",
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { colors.take(5).forEach { ColorDot(it.toColor(), 8) } }
                            }
                        }
                    }
                }
            }
            item {
                Text("Go to", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp))
                Spacer(Modifier.height(8.dp))
                val shortcuts = listOf(
                    Triple("Exercises", Icons.Filled.FitnessCenter, Routes.EXERCISES),
                    Triple("Routines", Icons.Filled.SwapVert, Routes.ROUTINES),
                    Triple("History", Icons.Filled.CalendarMonth, Routes.HISTORY),
                    Triple("Progress", Icons.AutoMirrored.Filled.ShowChart, Routes.PROGRESS),
                    Triple("Statistics", Icons.Filled.BarChart, Routes.STATS),
                    Triple("Measurements", Icons.Filled.MonitorWeight, Routes.BODY),
                    Triple("Import / Export", Icons.Filled.FileUpload, Routes.DATA),
                    Triple("Settings", Icons.Filled.Settings, Routes.SETTINGS),
                )
                val tabs = setOf(Routes.HISTORY, Routes.PROGRESS, Routes.STATS, Routes.BODY)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    shortcuts.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { (label, icon, route) ->
                                Shortcut(label, icon, Modifier.weight(1f)) { if (route in tabs) nav.openTab(route) else nav.navigate(route) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StartCard(onStart: () -> Unit, onRoutines: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(20.dp)) {
            Text("Ready to train?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                "Pick a routine or choose exercises as you go.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onStart, modifier = Modifier.weight(1f).height(52.dp)) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Start workout", style = MaterialTheme.typography.titleSmall)
                }
                OutlinedButton(onClick = onRoutines, modifier = Modifier.height(52.dp)) { Text("Routines") }
            }
        }
    }
}

@Composable
private fun ActiveWorkoutCard(title: String, start: Long, sets: Int, onContinue: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(start) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(20.dp)) {
            Text("Workout in progress", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                "Started ${Fmt.time(start)} · ${Fmt.clock((now - start) / 1000)} · ${Fmt.count(sets, "set")}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Continue workout", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
            }
        }
    }
}

@Composable
private fun Shortcut(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
