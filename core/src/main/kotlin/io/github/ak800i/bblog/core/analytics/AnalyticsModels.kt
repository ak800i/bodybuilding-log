package io.github.ak800i.bblog.core.analytics

import io.github.ak800i.bblog.core.model.BodyPart
import io.github.ak800i.bblog.core.model.Exercise
import io.github.ak800i.bblog.core.model.LoggedSet
import java.time.LocalDate

data class Overview(
    val workouts: Int,
    val totalDurationSeconds: Long,
    val avgDurationSeconds: Long,
    val totalVolume: Double,
    val totalSets: Int,
    val totalReps: Int,
    val activeDays: Int,
    val workoutsPerWeek: Double,
    val currentStreakWeeks: Int,
    val longestStreakWeeks: Int,
    val avgRestSeconds: Int,
    /** Weight moved per minute of training (sessions with a known duration only). */
    val avgVolumePerMinute: Double,
    val firstWorkout: Long?,
    val lastWorkout: Long?,
    /** Workouts whose recorded duration is over the cutoff and so is left out of the duration figures. */
    val ignoredDurations: Int = 0,
)

data class PeriodPoint(
    val periodStart: LocalDate,
    val workouts: Int,
    val volume: Double,
    val sets: Int,
    val reps: Int,
    val durationSeconds: Long,
)

data class SessionPoint(
    val sessionId: Long,
    val timestamp: Long,
    val durationSeconds: Long,
    val volume: Double,
    val sets: Int,
    val volumePerMinute: Double,
    /** The recorded duration when it is over the cutoff ([durationSeconds] is then 0); otherwise 0. */
    val ignoredDurationSeconds: Long = 0,
)

data class BodyPartShare(
    val bodyPart: BodyPart,
    val sets: Int,
    val volume: Double,
    val setShare: Double,
    val volumeShare: Double,
)

data class ExerciseUsage(
    val exercise: Exercise,
    val sessions: Int,
    val sets: Int,
    val volume: Double,
    val lastPerformed: Long,
)

data class ExerciseSessionStat(
    val sessionId: Long,
    val timestamp: Long,
    val sets: Int,
    val bestSet: LoggedSet,
    val bestOneRm: Double,
    val maxWeight: Double,
    val volume: Double,
    val totalReps: Int,
    val maxReps: Int,
    val maxDurationSeconds: Int,
    val totalDurationSeconds: Int,
    val avgRestSeconds: Int,
)

data class RepMax(val reps: Int, val weight: Double, val achievedReps: Int, val timestamp: Long)

data class PrEvent(
    val exercise: Exercise,
    val set: LoggedSet,
    val value: Double,
    val previous: Double?,
    val timestamp: Long,
)

data class ExerciseBest(val exercise: Exercise, val oneRm: Double, val set: LoggedSet)

/** Duration of the sessions of one routine; sessions without a recorded duration are ignored. */
data class DurationStats(
    val count: Int,
    val avgSeconds: Long,
    val medianSeconds: Long,
    val minSeconds: Long,
    val maxSeconds: Long,
    /** Average of the last five timed sessions. */
    val recentAvgSeconds: Long,
    val shortest: SessionPoint,
    val longest: SessionPoint,
)

/** What to expect from a routine, based on the past sessions started from it. */
data class RoutineStats(
    val routineId: Long,
    val workouts: Int,
    val duration: DurationStats?,
    val avgVolume: Double,
    val bestVolume: SessionPoint,
    val avgSets: Double,
    /** Average calendar days between consecutive sessions; null with fewer than two. */
    val avgDaysBetween: Double?,
    val first: SessionPoint,
    val last: SessionPoint,
    /** Oldest first. */
    val sessions: List<SessionPoint>,
    /** Sessions whose duration is over the cutoff and so is left out of [duration]. */
    val ignoredDurations: Int = 0,
)
