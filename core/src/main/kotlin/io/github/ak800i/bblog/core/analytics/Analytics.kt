package io.github.ak800i.bblog.core.analytics

import io.github.ak800i.bblog.core.OneRmFormula
import io.github.ak800i.bblog.core.model.*
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Statistics over the whole training history. All period bounds are epoch millis: `from` inclusive, `to` exclusive.
 * When [excludeWarmups] is on, sets without a difficulty are ignored (the original app's "warmup sets" setting).
 * Workouts recorded as longer than [maxDurationSeconds] (usually ones that were left running by mistake) still count
 * as workouts, but their duration is treated as unknown in every duration figure. Null means no cutoff.
 */
class Analytics(
    data: DataBundle,
    private val zone: ZoneId,
    private val formula: OneRmFormula,
    private val excludeWarmups: Boolean = false,
    private val maxDurationSeconds: Long? = null,
) {
    private val exercises = data.exercises.associateBy { it.id }
    private val bodyParts = data.bodyParts.associateBy { it.id }
    private val sessions: List<Session> = data.sessions.filter { it.finished }.sortedBy { it.startTime }
    private val sessionById = sessions.associateBy { it.id }
    private val setsBySession: Map<Long, List<LoggedSet>> = data.sets
        .filter { (!excludeWarmups || it.difficulty > 0) && it.sessionId in sessionById }
        .groupBy { it.sessionId }
        .mapValues { (_, v) -> v.sortedWith(compareBy({ it.timestamp }, { it.id })) }

    fun oneRm(set: LoggedSet): Double = formula.estimate(set.weight, set.reps)

    private fun isOverlong(s: Session) = maxDurationSeconds != null && s.durationSeconds > maxDurationSeconds

    /** The duration used in statistics: 0 (unknown) when it is over the cutoff. */
    private fun duration(s: Session): Long = if (isOverlong(s)) 0 else s.durationSeconds

    private fun date(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    private fun weekStart(d: LocalDate) = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun sessionsIn(from: Long? = null, to: Long? = null): List<Session> =
        sessions.filter { (from == null || it.startTime >= from) && (to == null || it.startTime < to) }

    private fun setsOf(list: List<Session>): List<LoggedSet> = list.flatMap { setsBySession[it.id].orEmpty() }

    fun overview(from: Long? = null, to: Long? = null, now: Long = System.currentTimeMillis()): Overview {
        val list = sessionsIn(from, to)
        val sets = setsOf(list)
        val volume = sets.sumOf { it.volume }
        val timed = list.filter { duration(it) > 0 }
        val totalDuration = timed.sumOf { duration(it) }
        val rests = sets.filter { it.restSeconds > 0 }
        val weeksSpan = if (list.isEmpty()) 0L else {
            val start = weekStart(date(from ?: list.first().startTime))
            val end = weekStart(date(minOf(to ?: now, now).coerceAtLeast(list.last().startTime)))
            ChronoUnit.WEEKS.between(start, end) + 1
        }
        val weeks = list.map { weekStart(date(it.startTime)) }.toSortedSet()
        return Overview(
            workouts = list.size,
            totalDurationSeconds = totalDuration,
            avgDurationSeconds = if (timed.isEmpty()) 0 else totalDuration / timed.size,
            totalVolume = volume,
            totalSets = sets.size,
            totalReps = sets.sumOf { it.reps },
            activeDays = list.map { date(it.startTime) }.distinct().size,
            workoutsPerWeek = if (weeksSpan == 0L) 0.0 else list.size.toDouble() / weeksSpan,
            currentStreakWeeks = currentStreak(now),
            longestStreakWeeks = longestStreak(weeks),
            avgRestSeconds = if (rests.isEmpty()) 0 else rests.sumOf { it.restSeconds } / rests.size,
            avgVolumePerMinute = if (totalDuration == 0L) 0.0 else timed.sumOf { s -> setsBySession[s.id].orEmpty().sumOf { it.volume } } / (totalDuration / 60.0),
            firstWorkout = list.firstOrNull()?.startTime,
            lastWorkout = list.lastOrNull()?.startTime,
            ignoredDurations = list.count(::isOverlong),
        )
    }

    private fun longestStreak(weeks: Set<LocalDate>): Int {
        var best = 0
        var run = 0
        var prev: LocalDate? = null
        for (w in weeks.sorted()) {
            run = if (prev != null && prev.plusWeeks(1) == w) run + 1 else 1
            best = maxOf(best, run)
            prev = w
        }
        return best
    }

    /** Consecutive weeks with at least one workout, ending this week (an empty current week does not break it). */
    private fun currentStreak(now: Long): Int {
        val weeks = sessions.map { weekStart(date(it.startTime)) }.toHashSet()
        var week = weekStart(date(now))
        if (week !in weeks) week = week.minusWeeks(1)
        var n = 0
        while (week in weeks) { n++; week = week.minusWeeks(1) }
        return n
    }

    fun weekly(from: Long?, to: Long?): List<PeriodPoint> = periodSeries(from, to, ::weekStart) { it.plusWeeks(1) }

    fun monthly(from: Long?, to: Long?): List<PeriodPoint> = periodSeries(from, to, { it.withDayOfMonth(1) }) { it.plusMonths(1) }

    private fun periodSeries(from: Long?, to: Long?, startOf: (LocalDate) -> LocalDate, next: (LocalDate) -> LocalDate): List<PeriodPoint> {
        val list = sessionsIn(from, to)
        if (list.isEmpty() && from == null) return emptyList()
        val first = startOf(date(from ?: list.first().startTime))
        val last = startOf(date(if (to != null) to - 1 else list.lastOrNull()?.startTime ?: from!!))
        val grouped = list.groupBy { startOf(date(it.startTime)) }
        val out = mutableListOf<PeriodPoint>()
        var p = first
        while (!p.isAfter(last)) {
            val ss = grouped[p].orEmpty()
            val sets = setsOf(ss)
            out += PeriodPoint(p, ss.size, sets.sumOf { it.volume }, sets.size, sets.sumOf { it.reps }, ss.sumOf { duration(it) })
            p = next(p)
        }
        return out
    }

    fun sessionSeries(from: Long? = null, to: Long? = null): List<SessionPoint> = sessionsIn(from, to).map(::point)

    private fun point(s: Session): SessionPoint {
        val sets = setsBySession[s.id].orEmpty()
        val volume = sets.sumOf { it.volume }
        val d = duration(s)
        return SessionPoint(
            s.id, s.startTime, d, volume, sets.size, if (d > 0) volume / (d / 60.0) else 0.0,
            ignoredDurationSeconds = if (isOverlong(s)) s.durationSeconds else 0,
        )
    }

    /** Stats of the sessions started from routine [routineId], or null when there are none in the period. */
    fun routineStats(routineId: Long, from: Long? = null, to: Long? = null): RoutineStats? =
        routineStatsOf(routineId, sessionsIn(from, to).filter { it.routineId == routineId })

    /** [routineStats] for every routine trained in the period, most frequent first. Free workouts are skipped. */
    fun allRoutineStats(from: Long? = null, to: Long? = null): List<RoutineStats> =
        sessionsIn(from, to).filter { it.routineId != null }.groupBy { it.routineId!! }
            .mapNotNull { (id, list) -> routineStatsOf(id, list) }
            .sortedWith(compareByDescending<RoutineStats> { it.workouts }.thenByDescending { it.last.timestamp })

    private fun routineStatsOf(routineId: Long, list: List<Session>): RoutineStats? {
        if (list.isEmpty()) return null
        val points = list.map(::point)
        val gaps = list.zipWithNext { a, b -> ChronoUnit.DAYS.between(date(a.startTime), date(b.startTime)) }
        return RoutineStats(
            routineId = routineId,
            workouts = points.size,
            duration = durationStats(points),
            avgVolume = points.sumOf { it.volume } / points.size,
            bestVolume = points.maxBy { it.volume },
            avgSets = points.sumOf { it.sets }.toDouble() / points.size,
            avgDaysBetween = if (gaps.isEmpty()) null else gaps.average(),
            first = points.first(),
            last = points.last(),
            sessions = points,
            ignoredDurations = list.count(::isOverlong),
        )
    }

    private fun durationStats(points: List<SessionPoint>, recent: Int = 5): DurationStats? {
        val timed = points.filter { it.durationSeconds > 0 }
        if (timed.isEmpty()) return null
        val sorted = timed.map { it.durationSeconds }.sorted()
        val n = sorted.size
        val median = if (n % 2 == 1) sorted[n / 2] else (sorted[n / 2 - 1] + sorted[n / 2]) / 2
        val latest = timed.takeLast(recent)
        return DurationStats(
            count = n,
            avgSeconds = sorted.sum() / n,
            medianSeconds = median,
            minSeconds = sorted.first(),
            maxSeconds = sorted.last(),
            recentAvgSeconds = latest.sumOf { it.durationSeconds } / latest.size,
            shortest = timed.minBy { it.durationSeconds },
            longest = timed.maxBy { it.durationSeconds },
        )
    }

    /** Start time of the latest workout that trained each body part (by id). */
    fun lastTrainedByBodyPart(): Map<Long, Long> {
        val out = HashMap<Long, Long>()
        for (s in sessions) for (set in setsBySession[s.id].orEmpty()) {
            val bp = exercises[set.exerciseId]?.bodyPartId ?: continue
            out[bp] = s.startTime
        }
        return out
    }

    /** Number of workouts per calendar day. */
    fun trainingDays(from: Long? = null, to: Long? = null): Map<LocalDate, Int> =
        sessionsIn(from, to).groupingBy { date(it.startTime) }.eachCount()

    fun bodyPartDistribution(from: Long? = null, to: Long? = null): List<BodyPartShare> {
        val sets = setsOf(sessionsIn(from, to))
        if (sets.isEmpty()) return emptyList()
        val totalVolume = sets.sumOf { it.volume }
        return sets.groupBy { exercises[it.exerciseId]?.bodyPartId }
            .mapNotNull { (bpId, list) ->
                val bp = bodyParts[bpId] ?: return@mapNotNull null
                val v = list.sumOf { it.volume }
                BodyPartShare(bp, list.size, v, list.size.toDouble() / sets.size, if (totalVolume > 0) v / totalVolume else 0.0)
            }
            .sortedWith(compareByDescending<BodyPartShare> { it.sets }.thenByDescending { it.volume })
    }

    fun dayOfWeekDistribution(from: Long? = null, to: Long? = null): Map<DayOfWeek, Int> {
        val counts = sessionsIn(from, to).groupingBy { date(it.startTime).dayOfWeek }.eachCount()
        return DayOfWeek.entries.associateWith { counts[it] ?: 0 }
    }

    /** Workouts per hour of day (0..23). */
    fun hourOfDayDistribution(from: Long? = null, to: Long? = null): Map<Int, Int> {
        val counts = sessionsIn(from, to).groupingBy { Instant.ofEpochMilli(it.startTime).atZone(zone).hour }.eachCount()
        return (0..23).associateWith { counts[it] ?: 0 }
    }

    fun topExercises(from: Long? = null, to: Long? = null, limit: Int = 10): List<ExerciseUsage> {
        val list = sessionsIn(from, to)
        val bySessionStart = list.associate { it.id to it.startTime }
        return setsOf(list).groupBy { it.exerciseId }
            .mapNotNull { (exId, sets) ->
                val ex = exercises[exId] ?: return@mapNotNull null
                ExerciseUsage(ex, sets.map { it.sessionId }.distinct().size, sets.size, sets.sumOf { it.volume }, sets.maxOf { bySessionStart.getValue(it.sessionId) })
            }
            .sortedWith(compareByDescending<ExerciseUsage> { it.sessions }.thenByDescending { it.sets }.thenByDescending { it.volume })
            .take(limit)
    }

    fun exerciseSessions(exerciseId: Long, from: Long? = null, to: Long? = null): List<ExerciseSessionStat> =
        sessionsIn(from, to).mapNotNull { s ->
            val sets = setsBySession[s.id].orEmpty().filter { it.exerciseId == exerciseId }
            if (sets.isEmpty()) return@mapNotNull null
            val best = sets.maxWithOrNull(compareBy<LoggedSet> { oneRm(it) }.thenBy { it.weight })!!
            val rests = sets.filter { it.restSeconds > 0 }
            ExerciseSessionStat(
                sessionId = s.id,
                timestamp = s.startTime,
                sets = sets.size,
                bestSet = best,
                bestOneRm = oneRm(best),
                maxWeight = sets.maxOf { it.weight },
                volume = sets.sumOf { it.volume },
                totalReps = sets.sumOf { it.reps },
                maxReps = sets.maxOf { it.reps },
                maxDurationSeconds = sets.maxOf { it.durationSeconds },
                totalDurationSeconds = sets.sumOf { it.durationSeconds },
                avgRestSeconds = if (rests.isEmpty()) 0 else rests.sumOf { it.restSeconds } / rests.size,
            )
        }

    fun exerciseSets(exerciseId: Long): List<LoggedSet> =
        sessions.flatMap { s -> setsBySession[s.id].orEmpty().filter { it.exerciseId == exerciseId } }

    /** Heaviest weight lifted for at least N reps, for N in 1..[maxReps]. */
    fun repMaxes(exerciseId: Long, maxReps: Int = 12): List<RepMax> {
        val sets = exerciseSets(exerciseId).filter { it.reps > 0 }
        return (1..maxReps).mapNotNull { n ->
            sets.filter { it.reps >= n }
                .maxWithOrNull(compareBy<LoggedSet> { it.weight }.thenByDescending { -it.timestamp })
                ?.let { RepMax(n, it.weight, it.reps, it.timestamp) }
        }
    }

    /**
     * Every session in which the estimated 1RM of [exerciseId] improved (first entry is the baseline, previous = null).
     * Several improvements within one session count once, as the session's best set against the prior best.
     */
    fun oneRmPrTimeline(exerciseId: Long): List<PrEvent> {
        val ex = exercises[exerciseId] ?: return emptyList()
        val out = mutableListOf<PrEvent>()
        var best: Double? = null
        var bestBeforeSession: Double? = null
        var session: Long? = null
        for (set in exerciseSets(exerciseId)) {
            if (set.reps <= 0) continue
            if (set.sessionId != session) {
                session = set.sessionId
                bestBeforeSession = best
            }
            val v = oneRm(set)
            if (best == null || v > best + 1e-9) {
                if (out.lastOrNull()?.set?.sessionId == set.sessionId) out.removeAt(out.lastIndex)
                out += PrEvent(ex, set, v, bestBeforeSession, set.timestamp)
                best = v
            }
        }
        return out
    }

    /** Most recent 1RM personal records across all exercises (baselines excluded). */
    fun recentPrs(from: Long? = null, to: Long? = null, limit: Int = 20): List<PrEvent> =
        exercises.keys.flatMap { oneRmPrTimeline(it) }
            .filter { it.previous != null && (from == null || it.timestamp >= from) && (to == null || it.timestamp < to) }
            .sortedByDescending { it.timestamp }
            .take(limit)

    fun bestOneRmPerExercise(from: Long? = null, to: Long? = null): List<ExerciseBest> =
        setsOf(sessionsIn(from, to)).filter { it.reps > 0 && it.weight > 0 }
            .groupBy { it.exerciseId }
            .mapNotNull { (exId, sets) ->
                val ex = exercises[exId]?.takeIf { it.type == ExerciseType.WEIGHT_REPS } ?: return@mapNotNull null
                val best = sets.maxBy { oneRm(it) }
                ExerciseBest(ex, oneRm(best), best)
            }
            .sortedByDescending { it.oneRm }
}
