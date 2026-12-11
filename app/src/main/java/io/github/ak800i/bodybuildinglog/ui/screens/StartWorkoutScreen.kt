package io.github.ak800i.bodybuildinglog.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.ak800i.bblog.core.analytics.Analytics
import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bblog.core.training.TrainingLogic
import io.github.ak800i.bodybuildinglog.ui.Fmt
import io.github.ak800i.bodybuildinglog.ui.LocalSettings
import io.github.ak800i.bodybuildinglog.ui.Routes
import io.github.ak800i.bodybuildinglog.ui.components.AppTopBar
import io.github.ak800i.bodybuildinglog.ui.components.ColorDot
import io.github.ak800i.bodybuildinglog.ui.components.ConfirmDialog
import io.github.ak800i.bodybuildinglog.ui.components.EmptyState
import io.github.ak800i.bodybuildinglog.ui.components.LoadingBox
import io.github.ak800i.bodybuildinglog.ui.components.LocalContainer
import io.github.ak800i.bodybuildinglog.ui.components.SectionHeader
import io.github.ak800i.bodybuildinglog.ui.components.rememberUiScope
import io.github.ak800i.bodybuildinglog.ui.components.toColor
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/**
 * Returns a function that starts a workout from a routine (null = empty workout) and opens it in place of the
 * calling screen. When a workout with logged sets is in progress it first asks to finish it.
 */
@Composable
fun rememberWorkoutStarter(nav: NavController, data: DataBundle?): (Long?) -> Unit {
    val container = LocalContainer.current
    val scope = rememberUiScope()
    var pending by remember { mutableStateOf<Long?>(null) }
    var asking by remember { mutableStateOf(false) }
    val active = data?.sessions?.lastOrNull { !it.finished }
    val activeHasSets = data != null && active != null && data.sets.any { it.sessionId == active.id }

    fun launch(routineId: Long?) {
        // Leave the start flow behind: back from the workout returns to where "Start workout" was first opened.
        val fromStart = runCatching { nav.getBackStackEntry(Routes.START) }.isSuccess
        val here = nav.currentBackStackEntry?.destination?.id
        scope.launch {
            container.restTimer.cancel()
            container.repo.startSession(routineId)
            container.settings.update { it.copy(activeExerciseId = 0) }
            nav.navigate(Routes.WORKOUT) {
                if (fromStart) popUpTo(Routes.START) { inclusive = true } else if (here != null) popUpTo(here) { inclusive = true }
            }
        }
    }

    if (asking) {
        ConfirmDialog(
            title = "Finish current workout?",
            text = "\"${active?.title}\" is still in progress. It will be finished and saved before the new workout starts.",
            confirm = "Finish & start",
            onConfirm = {
                val target = pending
                scope.launch {
                    container.restTimer.cancel()
                    active?.let { container.repo.finishSession(it.id) }
                    launch(target)
                }
            },
            onDismiss = { pending = null; asking = false },
        )
    }
    return { routineId ->
        if (activeHasSets) {
            pending = routineId
            asking = true
        } else launch(routineId)
    }
}

@Composable
fun StartWorkoutScreen(nav: NavController) {
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val data = rememberData()
    val scope = rememberUiScope()
    val start = rememberWorkoutStarter(nav, data)
    val routineStats by rememberComputed(data, settings.excludeWarmups) {
        data?.let { Analytics(it, ZoneId.systemDefault(), settings.formula, settings.excludeWarmups).allRoutineStats().associateBy { r -> r.routineId } }
    }

    Scaffold(
        topBar = {
            AppTopBar("Start workout", onBack = { nav.popBackStack() }, actions = {
                IconButton(onClick = { nav.navigate(Routes.ROUTINES) }) { Icon(Icons.Filled.Edit, "Edit routines") }
            })
        },
    ) { padding ->
        if (data == null) {
            LoadingBox(Modifier.padding(padding))
            return@Scaffold
        }
        val active = data.sessions.lastOrNull { !it.finished }
        val activeHasSets = active != null && data.sets.any { it.sessionId == active.id }
        val routines = data.routines.sortedBy { it.sortOrder }
        val today = LocalDate.now()
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (active != null && activeHasSets) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Workout in progress", style = MaterialTheme.typography.labelLarge)
                                Text(active.title, style = MaterialTheme.typography.titleMedium)
                            }
                            Button(onClick = { nav.navigate(Routes.WORKOUT) { popUpTo(Routes.START) { inclusive = true } } }) { Text("Continue") }
                        }
                    }
                }
            }
            item {
                Card(
                    onClick = { start(null) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Filled.Add, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(10.dp))
                        }
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text("Empty workout", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text("Select exercises as you go", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                        }
                    }
                }
            }
            item { SectionHeader("Routines", Modifier.padding(start = 0.dp)) }
            if (routines.isEmpty()) {
                item {
                    EmptyState(Icons.AutoMirrored.Filled.PlaylistAdd, "No routines yet", "Routines are saved workout plans with exercises, rest times and supersets.") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { nav.navigate(Routes.routine(0)) }) { Text("Create routine") }
                            OutlinedButton(onClick = { scope.launch { container.repo.addPopularExercises(withRoutines = true) } }) { Text("Add samples") }
                        }
                    }
                }
            }
            items(routines, key = { it.id }) { r ->
                val items = data.routineExercises.filter { it.routineId == r.id }.sortedBy { it.position }
                val exercises = data.exercises.associateBy { it.id }
                val bodyParts = data.bodyParts.associateBy { it.id }
                val last = data.sessions.filter { it.finished && it.routineId == r.id }.maxOfOrNull { it.startTime }
                val duration = routineStats?.get(r.id)?.duration
                Card(onClick = { start(r.id) }, shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${items.size} exercise${if (items.size == 1) "" else "s"}" +
                                    (last?.let { " · last done ${TrainingLogic.relativeDay(Fmt.date(it), today)}" } ?: " · not done yet"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (duration != null) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                                    Icon(Icons.Filled.Timer, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (duration.count == 1) "took ${Fmt.duration(duration.avgSeconds)}"
                                        else "avg ${Fmt.duration(duration.avgSeconds)} · ${Fmt.duration(duration.minSeconds)}–${Fmt.duration(duration.maxSeconds)}",
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            if (items.isNotEmpty()) {
                                Spacer(Modifier.size(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    items.mapNotNull { exercises[it.exerciseId] }.distinctBy { it.bodyPartId }.take(6).forEach {
                                        ColorDot(bodyParts[it.bodyPartId]?.color?.toColor() ?: MaterialTheme.colorScheme.outline, 8)
                                        Spacer(Modifier.width(3.dp))
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        items.mapNotNull { exercises[it.exerciseId]?.name }.joinToString(", "),
                                        style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = { nav.navigate(Routes.routineStats(r.id)) }) {
                            Icon(Icons.Filled.Insights, "Routine stats", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Filled.PlayArrow, "Start", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (routines.isNotEmpty()) {
                item { TextButton(onClick = { nav.navigate(Routes.routine(0)) }) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("New routine") } }
            }
        }
    }
}
