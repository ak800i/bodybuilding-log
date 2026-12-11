package io.github.ak800i.bblog.core.legacy

import io.github.ak800i.bblog.core.model.DefaultBodyParts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class LegacyCsvParserTest {
    private val zone: ZoneId = ZoneOffset.UTC

    private val sample = "\"Date\",\"Exercise\",\"Set #\",\"Weight\",\"Reps\",\"Rest\",\"Routine\"\n" +
        "\"2020-06-01\",\"barbell bench press\",\"1\",\"60.0\",\"10\",\"90\",\"home push\"\n" +
        "\"2020-06-01\",\"barbell bench press\",\"2\",\"62.5\",\"8\",\"120\",\"home push\"\n" +
        "\"2020-06-01\",\"dip\",\"1\",\"0.0\",\"12\",\"60\",\"home push\"\n" +
        "\"2020-06-03\",\"barbell bench press\",\"1\",\"65.0\",\"6\",\"0\",\"\"\n"

    @Test
    fun groupsRowsIntoSessionsByDateAndRoutine() {
        val result = LegacyCsvParser.parse(sample, zone)
        val b = result.bundle
        assertEquals(2, b.sessions.size)
        assertEquals(2, b.exercises.size)
        assertEquals(4, b.sets.size)
        assertEquals(0, result.skippedRows)
        val push = b.sessions.first { it.title == "home push" }
        assertEquals(LocalDate.of(2020, 6, 1), java.time.Instant.ofEpochMilli(push.startTime).atZone(zone).toLocalDate())
        val pushSets = b.sets.filter { it.sessionId == push.id }
        assertEquals(listOf(60.0, 62.5, 0.0), pushSets.map { it.weight })
        assertEquals(listOf(10, 8, 12), pushSets.map { it.reps })
        assertEquals(listOf(1, 2, 1), pushSets.map { it.setNumber })
        assertEquals(listOf(90, 120, 60), pushSets.map { it.restSeconds })
        assertTrue(pushSets.zipWithNext().all { (a, c) -> a.timestamp <= c.timestamp })
        val dynamic = b.sessions.first { it.id != push.id }
        assertEquals(null, dynamic.routineId)
        assertEquals(LegacyCsvParser.DYNAMIC_TITLE, dynamic.title)
    }

    @Test
    fun createsRoutinesFromRoutineNamesAndOtherBodyPart() {
        val b = LegacyCsvParser.parse(sample, zone).bundle
        assertEquals(listOf("home push"), b.routines.map { it.name })
        val routineId = b.routines.single().id
        assertEquals(routineId, b.sessions.first { it.title == "home push" }.routineId)
        assertEquals(2, b.routineExercises.count { it.routineId == routineId })
        assertTrue(b.exercises.all { it.bodyPartId == DefaultBodyParts.OTHER_ID })
        assertEquals(DefaultBodyParts.all, b.bodyParts)
        assertEquals(3, b.sessionExercises.size)
    }

    @Test
    fun handlesQuotesCommasNewlinesCrlfBomAndLocalisedHeader() {
        val text = "\uFEFF\"Datum\",\"Übung\",\"Satz\",\"Gewicht\",\"Wdh\",\"Pause\",\"Routine\"\r\n" +
            "\"2021-01-02\",\"curl, \"\"EZ\"\" bar\",\"1\",\"20,5\",\"10\",\"60\",\"arms\nday\"\r\n"
        val b = LegacyCsvParser.parse(text, zone).bundle
        assertEquals("curl, \"EZ\" bar", b.exercises.single().name)
        assertEquals(20.5, b.sets.single().weight, 1e-9)
        assertEquals("arms\nday", b.sessions.single().title)
    }

    @Test
    fun acceptsSemicolonSeparatedAndUnquoted() {
        val text = "Date;Exercise;Set #;Weight;Reps;Rest;Routine\n2021-01-02;squat;1;100.0;5;180;legs\n"
        val b = LegacyCsvParser.parse(text, zone).bundle
        assertEquals("squat", b.exercises.single().name)
        assertEquals(100.0, b.sets.single().weight, 1e-9)
    }

    @Test
    fun skipsMalformedRowsAndCountsThem() {
        val text = sample + "\"bad\",\"row\"\n\"2020-13-45\",\"x\",\"1\",\"1\",\"1\",\"1\",\"\"\n"
        val result = LegacyCsvParser.parse(text, zone)
        assertEquals(2, result.skippedRows)
        assertEquals(4, result.bundle.sets.size)
    }

    @Test
    fun rejectsFilesWithoutAnyValidRow() {
        assertThrows(LegacyFormatException::class.java) { LegacyCsvParser.parse("hello\nworld", zone) }
    }

    @Test
    fun negativeWeightsAndMissingRoutineColumnAreFine() {
        val text = "\"2020-06-01\",\"assisted pullup\",\"1\",\"-20.0\",\"8\",\"60\"\n"
        val b = LegacyCsvParser.parse(text, zone).bundle
        assertEquals(-20.0, b.sets.single().weight, 1e-9)
        assertEquals(LegacyCsvParser.DYNAMIC_TITLE, b.sessions.single().title)
    }
}
