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
