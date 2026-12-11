package io.github.ak800i.bodybuildinglog.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.ak800i.bblog.core.analytics.Analytics
import io.github.ak800i.bblog.core.analytics.ExerciseSessionStat
import io.github.ak800i.bblog.core.analytics.PrEvent
import io.github.ak800i.bblog.core.analytics.RepMax
import io.github.ak800i.bblog.core.model.Exercise
import io.github.ak800i.bblog.core.model.ExerciseType
import io.github.ak800i.bblog.core.training.TrainingLogic
import io.github.ak800i.bodybuildinglog.data.WeightUnit
import io.github.ak800i.bodybuildinglog.ui.Fmt
import io.github.ak800i.bodybuildinglog.ui.LocalSettings
import io.github.ak800i.bodybuildinglog.ui.Routes
import io.github.ak800i.bodybuildinglog.ui.components.AppTopBar
import io.github.ak800i.bodybuildinglog.ui.components.ChartPoint
import io.github.ak800i.bodybuildinglog.ui.components.ChoiceChips
import io.github.ak800i.bodybuildinglog.ui.components.ColorDot
import io.github.ak800i.bodybuildinglog.ui.components.EmptyChart
import io.github.ak800i.bodybuildinglog.ui.components.EmptyState
import io.github.ak800i.bodybuildinglog.ui.components.LineChart
import io.github.ak800i.bodybuildinglog.ui.components.LoadingBox
import io.github.ak800i.bodybuildinglog.ui.components.SectionCard
import io.github.ak800i.bodybuildinglog.ui.components.SectionHeader
import io.github.ak800i.bodybuildinglog.ui.components.Sparkline
import io.github.ak800i.bodybuildinglog.ui.components.StatTile
import io.github.ak800i.bodybuildinglog.ui.components.TileGrid
import io.github.ak800i.bodybuildinglog.ui.components.toColor
import java.time.LocalDate

private data class ExerciseRow(val exercise: Exercise, val color: Long?, val sessions: Int, val last: Long, val spark: List<Double>, val best: String)

private enum class Sort(val label: String) { RECENT("Recent"), MOST("Most trained"), NAME("Name") }

@Composable
fun ProgressListScreen(nav: NavController) {
    val data = rememberData()
    val settings = LocalSettings.current
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(Sort.RECENT) }
    Scaffold(topBar = { AppTopBar("Progress") }) { padding ->
        if (data == null) {
            LoadingBox(Modifier.padding(padding))
            return@Scaffold
        }
        val rows by rememberComputed(data, settings.formula, settings.excludeWarmups, settings.weightUnit) {
            val a = Analytics(data, java.time.ZoneId.systemDefault(), settings.formula, settings.excludeWarmups)
            val bodyParts = data.bodyParts.associateBy { it.id }
            a.topExercises(limit = Int.MAX_VALUE).map { u ->
                val stats = a.exerciseSessions(u.exercise.id)
                val bodyweightOnly = u.exercise.type == ExerciseType.WEIGHT_REPS && stats.all { it.maxWeight == 0.0 }
                val (spark, best) = when (if (bodyweightOnly) ExerciseType.REPS_ONLY else u.exercise.type) {
                    ExerciseType.WEIGHT_REPS -> stats.map { it.bestOneRm } to Fmt.weight(Math.round((stats.maxOfOrNull { it.bestOneRm } ?: 0.0) * 10) / 10.0, settings.weightUnit)
                    ExerciseType.REPS_ONLY -> stats.map { it.maxReps.toDouble() } to "${stats.maxOfOrNull { it.maxReps } ?: 0} reps"
                    ExerciseType.TIME -> stats.map { it.maxDurationSeconds.toDouble() } to Fmt.clock((stats.maxOfOrNull { it.maxDurationSeconds } ?: 0).toLong())
                }
                ExerciseRow(u.exercise, bodyParts[u.exercise.bodyPartId]?.color, u.sessions, u.lastPerformed, spark.takeLast(16), best)
            }
        }
        val list = rows ?: run { LoadingBox(Modifier.padding(padding)); return@Scaffold }
        if (list.isEmpty()) {
            EmptyState(Icons.AutoMirrored.Filled.ShowChart, "No progress yet", "Log some workouts and your exercises will show up here with charts and records.", Modifier.padding(padding))
            return@Scaffold
        }
        val q = query.trim().lowercase()
        val shown = list.filter { q.isEmpty() || q in it.exercise.name.lowercase() }.let { l ->
            when (sort) {
                Sort.RECENT -> l.sortedByDescending { it.last }
                Sort.MOST -> l.sortedByDescending { it.sessions }
                Sort.NAME -> l.sortedBy { it.exercise.name.lowercase() }
            }
        }
        val today = LocalDate.now()
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
        ) {
            item {
                OutlinedTextField(
                    query, { query = it }, placeholder = { Text("Search exercises") }, singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "Clear") } },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), shape = MaterialTheme.shapes.extraLarge,
                )
                ChoiceChips(Sort.entries, sort, { it.label }, { sort = it }, Modifier.padding(vertical = 4.dp))
            }
            items(shown, key = { it.exercise.id }) { r ->
                Row(
                    Modifier.fillMaxWidth().clickable { nav.navigate(Routes.exerciseProgress(r.exercise.id)) }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ColorDot(r.color?.toColor() ?: MaterialTheme.colorScheme.outline, 12)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.exercise.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${r.sessions} session${if (r.sessions == 1) "" else "s"} · ${TrainingLogic.relativeDay(Fmt.date(r.last), today)}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (r.spark.size >= 2) Sparkline(r.spark, Modifier.width(64.dp).height(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(r.best, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.width(76.dp))
                }
            }
        }
    }
}

private enum class Metric(val label: String) {
    E1RM("Est. 1RM"), MAX_WEIGHT("Max weight"), VOLUME("Volume"), TOTAL_REPS("Total reps"), MAX_REPS("Max reps"),
    MAX_DURATION("Longest set"), TOTAL_DURATION("Total time");

    fun of(s: ExerciseSessionStat): Double = when (this) {
        E1RM -> s.bestOneRm
        MAX_WEIGHT -> s.maxWeight
        VOLUME -> s.volume
        TOTAL_REPS -> s.totalReps.toDouble()
        MAX_REPS -> s.maxReps.toDouble()
        MAX_DURATION -> s.maxDurationSeconds.toDouble()
        TOTAL_DURATION -> s.totalDurationSeconds.toDouble()
    }

    fun format(v: Double, unit: WeightUnit): String = when (this) {
        E1RM, MAX_WEIGHT -> Fmt.weight(Math.round(v * 10) / 10.0, unit)
        VOLUME -> Fmt.volume(v, unit)
        TOTAL_REPS, MAX_REPS -> Fmt.int(v.toLong())
        MAX_DURATION, TOTAL_DURATION -> Fmt.clock(v.toLong())
    }

    companion object {
        fun forType(t: ExerciseType) = when (t) {
            ExerciseType.WEIGHT_REPS -> listOf(E1RM, MAX_WEIGHT, VOLUME, TOTAL_REPS, MAX_REPS)
            ExerciseType.REPS_ONLY -> listOf(MAX_REPS, TOTAL_REPS, MAX_WEIGHT)
            ExerciseType.TIME -> listOf(MAX_DURATION, TOTAL_DURATION)
        }
    }
}

private data class ExerciseAnalysis(val stats: List<ExerciseSessionStat>, val repMaxes: List<RepMax>, val prs: List<PrEvent>)

@Composable
fun ExerciseProgressScreen(nav: NavController, exerciseId: Long) {
    val data = rememberData()
    val settings = LocalSettings.current
    val unit = settings.weightUnit
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val exercise = data?.exercises?.firstOrNull { it.id == exerciseId }
    val bodyPart = data?.bodyParts?.firstOrNull { it.id == exercise?.bodyPartId }
    Scaffold(topBar = {
        Column {
            AppTopBar(exercise?.name ?: "Exercise", onBack = { nav.popBackStack() }, subtitle = bodyPart?.name)
            PrimaryTabRow(selectedTabIndex = tab) {
                listOf("Charts", "Records", "Data").forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) }
            }
        }
    }) { padding ->
        if (data == null || exercise == null) {
            LoadingBox(Modifier.padding(padding))
            return@Scaffold
        }
        val analysis by rememberComputed(data, exerciseId, settings.formula, settings.excludeWarmups) {
            val a = Analytics(data, java.time.ZoneId.systemDefault(), settings.formula, settings.excludeWarmups)
            ExerciseAnalysis(a.exerciseSessions(exerciseId), a.repMaxes(exerciseId), a.oneRmPrTimeline(exerciseId))
        }
        val an = analysis ?: run { LoadingBox(Modifier.padding(padding)); return@Scaffold }
        if (an.stats.isEmpty()) {
            EmptyState(Icons.AutoMirrored.Filled.ShowChart, "No sets logged", "Finished workouts with ${exercise.name} will show up here.", Modifier.padding(padding))
            return@Scaffold
        }
        val content = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 12.dp, bottom = padding.calculateBottomPadding() + 24.dp)
        when (tab) {
            0 -> ChartsTab(exercise, an, unit, content)
            1 -> RecordsTab(exercise, an, unit, content, nav)
            else -> DataTab(exercise, an, unit, content, nav)
        }
    }
}

@Composable
private fun ChartsTab(exercise: Exercise, an: ExerciseAnalysis, unit: WeightUnit, padding: PaddingValues) {
    var period by rememberSaveable { mutableStateOf(Period.ALL) }
    val bodyweightOnly = exercise.type == ExerciseType.WEIGHT_REPS && an.stats.all { it.maxWeight == 0.0 }
    val metrics = if (bodyweightOnly) Metric.forType(ExerciseType.REPS_ONLY) else Metric.forType(exercise.type)
    var metric by rememberSaveable(exercise.type, bodyweightOnly) { mutableStateOf(metrics.first()) }
    val from = period.from()
    val stats = an.stats.filter { from == null || it.timestamp >= from }
    LazyColumn(contentPadding = padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ChoiceChips(Period.entries, period, { it.label }, { period = it }, contentPadding = PaddingValues(0.dp))
        }
        item {
            SectionCard {
                ChoiceChips(metrics, metric, { it.label }, { metric = it }, contentPadding = PaddingValues(0.dp))
                Spacer(Modifier.height(8.dp))
                if (stats.size < 2) {
                    EmptyChart(200.dp)
                    Text("Needs at least two sessions in this period.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LineChart(
                        stats.map { ChartPoint(it.timestamp.toDouble(), metric.of(it), Fmt.dateMed(it.timestamp)) },
                        height = 220.dp, highlightMax = true,
                        yFormat = { if (metric == Metric.VOLUME) Fmt.compact(it) else if (metric == Metric.MAX_DURATION || metric == Metric.TOTAL_DURATION) Fmt.clock(it.toLong()) else Fmt.num(Math.round(it * 10) / 10.0) },
                        xFormat = { Fmt.dateShort(it.toLong()) },
                        selectedText = { "${it.label}: ${metric.format(it.y, unit)}" },
                    )
                }
            }
        }
        if (stats.isNotEmpty()) {
            item {
                val first = metric.of(stats.first())
                val last = metric.of(stats.last())
                val best = stats.maxOf { metric.of(it) }
                val change = if (first > 0) (last - first) / first * 100 else 0.0
                TileGrid(listOf(
                    { m -> StatTile("Best ${metric.label.replaceFirstChar { it.lowercase() }}", metric.format(best, unit), m, icon = Icons.Filled.EmojiEvents) },
                    { m -> StatTile("Latest", metric.format(last, unit), m, sub = Fmt.dateMed(stats.last().timestamp)) },
                    { m -> StatTile("Change", (if (change >= 0) "+" else "−") + Fmt.one(kotlin.math.abs(change)) + "%", m, sub = "since ${Fmt.dateMed(stats.first().timestamp)}") },
                    { m -> StatTile("Sessions", "${stats.size}", m, sub = Fmt.count(stats.sumOf { it.sets }, "set")) },
                    { m -> StatTile("Total volume", Fmt.volume(stats.sumOf { it.volume }, unit), m) },
                    { m ->
                        val rests = stats.filter { it.avgRestSeconds > 0 }
                        StatTile("Avg rest", if (rests.isEmpty()) "—" else Fmt.rest(rests.sumOf { it.avgRestSeconds } / rests.size), m)
                    },
                ))
            }
        }
    }
}

@Composable
private fun RecordsTab(exercise: Exercise, an: ExerciseAnalysis, unit: WeightUnit, padding: PaddingValues, nav: NavController) {
    LazyColumn(contentPadding = padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (exercise.type == ExerciseType.WEIGHT_REPS) {
            item {
                SectionCard(title = "Rep maxes", subtitle = "Heaviest weight lifted for at least N reps") {
                    an.repMaxes.forEach { rm ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${rm.reps} RM", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(56.dp))
                            Text(Fmt.weight(rm.weight, unit), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            if (rm.achievedReps > rm.reps) Text("(${rm.achievedReps} reps) ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Fmt.dateMed(rm.timestamp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item { SectionHeader("1RM personal records", Modifier.padding(start = 0.dp)) }
            items(an.prs.reversed(), key = { it.set.id }) { pr ->
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
                        .clickable { nav.navigate(Routes.session(pr.set.sessionId)) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.EmojiEvents, null, tint = if (pr.previous == null) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Fmt.weight(Math.round(pr.value * 10) / 10.0, unit), style = MaterialTheme.typography.titleMedium)
                        Text("${Fmt.set(pr.set, exercise)} · ${Fmt.dateMed(pr.timestamp)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        pr.previous?.let { Fmt.delta(Math.round((pr.value - it) * 10) / 10.0, " ${unit.label}") } ?: "first",
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        } else {
            val top = an.stats.sortedByDescending { if (exercise.type == ExerciseType.TIME) it.maxDurationSeconds.toDouble() else it.maxReps.toDouble() }.take(10)
            item {
                SectionCard(title = "Best sessions") {
                    top.forEachIndexed { i, s ->
                        Row(Modifier.fillMaxWidth().clickable { nav.navigate(Routes.session(s.sessionId)) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${i + 1}.", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(32.dp))
                            Text(
                                if (exercise.type == ExerciseType.TIME) Fmt.clock(s.maxDurationSeconds.toLong()) else "${s.maxReps} reps",
                                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                            )
                            Text(Fmt.dateMed(s.timestamp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DataTab(exercise: Exercise, an: ExerciseAnalysis, unit: WeightUnit, padding: PaddingValues, nav: NavController) {
    val rows = remember(an) { an.stats.reversed() }
    val weighted = exercise.type == ExerciseType.WEIGHT_REPS
    val bestId = remember(an) {
        when (exercise.type) {
            ExerciseType.WEIGHT_REPS -> an.stats.maxByOrNull { it.bestOneRm }
            ExerciseType.REPS_ONLY -> an.stats.maxByOrNull { it.maxReps }
            ExerciseType.TIME -> an.stats.maxByOrNull { it.maxDurationSeconds }
        }?.sessionId
    }
    LazyColumn(contentPadding = padding) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
                Text("Date", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1.1f))
                Text("Result", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1.2f))
                Text(if (weighted) "1RM" else "Sets", style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
            }
        }
        items(rows, key = { it.sessionId }) { s ->
            val best = s.sessionId == bestId
            Row(
                Modifier.fillMaxWidth()
                    .background(if (best) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent, MaterialTheme.shapes.small)
                    .clickable { nav.navigate(Routes.session(s.sessionId)) }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(Fmt.dateMed(s.timestamp), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1.1f))
                Text(Fmt.set(s.bestSet, exercise), style = MaterialTheme.typography.bodyMedium, fontWeight = if (best) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1.2f))
                Text(
                    if (weighted) Fmt.num(Math.round(s.bestOneRm * 10) / 10.0) else "${s.sets}",
                    style = MaterialTheme.typography.bodyMedium, fontWeight = if (best) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.End, modifier = Modifier.weight(0.8f),
                )
            }
        }
    }
}
