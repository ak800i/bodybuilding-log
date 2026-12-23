package io.github.ak800i.bblog.core.backup

import io.github.ak800i.bblog.core.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class JsonBackupTest {
    private val bundle = DataBundle(
        bodyParts = DefaultBodyParts.all,
        exercises = listOf(Exercise(1, "Bench \"press\"", 1, ExerciseType.WEIGHT_REPS)),
        routines = listOf(Routine(1, "Push", reuseRest = true)),
        routineExercises = listOf(RoutineExercise(1, 1, 1, 0, 90, "slow", 3)),
        sessions = listOf(Session(1, 1, "Push", 1_600_000_000_000, 3600)),
        sessionExercises = listOf(SessionExercise(1, 1, 1, 0)),
        sets = listOf(LoggedSet(1, 1, 1, 1, 82.5, 8, timestamp = 1_600_000_100_000, difficulty = 3)),
        measurements = listOf(Measurement(1, MeasurementType.BICEPS, 1_600_000_000_000, 40.0, 39.5)),
    )

    @Test
    fun roundTrip() {
        val json = JsonBackup.encode(bundle, exportedAt = 123L)
        assertEquals(bundle, JsonBackup.decode(json))
    }

    @Test
    fun ignoresUnknownFieldsFromNewerVersions() {
        val json = JsonBackup.encode(bundle, exportedAt = 1L).replace("\"reuseRest\"", "\"futureField\":1,\"reuseRest\"")
        assertEquals(bundle, JsonBackup.decode(json))
    }

    @Test
    fun skippedExerciseAndReasonSurviveRoundTripAndOldBackupsReadAsNotSkipped() {
        val skipped = bundle.copy(sessionExercises = listOf(SessionExercise(1, 1, 1, 0, skipReason = "shoulder hurts"), SessionExercise(2, 1, 1, 1, skipReason = "")))
        assertEquals(skipped, JsonBackup.decode(JsonBackup.encode(skipped, exportedAt = 1L)))

        val old = JsonBackup.encode(bundle, exportedAt = 1L).replace(",\"skipReason\":null", "")
        assertEquals(null, JsonBackup.decode(old).sessionExercises.single().skipReason)
    }

    @Test
    fun rejectsForeignJson() {
        assertThrows(InvalidBackupException::class.java) { JsonBackup.decode("{\"hello\":1}") }
        assertThrows(InvalidBackupException::class.java) { JsonBackup.decode("not json") }
    }
}
