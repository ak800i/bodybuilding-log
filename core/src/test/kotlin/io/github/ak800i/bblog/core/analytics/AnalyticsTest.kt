package io.github.ak800i.bblog.core.analytics

import io.github.ak800i.bblog.core.HistoryBuilder
import io.github.ak800i.bblog.core.OneRmFormula
import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bblog.core.t
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class AnalyticsTest {
    private val h = HistoryBuilder()
    private val mon = LocalDate.of(2024, 1, 1) // Monday

    private fun sample(): DataBundle {
        h.session(mon, 60, null, "A", t(1, 100.0, 5), t(1, 100.0, 5), t(2, 120.0, 5))
        h.session(mon.plusDays(2), 30, null, "B", t(1, 105.0, 3), t(3, 0.0, 10))
        h.session(mon.plusDays(14), 45, null, "C", t(1, 110.0, 2), t(4, 0.0, 60))
        return h.build()
    }

    private fun analytics(b: DataBundle, warm: Boolean = false) = Analytics(b, h.zone, OneRmFormula.OCONNER, excludeWarmups = warm)

    @Test
    fun overviewTotals() {
        val o = analytics(sample()).overview(now = h.millis(mon.plusDays(16)))
        assertEquals(3, o.workouts)
        assertEquals(135 * 60L, o.totalDurationSeconds)
        assertEquals(45 * 60L, o.avgDurationSeconds)
        assertEquals(500.0 + 500.0 + 600.0 + 315.0 + 220.0, o.totalVolume, 1e-9)
        assertEquals(7, o.totalSets)
        assertEquals(5 + 5 + 5 + 3 + 10 + 2, o.totalReps)
        assertEquals(3, o.activeDays)
        assertEquals(1, o.currentStreakWeeks)
        assertEquals(1, o.longestStreakWeeks)
        assertEquals(90, o.avgRestSeconds)
        assertEquals(h.millis(mon), o.firstWorkout)
    }

    @Test
    fun overviewRespectsPeriod() {
        val o = analytics(sample()).overview(from = h.millis(mon.plusDays(1)), to = null, now = h.millis(mon.plusDays(16)))
        assertEquals(2, o.workouts)
    }

    @Test
    fun emptyHistoryIsAllZeros() {
        val a = analytics(DataBundle())
        val o = a.overview(now = 0)
        assertEquals(0, o.workouts)
        assertEquals(0.0, o.workoutsPerWeek, 0.0)
        assertEquals(0L, o.avgDurationSeconds)
        assertEquals(0.0, o.avgVolumePerMinute, 0.0)
        assertNull(o.firstWorkout)
        assertTrue(a.weekly(null, null).isEmpty())
        assertTrue(a.bodyPartDistribution().isEmpty())
        assertTrue(a.exerciseSessions(1).isEmpty())
        assertTrue(a.repMaxes(1).isEmpty())
    }

    @Test
    fun weeklySeriesFillsGaps() {
        val weeks = analytics(sample()).weekly(null, null)
        assertEquals(3, weeks.size)
        assertEquals(listOf(2, 0, 1), weeks.map { it.workouts })
        assertEquals(mon, weeks.first().periodStart)
        assertEquals(1600.0 + 315.0, weeks.first().volume, 1e-9)
    }

    @Test
    fun monthlySeries() {
        val months = analytics(sample()).monthly(null, null)
        assertEquals(1, months.size)
        assertEquals(3, months.single().workouts)
    }

    @Test
    fun streaksCountConsecutiveWeeks() {
        val b = HistoryBuilder()
        listOf(0L, 7, 14, 35, 42).forEach { b.session(mon.plusDays(it), 30, null, "x", t(1, 50.0, 5)) }
        val o = Analytics(b.build(), b.zone, OneRmFormula.OCONNER).overview(now = b.millis(mon.plusDays(50)))
        assertEquals(3, o.longestStreakWeeks)
        assertEquals(2, o.currentStreakWeeks) // current week (day 49..55) empty yet does not break the streak
        val later = Analytics(b.build(), b.zone, OneRmFormula.OCONNER).overview(now = b.millis(mon.plusDays(63)))
        assertEquals(0, later.currentStreakWeeks)
    }

    @Test
    fun distributionsAndHeatmap() {
        val a = analytics(sample())
        val bp = a.bodyPartDistribution()
        assertEquals("Chest", bp.first().bodyPart.name)
        assertEquals(4, bp.first().sets)
        assertEquals(1.0, bp.sumOf { it.setShare }, 1e-9)
        val dow = a.dayOfWeekDistribution()
        assertEquals(2, dow[DayOfWeek.MONDAY])
        assertEquals(1, dow[DayOfWeek.WEDNESDAY])
        assertEquals(mapOf(mon to 1, mon.plusDays(2) to 1, mon.plusDays(14) to 1), a.trainingDays())
        val top = a.topExercises(limit = 2)
        assertEquals(listOf(1L, 2L), top.map { it.exercise.id })
        assertEquals(3, top.first().sessions)
    }

    @Test
    fun perExerciseSessionStats() {
        val a = analytics(sample())
        val stats = a.exerciseSessions(1)
        assertEquals(3, stats.size)
        val first = stats.first()
        assertEquals(100.0 * 1.125, first.bestOneRm, 1e-9)
        assertEquals(100.0, first.maxWeight, 0.0)
        assertEquals(1000.0, first.volume, 1e-9)
        assertEquals(10, first.totalReps)
        assertEquals(2, first.sets)
        val plank = a.exerciseSessions(4).single()
        assertEquals(60, plank.maxDurationSeconds)
    }

    @Test
    fun repMaxTableUsesBestWeightForAtLeastNReps() {
        val rm = analytics(sample()).repMaxes(1, maxReps = 6).associate { it.reps to it.weight }
        assertEquals(110.0, rm[1]!!, 0.0)
        assertEquals(110.0, rm[2]!!, 0.0)
        assertEquals(105.0, rm[3]!!, 0.0)
        assertEquals(100.0, rm[5]!!, 0.0)
        assertNull(rm[6])
    }

    @Test
    fun prTimelineOnlyContainsImprovements() {
        val prs = analytics(sample()).oneRmPrTimeline(1)
        assertEquals(listOf(112.5, 112.875, 115.5), prs.map { it.value })
        val b = HistoryBuilder()
        b.session(mon, 30, null, "x", t(1, 100.0, 5))
        b.session(mon.plusDays(1), 30, null, "x", t(1, 90.0, 5))
        b.session(mon.plusDays(2), 30, null, "x", t(1, 101.0, 5))
        val prs2 = Analytics(b.build(), b.zone, OneRmFormula.OCONNER).oneRmPrTimeline(1)
        assertEquals(listOf(100.0, 101.0), prs2.map { it.set.weight })
    }

    @Test
    fun severalPrsInOneSessionCountOnce() {
        val b = HistoryBuilder()
        b.session(mon, 30, null, "x", t(1, 100.0, 5))
        b.session(mon.plusDays(2), 30, null, "x", t(1, 100.0, 6), t(1, 100.0, 8), t(1, 90.0, 5))
        val prs = Analytics(b.build(), b.zone, OneRmFormula.OCONNER).oneRmPrTimeline(1)
        assertEquals(listOf(5, 8), prs.map { it.set.reps })
        assertEquals(112.5, prs.last().previous!!, 1e-9)
        assertEquals(1, Analytics(b.build(), b.zone, OneRmFormula.OCONNER).recentPrs().size)
    }

    @Test
    fun warmupSetsExcludedWhenEnabled() {
        val b = HistoryBuilder()
        b.session(mon, 30, null, "x", t(1, 40.0, 10), difficulty = 0)
        b.session(mon.plusDays(1), 30, null, "y", t(1, 100.0, 5))
        val a = Analytics(b.build(), b.zone, OneRmFormula.OCONNER, excludeWarmups = true)
        assertEquals(500.0, a.overview(now = b.millis(mon.plusDays(2))).totalVolume, 1e-9)
        assertEquals(1, a.exerciseSessions(1).size)
        assertEquals(2, a.overview(now = b.millis(mon.plusDays(2))).workouts)
    }

    @Test
    fun intensityAndRecordsList() {
        val a = analytics(sample())
        val o = a.overview(now = h.millis(mon.plusDays(16)))
        assertEquals(o.totalVolume / 135.0, o.avgVolumePerMinute, 1e-9)
        val best = a.bestOneRmPerExercise()
        assertEquals(115.5, best.first { it.exercise.id == 1L }.oneRm, 1e-9)
    }
    @Test
    fun routineDurationMinMaxAvgIgnoresUntimedSessions() {
        h.session(mon, 50, 7, "Push", t(1, 100.0, 5))
        val shortest = h.session(mon.plusDays(2), 40, 7, "Push", t(1, 100.0, 5))
        h.session(mon.plusDays(3), 30, 8, "Legs", t(2, 100.0, 5))
        h.session(mon.plusDays(4), 0, 7, "Push", t(1, 100.0, 5))
        val longest = h.session(mon.plusDays(6), 60, 7, "Push", t(1, 100.0, 5))
        val r = analytics(h.build()).routineStats(7)!!
        assertEquals(4, r.workouts)
        val d = r.duration!!
        assertEquals(3, d.count)
        assertEquals(50 * 60L, d.avgSeconds)
        assertEquals(50 * 60L, d.medianSeconds)
        assertEquals(40 * 60L, d.minSeconds)
        assertEquals(60 * 60L, d.maxSeconds)
        assertEquals(shortest, d.shortest.sessionId)
        assertEquals(longest, d.longest.sessionId)
    }

    @Test
    fun routineRecentDurationUsesLastFiveAndMedianOfEvenCount() {
        listOf(10L, 20, 30, 40, 50, 60).forEachIndexed { i, m -> h.session(mon.plusDays(i.toLong()), m, 7, "Push", t(1, 100.0, 5)) }
        val d = analytics(h.build()).routineStats(7)!!.duration!!
        assertEquals(40 * 60L, d.recentAvgSeconds)
        assertEquals(35 * 60L, d.medianSeconds)
        assertEquals(35 * 60L, d.avgSeconds)
    }

    @Test
    fun routineVolumeSetsAndFrequency() {
        h.session(mon, 60, 7, "Push", t(1, 100.0, 5), t(1, 100.0, 5))
        val best = h.session(mon.plusDays(2), 60, 7, "Push", t(1, 100.0, 10), t(1, 100.0, 10), t(1, 100.0, 10))
        val last = h.session(mon.plusDays(6), 60, 7, "Push", t(1, 100.0, 4))
        val r = analytics(h.build()).routineStats(7)!!
        assertEquals((1000.0 + 3000.0 + 400.0) / 3, r.avgVolume, 1e-9)
        assertEquals(best, r.bestVolume.sessionId)
        assertEquals(last, r.last.sessionId)
        assertEquals(h.millis(mon), r.first.timestamp)
        assertEquals(2.0, r.avgSets, 1e-9)
        assertEquals(3.0, r.avgDaysBetween!!, 1e-9)
        assertEquals(listOf(1L, best, last), r.sessions.map { it.sessionId })
    }

    @Test
    fun routineStatsRespectPeriodAndUnknownRoutine() {
        h.session(mon, 90, 7, "Push", t(1, 100.0, 5))
        h.session(mon.plusDays(10), 30, 7, "Push", t(1, 100.0, 5))
        val a = analytics(h.build())
        val r = a.routineStats(7, from = h.millis(mon.plusDays(1)))!!
        assertEquals(1, r.workouts)
        assertEquals(30 * 60L, r.duration!!.maxSeconds)
        assertNull(r.avgDaysBetween)
        assertNull(a.routineStats(99))
        assertNull(a.routineStats(7, from = h.millis(mon.plusDays(20))))
    }

    @Test
    fun allRoutineStatsSkipsFreeWorkoutsAndSortsByCount() {
        h.session(mon, 60, 8, "Legs", t(2, 100.0, 5))
        h.session(mon.plusDays(1), 60, 7, "Push", t(1, 100.0, 5))
        h.session(mon.plusDays(2), 60, 7, "Push", t(1, 100.0, 5))
        h.session(mon.plusDays(3), 60, null, "Free", t(1, 100.0, 5))
        val all = analytics(h.build()).allRoutineStats()
        assertEquals(listOf(7L, 8L), all.map { it.routineId })
        assertEquals(listOf(2, 1), all.map { it.workouts })
    }

    @Test
    fun durationsOverCutoffAreLeftOutOfDurationStats() {
        h.session(mon, 60, 7, "Push", t(1, 100.0, 5))
        val forgotten = h.session(mon.plusDays(2), 11 * 60, 7, "Push", t(1, 100.0, 5))
        h.session(mon.plusDays(4), 5 * 60, 7, "Push", t(1, 100.0, 5))
        val b = h.build()
        val a = Analytics(b, h.zone, OneRmFormula.OCONNER, maxDurationSeconds = 5 * 3600L)

        val o = a.overview(now = h.millis(mon.plusDays(5)))
        assertEquals(3, o.workouts)
        assertEquals(360 * 60L, o.totalDurationSeconds)
        assertEquals(180 * 60L, o.avgDurationSeconds)
        assertEquals(1, o.ignoredDurations)
        assertEquals(1000.0 / 360.0, o.avgVolumePerMinute, 1e-9)
        assertEquals(360 * 60L, a.weekly(null, null).sumOf { it.durationSeconds })

        val r = a.routineStats(7)!!
        assertEquals(3, r.workouts)
        assertEquals(1, r.ignoredDurations)
        assertEquals(2, r.duration!!.count)
        assertEquals(5 * 3600L, r.duration!!.maxSeconds)
        val p = r.sessions.first { it.sessionId == forgotten }
        assertEquals(0L, p.durationSeconds)
        assertEquals(11 * 3600L, p.ignoredDurationSeconds)
        assertEquals(0.0, p.volumePerMinute, 1e-9)
        assertEquals(0L, a.sessionSeries().first { it.sessionId == forgotten }.durationSeconds)

        val uncapped = analytics(b)
        assertEquals(0, uncapped.overview().ignoredDurations)
        assertEquals(11 * 3600L, uncapped.routineStats(7)!!.duration!!.maxSeconds)
    }

    @Test
    fun routineWithOnlyOverlongWorkoutsHasNoDurationStats() {
        h.session(mon, 10 * 60, 7, "Push", t(1, 100.0, 5))
        val r = Analytics(h.build(), h.zone, OneRmFormula.OCONNER, maxDurationSeconds = 5 * 3600L).routineStats(7)!!
        assertEquals(1, r.workouts)
        assertNull(r.duration)
        assertEquals(1, r.ignoredDurations)
    }

    @Test
    fun lastTrainedByBodyPart() {
        h.session(mon, 60, null, "A", t(1, 100.0, 5), t(2, 100.0, 5))
        h.session(mon.plusDays(3), 60, null, "B", t(1, 100.0, 5))
        val last = analytics(h.build()).lastTrainedByBodyPart()
        assertEquals(h.millis(mon.plusDays(3)), last[1L])
        assertEquals(h.millis(mon), last[6L])
        assertNull(last[2L])
    }
}
