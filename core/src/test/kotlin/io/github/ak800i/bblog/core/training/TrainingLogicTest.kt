package io.github.ak800i.bblog.core.training

import io.github.ak800i.bblog.core.model.LoggedSet
import io.github.ak800i.bblog.core.model.SessionExercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class TrainingLogicTest {
    private fun set(session: Long, n: Int, w: Double, r: Int, rest: Int = 0, ts: Long = session * 1000 + n) =
        LoggedSet(session * 100 + n, session, 1, n, w, r, restSeconds = rest, timestamp = ts)

    @Test
    fun titleMatchesOriginalFormat() {
        assertEquals("1/3 #1 incline dumbbell press", TrainingLogic.title(0, 3, 1, "incline dumbbell press"))
        assertEquals("#2 squat", TrainingLogic.title(null, null, 2, "squat"))
    }

    @Test
    fun suggestionUsesSameSetOfPreviousSession() {
        val history = listOf(set(1, 1, 60.0, 10), set(1, 2, 65.0, 8), set(2, 1, 62.5, 10))
        assertEquals(SetSuggestion(65.0, 8), TrainingLogic.suggestSet(history, currentSessionId = 2, nextSetNumber = 2))
    }

    @Test
    fun suggestionFallsBackToLastSetThisSession() {
        val history = listOf(set(1, 1, 60.0, 10), set(2, 1, 62.5, 9), set(2, 2, 62.5, 8))
        assertEquals(SetSuggestion(62.5, 8), TrainingLogic.suggestSet(history, currentSessionId = 2, nextSetNumber = 3))
    }

    @Test
    fun firstSetUsesPreviousSessionFirstSet() {
        val history = listOf(set(1, 1, 60.0, 10), set(1, 2, 70.0, 6))
        assertEquals(SetSuggestion(60.0, 10), TrainingLogic.suggestSet(history, currentSessionId = 9, nextSetNumber = 1))
        assertNull(TrainingLogic.suggestSet(emptyList(), currentSessionId = 9, nextSetNumber = 1))
    }

    @Test
    fun restSuggestionPriority() {
        val prev = listOf(set(1, 1, 60.0, 10, rest = 75), set(1, 2, 60.0, 10, rest = 80))
        assertEquals(80, TrainingLogic.suggestRest(routineRest = 120, reuseRest = true, previousSessionSets = prev, setNumber = 2, lastUsed = 30, default = 90))
        assertEquals(120, TrainingLogic.suggestRest(routineRest = 120, reuseRest = false, previousSessionSets = prev, setNumber = 2, lastUsed = 30, default = 90))
        assertEquals(30, TrainingLogic.suggestRest(routineRest = 0, reuseRest = false, previousSessionSets = prev, setNumber = 2, lastUsed = 30, default = 90))
        assertEquals(90, TrainingLogic.suggestRest(routineRest = 0, reuseRest = true, previousSessionSets = emptyList(), setNumber = 1, lastUsed = null, default = 90))
    }

    @Test
    fun supersetRotationWraps() {
        val group = listOf(SessionExercise(1, 1, 10, 0, 5), SessionExercise(2, 1, 11, 1, 5), SessionExercise(3, 1, 12, 2, 5))
        assertEquals(11L, TrainingLogic.nextInSuperset(group, currentExerciseId = 10).exerciseId)
        assertEquals(10L, TrainingLogic.nextInSuperset(group, currentExerciseId = 12).exerciseId)
    }

    @Test
    fun relativeDays() {
        val today = LocalDate.of(2024, 5, 20)
        assertEquals("today", TrainingLogic.relativeDay(today, today))
        assertEquals("1 day ago", TrainingLogic.relativeDay(today.minusDays(1), today))
        assertEquals("6 days ago", TrainingLogic.relativeDay(today.minusDays(6), today))
        assertEquals("2 weeks ago", TrainingLogic.relativeDay(today.minusDays(14), today))
        assertEquals("3 months ago", TrainingLogic.relativeDay(today.minusDays(95), today))
        assertEquals("1 year ago", TrainingLogic.relativeDay(today.minusDays(400), today))
    }
}
