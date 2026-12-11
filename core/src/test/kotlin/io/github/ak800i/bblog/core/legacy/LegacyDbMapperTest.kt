package io.github.ak800i.bblog.core.legacy

import io.github.ak800i.bblog.core.model.DefaultBodyParts
import io.github.ak800i.bblog.core.model.MeasurementType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.time.ZoneOffset

class LegacyDbMapperTest {
    private fun db(vararg sql: String): Connection {
        val f = File.createTempFile("legacy", ".db").apply { deleteOnExit() }
        val c = DriverManager.getConnection("jdbc:sqlite:${f.absolutePath}")
        c.createStatement().use { st -> sql.forEach { st.executeUpdate(it) } }
        return c
    }

    private val fullSchema = arrayOf(
        "CREATE TABLE body_parts (_id INTEGER PRIMARY KEY, name VARCHAR, color VARCHAR)",
        "CREATE TABLE routines (_id INTEGER PRIMARY KEY AUTOINCREMENT, name VARCHAR, reuse_rest INTEGER)",
        "CREATE TABLE exercises (_id INTEGER PRIMARY KEY AUTOINCREMENT, body_part_id INTEGER, name VARCHAR)",
        "CREATE TABLE routine_exercises (_id INTEGER PRIMARY KEY AUTOINCREMENT, routine_id INTEGER, exercise_id INTEGER, rest_time INTEGER, order_id INTEGER, superset_id INTEGER, comment VARCHAR)",
        "CREATE TABLE logged_sets (_id INTEGER PRIMARY KEY AUTOINCREMENT, exercise_id INTEGER, routine_id INTEGER, order_id INTEGER, weight REAL, reps INTEGER, rest_after INTEGER, timestamp INTEGER, onerm REAL, notes VARCHAR, training_session_id INTEGER, difficulty INTEGER, superset_id INTEGER)",
        "CREATE TABLE best_logged_sets (_id INTEGER PRIMARY KEY, logged_set_id INTEGER, timestamp INTEGER)",
        "CREATE TABLE training_sessions (_id INTEGER PRIMARY KEY AUTOINCREMENT, duration INTEGER, startTimestamp INTEGER, isFinished INTEGER, isComplete INTEGER, routineId INTEGER, totalWeight REAL)",
        "CREATE TABLE measurements (_id INTEGER PRIMARY KEY, type INTEGER, measureTimestamp INTEGER, sizeRight REAL, sizeLeft REAL)",
        "CREATE TABLE training_session_exercises (_id INTEGER PRIMARY KEY AUTOINCREMENT, exerciseId INTEGER, trainingSessionId INTEGER, orderId INTEGER, superset_id INTEGER, comment VARCHAR, isCurrent INTEGER DEFAULT 0)",
        "CREATE TABLE supersets(_id INTEGER PRIMARY KEY AUTOINCREMENT, routine_id INTEGER NOT NULL)",
    )

    @Test
    fun mapsCurrentSchema() {
        val c = db(
            *fullSchema,
            "INSERT INTO body_parts VALUES (1,'Chest','8D2B16'),(8,'Other','B4C71F'),(9,'Glutes','112233')",
            "INSERT INTO exercises VALUES (1,1,'bench press'),(2,9,'hip thrust')",
            "INSERT INTO routines VALUES (3,'home push',1)",
            "INSERT INTO supersets VALUES (7,3)",
            "INSERT INTO routine_exercises VALUES (1,3,2,90,2,7,'slow'),(2,3,1,120,1,7,NULL)",
            "INSERT INTO training_sessions VALUES (5,2825,1591000000,1,1,3,1000.0)",
            "INSERT INTO training_session_exercises VALUES (1,1,5,1,7,'felt good',0),(2,2,5,2,7,NULL,1)",
            "INSERT INTO logged_sets VALUES (10,1,3,1,60.0,10,90,1591000100,75.0,'easy',5,2,7)",
            "INSERT INTO logged_sets VALUES (11,1,3,2,62.5,8,0,1591000300,75.0,NULL,5,NULL,7)",
            "INSERT INTO logged_sets VALUES (12,2,3,1,-10.0,12,60,1591000400,0,NULL,5,9,7)",
            "INSERT INTO measurements VALUES (1,1,1591000000,80.5,0),(2,4,1591000000,40.0,39.5),(3,99,1591000000,1,1)",
        )
        val b = LegacyDbMapper.map(JdbcRowSource(c), ZoneOffset.UTC).bundle

        assertEquals(listOf("Chest", "Other", "Glutes"), b.bodyParts.map { it.name })
        assertEquals(0xFF8D2B16, b.bodyParts.first().color)
        assertEquals(listOf("bench press", "hip thrust"), b.exercises.map { it.name })
        assertEquals(9L, b.exercises[1].bodyPartId)

        val routine = b.routines.single()
        assertEquals("home push", routine.name)
        assertTrue(routine.reuseRest)
        assertEquals(listOf(1L, 2L), b.routineExercises.sortedBy { it.position }.map { it.exerciseId })
        assertEquals(listOf(120, 90), b.routineExercises.sortedBy { it.position }.map { it.restSeconds })
        assertTrue(b.routineExercises.all { it.supersetGroup == 7L })
        assertEquals("slow", b.routineExercises.first { it.exerciseId == 2L }.comment)

        val s = b.sessions.single()
        assertEquals(1_591_000_000_000L, s.startTime)
        assertEquals(2825L, s.durationSeconds)
        assertEquals("home push", s.title)
        assertEquals(3L, s.routineId)
        assertTrue(s.finished)
        assertEquals(listOf(1L, 2L), b.sessionExercises.sortedBy { it.position }.map { it.exerciseId })
        assertEquals("felt good", b.sessionExercises.first { it.exerciseId == 1L }.comment)

        assertEquals(3, b.sets.size)
        val first = b.sets.first { it.id == 10L }
        assertEquals(1_591_000_100_000L, first.timestamp)
        assertEquals(60.0, first.weight, 0.0)
        assertEquals(10, first.reps)
        assertEquals(90, first.restSeconds)
        assertEquals(2, first.difficulty)
        assertEquals("easy", first.notes)
        assertEquals(0, b.sets.first { it.id == 11L }.difficulty)
        assertEquals(5, b.sets.first { it.id == 12L }.difficulty)
        assertEquals(-10.0, b.sets.first { it.id == 12L }.weight, 0.0)

        assertEquals(2, b.measurements.size)
        val weight = b.measurements.first { it.type == MeasurementType.WEIGHT }
        assertEquals(80.5, weight.value, 0.0)
        assertNull(weight.valueLeft)
        val biceps = b.measurements.first { it.type == MeasurementType.BICEPS }
        assertEquals(40.0, biceps.value, 0.0)
        assertEquals(39.5, biceps.valueLeft!!, 0.0)
    }

    @Test
    fun mapsOldSchemaWithoutSessionsAndMissingColumns() {
        val c = db(
            "CREATE TABLE body_parts (_id INTEGER PRIMARY KEY, name VARCHAR)",
            "CREATE TABLE routines (_id INTEGER PRIMARY KEY, name VARCHAR)",
            "CREATE TABLE exercises (_id INTEGER PRIMARY KEY, body_part_id INTEGER, name VARCHAR)",
            "CREATE TABLE routine_exercises (_id INTEGER PRIMARY KEY, routine_id INTEGER, exercise_id INTEGER, rest_time INTEGER, order_id INTEGER)",
            "CREATE TABLE logged_sets (_id INTEGER PRIMARY KEY, exercise_id INTEGER, routine_id INTEGER, order_id INTEGER, weight REAL, reps INTEGER, rest_after INTEGER, timestamp INTEGER)",
            "INSERT INTO body_parts VALUES (1,'Chest'),(2,'Back')",
            "INSERT INTO exercises VALUES (1,1,'bench'),(2,2,'row')",
            "INSERT INTO routines VALUES (1,'A')",
            "INSERT INTO routine_exercises VALUES (1,1,1,60,1)",
            // two different days, routine 1; one dynamic set on day 2
            "INSERT INTO logged_sets VALUES (1,1,1,1,50,10,60,86400*100+3600)",
            "INSERT INTO logged_sets VALUES (2,1,1,2,50,9,60,86400*100+3700)",
            "INSERT INTO logged_sets VALUES (3,2,1,1,40,10,60,86400*101+3600)",
            "INSERT INTO logged_sets VALUES (4,2,0,1,40,10,60,86400*101+7200)",
            // set of a deleted exercise
            "INSERT INTO logged_sets VALUES (5,42,1,1,10,10,0,86400*101+3700)",
        )
        val b = LegacyDbMapper.map(JdbcRowSource(c), ZoneOffset.UTC).bundle
        assertEquals(DefaultBodyParts.all.first().color, b.bodyParts.first { it.name == "Chest" }.color)
        assertTrue(b.bodyParts.any { it.id == DefaultBodyParts.OTHER_ID })
        assertEquals(3, b.sessions.size)
        assertEquals(5, b.sets.size)
        val placeholder = b.exercises.first { it.id == 42L }
        assertTrue(placeholder.name.contains("42"))
        assertEquals(DefaultBodyParts.OTHER_ID, placeholder.bodyPartId)
        val dynamic = b.sessions.single { it.routineId == null }
        assertEquals(1, b.sets.count { it.sessionId == dynamic.id })
        b.sessions.forEach { s -> assertTrue(b.sets.filter { it.sessionId == s.id }.all { it.timestamp >= s.startTime }) }
        assertTrue(b.sets.all { it.difficulty == 0 && it.notes == "" })
        assertTrue(b.sessions.all { it.durationSeconds > 0 })
    }

    @Test
    fun sessionsWithoutSetsAreDroppedAndDeletedRoutinesKeepData() {
        val c = db(
            *fullSchema,
            "INSERT INTO exercises VALUES (1,1,'bench')",
            "INSERT INTO training_sessions VALUES (1,100,1591000000,1,1,77,0),(2,0,1592000000,0,0,0,0)",
            "INSERT INTO logged_sets VALUES (1,1,77,1,60.0,10,90,1591000010,75.0,NULL,1,NULL,NULL)",
        )
        val b = LegacyDbMapper.map(JdbcRowSource(c), ZoneOffset.UTC).bundle
        val s = b.sessions.single()
        assertNull(s.routineId)
        assertEquals(LegacyDbMapper.DELETED_ROUTINE_TITLE, s.title)
        assertEquals(DefaultBodyParts.all.map { it.name }, b.bodyParts.map { it.name })
    }
}
