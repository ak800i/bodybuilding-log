package io.github.ak800i.bblog.core.data

import io.github.ak800i.bblog.core.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BundleMergerTest {
    private val existing = DataBundle(
        bodyParts = DefaultBodyParts.all,
        exercises = listOf(Exercise(1, "Bench Press", 1), Exercise(2, "Squat", 6)),
        routines = listOf(Routine(1, "Push")),
        routineExercises = listOf(RoutineExercise(1, 1, 1, 0)),
        sessions = listOf(Session(1, 1, "Push", 1000L, 60)),
        sessionExercises = listOf(SessionExercise(1, 1, 1, 0)),
        sets = listOf(LoggedSet(1, 1, 1, 1, 50.0, 5, timestamp = 1001L)),
        measurements = listOf(Measurement(1, MeasurementType.WEIGHT, 5000L, 80.0)),
    )

    private val incoming = DataBundle(
        bodyParts = listOf(BodyPart(1, "chest", 0xFF000000), BodyPart(9, "Glutes", 0xFF111111)),
        exercises = listOf(Exercise(1, " bench press ", 1), Exercise(2, "Hip thrust", 9)),
        routines = listOf(Routine(1, "push"), Routine(2, "Legs")),
        routineExercises = listOf(RoutineExercise(1, 1, 2, 0), RoutineExercise(2, 2, 2, 0)),
        sessions = listOf(Session(1, 1, "Push", 1000L, 60), Session(2, 2, "Legs", 9000L, 60)),
        sessionExercises = listOf(SessionExercise(1, 1, 1, 0), SessionExercise(2, 2, 2, 0)),
        sets = listOf(LoggedSet(1, 1, 1, 1, 50.0, 5, timestamp = 1001L), LoggedSet(2, 2, 2, 1, 100.0, 8, timestamp = 9001L)),
        measurements = listOf(Measurement(1, MeasurementType.WEIGHT, 5000L, 80.0), Measurement(2, MeasurementType.WEIGHT, 6000L, 79.0)),
    )

    @Test
    fun mergesByNameAndRemapsIds() {
        val m = BundleMerger.merge(existing, incoming)
        assertEquals(9, m.bodyParts.size)
        val glutes = m.bodyParts.single { it.name == "Glutes" }
        assertTrue(glutes.id > 8)
        assertEquals(3, m.exercises.size)
        val hip = m.exercises.single { it.name == "Hip thrust" }
        assertEquals(glutes.id, hip.bodyPartId)
        assertEquals(2, m.routines.size) // "push" matches "Push"
        val legs = m.routines.single { it.name == "Legs" }
        assertEquals(listOf(hip.id), m.routineExercises.filter { it.routineId == legs.id }.map { it.exerciseId })
        assertEquals(1, m.routineExercises.count { it.routineId == 1L }) // existing routine untouched
        assertEquals(2, m.sessions.size) // duplicate session skipped
        val newSession = m.sessions.single { it.title == "Legs" }
        assertEquals(legs.id, newSession.routineId)
        assertEquals(listOf(hip.id), m.sets.filter { it.sessionId == newSession.id }.map { it.exerciseId })
        assertEquals(2, m.sessionExercises.size)
        assertEquals(2, m.measurements.size)
        assertEquals(m.sets.size, m.sets.map { it.id }.distinct().size)
    }

    @Test
    fun mergingIntoEmptyKeepsEverything() {
        val m = BundleMerger.merge(DataBundle(), incoming)
        assertEquals(incoming.sets.size, m.sets.size)
        assertEquals(incoming.sessions.size, m.sessions.size)
        assertEquals(incoming.exercises.size, m.exercises.size)
    }

    @Test
    fun convertsWeights() {
        val c = UnitConversion.convertWeights(existing, UnitConversion.KG_TO_LB)
        assertEquals(50.0 * 2.20462262, c.sets.single().weight, 1e-3)
        assertEquals(80.0 * 2.20462262, c.measurements.single().value, 1e-3)
    }
}
