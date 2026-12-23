package io.github.ak800i.bblog.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ExerciseType {
    /** Weight × reps (weight may be negative for assisted exercises). */
    WEIGHT_REPS,

    /** Body-weight exercise: only reps are logged (weight optional, added load). */
    REPS_ONLY,

    /** Timed exercise: duration in seconds (weight optional). */
    TIME,
}

@Serializable
data class BodyPart(
    val id: Long,
    val name: String,
    /** ARGB colour. */
    val color: Long,
    val sortOrder: Int = 0,
)

@Serializable
data class Exercise(
    val id: Long,
    val name: String,
    val bodyPartId: Long,
    val type: ExerciseType = ExerciseType.WEIGHT_REPS,
    val notes: String = "",
)

@Serializable
data class Routine(
    val id: Long,
    val name: String,
    val reuseRest: Boolean = false,
    val sortOrder: Int = 0,
    val notes: String = "",
)

@Serializable
data class RoutineExercise(
    val id: Long,
    val routineId: Long,
    val exerciseId: Long,
    val position: Int,
    /** Planned rest after each set in seconds, 0 = not set. */
    val restSeconds: Int = 0,
    val comment: String = "",
    /** Exercises sharing the same non-zero group form a superset. */
    val supersetGroup: Long = 0,
)

@Serializable
data class Session(
    val id: Long,
    val routineId: Long? = null,
    val title: String,
    /** Epoch milliseconds. */
    val startTime: Long,
    val durationSeconds: Long = 0,
    val finished: Boolean = true,
    val notes: String = "",
)

@Serializable
data class SessionExercise(
    val id: Long,
    val sessionId: Long,
    val exerciseId: Long,
    val position: Int,
    val supersetGroup: Long = 0,
    val comment: String = "",
    /** Non-null when the exercise was skipped in this workout; the text is the optional reason (may be empty). */
    val skipReason: String? = null,
) {
    val skipped: Boolean get() = skipReason != null
}

@Serializable
data class LoggedSet(
    val id: Long,
    val sessionId: Long,
    val exerciseId: Long,
    /** 1-based set number within the exercise in the session. */
    val setNumber: Int,
    val weight: Double,
    val reps: Int,
    val durationSeconds: Int = 0,
    /** Rest taken after this set, seconds. */
    val restSeconds: Int = 0,
    /** Epoch milliseconds. */
    val timestamp: Long,
    /** 0 = not set (treated as warmup when that setting is on), 1..5 = difficulty. */
    val difficulty: Int = 0,
    val notes: String = "",
    val supersetGroup: Long = 0,
) {
    val volume: Double get() = weight * reps
}

@Serializable
enum class MeasurementUnitKind { BODY_WEIGHT, PERCENT, LENGTH }

@Serializable
enum class MeasurementType(val legacyId: Int, val label: String, val paired: Boolean, val kind: MeasurementUnitKind) {
    WEIGHT(1, "Weight", false, MeasurementUnitKind.BODY_WEIGHT),
    BODY_FAT(2, "Body fat", false, MeasurementUnitKind.PERCENT),
    SHOULDERS(3, "Shoulders", false, MeasurementUnitKind.LENGTH),
    BICEPS(4, "Biceps", true, MeasurementUnitKind.LENGTH),
    CALVES(5, "Calves", true, MeasurementUnitKind.LENGTH),
    CHEST(6, "Chest", false, MeasurementUnitKind.LENGTH),
    FOREARMS(7, "Forearms", true, MeasurementUnitKind.LENGTH),
    HIPS(8, "Hips", false, MeasurementUnitKind.LENGTH),
    NECK(9, "Neck", false, MeasurementUnitKind.LENGTH),
    THIGHS(10, "Thighs", true, MeasurementUnitKind.LENGTH),
    WAIST(11, "Waist", false, MeasurementUnitKind.LENGTH);

    companion object {
        fun fromLegacyId(id: Int): MeasurementType? = entries.firstOrNull { it.legacyId == id }
    }
}

@Serializable
data class Measurement(
    val id: Long,
    val type: MeasurementType,
    /** Epoch milliseconds. */
    val timestamp: Long,
    /** Single value, or the right side for paired measurements. */
    val value: Double,
    /** Left side for paired measurements. */
    val valueLeft: Double? = null,
)

/** A complete snapshot of user data; used for import, export and analytics. */
@Serializable
data class DataBundle(
    val bodyParts: List<BodyPart> = emptyList(),
    val exercises: List<Exercise> = emptyList(),
    val routines: List<Routine> = emptyList(),
    val routineExercises: List<RoutineExercise> = emptyList(),
    val sessions: List<Session> = emptyList(),
    val sessionExercises: List<SessionExercise> = emptyList(),
    val sets: List<LoggedSet> = emptyList(),
    val measurements: List<Measurement> = emptyList(),
)
