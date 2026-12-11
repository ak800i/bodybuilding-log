package io.github.ak800i.bblog.core.csv

import io.github.ak800i.bblog.core.legacy.LegacyCsvParser
import io.github.ak800i.bblog.core.model.*
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class CsvExporterTest {
    private val zone = ZoneOffset.UTC
    private fun millis(y: Int, m: Int, d: Int, h: Int) = LocalDateTime.of(y, m, d, h, 0).toInstant(zone).toEpochMilli()

    private val bundle = DataBundle(
        bodyParts = DefaultBodyParts.all,
        exercises = listOf(Exercise(1, "bench, \"flat\"", 1), Exercise(2, "row", 2)),
        routines = listOf(Routine(5, "Upper")),
        sessions = listOf(Session(1, 5, "Upper", millis(2022, 3, 4, 10), 3600), Session(2, null, "Free", millis(2022, 3, 6, 18), 1800)),
        sets = listOf(
            LoggedSet(1, 1, 1, 1, 80.0, 8, restSeconds = 120, timestamp = millis(2022, 3, 4, 10) + 1),
            LoggedSet(2, 1, 1, 2, 82.5, 6, restSeconds = 150, timestamp = millis(2022, 3, 4, 10) + 2),
            LoggedSet(3, 1, 2, 1, 60.0, 10, restSeconds = 90, timestamp = millis(2022, 3, 4, 10) + 3),
            LoggedSet(4, 2, 2, 1, 62.0, 10, restSeconds = 0, timestamp = millis(2022, 3, 6, 18) + 1),
        ),
    )

    @Test
    fun writesOriginalLayout() {
        val csv = CsvExporter.export(bundle, zone)
        val lines = csv.trimEnd('\n').split("\n")
        assertEquals("\"Date\",\"Exercise\",\"Set #\",\"Weight\",\"Reps\",\"Rest\",\"Routine\"", lines[0])
        assertEquals("\"2022-03-04\",\"bench, \"\"flat\"\"\",\"1\",\"80.0\",\"8\",\"120\",\"Upper\"", lines[1])
        assertEquals("\"2022-03-04\",\"bench, \"\"flat\"\"\",\"2\",\"82.5\",\"6\",\"150\",\"Upper\"", lines[2])
        assertEquals("\"2022-03-06\",\"row\",\"1\",\"62.0\",\"10\",\"0\",\"\"", lines[4])
        assertEquals(5, lines.size)
    }

    @Test
    fun roundTripsThroughLegacyParser() {
        val parsed = LegacyCsvParser.parse(CsvExporter.export(bundle, zone), zone).bundle
        assertEquals(bundle.sets.map { Triple(it.weight, it.reps, it.restSeconds) }, parsed.sets.map { Triple(it.weight, it.reps, it.restSeconds) })
        assertEquals(setOf("bench, \"flat\"", "row"), parsed.exercises.map { it.name }.toSet())
    }
}
