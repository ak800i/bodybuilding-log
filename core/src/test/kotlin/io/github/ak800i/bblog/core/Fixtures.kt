package io.github.ak800i.bblog.core

import io.github.ak800i.bblog.core.model.*
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** Small builder for histories used by analytics / records tests. */
class HistoryBuilder {
    val zone: ZoneOffset = ZoneOffset.UTC
    private val sessions = mutableListOf<Session>()
    private val sets = mutableListOf<LoggedSet>()
    val exercises = mutableListOf(
        Exercise(1, "Bench", 1),
        Exercise(2, "Squat", 6),
        Exercise(3, "Pull-up", 2, ExerciseType.REPS_ONLY),
        Exercise(4, "Plank", 7, ExerciseType.TIME),
    )

    fun millis(date: LocalDate, hour: Int = 10) = date.atTime(LocalTime.of(hour, 0)).toInstant(zone).toEpochMilli()

    /** sets: Triple(exerciseId, weight, reps); difficulty defaults to 3. */
    fun session(
        date: LocalDate, durationMin: Long = 60, routineId: Long? = null, title: String = "W",
        vararg s: Triple<Long, Double, Int>, difficulty: Int = 3, rest: Int = 90,
    ): Long {
        val id = sessions.size + 1L
        val start = millis(date)
        sessions += Session(id, routineId, title, start, durationMin * 60)
        val counters = HashMap<Long, Int>()
        s.forEachIndexed { i, (ex, w, r) ->
            val n = counters.merge(ex, 1, Int::plus)!!
            sets += LoggedSet(sets.size + 1L, id, ex, n, w, if (ex == 4L) 0 else r, restSeconds = rest, timestamp = start + (i + 1) * 60_000L, difficulty = difficulty,
                durationSeconds = if (ex == 4L) r else 0)
        }
        return id
    }

    fun addSet(set: LoggedSet) { sets += set }

    fun build() = DataBundle(bodyParts = DefaultBodyParts.all, exercises = exercises, sessions = sessions, sets = sets)
}

fun t(ex: Long, w: Double, r: Int) = Triple(ex, w, r)
