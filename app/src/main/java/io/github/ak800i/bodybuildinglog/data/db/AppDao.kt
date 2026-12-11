package io.github.ak800i.bodybuildinglog.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // Observed tables
    @Query("SELECT * FROM body_parts ORDER BY sortOrder, id") fun bodyParts(): Flow<List<BodyPartEntity>>
    @Query("SELECT * FROM exercises ORDER BY name COLLATE NOCASE") fun exercises(): Flow<List<ExerciseEntity>>
    @Query("SELECT * FROM routines ORDER BY sortOrder, id") fun routines(): Flow<List<RoutineEntity>>
    @Query("SELECT * FROM routine_exercises ORDER BY routineId, position") fun routineExercises(): Flow<List<RoutineExerciseEntity>>
    @Query("SELECT * FROM sessions ORDER BY startTime") fun sessions(): Flow<List<SessionEntity>>
    @Query("SELECT * FROM session_exercises ORDER BY sessionId, position") fun sessionExercises(): Flow<List<SessionExerciseEntity>>
    @Query("SELECT * FROM sets ORDER BY timestamp, id") fun sets(): Flow<List<SetEntity>>
    @Query("SELECT * FROM measurements ORDER BY timestamp") fun measurements(): Flow<List<MeasurementEntity>>

    // Snapshots
    @Query("SELECT * FROM body_parts ORDER BY sortOrder, id") suspend fun allBodyParts(): List<BodyPartEntity>
    @Query("SELECT * FROM exercises") suspend fun allExercises(): List<ExerciseEntity>
    @Query("SELECT * FROM routines ORDER BY sortOrder, id") suspend fun allRoutines(): List<RoutineEntity>
    @Query("SELECT * FROM routine_exercises ORDER BY routineId, position") suspend fun allRoutineExercises(): List<RoutineExerciseEntity>
    @Query("SELECT * FROM sessions ORDER BY startTime") suspend fun allSessions(): List<SessionEntity>
    @Query("SELECT * FROM session_exercises ORDER BY sessionId, position") suspend fun allSessionExercises(): List<SessionExerciseEntity>
    @Query("SELECT * FROM sets ORDER BY timestamp, id") suspend fun allSets(): List<SetEntity>
    @Query("SELECT * FROM measurements ORDER BY timestamp") suspend fun allMeasurements(): List<MeasurementEntity>

    // Body parts
    @Upsert suspend fun upsertBodyPart(e: BodyPartEntity): Long
    @Query("DELETE FROM body_parts WHERE id = :id") suspend fun deleteBodyPart(id: Long)
    @Query("UPDATE exercises SET bodyPartId = :to WHERE bodyPartId = :from") suspend fun moveExercises(from: Long, to: Long)

    // Exercises
    @Upsert suspend fun upsertExercise(e: ExerciseEntity): Long
    @Insert suspend fun insertExercises(e: List<ExerciseEntity>): List<Long>
    @Query("DELETE FROM exercises WHERE id = :id") suspend fun deleteExercise(id: Long)
    @Query("DELETE FROM routine_exercises WHERE exerciseId = :id") suspend fun deleteRoutineExercisesOf(id: Long)
    @Query("DELETE FROM session_exercises WHERE exerciseId = :id") suspend fun deleteSessionExercisesOf(id: Long)
    @Query("DELETE FROM sets WHERE exerciseId = :id") suspend fun deleteSetsOf(id: Long)
    @Query("SELECT COUNT(*) FROM sets WHERE exerciseId = :id") suspend fun countSetsOf(id: Long): Int

    // Routines
    @Upsert suspend fun upsertRoutine(e: RoutineEntity): Long
    @Query("DELETE FROM routines WHERE id = :id") suspend fun deleteRoutineRow(id: Long)
    @Query("DELETE FROM routine_exercises WHERE routineId = :id") suspend fun clearRoutineExercises(id: Long)
    @Insert suspend fun insertRoutineExercises(e: List<RoutineExerciseEntity>)
    @Query("SELECT * FROM routine_exercises WHERE routineId = :id ORDER BY position") suspend fun routineExercisesOf(id: Long): List<RoutineExerciseEntity>
    @Query("SELECT * FROM routines WHERE id = :id") suspend fun routine(id: Long): RoutineEntity?
    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM routines") suspend fun nextRoutineOrder(): Int
    @Update suspend fun updateRoutines(e: List<RoutineEntity>)

    // Sessions
    @Insert suspend fun insertSession(e: SessionEntity): Long
    @Update suspend fun updateSession(e: SessionEntity)
    @Query("SELECT * FROM sessions WHERE id = :id") suspend fun session(id: Long): SessionEntity?
    @Query("SELECT * FROM sessions WHERE finished = 0 ORDER BY startTime DESC") suspend fun unfinishedSessions(): List<SessionEntity>
    @Query("DELETE FROM sessions WHERE id = :id") suspend fun deleteSessionRow(id: Long)
    @Query("DELETE FROM session_exercises WHERE sessionId = :id") suspend fun deleteSessionExercisesIn(id: Long)
    @Query("DELETE FROM sets WHERE sessionId = :id") suspend fun deleteSetsIn(id: Long)
    @Query("SELECT COUNT(*) FROM sets WHERE sessionId = :id") suspend fun countSetsIn(id: Long): Int

    @Insert suspend fun insertSessionExercise(e: SessionExerciseEntity): Long
    @Insert suspend fun insertSessionExercises(e: List<SessionExerciseEntity>)
    @Update suspend fun updateSessionExercises(e: List<SessionExerciseEntity>)
    @Query("SELECT * FROM session_exercises WHERE sessionId = :id ORDER BY position") suspend fun sessionExercisesOf(id: Long): List<SessionExerciseEntity>
    @Query("DELETE FROM session_exercises WHERE id = :id") suspend fun deleteSessionExercise(id: Long)
    @Query("DELETE FROM sets WHERE sessionId = :sessionId AND exerciseId = :exerciseId") suspend fun deleteSetsOfIn(sessionId: Long, exerciseId: Long)
    @Query("UPDATE sets SET exerciseId = :to WHERE sessionId = :sessionId AND exerciseId = :from") suspend fun moveSetsIn(sessionId: Long, from: Long, to: Long)

    // Sets
    @Insert suspend fun insertSet(e: SetEntity): Long
    @Update suspend fun updateSet(e: SetEntity)
    @Query("SELECT * FROM sets WHERE id = :id") suspend fun set(id: Long): SetEntity?
    @Query("DELETE FROM sets WHERE id = :id") suspend fun deleteSet(id: Long)
    @Query("SELECT * FROM sets WHERE sessionId = :sessionId AND exerciseId = :exerciseId ORDER BY setNumber") suspend fun setsOfIn(sessionId: Long, exerciseId: Long): List<SetEntity>
    @Query("SELECT * FROM sets WHERE sessionId = :sessionId ORDER BY timestamp DESC, id DESC LIMIT 1") suspend fun lastSetIn(sessionId: Long): SetEntity?
    @Query("UPDATE sets SET restSeconds = :rest WHERE id = :id") suspend fun setRest(id: Long, rest: Int)

    // Measurements
    @Upsert suspend fun upsertMeasurement(e: MeasurementEntity): Long
    @Query("SELECT * FROM measurements WHERE type = :type AND timestamp >= :from AND timestamp < :to LIMIT 1") suspend fun measurementIn(type: String, from: Long, to: Long): MeasurementEntity?
    @Query("DELETE FROM measurements WHERE id = :id") suspend fun deleteMeasurement(id: Long)

    // Bulk
    @Query("DELETE FROM body_parts") suspend fun clearBodyParts()
    @Query("DELETE FROM exercises") suspend fun clearExercises()
    @Query("DELETE FROM routines") suspend fun clearRoutines()
    @Query("DELETE FROM routine_exercises") suspend fun clearAllRoutineExercises()
    @Query("DELETE FROM sessions") suspend fun clearSessions()
    @Query("DELETE FROM session_exercises") suspend fun clearSessionExercises()
    @Query("DELETE FROM sets") suspend fun clearSets()
    @Query("DELETE FROM measurements") suspend fun clearMeasurements()

    @Insert suspend fun insertBodyParts(e: List<BodyPartEntity>)
    @Insert suspend fun insertRoutines(e: List<RoutineEntity>)
    @Insert suspend fun insertSessions(e: List<SessionEntity>)
    @Insert suspend fun insertSets(e: List<SetEntity>)
    @Insert suspend fun insertMeasurements(e: List<MeasurementEntity>)

    @Transaction
    suspend fun replaceAll(
        bodyParts: List<BodyPartEntity>,
        exercises: List<ExerciseEntity>,
        routines: List<RoutineEntity>,
        routineExercises: List<RoutineExerciseEntity>,
        sessions: List<SessionEntity>,
        sessionExercises: List<SessionExerciseEntity>,
        sets: List<SetEntity>,
        measurements: List<MeasurementEntity>,
    ) {
        clearBodyParts(); clearExercises(); clearRoutines(); clearAllRoutineExercises()
        clearSessions(); clearSessionExercises(); clearSets(); clearMeasurements()
        insertBodyParts(bodyParts)
        insertExercises(exercises)
        insertRoutines(routines)
        insertRoutineExercises(routineExercises)
        insertSessions(sessions)
        insertSessionExercises(sessionExercises)
        insertSets(sets)
        insertMeasurements(measurements)
    }
}
