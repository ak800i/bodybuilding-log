package io.github.ak800i.bodybuildinglog.data

import androidx.room.withTransaction
import io.github.ak800i.bblog.core.legacy.LegacyCsvParser
import io.github.ak800i.bblog.core.model.*
import io.github.ak800i.bodybuildinglog.data.db.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.ZoneId

/** Single source of truth. Every screen observes [data]; all writes go through this class. */
class Repository(private val db: AppDatabase, scope: CoroutineScope, private val clock: () -> Long = System::currentTimeMillis) {
    private val dao = db.dao()

    @Suppress("UNCHECKED_CAST")
    val data: StateFlow<DataBundle?> = combine(
        listOf<Flow<List<Any>>>(
            dao.bodyParts(), dao.exercises(), dao.routines(), dao.routineExercises(),
            dao.sessions(), dao.sessionExercises(), dao.sets(), dao.measurements(),
        ),
    ) { a ->
        DataBundle(
            bodyParts = (a[0] as List<BodyPartEntity>).map { it.toModel() },
            exercises = (a[1] as List<ExerciseEntity>).map { it.toModel() },
            routines = (a[2] as List<RoutineEntity>).map { it.toModel() },
            routineExercises = (a[3] as List<RoutineExerciseEntity>).map { it.toModel() },
            sessions = (a[4] as List<SessionEntity>).map { it.toModel() },
            sessionExercises = (a[5] as List<SessionExerciseEntity>).map { it.toModel() },
            sets = (a[6] as List<SetEntity>).map { it.toModel() },
            measurements = (a[7] as List<MeasurementEntity>).mapNotNull { it.toModel() },
        )
    }.stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun snapshot(): DataBundle = db.withTransaction {
        DataBundle(
            bodyParts = dao.allBodyParts().map { it.toModel() },
            exercises = dao.allExercises().map { it.toModel() },
            routines = dao.allRoutines().map { it.toModel() },
            routineExercises = dao.allRoutineExercises().map { it.toModel() },
            sessions = dao.allSessions().map { it.toModel() },
            sessionExercises = dao.allSessionExercises().map { it.toModel() },
            sets = dao.allSets().map { it.toModel() },
            measurements = dao.allMeasurements().mapNotNull { it.toModel() },
        )
    }

    // ---------------------------------------------------------------- body parts & exercises

    suspend fun saveBodyPart(bp: BodyPart): Long {
        val order = if (bp.id == 0L) (dao.allBodyParts().maxOfOrNull { it.sortOrder } ?: -1) + 1 else bp.sortOrder
        val id = dao.upsertBodyPart(bp.copy(sortOrder = order).toEntity())
        return if (bp.id == 0L) id else bp.id
    }

    /** Deletes a body part; its exercises move to "Other" (or the first remaining body part). */
    suspend fun deleteBodyPart(id: Long) = db.withTransaction {
        val remaining = dao.allBodyParts().filter { it.id != id }
        val target = remaining.firstOrNull { it.name.equals("Other", true) } ?: remaining.firstOrNull() ?: return@withTransaction
        dao.moveExercises(id, target.id)
        dao.deleteBodyPart(id)
    }

    suspend fun saveExercise(e: Exercise): Long {
        val id = dao.upsertExercise(e.toEntity())
        return if (e.id == 0L) id else e.id
    }

    suspend fun exerciseSetCount(id: Long): Int = dao.countSetsOf(id)

    suspend fun deleteExercise(id: Long) = db.withTransaction {
        dao.deleteSetsOf(id)
        dao.deleteSessionExercisesOf(id)
        dao.deleteRoutineExercisesOf(id)
        dao.deleteExercise(id)
    }

    /** Adds the bundled popular exercises (and optionally sample routines) that are not present yet. */
    suspend fun addPopularExercises(withRoutines: Boolean) = db.withTransaction {
        var parts = dao.allBodyParts()
        for (bp in DefaultBodyParts.all) {
            if (parts.none { it.name.equals(bp.name, true) }) dao.upsertBodyPart(bp.copy(id = 0).toEntity())
        }
        parts = dao.allBodyParts()
        val byName = parts.associateBy { it.name.lowercase() }
        val existing = dao.allExercises().associateBy { it.name.trim().lowercase() }.toMutableMap()
        for (seed in SeedData.exercises) {
            if (seed.name.lowercase() in existing) continue
            val bpId = byName[seed.bodyPart.lowercase()]?.id ?: parts.first().id
            val id = dao.upsertExercise(ExerciseEntity(name = seed.name, bodyPartId = bpId, type = seed.type.name))
            existing[seed.name.lowercase()] = ExerciseEntity(id, seed.name, bpId, seed.type.name)
        }
        if (withRoutines) {
            val routines = dao.allRoutines()
            for (r in SeedData.routines) {
                if (routines.any { it.name.equals(r.name, true) }) continue
                val rid = dao.upsertRoutine(RoutineEntity(name = r.name, reuseRest = false, sortOrder = dao.nextRoutineOrder()))
                dao.insertRoutineExercises(r.items.mapIndexedNotNull { i, item ->
                    val ex = existing[item.exercise.lowercase()] ?: return@mapIndexedNotNull null
                    RoutineExerciseEntity(routineId = rid, exerciseId = ex.id, position = i, restSeconds = item.rest, supersetGroup = item.superset.toLong())
                })
            }
        }
    }

    /** First launch: default body parts and the popular exercise catalogue. */
    suspend fun seedIfEmpty() {
        if (dao.allBodyParts().isEmpty() && dao.allExercises().isEmpty()) addPopularExercises(withRoutines = true)
    }

    // ---------------------------------------------------------------- routines

    suspend fun saveRoutine(routine: Routine, items: List<RoutineExercise>): Long = db.withTransaction {
        val order = if (routine.id == 0L) dao.nextRoutineOrder() else routine.sortOrder
        val id = dao.upsertRoutine(routine.copy(sortOrder = order).toEntity()).let { if (routine.id == 0L) it else routine.id }
        dao.clearRoutineExercises(id)
        dao.insertRoutineExercises(items.mapIndexed { i, it -> it.copy(id = 0, routineId = id, position = i).toEntity() })
        id
    }

    suspend fun deleteRoutine(id: Long) = db.withTransaction {
        dao.clearRoutineExercises(id)
        dao.deleteRoutineRow(id)
    }

    suspend fun duplicateRoutine(id: Long): Long? = db.withTransaction {
        val r = dao.routine(id) ?: return@withTransaction null
        val items = dao.routineExercisesOf(id)
        val newId = dao.upsertRoutine(r.copy(id = 0, name = "${r.name} (copy)", sortOrder = dao.nextRoutineOrder()))
        dao.insertRoutineExercises(items.map { it.copy(id = 0, routineId = newId) })
        newId
    }

    suspend fun reorderRoutines(orderedIds: List<Long>) = db.withTransaction {
        val all = dao.allRoutines().associateBy { it.id }
        dao.updateRoutines(orderedIds.mapIndexedNotNull { i, id -> all[id]?.copy(sortOrder = i) })
    }

    // ---------------------------------------------------------------- sessions

    suspend fun unfinishedSession(): Session? {
        val list = dao.unfinishedSessions()
        // Empty abandoned sessions are discarded, like in the original app.
        for (s in list) if (dao.countSetsIn(s.id) == 0 && clock() - s.startTime > 12 * 3600_000L) deleteSession(s.id)
        return dao.unfinishedSessions().firstOrNull()?.toModel()
    }

    /** Starts a workout from a routine, or a dynamic one ("select exercises as you go") when [routineId] is null. */
    suspend fun startSession(routineId: Long?): Long = db.withTransaction {
        for (s in dao.unfinishedSessions()) if (dao.countSetsIn(s.id) == 0) deleteSession(s.id)
        val routine = routineId?.let { dao.routine(it) }
        val id = dao.insertSession(
            SessionEntity(routineId = routine?.id, title = routine?.name ?: LegacyCsvParser.DYNAMIC_TITLE, startTime = clock(), finished = false),
        )
        if (routine != null) {
            dao.insertSessionExercises(dao.routineExercisesOf(routine.id).mapIndexed { i, re ->
                SessionExerciseEntity(sessionId = id, exerciseId = re.exerciseId, position = i, supersetGroup = re.supersetGroup, comment = re.comment)
            })
        }
        id
    }

    suspend fun addSessionExercises(sessionId: Long, exerciseIds: List<Long>, supersetGroup: Long = 0) = db.withTransaction {
        val existing = dao.sessionExercisesOf(sessionId)
        var pos = (existing.maxOfOrNull { it.position } ?: -1) + 1
        val present = existing.map { it.exerciseId }.toHashSet()
        dao.insertSessionExercises(exerciseIds.filter { present.add(it) }.map {
            SessionExerciseEntity(sessionId = sessionId, exerciseId = it, position = pos++, supersetGroup = supersetGroup)
        })
    }

    suspend fun removeSessionExercise(sessionId: Long, exerciseId: Long) = db.withTransaction {
        dao.sessionExercisesOf(sessionId).filter { it.exerciseId == exerciseId }.forEach { dao.deleteSessionExercise(it.id) }
        dao.deleteSetsOfIn(sessionId, exerciseId)
        renumberSessionExercises(sessionId)
    }

    suspend fun reorderSessionExercises(sessionId: Long, orderedExerciseIds: List<Long>) = db.withTransaction {
        val existing = dao.sessionExercisesOf(sessionId).map { it.exerciseId }
        val logged = dao.allSets().filter { it.sessionId == sessionId }.map { it.exerciseId }
        require(orderedExerciseIds.size == orderedExerciseIds.distinct().size &&
            orderedExerciseIds.toSet() == (existing + logged).toSet()) { "The exercise list changed. Reopen the workout and try again." }
        addSessionExercises(sessionId, orderedExerciseIds)
        val positions = orderedExerciseIds.withIndex().associate { it.value to it.index }
        dao.updateSessionExercises(dao.sessionExercisesOf(sessionId).map { it.copy(position = positions.getValue(it.exerciseId)) })
    }

    suspend fun setSessionSuperset(sessionId: Long, exerciseIds: Set<Long>, group: Long) = db.withTransaction {
        dao.updateSessionExercises(dao.sessionExercisesOf(sessionId).filter { it.exerciseId in exerciseIds }.map { it.copy(supersetGroup = group) })
    }

    /** Marks an exercise of this workout as skipped with an optional [reason], or clears the skip when [reason] is null. */
    suspend fun setSkipped(sessionId: Long, exerciseId: Long, reason: String?) = db.withTransaction {
        dao.updateSessionExercises(dao.sessionExercisesOf(sessionId).filter { it.exerciseId == exerciseId }.map { it.copy(skipReason = reason?.trim()) })
    }

    /** Replaces an exercise in this session without changing its sets' values or timestamps. */
    suspend fun replaceSessionExercise(sessionId: Long, from: Long, to: Long) = db.withTransaction {
        if (from == to) return@withTransaction
        val list = dao.sessionExercisesOf(sessionId)
        val sets = dao.setsOfIn(sessionId, from)
        require(list.any { it.exerciseId == from } || sets.isNotEmpty()) { "The exercise is no longer in this workout." }
        require(dao.allExercises().any { it.id == to }) { "The replacement exercise no longer exists." }
        require(list.none { it.exerciseId == to } && dao.setsOfIn(sessionId, to).isEmpty()) { "That exercise is already in this workout. Move individual sets instead." }
        addSessionExercises(sessionId, listOf(from), sets.firstOrNull()?.supersetGroup ?: 0)
        dao.updateSessionExercises(dao.sessionExercisesOf(sessionId).filter { it.exerciseId == from }.map { it.copy(exerciseId = to) })
        dao.moveSetsIn(sessionId, from, to)
    }

    private suspend fun renumberSessionExercises(sessionId: Long) {
        dao.updateSessionExercises(dao.sessionExercisesOf(sessionId).mapIndexed { i, se -> se.copy(position = i) })
    }

    suspend fun logSet(
        sessionId: Long, exerciseId: Long, weight: Double, reps: Int, durationSeconds: Int, difficulty: Int, notes: String,
        timestamp: Long? = null,
    ): LoggedSet = db.withTransaction {
        val se = dao.sessionExercisesOf(sessionId)
        if (se.none { it.exerciseId == exerciseId }) {
            dao.insertSessionExercise(SessionExerciseEntity(sessionId = sessionId, exerciseId = exerciseId, position = (se.maxOfOrNull { it.position } ?: -1) + 1))
        }
        val group = se.firstOrNull { it.exerciseId == exerciseId }?.supersetGroup ?: 0
        // Logging a set means the exercise was done after all.
        se.filter { it.exerciseId == exerciseId && it.skipReason != null }.takeIf { it.isNotEmpty() }
            ?.let { dao.updateSessionExercises(it.map { e -> e.copy(skipReason = null) }) }
        val number = (dao.setsOfIn(sessionId, exerciseId).maxOfOrNull { it.setNumber } ?: 0) + 1
        val entity = SetEntity(
            sessionId = sessionId, exerciseId = exerciseId, setNumber = number, weight = weight, reps = reps,
            durationSeconds = durationSeconds, timestamp = timestamp ?: clock(), difficulty = difficulty, notes = notes.trim(), supersetGroup = group,
        )
        entity.copy(id = dao.insertSet(entity)).toModel()
    }

    suspend fun updateSet(set: LoggedSet) = dao.updateSet(set.toEntity())

    suspend fun reorderSets(sessionId: Long, exerciseId: Long, orderedSetIds: List<Long>) = db.withTransaction {
        val sets = dao.setsOfIn(sessionId, exerciseId).associateBy { it.id }
        require(orderedSetIds.size == sets.size && orderedSetIds.toSet() == sets.keys) {
            "The set list changed. Reopen the workout and try again."
        }
        orderedSetIds.forEachIndexed { index, id -> dao.updateSet(sets.getValue(id).copy(setNumber = index + 1)) }
    }

    suspend fun moveSetToExercise(setId: Long, exerciseId: Long) = db.withTransaction {
        val set = requireNotNull(dao.set(setId)) { "The set no longer exists." }
        if (set.exerciseId == exerciseId) return@withTransaction
        require(dao.allExercises().any { it.id == exerciseId }) { "The replacement exercise no longer exists." }
        addSessionExercises(set.sessionId, listOf(exerciseId))
        val target = dao.sessionExercisesOf(set.sessionId).first { it.exerciseId == exerciseId }
        val number = (dao.setsOfIn(set.sessionId, exerciseId).maxOfOrNull { it.setNumber } ?: 0) + 1
        dao.updateSet(set.copy(exerciseId = exerciseId, setNumber = number, supersetGroup = target.supersetGroup))
        dao.setsOfIn(set.sessionId, set.exerciseId).forEachIndexed { index, remaining ->
            dao.updateSet(remaining.copy(setNumber = index + 1))
        }
    }

    suspend fun setRest(setId: Long, seconds: Int) = dao.setRest(setId, seconds)

    /** Deletes a set and renumbers the remaining sets of that exercise in the session. */
    suspend fun deleteSet(id: Long) = db.withTransaction {
        val s = dao.set(id) ?: return@withTransaction
        dao.deleteSet(id)
        dao.setsOfIn(s.sessionId, s.exerciseId).forEachIndexed { i, it -> if (it.setNumber != i + 1) dao.updateSet(it.copy(setNumber = i + 1)) }
    }

    suspend fun lastSetIn(sessionId: Long): LoggedSet? = dao.lastSetIn(sessionId)?.toModel()

    /** Finishes a workout. Returns false when it had no sets and was discarded instead. */
    suspend fun finishSession(id: Long): Boolean = db.withTransaction {
        val s = dao.session(id) ?: return@withTransaction false
        if (dao.countSetsIn(id) == 0) {
            deleteSession(id)
            return@withTransaction false
        }
        val last = dao.lastSetIn(id)
        val now = clock()
        // Guard against a workout left open for hours: end at most 30 minutes after the last set.
        val end = if (last != null) minOf(now, last.timestamp + maxOf(last.restSeconds * 1000L, 30 * 60_000L)) else now
        dao.updateSession(s.copy(finished = true, durationSeconds = ((end - s.startTime) / 1000).coerceAtLeast(60)))
        true
    }

    suspend fun updateSession(session: Session) = dao.updateSession(session.toEntity())

    /** Moves a session (and the timestamps of its sets) to a new start time. */
    suspend fun moveSession(id: Long, newStart: Long, title: String, durationSeconds: Long, notes: String) = db.withTransaction {
        val s = dao.session(id) ?: return@withTransaction
        val delta = newStart - s.startTime
        dao.updateSession(s.copy(startTime = newStart, title = title, durationSeconds = durationSeconds, notes = notes))
        if (delta != 0L) dao.allSets().filter { it.sessionId == id }.forEach { dao.updateSet(it.copy(timestamp = it.timestamp + delta)) }
    }

    suspend fun deleteSession(id: Long) = db.withTransaction {
        dao.deleteSetsIn(id)
        dao.deleteSessionExercisesIn(id)
        dao.deleteSessionRow(id)
    }

    /** "Save performed exercises as a new routine". */
    suspend fun saveSessionAsRoutine(sessionId: Long, name: String): Long = db.withTransaction {
        val sets = dao.allSets().filter { it.sessionId == sessionId }
        val ses = dao.sessionExercisesOf(sessionId).filter { se -> sets.any { it.exerciseId == se.exerciseId } }
        val rid = dao.upsertRoutine(RoutineEntity(name = name, sortOrder = dao.nextRoutineOrder()))
        dao.insertRoutineExercises(ses.mapIndexed { i, se ->
            val rest = sets.filter { it.exerciseId == se.exerciseId && it.restSeconds > 0 }.groupingBy { it.restSeconds }.eachCount()
                .maxByOrNull { it.value }?.key ?: 0
            RoutineExerciseEntity(routineId = rid, exerciseId = se.exerciseId, position = i, restSeconds = rest, comment = se.comment, supersetGroup = se.supersetGroup)
        })
        dao.session(sessionId)?.let { dao.updateSession(it.copy(routineId = rid, title = name)) }
        rid
    }

    // ---------------------------------------------------------------- measurements

    /** Saves a measurement; like the original app there is at most one value per type and day. */
    suspend fun saveMeasurement(m: Measurement, zone: ZoneId = ZoneId.systemDefault()): Long = db.withTransaction {
        val day = Instant.ofEpochMilli(m.timestamp).atZone(zone).toLocalDate()
        val from = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val sameDay = dao.measurementIn(m.type.name, from, to)
        if (sameDay != null && sameDay.id != m.id) {
            if (m.id != 0L) dao.deleteMeasurement(m.id)
            dao.upsertMeasurement(m.copy(id = sameDay.id).toEntity())
            sameDay.id
        } else {
            val id = dao.upsertMeasurement(m.toEntity())
            if (m.id == 0L) id else m.id
        }
    }

    suspend fun deleteMeasurement(id: Long) = dao.deleteMeasurement(id)

    // ---------------------------------------------------------------- bulk

    suspend fun replaceAll(b: DataBundle) = dao.replaceAll(
        b.bodyParts.map { it.toEntity() }, b.exercises.map { it.toEntity() }, b.routines.map { it.toEntity() },
        b.routineExercises.map { it.toEntity() }, b.sessions.map { it.toEntity() }, b.sessionExercises.map { it.toEntity() },
        b.sets.map { it.toEntity() }, b.measurements.map { it.toEntity() },
    )
}
