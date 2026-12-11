package io.github.ak800i.bblog.core.training

import io.github.ak800i.bblog.core.model.LoggedSet
import io.github.ak800i.bblog.core.model.SessionExercise
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class SetSuggestion(val weight: Double, val reps: Int, val durationSeconds: Int = 0)

object TrainingLogic {
    const val DEFAULT_REST_SECONDS = 90

    /** "1/3 #1 incline dumbbell press" (routine position/count, set number, name); dynamic sessions omit the position. */
    fun title(position: Int?, count: Int?, setNumber: Int, exerciseName: String): String =
        if (position != null && count != null) "${position + 1}/$count #$setNumber $exerciseName" else "#$setNumber $exerciseName"

    /**
     * Smart pre-fill: the same set number from the previous session of this exercise, otherwise the last set
     * logged in this session, otherwise the first set of the previous session.
     */
    fun suggestSet(history: List<LoggedSet>, currentSessionId: Long, nextSetNumber: Int): SetSuggestion? {
        val current = history.filter { it.sessionId == currentSessionId }.sortedWith(compareBy({ it.timestamp }, { it.setNumber }))
        val previousSessionId = history.filter { it.sessionId != currentSessionId }.maxByOrNull { it.timestamp }?.sessionId
        val previous = history.filter { it.sessionId == previousSessionId }.sortedBy { it.setNumber }
        val pick = previous.firstOrNull { it.setNumber == nextSetNumber } ?: current.lastOrNull() ?: previous.firstOrNull()
        return pick?.let { SetSuggestion(it.weight, it.reps, it.durationSeconds) }
    }

    /**
     * Smart rest selection: the previous session's rest for this set when the routine reuses rest intervals,
     * else the routine's planned rest, else the last rest used, else [default].
     */
    fun suggestRest(
        routineRest: Int, reuseRest: Boolean, previousSessionSets: List<LoggedSet>, setNumber: Int, lastUsed: Int?, default: Int,
    ): Int {
        if (reuseRest) {
            val prev = previousSessionSets.firstOrNull { it.setNumber == setNumber && it.restSeconds > 0 }
                ?: previousSessionSets.filter { it.restSeconds > 0 }.maxByOrNull { it.setNumber }
            if (prev != null) return prev.restSeconds
        }
        if (routineRest > 0) return routineRest
        return lastUsed?.takeIf { it > 0 } ?: default
    }

    /** Next exercise of a superset (ordered by position), wrapping around to the first. */
    fun nextInSuperset(group: List<SessionExercise>, currentExerciseId: Long): SessionExercise {
        val sorted = group.sortedBy { it.position }
        val idx = sorted.indexOfFirst { it.exerciseId == currentExerciseId }
        return sorted[(idx + 1).mod(sorted.size)]
    }

    fun relativeDay(date: LocalDate, today: LocalDate): String {
        val days = ChronoUnit.DAYS.between(date, today)
        fun plural(n: Long, unit: String) = if (n == 1L) "1 $unit ago" else "$n ${unit}s ago"
        return when {
            days <= 0 -> "today"
            days < 7 -> plural(days, "day")
            days < 30 -> plural(days / 7, "week")
            days < 365 -> plural(days / 30, "month")
            else -> plural(days / 365, "year")
        }
    }
}
