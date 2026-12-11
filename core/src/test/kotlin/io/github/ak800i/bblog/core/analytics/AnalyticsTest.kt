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
}
