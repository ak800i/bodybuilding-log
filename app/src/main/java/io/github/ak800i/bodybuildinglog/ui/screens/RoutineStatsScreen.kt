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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.ak800i.bblog.core.analytics.Analytics
import io.github.ak800i.bblog.core.analytics.DurationStats
import io.github.ak800i.bblog.core.analytics.ExerciseSessionStat
import io.github.ak800i.bblog.core.analytics.RoutineStats
import io.github.ak800i.bblog.core.model.BodyPart
import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bblog.core.model.Exercise
import io.github.ak800i.bblog.core.model.ExerciseType
import io.github.ak800i.bblog.core.training.TrainingLogic
import io.github.ak800i.bodybuildinglog.data.WeightUnit
import io.github.ak800i.bodybuildinglog.ui.Fmt
import io.github.ak800i.bodybuildinglog.ui.LocalSettings
import io.github.ak800i.bodybuildinglog.ui.Routes
import io.github.ak800i.bodybuildinglog.ui.components.AppTopBar
import io.github.ak800i.bodybuildinglog.ui.components.ChartPoint
import io.github.ak800i.bodybuildinglog.ui.components.ColorDot
import io.github.ak800i.bodybuildinglog.ui.components.EmptyState
import io.github.ak800i.bodybuildinglog.ui.components.InfoNote
import io.github.ak800i.bodybuildinglog.ui.components.LineChart
import io.github.ak800i.bodybuildinglog.ui.components.LoadingBox
import io.github.ak800i.bodybuildinglog.ui.components.RangeBar
import io.github.ak800i.bodybuildinglog.ui.components.SectionCard
import io.github.ak800i.bodybuildinglog.ui.components.StatTile
import io.github.ak800i.bodybuildinglog.ui.components.TileGrid
import io.github.ak800i.bodybuildinglog.ui.components.toColor
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToLong

private data class ExerciseInsight(val exercise: Exercise, val last: ExerciseSessionStat?, val best: Double?)
private data class MuscleInsight(val bodyPart: BodyPart, val lastTrained: Long?)
private data class RoutineInsights(val stats: RoutineStats?, val exercises: List<ExerciseInsight>, val muscles: List<MuscleInsight>)

private fun routineInsights(data: DataBundle, a: Analytics, routineId: Long): RoutineInsights {
    val stats = a.routineStats(routineId)
    val exercises = data.exercises.associateBy { it.id }
    val planned = data.routineExercises.filter { it.routineId == routineId }.sortedBy { it.position }.map { it.exerciseId }
    // A deleted routine has no plan left; fall back to what was done the last time.
    val ids = planned.ifEmpty { stats?.let { s -> data.sets.filter { it.sessionId == s.last.sessionId }.sortedBy { it.timestamp }.map { it.exerciseId } }.orEmpty() }
    val list = ids.distinct().mapNotNull { exercises[it] }.map { ex ->
        val history = a.exerciseSessions(ex.id)
        val best = when (ex.type) {
            ExerciseType.WEIGHT_REPS -> history.filter { it.bestSet.weight > 0 && it.bestSet.reps > 0 }.maxOfOrNull { it.bestOneRm }
            ExerciseType.REPS_ONLY -> history.maxOfOrNull { it.maxReps.toDouble() }
            ExerciseType.TIME -> history.maxOfOrNull { it.maxDurationSeconds.toDouble() }
        }
        ExerciseInsight(ex, history.lastOrNull(), best?.takeIf { it > 0 })
    }
    val lastTrained = a.lastTrainedByBodyPart()
    val bodyParts = data.bodyParts.associateBy { it.id }
    val muscles = list.map { it.exercise.bodyPartId }.distinct().mapNotNull { bodyParts[it] }.map { MuscleInsight(it, lastTrained[it.id]) }
    return RoutineInsights(stats, list, muscles)
}

/** "Before you start" view of a routine: how long it usually takes, what was lifted last time, and how often it is done. */
@Composable
fun RoutineStatsScreen(nav: NavController, routineId: Long) {
    val data = rememberData()
    val settings = LocalSettings.current
    val unit = settings.weightUnit
    val start = rememberWorkoutStarter(nav, data)
    val routine = data?.routines?.firstOrNull { it.id == routineId }
    val name = routine?.name ?: data?.sessions?.lastOrNull { it.routineId == routineId }?.title ?: "Routine"
    Scaffold(
        topBar = {
            AppTopBar(name, onBack = { nav.popBackStack() }, subtitle = "Routine stats", actions = {
                if (routine != null) IconButton(onClick = { nav.navigate(Routes.routine(routineId)) }) { Icon(Icons.Filled.Edit, "Edit routine") }
            })
        },
        bottomBar = {
            if (routine != null) {
                Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
                    Button(
                        onClick = { start(routineId) },
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp).height(52.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Start workout")
                    }
                }
            }
        },
    ) { padding ->
        if (data == null) {
            LoadingBox(Modifier.padding(padding))
            return@Scaffold
        }
        val computed by rememberComputed(data, routineId, settings.formula, settings.excludeWarmups, settings.longWorkoutMinutes) {
            routineInsights(data, settings.analytics(data), routineId)
        }
        val ins = computed ?: run { LoadingBox(Modifier.padding(padding)); return@Scaffold }
        val st = ins.stats
        val m = Modifier.padding(horizontal = 16.dp)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (st == null) {
                item {
                    EmptyState(
                        Icons.Filled.Insights, "Not done yet",
                        "Finish a workout started from this routine to see how long it usually takes, what you lifted last time and how often you do it.",
                    )
                }
            } else {
                item(key = "duration") { DurationCard(st, nav, m) }
                item(key = "last") { LastTimeCard(st, unit, nav, m) }
            }
            if (ins.exercises.isNotEmpty()) item(key = "exercises") { ExercisesCard(ins.exercises, data, unit, nav, m) }
            if (ins.muscles.isNotEmpty()) item(key = "muscles") { MusclesCard(ins.muscles, m) }
            if (st != null) {
                item(key = "habits") { HabitsCard(st, unit, m) }
                item(key = "recent") { RecentCard(st, unit, nav, m) }
            }
        }
    }
}

@Composable
private fun DurationCard(st: RoutineStats, nav: NavController, modifier: Modifier) {
    val d = st.duration
    val cutoff = LocalSettings.current.longWorkoutMinutes
    SectionCard(modifier, title = "Duration", subtitle = d?.let { "From ${Fmt.count(it.count, "timed workout")}" }) {
        if (d == null) {
            Text(
                if (st.ignoredDurations > 0) "Every recorded duration is over ${Fmt.hours(cutoff)}, so none are used. You can change the limit in Settings."
                else "No workout durations recorded for this routine yet.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionCard
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(Fmt.duration(d.avgSeconds), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(8.dp))
            Text("on average", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Timer, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 6.dp).size(16.dp))
            Text(
                "Start now and you'll likely be done around ${Fmt.time(System.currentTimeMillis() + d.recentAvgSeconds * 1000)}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
            )
        }
        if (d.count >= 2) {
            Spacer(Modifier.height(14.dp))
            RangeBar(
                lo = d.minSeconds.toDouble(), hi = d.maxSeconds.toDouble(), mid = d.avgSeconds.toDouble(),
                axisLo = d.minSeconds.toDouble(), axisHi = d.maxSeconds.toDouble(),
                marks = st.sessions.filter { it.durationSeconds > 0 }.map { it.durationSeconds.toDouble() },
            )
            Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                Text(Fmt.duration(d.minSeconds), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(Fmt.duration(d.maxSeconds), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(12.dp))
        TileGrid(
            listOf(
                { tm -> StatTile("Average", Fmt.duration(d.avgSeconds), tm, sub = "median ${Fmt.duration(d.medianSeconds)}") },
                { tm -> StatTile("Last 5 average", Fmt.duration(d.recentAvgSeconds), tm, sub = trendText(d)) },
                { tm ->
                    StatTile("Shortest", Fmt.duration(d.minSeconds), tm.clip(MaterialTheme.shapes.medium).clickable { nav.navigate(Routes.session(d.shortest.sessionId)) }, sub = Fmt.dateMed(d.shortest.timestamp))
                },
                { tm ->
                    StatTile("Longest", Fmt.duration(d.maxSeconds), tm.clip(MaterialTheme.shapes.medium).clickable { nav.navigate(Routes.session(d.longest.sessionId)) }, sub = Fmt.dateMed(d.longest.timestamp))
                },
            ),
        )
        if (st.ignoredDurations > 0) {
            Spacer(Modifier.height(12.dp))
            InfoNote("${Fmt.count(st.ignoredDurations, "workout")} longer than ${Fmt.hours(cutoff)} left out (probably not finished in time)")
        }
        val timed = st.sessions.filter { it.durationSeconds > 0 }
        if (timed.size >= 2) {
            Spacer(Modifier.height(12.dp))
            Text("Duration per workout", style = MaterialTheme.typography.labelLarge)
            LineChart(
                timed.map { ChartPoint(it.timestamp.toDouble(), it.durationSeconds / 60.0, Fmt.dateMed(it.timestamp)) },
                height = 160.dp,
                yFormat = { if (abs(it - it.roundToLong()) < 0.05) "${it.roundToLong()}m" else "${Fmt.num1(it)}m" },
                xFormat = { Fmt.dateShort(it.toLong()) },
                selectedText = { "${it.label}: ${Fmt.duration((it.y * 60).roundToLong())}" },
            )
        }
    }
}

private fun trendText(d: DurationStats): String {
    val diff = d.recentAvgSeconds - d.avgSeconds
    return when {
        d.count <= 5 -> "all workouts so far"
        diff >= 60 -> "${Fmt.duration(diff)} longer lately"
        diff <= -60 -> "${Fmt.duration(-diff)} shorter lately"
        else -> "steady"
    }
}

@Composable
private fun LastTimeCard(st: RoutineStats, unit: WeightUnit, nav: NavController, modifier: Modifier) {
    val last = st.last
    val d = st.duration
    SectionCard(
        modifier, title = "Last time",
        subtitle = "${Fmt.dateLong(last.timestamp)} · ${TrainingLogic.relativeDay(Fmt.date(last.timestamp), LocalDate.now())}",
        action = { TextButton(onClick = { nav.navigate(Routes.session(last.sessionId)) }) { Text("Details") } },
    ) {
        TileGrid(
            listOf(
                { tm ->
                    StatTile(
                        "Duration",
                        when {
                            last.durationSeconds > 0 -> Fmt.duration(last.durationSeconds)
                            last.ignoredDurationSeconds > 0 -> Fmt.duration(last.ignoredDurationSeconds)
                            else -> "–"
                        },
                        tm,
                        sub = when {
                            last.ignoredDurationSeconds > 0 -> "too long, ignored"
                            last.durationSeconds > 0 && d != null && d.count > 1 -> vsAverage(last.durationSeconds - d.avgSeconds)
                            else -> null
                        },
                    )
                },
                { tm ->
                    StatTile(
                        "Volume", Fmt.volume(last.volume, unit), tm,
                        sub = if (st.workouts > 1 && st.avgVolume > 0) "${Fmt.delta(Math.round((last.volume / st.avgVolume - 1) * 100).toDouble(), "%")} vs average" else null,
                    )
                },
                { tm -> StatTile("Sets", Fmt.int(last.sets), tm, sub = if (st.workouts > 1) "avg ${Fmt.num1(st.avgSets)}" else null) },
                { tm ->
                    StatTile(
                        "Intensity", if (last.volumePerMinute > 0) "${Fmt.compact(last.volumePerMinute)} ${unit.label}" else "–", tm,
                        sub = "volume per minute",
                    )
                },
            ),
        )
    }
}

private fun vsAverage(diffSeconds: Long): String = when {
    diffSeconds >= 60 -> "${Fmt.duration(diffSeconds)} over average"
    diffSeconds <= -60 -> "${Fmt.duration(-diffSeconds)} under average"
    else -> "about average"
}

@Composable
private fun ExercisesCard(list: List<ExerciseInsight>, data: DataBundle, unit: WeightUnit, nav: NavController, modifier: Modifier) {
    val bodyParts = data.bodyParts.associateBy { it.id }
    val today = LocalDate.now()
    SectionCard(modifier, title = "Exercises", subtitle = "Top set last time, and your best ever") {
        list.forEachIndexed { i, e ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Row(
                Modifier.fillMaxWidth().clickable { nav.navigate(Routes.exerciseProgress(e.exercise.id)) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ColorDot(bodyParts[e.exercise.bodyPartId]?.color?.toColor() ?: MaterialTheme.colorScheme.outline, 8)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(e.exercise.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        e.last?.let { "${lastSetText(it, e.exercise.type, unit)} · ${Fmt.count(it.sets, "set")} · ${TrainingLogic.relativeDay(Fmt.date(it.timestamp), today)}" }
                            ?: "Not done yet",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (e.best != null) {
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            when (e.exercise.type) {
                                ExerciseType.WEIGHT_REPS -> Fmt.weight(Math.round(e.best * 10) / 10.0, unit)
                                ExerciseType.REPS_ONLY -> Fmt.count(e.best.toInt(), "rep")
                                ExerciseType.TIME -> Fmt.clock(e.best.toLong())
                            },
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            if (e.exercise.type == ExerciseType.WEIGHT_REPS) "best est. 1RM" else "best set",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun lastSetText(s: ExerciseSessionStat, type: ExerciseType, unit: WeightUnit): String = when (type) {
    ExerciseType.TIME -> Fmt.clock(s.maxDurationSeconds.toLong())
    ExerciseType.REPS_ONLY -> if (s.bestSet.weight == 0.0) "${s.maxReps} reps" else setText(s.bestSet, type, unit)
    ExerciseType.WEIGHT_REPS -> setText(s.bestSet, type, unit)
}

@Composable
private fun MusclesCard(list: List<MuscleInsight>, modifier: Modifier) {
    val today = LocalDate.now()
    SectionCard(modifier, title = "Muscles", subtitle = "When each muscle group in this routine was last trained, in any workout") {
        list.sortedByDescending { it.lastTrained ?: 0L }.forEach { mi ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                ColorDot(mi.bodyPart.color.toColor(), 10)
                Spacer(Modifier.width(10.dp))
                Text(mi.bodyPart.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                val days = mi.lastTrained?.let { ChronoUnit.DAYS.between(Fmt.date(it), today) }
                Text(
                    when (days) {
                        null -> "never"
                        0L -> "today"
                        1L -> "yesterday"
                        else -> "$days days ago"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (days != null && days <= 1) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HabitsCard(st: RoutineStats, unit: WeightUnit, modifier: Modifier) {
    val today = LocalDate.now()
    val daysSince = ChronoUnit.DAYS.between(Fmt.date(st.last.timestamp), today)
    SectionCard(modifier, title = "Frequency & volume") {
        TileGrid(
            listOf(
                { tm -> StatTile("Times done", Fmt.int(st.workouts), tm, sub = "since ${Fmt.dateMed(st.first.timestamp)}") },
                { tm ->
                    StatTile(
                        "Done every", st.avgDaysBetween?.let { if (it < 1.05) "day" else "${Fmt.num1(it)} days" } ?: "–", tm,
                        sub = if (st.avgDaysBetween != null) "on average" else "needs two workouts",
                    )
                },
                { tm -> StatTile("Days since last", Fmt.int(daysSince), tm, sub = if (daysSince == 0L) "done today" else Fmt.dateMed(st.last.timestamp)) },
                { tm -> StatTile("Average sets", Fmt.num1(st.avgSets), tm, sub = "per workout") },
                { tm -> StatTile("Average volume", Fmt.volume(st.avgVolume, unit), tm, sub = "per workout") },
                { tm -> StatTile("Best volume", Fmt.volume(st.bestVolume.volume, unit), tm, sub = Fmt.dateMed(st.bestVolume.timestamp)) },
            ),
        )
        if (st.sessions.size >= 2) {
            Spacer(Modifier.height(12.dp))
            Text("Volume per workout", style = MaterialTheme.typography.labelLarge)
            LineChart(
                st.sessions.map { ChartPoint(it.timestamp.toDouble(), it.volume, Fmt.dateMed(it.timestamp)) },
                height = 160.dp, color = MaterialTheme.colorScheme.tertiary,
                yFormat = { Fmt.compact(it) },
                xFormat = { Fmt.dateShort(it.toLong()) },
                selectedText = { "${it.label}: ${Fmt.volume(it.y, unit)}" },
                highlightMax = true,
            )
        }
    }
}

@Composable
private fun RecentCard(st: RoutineStats, unit: WeightUnit, nav: NavController, modifier: Modifier) {
    val avg = st.duration?.avgSeconds
    SectionCard(modifier, title = "Recent workouts") {
        st.sessions.asReversed().take(10).forEachIndexed { i, p ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Row(
                Modifier.fillMaxWidth().clickable { nav.navigate(Routes.session(p.sessionId)) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(Fmt.dateLong(p.timestamp), style = MaterialTheme.typography.bodyLarge)
                    Text("${Fmt.volume(p.volume, unit)} · ${Fmt.count(p.sets, "set")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (p.ignoredDurationSeconds > 0) {
                        Text(
                            Fmt.duration(p.ignoredDurationSeconds), style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.outline, textDecoration = TextDecoration.LineThrough,
                        )
                        Text("ignored", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    } else {
                        Text(if (p.durationSeconds > 0) Fmt.duration(p.durationSeconds) else "–", style = MaterialTheme.typography.titleSmall)
                    }
                    if (avg != null && p.durationSeconds > 0 && (st.duration?.count ?: 0) > 1) {
                        val diff = p.durationSeconds - avg
                        if (abs(diff) >= 60) {
                            Text(
                                (if (diff > 0) "+" else "−") + Fmt.duration(abs(diff)),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (diff > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}
