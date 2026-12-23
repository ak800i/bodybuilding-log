package io.github.ak800i.bodybuildinglog

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ak800i.bblog.core.model.*
import io.github.ak800i.bodybuildinglog.data.Repository
import io.github.ak800i.bodybuildinglog.data.db.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SessionEditingTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: Repository
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val original = DataBundle(
        exercises = (1L..4L).map { Exercise(it, "Exercise $it", 0) },
        sessions = listOf(Session(1, title = "History", startTime = 1000, durationSeconds = 60), Session(2, title = "Other", startTime = 5000)),
        sessionExercises = listOf(SessionExercise(1, 1, 1, 0, 5, "Pause"), SessionExercise(2, 1, 2, 1, 7), SessionExercise(3, 2, 1, 0)),
        sets = listOf(
            LoggedSet(1, 1, 1, 1, 40.0, 10, restSeconds = 90, timestamp = 1000, difficulty = 2, notes = "First", supersetGroup = 5),
            LoggedSet(2, 1, 1, 2, 50.0, 8, restSeconds = 120, timestamp = 2000, difficulty = 4, notes = "Second", supersetGroup = 5),
            LoggedSet(3, 1, 1, 3, 60.0, 6, timestamp = 3000, supersetGroup = 5),
            LoggedSet(4, 1, 2, 1, 20.0, 12, timestamp = 4000, supersetGroup = 7),
            LoggedSet(5, 2, 1, 1, 80.0, 4, timestamp = 5000),
        ),
    )

    @Before
    fun setUp() = runBlocking {
        db = AppDatabase.create(ApplicationProvider.getApplicationContext(), inMemory = true)
        repo = Repository(db, scope)
        repo.replaceAll(original)
    }

    @After
    fun tearDown() = runBlocking {
        scope.coroutineContext.job.cancelAndJoin()
        db.close()
    }

    @Test
    fun skippingStoresTheReasonAndLoggingASetClearsIt() = runBlocking {
        repo.setSkipped(2, 1, "  sore elbow ")
        assertEquals("sore elbow", repo.snapshot().sessionExercises.single { it.sessionId == 2L }.skipReason)

        repo.setSkipped(2, 1, null)
        assertEquals(null, repo.snapshot().sessionExercises.single { it.sessionId == 2L }.skipReason)

        repo.setSkipped(2, 1, "")
        assertTrue(repo.snapshot().sessionExercises.single { it.sessionId == 2L }.skipped)
        repo.logSet(2, 1, 60.0, 5, 0, 0, "")
        assertEquals(null, repo.snapshot().sessionExercises.single { it.sessionId == 2L }.skipReason)
    }

    @Test
    fun reorderingSetsChangesOnlyTheirNumbersAndRejectsForeignOrDuplicateIds() = runBlocking {
        repo.reorderSets(1, 1, listOf(3, 1, 2))
        val saved = repo.snapshot()
        val expected = original.sets.map {
            it.copy(setNumber = when (it.id) { 3L -> 1; 1L -> 2; 2L -> 3; else -> it.setNumber })
        }
        assertEquals(expected, saved.sets)
        assertEquals(original.sessions, saved.sessions)
        for (ids in listOf(listOf(1L, 1L, 2L), listOf(1L, 2L, 5L), listOf(1L, 2L))) {
            val failure = runCatching { repo.reorderSets(1, 1, ids) }.exceptionOrNull()
            assertTrue(failure is IllegalArgumentException)
            assertEquals(saved, repo.snapshot())
        }
    }

    @Test
    fun replacingAndReorderingExercisesPreservesSetsAndSessionMetadata() = runBlocking {
        repo.replaceSessionExercise(1, 1, 3)
        repo.reorderSessionExercises(1, listOf(2, 3))
        val saved = repo.snapshot()
        assertEquals(listOf(2L, 3L), saved.sessionExercises.filter { it.sessionId == 1L }.map { it.exerciseId })
        assertEquals("Pause", saved.sessionExercises.first { it.exerciseId == 3L }.comment)
        assertEquals(5L, saved.sessionExercises.first { it.exerciseId == 3L }.supersetGroup)
        assertEquals(original.sets.map { if (it.sessionId == 1L && it.exerciseId == 1L) it.copy(exerciseId = 3) else it }, saved.sets)
        assertEquals(original.sessions, saved.sessions)
        assertTrue(runCatching { repo.replaceSessionExercise(1, 3, 2) }.exceptionOrNull() is IllegalArgumentException)
        assertEquals(saved, repo.snapshot())
        repo.replaceSessionExercise(1, 3, 3)
        assertEquals(saved, repo.snapshot())
    }

    @Test
    fun movingOneSetToExistingOrNewExerciseKeepsValuesAndRenumbersBothGroups() = runBlocking {
        repo.moveSetToExercise(2, 2)
        var saved = repo.snapshot()
        assertEquals(original.sets[1].copy(exerciseId = 2, setNumber = 2, supersetGroup = 7), saved.sets.first { it.id == 2L })
        assertEquals(listOf(1, 2), saved.sets.filter { it.sessionId == 1L && it.exerciseId == 1L }.map { it.setNumber })
        repo.moveSetToExercise(2, 4)
        saved = repo.snapshot()
        assertEquals(original.sets[1].copy(exerciseId = 4, setNumber = 1, supersetGroup = 0), saved.sets.first { it.id == 2L })
        assertEquals(listOf(1L, 2L, 4L), saved.sessionExercises.filter { it.sessionId == 1L }.map { it.exerciseId })
        assertEquals(original.sets.last(), saved.sets.last())
        assertEquals(original.sessions, saved.sessions)
        assertTrue(runCatching { repo.moveSetToExercise(2, 999) }.exceptionOrNull() is IllegalArgumentException)
        assertEquals(saved, repo.snapshot())
    }

    @Test
    fun importedSetsWithoutSessionExerciseRowsCanBeReplacedAndReordered() = runBlocking {
        repo.replaceAll(original.copy(sessionExercises = emptyList()))
        repo.reorderSessionExercises(1, listOf(2, 1))
        repo.replaceSessionExercise(1, 1, 3)
        val saved = repo.snapshot()
        assertEquals(listOf(2L, 3L), saved.sessionExercises.map { it.exerciseId })
        assertEquals(original.sets.size, saved.sets.size)
        assertEquals(original.sessions, saved.sessions)
    }
}
