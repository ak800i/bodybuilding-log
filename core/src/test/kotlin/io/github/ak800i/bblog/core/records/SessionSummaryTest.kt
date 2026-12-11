package io.github.ak800i.bblog.core.records

import io.github.ak800i.bblog.core.HistoryBuilder
import io.github.ak800i.bblog.core.OneRmFormula
import io.github.ak800i.bblog.core.t
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SessionSummaryTest {
    private val d = LocalDate.of(2024, 3, 1)

    @Test
    fun totalsAndIntensity() {
        val h = HistoryBuilder()
        val id = h.session(d, 50, null, "A", t(1, 100.0, 5), t(2, 50.0, 10))
        val s = SessionSummarizer.summarize(h.build(), id, OneRmFormula.OCONNER)
        assertEquals(50 * 60L, s.durationSeconds)
        assertEquals(1000.0, s.volume, 1e-9)
        assertEquals(2, s.sets)
        assertEquals(15, s.reps)
        assertEquals(2, s.exercises)
        assertEquals(20.0, s.volumePerMinute, 1e-9)
        assertTrue(s.records.isEmpty()) // nothing to compare with
    }

    @Test
    fun allTimeRecords() {
        val h = HistoryBuilder()
        h.session(d, 50, null, "A", t(1, 100.0, 5), t(1, 100.0, 5))
        val id = h.session(d.plusDays(3), 50, null, "A", t(1, 105.0, 5), t(1, 100.0, 7))
        val r = SessionSummarizer.summarize(h.build(), id, OneRmFormula.OCONNER).records
        val kinds = r.map { it.kind }.toSet()
        assertTrue(RecordKind.BEST_ONE_RM in kinds)
        assertTrue(RecordKind.MAX_WEIGHT in kinds)
        assertTrue(RecordKind.VOLUME in kinds)
        val reps = r.single { it.kind == RecordKind.REPS_AT_WEIGHT }
        assertEquals(100.0, reps.weight!!, 0.0)
        assertEquals(2, reps.extraReps)
        assertTrue(r.all { it.scope == RecordScope.ALL_TIME })
        assertEquals(105.0 * 1.125, r.single { it.kind == RecordKind.BEST_ONE_RM }.value, 1e-9)
        assertEquals(112.5, r.single { it.kind == RecordKind.BEST_ONE_RM }.previous!!, 1e-9)
    }

    @Test
    fun pastYearRecordsWhenAllTimeNotBeaten() {
        val h = HistoryBuilder()
        h.session(d, 50, null, "A", t(1, 150.0, 5))
        h.session(d.plusDays(400), 50, null, "A", t(1, 100.0, 5))
        val id = h.session(d.plusDays(410), 50, null, "A", t(1, 110.0, 5))
        val r = SessionSummarizer.summarize(h.build(), id, OneRmFormula.OCONNER).records
        val oneRm = r.single { it.kind == RecordKind.BEST_ONE_RM }
        assertEquals(RecordScope.PAST_YEAR, oneRm.scope)
        assertEquals(112.5, oneRm.previous!!, 1e-9)
    }

    @Test
    fun repsOnlyAndTimedExercises() {
        val h = HistoryBuilder()
        h.session(d, 50, null, "A", t(3, 0.0, 10), t(4, 0.0, 60))
        val id = h.session(d.plusDays(1), 50, null, "A", t(3, 0.0, 12), t(4, 0.0, 90))
        val r = SessionSummarizer.summarize(h.build(), id, OneRmFormula.OCONNER).records
        assertEquals(setOf(RecordKind.MAX_REPS, RecordKind.MAX_DURATION), r.map { it.kind }.toSet())
    }

    @Test
    fun warmupsIgnoredWhenRequested() {
        val h = HistoryBuilder()
        h.session(d, 50, null, "A", t(1, 100.0, 5))
        val id = h.session(d.plusDays(1), 50, null, "A", t(1, 200.0, 5), difficulty = 0)
        val r = SessionSummarizer.summarize(h.build(), id, OneRmFormula.OCONNER, excludeWarmups = true)
        assertTrue(r.records.isEmpty())
        assertEquals(0.0, r.volume, 0.0)
    }
}
