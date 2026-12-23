package io.github.ak800i.bodybuildinglog.ui.screens

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.navigation.NavController
import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bblog.core.model.ExerciseType
import io.github.ak800i.bblog.core.records.Record
import io.github.ak800i.bblog.core.records.RecordScope
import io.github.ak800i.bblog.core.records.SessionSummarizer
import io.github.ak800i.bblog.core.records.SessionSummary
import io.github.ak800i.bodybuildinglog.data.WeightUnit
import io.github.ak800i.bodybuildinglog.ui.Fmt
import io.github.ak800i.bodybuildinglog.ui.LocalSettings
import io.github.ak800i.bodybuildinglog.ui.Routes
import io.github.ak800i.bodybuildinglog.ui.components.ColorDot
import io.github.ak800i.bodybuildinglog.ui.components.InfoNote
import io.github.ak800i.bodybuildinglog.ui.components.LoadingBox
import io.github.ak800i.bodybuildinglog.ui.components.LocalContainer
import io.github.ak800i.bodybuildinglog.ui.components.SectionCard
import io.github.ak800i.bodybuildinglog.ui.components.StatTile
import io.github.ak800i.bodybuildinglog.ui.components.TextInputDialog
import io.github.ak800i.bodybuildinglog.ui.components.TileGrid
import io.github.ak800i.bodybuildinglog.ui.components.rememberUiScope
import io.github.ak800i.bodybuildinglog.ui.components.toColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SummaryScreen(nav: NavController, sessionId: Long) {
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val data = rememberData()
    val context = LocalContext.current
    val scope = rememberUiScope()
    val snackbar = remember { SnackbarHostState() }
    val layer = rememberGraphicsLayer()
    var saveAs by remember { mutableStateOf(false) }
    val summary by rememberComputed(data, sessionId, settings.formula, settings.excludeWarmups) {
        data?.takeIf { d -> d.sessions.any { it.id == sessionId } }?.let { SessionSummarizer.summarize(it, sessionId, settings.formula, settings.excludeWarmups) }
    }
    fun done() {
        if (!nav.popBackStack()) nav.navigate(Routes.HOME)
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Workout complete") },
                navigationIcon = { IconButton(onClick = ::done) { Icon(Icons.Filled.Close, "Close") } },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            val bitmap = layer.toImageBitmap().asAndroidBitmap()
                            shareImage(context, bitmap, summary?.session?.title ?: "Workout")
                        }
                    }, enabled = summary != null) { Icon(Icons.Filled.Share, "Share") }
                },
            )
        },
        bottomBar = {
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val s = summary?.session
                if (s != null && s.routineId == null) {
                    OutlinedButton(onClick = { saveAs = true }, modifier = Modifier.weight(1f).height(52.dp)) {
                        Icon(Icons.Filled.BookmarkAdd, null); Spacer(Modifier.width(6.dp)); Text("Save as routine", maxLines = 1)
                    }
                }
                Button(onClick = ::done, modifier = Modifier.weight(1f).height(52.dp)) { Text("Done") }
            }
        },
    ) { padding ->
        val s = summary
        if (s == null || data == null) {
            LoadingBox(Modifier.padding(padding))
            return@Scaffold
        }
        val bg = MaterialTheme.colorScheme.surface
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            if (settings.isOverlong(s.durationSeconds)) {
                InfoNote(
                    "Longer than ${Fmt.hours(settings.longWorkoutMinutes)}, so this duration is left out of your statistics. Forgot to finish? Fix the duration.",
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    action = { TextButton(onClick = { nav.navigate(Routes.sessionEdit(sessionId)) }) { Text("Fix") } },
                )
            }
            Column(
                Modifier
                    .drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    }
                    .background(bg)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SummaryContent(s, data, settings.weightUnit)
                Text(
                    "Bodybuilding Log", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }
    if (saveAs) {
        TextInputDialog("Save as routine", summary?.session?.title?.takeIf { it != "Workout" } ?: "", "Routine name", onConfirm = { name ->
            scope.launch {
                container.repo.saveSessionAsRoutine(sessionId, name)
                snackbar.showSnackbar("Routine \"$name\" created")
            }
        }, onDismiss = { saveAs = false })
    }
}

@Composable
fun SummaryContent(s: SessionSummary, data: DataBundle, unit: WeightUnit) {
    Column {
        Text(s.session.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("${Fmt.dateLong(s.session.startTime)} · ${Fmt.time(s.session.startTime)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    TileGrid(listOf(
        { m -> StatTile("Training time", Fmt.duration(s.durationSeconds), m, sub = Fmt.clock(s.durationSeconds)) },
        { m -> StatTile("Weight moved", Fmt.volume(s.volume, unit), m) },
        { m ->
            val overlong = LocalSettings.current.isOverlong(s.durationSeconds)
            StatTile("Weight / minute", if (overlong) "—" else Fmt.weight(Math.round(s.volumePerMinute * 10) / 10.0, unit), m)
        },
        { m -> StatTile("Sets · reps", "${s.sets} · ${s.reps}", m, sub = Fmt.count(s.exercises, "exercise")) },
    ))
    val all = s.records.filter { it.scope == RecordScope.ALL_TIME }
    val year = s.records.filter { it.scope == RecordScope.PAST_YEAR }
    if (s.records.isEmpty()) {
        SectionCard {
            Text("No new records this time — consistency is what counts.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (all.isNotEmpty()) RecordsCard("All-time records", all, unit)
    if (year.isNotEmpty()) RecordsCard("Past-year records", year, unit)
    val sets = data.sets.filter { it.sessionId == s.session.id }
    val exercises = data.exercises.associateBy { it.id }
    val bodyParts = data.bodyParts.associateBy { it.id }
    val order = data.sessionExercises.filter { it.sessionId == s.session.id }.sortedBy { it.position }.map { it.exerciseId }
    val grouped = sets.groupBy { it.exerciseId }.entries.sortedBy { e -> order.indexOf(e.key).let { if (it < 0) Int.MAX_VALUE else it } }
    SectionCard(title = "Exercises") {
        grouped.forEachIndexed { i, (exId, list) ->
            val ex = exercises[exId]
            val type = ex?.type ?: ExerciseType.WEIGHT_REPS
            if (i > 0) Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ColorDot(bodyParts[ex?.bodyPartId]?.color?.toColor() ?: MaterialTheme.colorScheme.outline, 10)
                Spacer(Modifier.width(8.dp))
                Text(ex?.name ?: "Exercise", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (type == ExerciseType.WEIGHT_REPS) Text(Fmt.volume(list.sumOf { it.volume }, unit), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                list.sortedBy { it.setNumber }.joinToString("   ") { Fmt.set(it, type) },
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 18.dp),
            )
        }
    }
    SkippedCard(
        data.sessionExercises.filter { it.sessionId == s.session.id && it.skipped && it.exerciseId !in sets.map { set -> set.exerciseId } }.sortedBy { it.position },
        exercises, bodyParts,
    )
}

@Composable
private fun RecordsCard(title: String, records: List<Record>, unit: WeightUnit) {
    SectionCard(title = title, action = { Icon(Icons.Filled.EmojiEvents, null, tint = MaterialTheme.colorScheme.primary) }) {
        records.groupBy { it.exercise.id }.values.forEachIndexed { i, list ->
            if (i > 0) Spacer(Modifier.height(10.dp))
            Text(list.first().exercise.name, style = MaterialTheme.typography.titleSmall)
            list.forEach { r ->
                val (value, delta) = recordText(r, unit)
                Row(Modifier.padding(start = 8.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(6.dp)) {}
                    Spacer(Modifier.width(8.dp))
                    Text(recordKindLabel(r.kind), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(8.dp))
                    Text(delta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

suspend fun shareImage(context: Context, bitmap: Bitmap, title: String) {
    val uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "workout.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, title)
        clipData = ClipData.newRawUri(title, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share workout"))
}
