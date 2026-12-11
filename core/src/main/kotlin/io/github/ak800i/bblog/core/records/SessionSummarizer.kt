package io.github.ak800i.bblog.core.records

import io.github.ak800i.bblog.core.OneRmFormula
import io.github.ak800i.bblog.core.model.*

enum class RecordKind { BEST_ONE_RM, MAX_WEIGHT, VOLUME, REPS_AT_WEIGHT, MAX_REPS, MAX_DURATION }

enum class RecordScope { ALL_TIME, PAST_YEAR }

data class Record(
    val exercise: Exercise,
    val kind: RecordKind,
    val scope: RecordScope,
    val value: Double,
    val previous: Double?,
    /** For [RecordKind.REPS_AT_WEIGHT]: the weight and how many more reps than before. */
    val weight: Double? = null,
    val extraReps: Int? = null,
)

data class SessionSummary(
    val session: Session,
    val durationSeconds: Long,
    val volume: Double,
    val sets: Int,
    val reps: Int,
    val exercises: Int,
    val volumePerMinute: Double,
    val records: List<Record>,
)

/** Builds the workout-finished summary including new personal records ("all time" and "past year"). */
object SessionSummarizer {
    private const val YEAR_MILLIS = 365L * 24 * 3600 * 1000

    fun summarize(data: DataBundle, sessionId: Long, formula: OneRmFormula, excludeWarmups: Boolean = false): SessionSummary {
        val session = data.sessions.first { it.id == sessionId }
        fun counted(s: LoggedSet) = !excludeWarmups || s.difficulty > 0
        val sets = data.sets.filter { it.sessionId == sessionId && counted(it) }
        val earlierSessions = data.sessions.filter { it.id != sessionId && it.finished && it.startTime < session.startTime }.associateBy { it.id }
        val prior = data.sets.filter { it.sessionId in earlierSessions && counted(it) }.groupBy { it.exerciseId }
        val yearStart = session.startTime - YEAR_MILLIS
        val exercises = data.exercises.associateBy { it.id }

        val records = mutableListOf<Record>()
        for ((exId, cur) in sets.groupBy { it.exerciseId }) {
            val ex = exercises[exId] ?: continue
            val all = prior[exId].orEmpty()
            if (all.isEmpty()) continue
            val year = all.filter { earlierSessions.getValue(it.sessionId).startTime >= yearStart }

            fun check(kind: RecordKind, metric: (List<LoggedSet>) -> Double?) {
                val value = metric(cur) ?: return
                val allBest = metric(all)
                if (allBest == null || value > allBest + 1e-9) {
                    records += Record(ex, kind, RecordScope.ALL_TIME, value, allBest)
                    return
                }
                val yearBest = if (year.isEmpty()) null else metric(year)
                if (yearBest != null && value > yearBest + 1e-9) records += Record(ex, kind, RecordScope.PAST_YEAR, value, yearBest)
            }

            fun perSessionMax(list: List<LoggedSet>, f: (List<LoggedSet>) -> Double): Double? =
                list.groupBy { it.sessionId }.values.maxOfOrNull(f)

            when (ex.type) {
                ExerciseType.WEIGHT_REPS -> {
                    check(RecordKind.BEST_ONE_RM) { l -> l.filter { it.reps > 0 }.maxOfOrNull { formula.estimate(it.weight, it.reps) } }
                    check(RecordKind.MAX_WEIGHT) { l -> l.filter { it.reps > 0 }.maxOfOrNull { it.weight } }
                    check(RecordKind.VOLUME) { l -> perSessionMax(l) { g -> g.sumOf { it.volume } } }
                    for ((w, atWeight) in cur.filter { it.reps > 0 }.groupBy { it.weight }) {
                        val reps = atWeight.maxOf { it.reps }
                        val allPrev = all.filter { it.weight == w }.maxOfOrNull { it.reps } ?: continue
                        if (reps > allPrev) {
                            records += Record(ex, RecordKind.REPS_AT_WEIGHT, RecordScope.ALL_TIME, reps.toDouble(), allPrev.toDouble(), w, reps - allPrev)
                        } else {
                            val yearPrev = year.filter { it.weight == w }.maxOfOrNull { it.reps } ?: continue
                            if (reps > yearPrev) records += Record(ex, RecordKind.REPS_AT_WEIGHT, RecordScope.PAST_YEAR, reps.toDouble(), yearPrev.toDouble(), w, reps - yearPrev)
                        }
                    }
                }
                ExerciseType.REPS_ONLY -> check(RecordKind.MAX_REPS) { l -> l.maxOfOrNull { it.reps.toDouble() } }
                ExerciseType.TIME -> check(RecordKind.MAX_DURATION) { l -> l.maxOfOrNull { it.durationSeconds.toDouble() } }
            }
        }

        val volume = sets.sumOf { it.volume }
        val minutes = session.durationSeconds / 60.0
        return SessionSummary(
            session = session,
            durationSeconds = session.durationSeconds,
            volume = volume,
            sets = sets.size,
            reps = sets.sumOf { it.reps },
            exercises = sets.map { it.exerciseId }.distinct().size,
            volumePerMinute = if (minutes > 0) volume / minutes else 0.0,
            records = records.sortedWith(compareBy({ it.scope }, { it.exercise.name }, { it.kind })),
        )
    }
}
