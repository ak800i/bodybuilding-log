package io.github.ak800i.bodybuildinglog.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ak800i.bblog.core.OneRmFormula
import io.github.ak800i.bblog.core.model.BodyPart
import io.github.ak800i.bblog.core.model.Exercise
import io.github.ak800i.bblog.core.model.SessionExercise
import io.github.ak800i.bodybuildinglog.data.AppSettings
import io.github.ak800i.bodybuildinglog.data.WeightUnit
import io.github.ak800i.bodybuildinglog.timer.RestState
import io.github.ak800i.bodybuildinglog.ui.Fmt
import io.github.ak800i.bodybuildinglog.ui.components.ColorDot
import io.github.ak800i.bodybuildinglog.ui.components.SectionCard
import io.github.ak800i.bodybuildinglog.ui.components.NumberStepper
import io.github.ak800i.bodybuildinglog.ui.components.toColor
import kotlinx.coroutines.delay
import kotlin.math.floor
import kotlin.math.round

/** Ticking "h:mm:ss" since [start]. */
@Composable
fun ElapsedText(start: Long, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.labelMedium) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(start) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    Text(Fmt.clock(((now - start) / 1000).coerceAtLeast(0)), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Countdown shown above the save buttons while resting. */
@Composable
fun RestPanel(state: RestState, onAdjust: (Int) -> Unit, onSkip: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state) {
        while (true) {
            now = System.currentTimeMillis()
            delay(200)
        }
    }
    val remainingMs = (state.endsAt - now).coerceAtLeast(0)
    val remaining = (remainingMs + 999) / 1000
    val over = state.done || remainingMs == 0L
    val progress = if (state.totalSeconds > 0) remainingMs / (state.totalSeconds * 1000f) else 0f
    Surface(
        color = if (over) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(64.dp)) {
                CircularProgressIndicator(
                    progress = { progress }, modifier = Modifier.size(64.dp), strokeWidth = 5.dp,
                    trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                )
                Text(
                    if (over) "+" + Fmt.clock((now - state.endsAt).coerceAtLeast(0) / 1000) else Fmt.clock(remaining),
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (over) "Rest over — go!" else "Resting", style = MaterialTheme.typography.titleSmall)
                Text("Next: ${state.nextLabel}", style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (!over) {
                TextButton(onClick = { onAdjust(-15) }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("−15") }
                TextButton(onClick = { onAdjust(15) }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("+15") }
            }
            FilledTonalButton(onClick = onSkip, contentPadding = PaddingValues(horizontal = 12.dp)) { Text(if (over) "Continue" else "Skip") }
        }
    }
}

/** Rest selection after a set: the original's six presets, a custom value and "no rest". */
@Composable
fun RestPickerSheet(settings: AppSettings, suggested: Int, nextLabel: String, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    var custom by remember { mutableStateOf(Fmt.clock(settings.customRest.toLong())) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            Text("Rest before next set", style = MaterialTheme.typography.titleLarge)
            Text("Next: $nextLabel", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { onPick(suggested) }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("Suggested · ${Fmt.rest(suggested)}", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(12.dp))
            val presets = settings.restPresets.zip(AppSettings.PRESET_NAMES)
            presets.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    row.forEach { (sec, name) ->
                        OutlinedCard(
                            onClick = { onPick(sec) }, modifier = Modifier.weight(1f),
                            border = BorderStroke(if (sec == suggested) 2.dp else 1.dp, if (sec == suggested) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(Fmt.rest(sec), style = MaterialTheme.typography.titleMedium)
                                Text(name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                NumberStepper("Custom (m:ss)", custom, { custom = it }, { step ->
                    custom = Fmt.clock(((parseDuration(custom) ?: 0) + step * 15).coerceAtLeast(0).toLong())
                }, modifier = Modifier.weight(1f), decimal = false, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.width(8.dp))
                val customSeconds = parseDuration(custom)
                FilledTonalButton(onClick = { customSeconds?.let(onPick) }, enabled = customSeconds != null, modifier = Modifier.padding(bottom = 4.dp)) { Text("Start") }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { onPick(0) }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("No rest") }
        }
    }
}

/** Session overview: jump to, reorder, remove, add exercises and build supersets. */
@Composable
fun OverviewSheet(
    items: List<SessionExercise>,
    exercises: Map<Long, Exercise>,
    bodyParts: Map<Long, BodyPart>,
    setCounts: Map<Long, Int>,
    currentId: Long,
    onDismiss: () -> Unit,
    onSelect: (Long) -> Unit,
    onMove: (Long, Int) -> Unit,
    onRemove: (Long) -> Unit,
    onAdd: () -> Unit,
    onGroup: (Set<Long>) -> Unit,
    onUngroup: (Set<Long>) -> Unit,
) {
    var selecting by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<Long>() }
    val letters = supersetLetters(items)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Workout overview", style = MaterialTheme.typography.titleLarge)
                    Text("${Fmt.count(items.size, "exercise")} · ${Fmt.count(setCounts.values.sum(), "set")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { selecting = !selecting; selected.clear() }) { Text(if (selecting) "Done" else "Supersets") }
            }
            if (selecting) {
                Text(
                    "Select exercises to group them as a superset, or select grouped ones to ungroup.",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
            LazyColumn(Modifier.heightIn(max = 460.dp)) {
                itemsIndexed(items, key = { _, it -> it.id }) { i, se ->
                    val ex = exercises[se.exerciseId]
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable {
                                if (selecting) {
                                    if (se.exerciseId in selected) selected.remove(se.exerciseId) else selected.add(se.exerciseId)
                                } else onSelect(se.exerciseId)
                            }
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selecting) Checkbox(se.exerciseId in selected, { if (it) selected.add(se.exerciseId) else selected.remove(se.exerciseId) })
                        else Text("${i + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(28.dp), textAlign = TextAlign.Center)
                        Spacer(Modifier.width(8.dp))
                        ColorDot(bodyParts[ex?.bodyPartId]?.color?.toColor() ?: MaterialTheme.colorScheme.outline, 10)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                ex?.name ?: "Unknown exercise", maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (se.exerciseId == currentId) FontWeight.Bold else FontWeight.Normal,
                                color = if (se.exerciseId == currentId) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                            val n = setCounts[se.exerciseId] ?: 0
                            Text(
                                listOfNotNull(
                                    letters[se.supersetGroup]?.let { "Superset $it" },
                                    when {
                                        n > 0 -> "$n set${if (n == 1) "" else "s"}"
                                        se.skipReason != null -> skipLabel(se.skipReason)
                                        else -> "no sets yet"
                                    },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (n == 0 && se.skipped) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!selecting) {
                            IconButton(onClick = { onMove(se.exerciseId, -1) }, enabled = i > 0) { Icon(Icons.Filled.KeyboardArrowUp, "Move up") }
                            IconButton(onClick = { onMove(se.exerciseId, 1) }, enabled = i < items.lastIndex) { Icon(Icons.Filled.KeyboardArrowDown, "Move down") }
                            IconButton(onClick = { onRemove(se.exerciseId) }) { Icon(Icons.Filled.DeleteOutline, "Remove") }
                        }
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (selecting) {
                    Button(onClick = { onGroup(selected.toSet()); selected.clear(); selecting = false }, enabled = selected.size >= 2) {
                        Icon(Icons.Filled.Link, null); Spacer(Modifier.width(6.dp)); Text("Superset")
                    }
                    OutlinedButton(onClick = { onUngroup(selected.toSet()); selected.clear(); selecting = false }, enabled = selected.isNotEmpty()) {
                        Icon(Icons.Filled.LinkOff, null); Spacer(Modifier.width(6.dp)); Text("Ungroup")
                    }
                } else {
                    Button(onClick = onAdd) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("Add exercises") }
                }
            }
        }
    }
}

/** "Skipped" or "Skipped · reason". */
fun skipLabel(reason: String?): String = if (reason.isNullOrBlank()) "Skipped" else "Skipped · ${reason.trim()}"

/** Exercises of a workout that were skipped and have no sets, with their reasons, for history and summary cards. */
@Composable
fun SkippedCard(skipped: List<SessionExercise>, exercises: Map<Long, Exercise>, bodyParts: Map<Long, BodyPart>) {
    if (skipped.isEmpty()) return
    SectionCard(title = "Skipped") {
        skipped.forEachIndexed { i, se ->
            val ex = exercises[se.exerciseId]
            if (i > 0) Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ColorDot(bodyParts[ex?.bodyPartId]?.color?.toColor() ?: MaterialTheme.colorScheme.outline, 10)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(ex?.name ?: "Exercise", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    se.skipReason?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Letters A, B, … for superset groups that have at least two exercises. */
fun supersetLetters(items: List<SessionExercise>): Map<Long, String> =
    items.filter { it.supersetGroup != 0L }.groupBy { it.supersetGroup }.filterValues { it.size > 1 }
        .keys.sortedBy { g -> items.indexOfFirst { it.supersetGroup == g } }
        .mapIndexed { i, g -> g to ('A' + i).toString() }.toMap()

private val PERCENTS = listOf(100, 95, 90, 85, 80, 75, 70, 65, 60, 55, 50)

/** Percent-of-1RM table and plate calculator. */
@Composable
fun CalculatorDialog(
    initialWeight: Double,
    initialReps: Int,
    formula: OneRmFormula,
    unit: WeightUnit,
    weightStep: Double,
    barWeight: Double,
    onUse: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    var weight by remember { mutableStateOf(Fmt.plain(initialWeight)) }
    var reps by remember { mutableStateOf(initialReps.coerceAtLeast(1).toString()) }
    var bar by remember { mutableStateOf(Fmt.plain(barWeight)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Calculator") },
        text = {
            Column {
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(tab == 0, { tab = 0 }, text = { Text("% of 1RM") })
                    Tab(tab == 1, { tab = 1 }, text = { Text("Plates") })
                }
                Spacer(Modifier.height(12.dp))
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    NumberStepper(
                        if (tab == 0) "Weight lifted" else "Target weight", weight, { weight = it },
                        { s -> weight = Fmt.plain(((parseNumber(weight) ?: 0.0) + s * weightStep).coerceAtLeast(0.0)) },
                        suffix = unit.label, style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.height(8.dp))
                    val w = parseNumber(weight) ?: 0.0
                    if (tab == 0) {
                        NumberStepper("Reps", reps, { reps = it.filter(Char::isDigit) }, { s ->
                            reps = ((reps.toIntOrNull() ?: 1) + s).coerceAtLeast(1).toString()
                        }, decimal = false, style = MaterialTheme.typography.titleLarge)
                        val oneRm = formula.estimate(w, reps.toIntOrNull() ?: 0)
                        Spacer(Modifier.height(12.dp))
                        Text("Estimated 1RM (${formula.label})", style = MaterialTheme.typography.labelMedium)
                        Text(Fmt.weight(round(oneRm * 10) / 10, unit), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        PERCENTS.forEach { p ->
                            val target = roundTo(oneRm * p / 100, weightStep)
                            Row(
                                Modifier.fillMaxWidth().clickable(enabled = oneRm > 0) { onUse(target); onDismiss() }.padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("$p%", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.width(56.dp))
                                Text(Fmt.weight(target, unit), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                Text("≈ ${repsAt(p)} reps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text("Tap a row to use that weight.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        NumberStepper("Bar", bar, { bar = it }, { s -> bar = Fmt.plain(((parseNumber(bar) ?: 0.0) + s * 2.5).coerceAtLeast(0.0)) },
                            suffix = unit.label, style = MaterialTheme.typography.titleLarge)
                        val b = parseNumber(bar) ?: 0.0
                        val (plates, left) = platesPerSide(w, b, unit)
                        Spacer(Modifier.height(12.dp))
                        Text("Per side", style = MaterialTheme.typography.labelMedium)
                        if (w < b) Text("Target is lighter than the bar.", color = MaterialTheme.colorScheme.error)
                        else if (plates.isEmpty()) Text("Just the bar.", style = MaterialTheme.typography.titleMedium)
                        else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            plates.forEach { (plate, count) ->
                                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
                                    Text("${Fmt.num(plate)} × $count", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.titleSmall)
                                }
                            }
                        }
                        if (left > 0.001 && w >= b) {
                            Spacer(Modifier.height(6.dp))
                            Text("${Fmt.num(left * 2)} ${unit.label} can't be loaded with standard plates.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { parseNumber(weight)?.let(onUse); onDismiss() }) { Text("Use weight") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

private fun repsAt(percent: Int) = when {
    percent >= 100 -> "1"
    percent >= 95 -> "2"
    percent >= 90 -> "4"
    percent >= 85 -> "6"
    percent >= 80 -> "8"
    percent >= 75 -> "10"
    percent >= 70 -> "12"
    percent >= 65 -> "15"
    percent >= 60 -> "20"
    else -> "25+"
}

fun roundTo(v: Double, step: Double): Double = if (step <= 0) v else round(v / step) * step

/** Greedy plate breakdown for one side of the bar; returns plates with counts and the weight left over. */
fun platesPerSide(target: Double, bar: Double, unit: WeightUnit): Pair<List<Pair<Double, Int>>, Double> {
    val plates = if (unit == WeightUnit.KG) listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25) else listOf(45.0, 35.0, 25.0, 10.0, 5.0, 2.5)
    var side = (target - bar) / 2
    if (side <= 0) return emptyList<Pair<Double, Int>>() to 0.0
    val out = mutableListOf<Pair<Double, Int>>()
    for (p in plates) {
        val n = floor((side + 1e-9) / p).toInt()
        if (n > 0) {
            out += p to n
            side -= n * p
        }
    }
    return out to side
}

/** Stopwatch for timed sets; reports elapsed seconds when stopped. */
@Composable
fun Stopwatch(onStop: (Int) -> Unit, modifier: Modifier = Modifier) {
    var startedAt by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(0L) }
    LaunchedEffect(startedAt) {
        while (startedAt > 0) {
            now = System.currentTimeMillis()
            delay(200)
        }
    }
    val running = startedAt > 0
    FilledTonalButton(
        onClick = {
            if (running) {
                onStop(((System.currentTimeMillis() - startedAt) / 1000).toInt())
                startedAt = 0
            } else {
                startedAt = System.currentTimeMillis()
                now = startedAt
            }
        },
        modifier = modifier,
    ) {
        Icon(if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow, null)
        Spacer(Modifier.width(6.dp))
        Text(if (running) "Stop · ${Fmt.clock((now - startedAt) / 1000)}" else "Start stopwatch")
    }
}

@Composable
fun CloseIcon(onClick: () -> Unit) = IconButton(onClick = onClick) { Icon(Icons.Filled.Close, "Close") }
