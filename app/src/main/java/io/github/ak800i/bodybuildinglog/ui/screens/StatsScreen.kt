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
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.ak800i.bblog.core.analytics.BodyPartShare
import io.github.ak800i.bblog.core.analytics.ExerciseBest
import io.github.ak800i.bblog.core.analytics.ExerciseUsage
import io.github.ak800i.bblog.core.analytics.Overview
import io.github.ak800i.bblog.core.analytics.PeriodPoint
import io.github.ak800i.bblog.core.analytics.PrEvent
import io.github.ak800i.bblog.core.analytics.RoutineStats
import io.github.ak800i.bblog.core.analytics.SessionPoint
import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bodybuildinglog.data.WeightUnit
import io.github.ak800i.bodybuildinglog.ui.Fmt
import io.github.ak800i.bodybuildinglog.ui.LocalSettings
import io.github.ak800i.bodybuildinglog.ui.Routes
import io.github.ak800i.bodybuildinglog.ui.components.RangeBar
import io.github.ak800i.bodybuildinglog.ui.components.AppTopBar
import io.github.ak800i.bodybuildinglog.ui.components.Bar
import io.github.ak800i.bodybuildinglog.ui.components.BarChart
import io.github.ak800i.bodybuildinglog.ui.components.ChartPoint
import io.github.ak800i.bodybuildinglog.ui.components.ChoiceChips
import io.github.ak800i.bodybuildinglog.ui.components.ColorDot
import io.github.ak800i.bodybuildinglog.ui.components.Donut
import io.github.ak800i.bodybuildinglog.ui.components.EmptyChart
import io.github.ak800i.bodybuildinglog.ui.components.EmptyState
import io.github.ak800i.bodybuildinglog.ui.components.HBars
import io.github.ak800i.bodybuildinglog.ui.components.Heatmap
import io.github.ak800i.bodybuildinglog.ui.components.LineChart
import io.github.ak800i.bodybuildinglog.ui.components.InfoNote
import io.github.ak800i.bodybuildinglog.ui.components.LoadingBox
import io.github.ak800i.bodybuildinglog.ui.components.SectionCard
import io.github.ak800i.bodybuildinglog.ui.components.Slice
import io.github.ak800i.bodybuildinglog.ui.components.StatTile
import io.github.ak800i.bodybuildinglog.ui.components.TileGrid
import io.github.ak800i.bodybuildinglog.ui.components.toColor
import io.github.ak800i.bodybuildinglog.ui.theme.ChartPalette
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.floor
import kotlin.math.ceil

private data class StatsData(
    val overview: Overview,
    val previous: Overview?,
    val periods: List<PeriodPoint>,
    val monthlyBuckets: Boolean,
    val days: Map<LocalDate, Int>,
    val bodyParts: List<BodyPartShare>,
    val weekdays: Map<DayOfWeek, Int>,
    val hours: Map<Int, Int>,
    val top: List<ExerciseUsage>,
    val sessions: List<SessionPoint>,
    val prs: List<PrEvent>,
    val bests: List<ExerciseBest>,
    val routines: List<RoutineStats>,
)

private enum class BucketMetric(val label: String) { WORKOUTS("Workouts"), VOLUME("Volume"), SETS("Sets"), TIME("Time") }
private enum class ShareMetric(val label: String) { SETS("By sets"), VOLUME("By volume") }

@Composable
fun StatsScreen(nav: NavController) {
    val data = rememberData()
    val settings = LocalSettings.current
    val unit = settings.weightUnit
    var period by rememberSaveable { mutableStateOf(Period.M3) }
    Scaffold(topBar = { AppTopBar("Statistics", subtitle = period.label) }) { padding ->
        if (data == null) {
            LoadingBox(Modifier.padding(padding))
            return@Scaffold
        }
        val stats by rememberComputed(data, period, settings.formula, settings.excludeWarmups, settings.longWorkoutMinutes) {
            val zone = ZoneId.systemDefault()
            val a = settings.analytics(data, zone)
            val now = System.currentTimeMillis()
            val from = period.from(now)
            val effectiveFrom = from ?: a.sessionsIn().firstOrNull()?.startTime
            val firstWorkout = a.sessionsIn().firstOrNull()?.startTime
            // Only compare when the history covers the whole previous period; a partial one gives misleading percentages.
            val previous = period.days?.let { d ->
                val start = LocalDate.now().minusDays(2 * d - 1).atStartOfDay(zone).toInstant().toEpochMilli()
                if (firstWorkout != null && firstWorkout <= start) a.overview(start, from, from!!) else null
            }
            val monthly = period == Period.Y1 || period == Period.ALL
            val periods = if (effectiveFrom == null) emptyList() else if (monthly) a.monthly(effectiveFrom, now) else a.weekly(effectiveFrom, now)
            StatsData(
                overview = a.overview(from, null, now),
                previous = previous,
                periods = periods,
                monthlyBuckets = monthly,
                days = a.trainingDays(),
                bodyParts = a.bodyPartDistribution(from),
                weekdays = a.dayOfWeekDistribution(from),
                hours = a.hourOfDayDistribution(from),
                top = a.topExercises(from, limit = 8),
                sessions = a.sessionSeries(from),
                prs = a.recentPrs(from, limit = 10),
                bests = a.bestOneRmPerExercise(from).take(10),
                routines = a.allRoutineStats(from),
            )
        }
        val s = stats ?: run { LoadingBox(Modifier.padding(padding)); return@Scaffold }
        if (data.sessions.none { it.finished }) {
            EmptyState(
                Icons.Filled.BarChart, "No statistics yet",
                "Finish a workout or import your history from Bodybuilding Workout Log to see training analytics.",
                Modifier.padding(padding),
            )
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { ChoiceChips(Period.entries, period, { it.label }, { period = it }, Modifier.padding(top = 4.dp)) }
            item { OverviewTiles(s.overview, s.previous, unit, Modifier.padding(horizontal = 16.dp)) }
            item { PeriodCard(s, unit, Modifier.padding(horizontal = 16.dp)) }
            item {
                val weeks = when (period) { Period.W4 -> 12; Period.M3 -> 13; Period.M6 -> 26; else -> 52 }
                SectionCard(Modifier.padding(horizontal = 16.dp), title = "Consistency", subtitle = "Workouts per day, last $weeks weeks") {
                    Heatmap(s.days, weeks, LocalDate.now(), Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Current streak: ${s.overview.currentStreakWeeks} wk · Longest: ${s.overview.longestStreakWeeks} wk · ${s.overview.activeDays} active days",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (s.routines.isNotEmpty()) item(key = "routines") { RoutinesCard(s.routines, data, nav, Modifier.padding(horizontal = 16.dp)) }
            if (s.bodyParts.isNotEmpty()) item { BodyPartCard(s.bodyParts, unit, Modifier.padding(horizontal = 16.dp)) }
            item {
                SectionCard(Modifier.padding(horizontal = 16.dp), title = "When you train") {
                    Text("Day of week", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    BarChart(
                        s.weekdays.map { (d, c) -> Bar(d.getDisplayName(TextStyle.SHORT, Locale.US).take(2), c.toDouble(), d.getDisplayName(TextStyle.FULL, Locale.US)) },
                        height = 140.dp, yFormat = { Fmt.int(it.toLong()) },
                        selectedText = { "${it.detail}: ${Fmt.count(it.value.toInt(), "workout")}" },
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Time of day", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    BarChart(
                        s.hours.map { (h, c) -> Bar(if (h % 6 == 0) "%02d".format(h) else "", c.toDouble(), "%02d:00–%02d:59".format(h, h)) },
                        height = 120.dp, color = MaterialTheme.colorScheme.tertiary, yFormat = { Fmt.int(it.toLong()) },
                        selectedText = { "${it.detail}: ${Fmt.count(it.value.toInt(), "workout")}" },
                    )
                }
            }
            if (s.top.isNotEmpty()) item {
                SectionCard(Modifier.padding(horizontal = 16.dp), title = "Most trained exercises") {
                    HBars(s.top.map { Triple(it.exercise.name, it.sessions.toDouble(), "${it.sessions}× · ${Fmt.count(it.sets, "set")}") })
                }
            }
            if (s.sessions.size >= 2) item { SessionTrendsCard(s.sessions, unit, Modifier.padding(horizontal = 16.dp)) }
            if (s.prs.isNotEmpty()) item {
                SectionCard(Modifier.padding(horizontal = 16.dp), title = "Recent personal records", subtitle = "Estimated 1RM (${settings.formula.label})") {
                    s.prs.forEach { pr ->
                        Row(
                            Modifier.fillMaxWidth().clickable { nav.navigate(Routes.exerciseProgress(pr.exercise.id)) }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.EmojiEvents, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(pr.exercise.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${Fmt.set(pr.set, pr.exercise)} · ${Fmt.dateMed(pr.timestamp)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(Fmt.weight(Math.round(pr.value * 10) / 10.0, unit), style = MaterialTheme.typography.titleSmall)
                                pr.previous?.let {
                                    Text(Fmt.delta(Math.round((pr.value - it) * 10) / 10.0), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
            if (s.bests.isNotEmpty()) item {
                SectionCard(Modifier.padding(horizontal = 16.dp), title = "Strongest lifts", subtitle = "Best estimated 1RM in this period") {
                    s.bests.forEach { b ->
                        Row(
                            Modifier.fillMaxWidth().clickable { nav.navigate(Routes.exerciseProgress(b.exercise.id)) }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(b.exercise.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(Fmt.set(b.set, b.exercise), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(Fmt.weight(Math.round(b.oneRm * 10) / 10.0, unit), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

/** Duration range per routine on a shared axis, so routines can be compared at a glance. */
@Composable
private fun RoutinesCard(list: List<RoutineStats>, data: DataBundle, nav: NavController, modifier: Modifier) {
    val names = data.routines.associate { it.id to it.name }
    // Shared axis in 5-minute steps, padded below the shortest workout so short ranges stay readable.
    val shown = list.take(8)
    val gLo = shown.mapNotNull { it.duration?.minSeconds }.minOrNull()?.toDouble() ?: 0.0
    val gHi = shown.mapNotNull { it.duration?.maxSeconds }.maxOrNull()?.toDouble() ?: 0.0
    val axisHi = ceil(gHi / 300) * 300
    val axisLo = (floor((gLo - (gHi - gLo) * 0.25) / 300) * 300).coerceIn(0.0, maxOf(0.0, axisHi - 600))
    SectionCard(modifier, title = "Routines", subtitle = "Workout duration: range, each workout and average") {
        shown.forEachIndexed { i, r ->
            if (i > 0) Spacer(Modifier.height(4.dp))
            val d = r.duration
            Column(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                    .clickable { nav.navigate(Routes.routineStats(r.routineId)) }.padding(vertical = 6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        names[r.routineId] ?: data.sessions.lastOrNull { it.routineId == r.routineId }?.title ?: "Routine",
                        style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${r.workouts}×" + (d?.let { " · avg ${Fmt.duration(it.avgSeconds)}" } ?: ""),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (d != null && axisHi > 0) {
                    Spacer(Modifier.height(4.dp))
                    RangeBar(
                        lo = d.minSeconds.toDouble(), hi = d.maxSeconds.toDouble(), mid = d.avgSeconds.toDouble(), axisLo = axisLo, axisHi = axisHi,
                        marks = r.sessions.filter { it.durationSeconds > 0 }.map { it.durationSeconds.toDouble() },
                    )
                    Text(
                        if (d.count == 1) Fmt.duration(d.minSeconds) else "${Fmt.duration(d.minSeconds)} – ${Fmt.duration(d.maxSeconds)}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (axisHi > 0) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Text("Scale: " + (if (axisLo < 60) "0m" else Fmt.duration(axisLo.toLong())), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline, modifier = Modifier.weight(1f))
                Text(Fmt.duration(axisHi.toLong()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

private fun change(now: Double, before: Double?): String? {
    if (before == null || before <= 0.0) return null
    val pct = (now - before) / before * 100
    return (if (pct >= 0) "▲ " else "▼ ") + Fmt.int(kotlin.math.abs(Math.round(pct))) + "% vs prev."
}

@Composable
private fun OverviewTiles(o: Overview, prev: Overview?, unit: WeightUnit, modifier: Modifier) {
    Column(modifier) {
        TileGrid(listOf(
            { m -> StatTile("Workouts", Fmt.int(o.workouts), m, sub = change(o.workouts.toDouble(), prev?.workouts?.toDouble()) ?: "${Fmt.one(o.workoutsPerWeek)} / week", icon = Icons.Filled.FitnessCenter) },
            { m -> StatTile("Volume", Fmt.volume(o.totalVolume, unit), m, sub = change(o.totalVolume, prev?.totalVolume) ?: "${Fmt.int(o.totalSets)} sets", icon = Icons.Filled.BarChart) },
            { m -> StatTile("Training time", Fmt.duration(o.totalDurationSeconds), m, sub = "avg ${Fmt.duration(o.avgDurationSeconds)}", icon = Icons.Filled.Schedule) },
            { m -> StatTile("Per week", Fmt.one(o.workoutsPerWeek), m, sub = "workouts", icon = Icons.Filled.LocalFireDepartment) },
            { m -> StatTile("Sets · Reps", "${Fmt.int(o.totalSets)} · ${Fmt.compact(o.totalReps.toDouble())}", m, sub = change(o.totalSets.toDouble(), prev?.totalSets?.toDouble())) },
            { m -> StatTile("Avg rest", if (o.avgRestSeconds > 0) Fmt.rest(o.avgRestSeconds) else "—", m, sub = if (o.avgVolumePerMinute > 0) "${Fmt.compact(o.avgVolumePerMinute)} ${unit.label}/min" else null, icon = Icons.Filled.Timer) },
        ))
        if (o.ignoredDurations > 0) {
            Spacer(Modifier.height(10.dp))
            InfoNote("Training time leaves out ${Fmt.count(o.ignoredDurations, "workout")} longer than ${Fmt.hours(LocalSettings.current.longWorkoutMinutes)} (change in Settings)")
        }
    }
}

@Composable
private fun PeriodCard(s: StatsData, unit: WeightUnit, modifier: Modifier) {
    var metric by rememberSaveable { mutableStateOf(BucketMetric.WORKOUTS) }
    SectionCard(modifier, title = if (s.monthlyBuckets) "Monthly" else "Weekly") {
        ChoiceChips(BucketMetric.entries, metric, { it.label }, { metric = it }, contentPadding = PaddingValues(0.dp))
        Spacer(Modifier.height(8.dp))
        if (s.periods.isEmpty()) {
            EmptyChart(180.dp)
        } else {
            fun value(p: PeriodPoint) = when (metric) {
                BucketMetric.WORKOUTS -> p.workouts.toDouble()
                BucketMetric.VOLUME -> p.volume
                BucketMetric.SETS -> p.sets.toDouble()
                BucketMetric.TIME -> p.durationSeconds / 60.0
            }
            fun fmt(v: Double) = when (metric) {
                BucketMetric.WORKOUTS, BucketMetric.SETS -> Fmt.int(Math.round(v))
                BucketMetric.VOLUME -> Fmt.volume(v, unit)
                BucketMetric.TIME -> Fmt.duration(Math.round(v * 60))
            }
            val bars = s.periods.takeLast(if (s.monthlyBuckets) 24 else 26).map { p ->
                Bar(
                    if (s.monthlyBuckets) Fmt.monthShort(p.periodStart) else Fmt.dateShort(p.periodStart),
                    value(p),
                    if (s.monthlyBuckets) Fmt.monthYear(p.periodStart) else "Week of ${Fmt.dateMed(p.periodStart)}",
                )
            }
            BarChart(
                bars, height = 180.dp, highlightLast = true,
                yFormat = { if (metric == BucketMetric.VOLUME) Fmt.compact(it) else Fmt.int(Math.round(it)) },
                selectedText = { "${it.detail}: ${fmt(it.value)}" },
            )
            val avg = bars.map { it.value }.average()
            Spacer(Modifier.height(6.dp))
            Text(
                "Average ${fmt(avg)} per ${if (s.monthlyBuckets) "month" else "week"}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BodyPartCard(shares: List<BodyPartShare>, unit: WeightUnit, modifier: Modifier) {
    var metric by rememberSaveable { mutableStateOf(ShareMetric.SETS) }
    SectionCard(modifier, title = "Muscle groups") {
        ChoiceChips(ShareMetric.entries, metric, { it.label }, { metric = it }, contentPadding = PaddingValues(0.dp))
        Spacer(Modifier.height(12.dp))
        val sorted = shares.sortedByDescending { if (metric == ShareMetric.SETS) it.setShare else it.volumeShare }
        val slices = sorted.mapIndexed { i, b ->
            val c = b.bodyPart.color.toColor().takeIf { b.bodyPart.color != 0L } ?: ChartPalette[i % ChartPalette.size]
            Slice(b.bodyPart.name, if (metric == ShareMetric.SETS) b.sets.toDouble() else b.volume, c,
                if (metric == ShareMetric.SETS) Fmt.count(b.sets, "set") else Fmt.volume(b.volume, unit))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Donut(
                slices, Modifier.size(140.dp),
                center = if (metric == ShareMetric.SETS) Fmt.int(shares.sumOf { it.sets }) else Fmt.compact(shares.sumOf { it.volume }),
                centerSub = if (metric == ShareMetric.SETS) "sets" else unit.label,
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                sorted.zip(slices).take(8).forEach { (b, sl) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ColorDot(sl.color, 10)
                        Spacer(Modifier.width(8.dp))
                        Text(b.bodyPart.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            Fmt.int(Math.round((if (metric == ShareMetric.SETS) b.setShare else b.volumeShare) * 100)) + "%",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

private enum class TrendMetric(val label: String) { DURATION("Duration"), VOLUME("Volume"), DENSITY("Density"), SETS("Sets") }

@Composable
private fun SessionTrendsCard(points: List<SessionPoint>, unit: WeightUnit, modifier: Modifier) {
    var metric by rememberSaveable { mutableStateOf(TrendMetric.DURATION) }
    SectionCard(modifier, title = "Workout trends", subtitle = "Per workout") {
        ChoiceChips(TrendMetric.entries, metric, { it.label }, { metric = it }, contentPadding = PaddingValues(0.dp))
        Spacer(Modifier.height(8.dp))
        val usable = when (metric) {
            TrendMetric.DURATION, TrendMetric.DENSITY -> points.filter { it.durationSeconds > 0 }
            else -> points
        }
        if (usable.size < 2) {
            EmptyChart(180.dp)
            return@SectionCard
        }
        fun v(p: SessionPoint) = when (metric) {
            TrendMetric.DURATION -> p.durationSeconds / 60.0
            TrendMetric.VOLUME -> p.volume
            TrendMetric.DENSITY -> p.volumePerMinute
            TrendMetric.SETS -> p.sets.toDouble()
        }
        fun f(x: Double) = when (metric) {
            TrendMetric.DURATION -> Fmt.duration(Math.round(x * 60))
            TrendMetric.VOLUME -> Fmt.volume(x, unit)
            TrendMetric.DENSITY -> "${Fmt.num(Math.round(x * 10) / 10.0)} ${unit.label}/min"
            TrendMetric.SETS -> Fmt.int(Math.round(x))
        }
        LineChart(
            usable.map { ChartPoint(it.timestamp.toDouble(), v(it), Fmt.dateMed(it.timestamp)) },
            height = 180.dp, color = MaterialTheme.colorScheme.secondary,
            yFormat = { if (metric == TrendMetric.VOLUME) Fmt.compact(it) else Fmt.int(Math.round(it)) },
            xFormat = { Fmt.dateShort(it.toLong()) },
            selectedText = { "${it.label}: ${f(it.y)}" },
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Average ${f(usable.map { v(it) }.average())}" + if (metric == TrendMetric.DENSITY) " — weight moved per minute" else "",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
