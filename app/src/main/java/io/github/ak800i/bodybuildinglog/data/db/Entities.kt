package io.github.ak800i.bodybuildinglog.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "body_parts")
data class BodyPartEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Long,
    val sortOrder: Int = 0,
)

@Entity(tableName = "exercises", indices = [Index("bodyPartId")])
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val bodyPartId: Long,
    val type: String,
    val notes: String = "",
)

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val reuseRest: Boolean = false,
    val sortOrder: Int = 0,
    val notes: String = "",
)

@Entity(tableName = "routine_exercises", indices = [Index("routineId")])
data class RoutineExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val exerciseId: Long,
    val position: Int,
    val restSeconds: Int = 0,
    val comment: String = "",
    val supersetGroup: Long = 0,
)

@Entity(tableName = "sessions", indices = [Index("startTime")])
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long? = null,
    val title: String,
    val startTime: Long,
    val durationSeconds: Long = 0,
    val finished: Boolean = false,
    val notes: String = "",
)

@Entity(tableName = "session_exercises", indices = [Index("sessionId")])
data class SessionExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long,
    val position: Int,
    val supersetGroup: Long = 0,
    val comment: String = "",
    val skipReason: String? = null,
)

@Entity(tableName = "sets", indices = [Index("sessionId"), Index("exerciseId")])
data class SetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long,
    val setNumber: Int,
    val weight: Double,
    val reps: Int,
    val durationSeconds: Int = 0,
    val restSeconds: Int = 0,
    val timestamp: Long,
    val difficulty: Int = 0,
    val notes: String = "",
    val supersetGroup: Long = 0,
)

@Entity(tableName = "measurements", indices = [Index("type", "timestamp")])
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val timestamp: Long,
    val value: Double,
    val valueLeft: Double? = null,
)
