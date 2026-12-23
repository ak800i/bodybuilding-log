package io.github.ak800i.bodybuildinglog.data.db

import io.github.ak800i.bblog.core.model.*

fun BodyPartEntity.toModel() = BodyPart(id, name, color, sortOrder)
fun BodyPart.toEntity() = BodyPartEntity(id, name, color, sortOrder)

fun ExerciseEntity.toModel() = Exercise(
    id, name, bodyPartId, runCatching { ExerciseType.valueOf(type) }.getOrDefault(ExerciseType.WEIGHT_REPS), notes,
)
fun Exercise.toEntity() = ExerciseEntity(id, name, bodyPartId, type.name, notes)

fun RoutineEntity.toModel() = Routine(id, name, reuseRest, sortOrder, notes)
fun Routine.toEntity() = RoutineEntity(id, name, reuseRest, sortOrder, notes)

fun RoutineExerciseEntity.toModel() = RoutineExercise(id, routineId, exerciseId, position, restSeconds, comment, supersetGroup)
fun RoutineExercise.toEntity() = RoutineExerciseEntity(id, routineId, exerciseId, position, restSeconds, comment, supersetGroup)

fun SessionEntity.toModel() = Session(id, routineId, title, startTime, durationSeconds, finished, notes)
fun Session.toEntity() = SessionEntity(id, routineId, title, startTime, durationSeconds, finished, notes)

fun SessionExerciseEntity.toModel() = SessionExercise(id, sessionId, exerciseId, position, supersetGroup, comment, skipReason)
fun SessionExercise.toEntity() = SessionExerciseEntity(id, sessionId, exerciseId, position, supersetGroup, comment, skipReason)

fun SetEntity.toModel() = LoggedSet(
    id, sessionId, exerciseId, setNumber, weight, reps, durationSeconds, restSeconds, timestamp, difficulty, notes, supersetGroup,
)
fun LoggedSet.toEntity() = SetEntity(
    id, sessionId, exerciseId, setNumber, weight, reps, durationSeconds, restSeconds, timestamp, difficulty, notes, supersetGroup,
)

fun MeasurementEntity.toModel(): Measurement? =
    runCatching { MeasurementType.valueOf(type) }.getOrNull()?.let { Measurement(id, it, timestamp, value, valueLeft) }
fun Measurement.toEntity() = MeasurementEntity(id, type.name, timestamp, value, valueLeft)
