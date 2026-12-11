package io.github.ak800i.bblog.core.legacy

import io.github.ak800i.bblog.core.model.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Converts the original app's SQLite database (any schema version) into a [DataBundle]. */
object LegacyDbMapper {
    const val DELETED_ROUTINE_TITLE = "Deleted routine"
    const val DYNAMIC_TITLE = LegacyCsvParser.DYNAMIC_TITLE
    private val palette = listOf(0xFF1E88E5, 0xFF43A047, 0xFFF4511E, 0xFF8E24AA, 0xFF00897B, 0xFFFDD835, 0xFF6D4C41, 0xFF546E7A)

    private class RawSet(
        val id: Long, val exerciseId: Long, val routineId: Long, val order: Int, val weight: Double, val reps: Int,
        val rest: Int, val ts: Long, val notes: String, val sessionId: Long?, val difficulty: Int, val superset: Long,
    )

    fun map(src: LegacyRowSource, zone: ZoneId): ImportResult {
        val tables = src.tables()
        fun rows(t: String) = if (t in tables) src.rows(t) else emptyList()
        var skipped = 0

        // Body parts
        val bodyParts = rows("body_parts").mapIndexedNotNull { i, r ->
            val id = r.long("_id") ?: return@mapIndexedNotNull null
            val default = DefaultBodyParts.all.firstOrNull { it.id == id }
            BodyPart(
                id = id,
                name = r.string("name")?.takeIf { it.isNotBlank() } ?: default?.name ?: "Body part $id",
                color = parseColor(r["color"]) ?: default?.color ?: palette[(id % palette.size).toInt()],
                sortOrder = i,
            )
        }.ifEmpty { DefaultBodyParts.all }.toMutableList()
        val fallbackBodyPart: Long = bodyParts.firstOrNull { it.name.equals("Other", ignoreCase = true) }?.id ?: run {
            val id = if (bodyParts.none { it.id == DefaultBodyParts.OTHER_ID }) DefaultBodyParts.OTHER_ID else bodyParts.maxOf { it.id } + 1
            bodyParts += BodyPart(id, "Other", 0xFFB4C71F, bodyParts.size)
            id
        }
        val bodyPartIds = bodyParts.map { it.id }.toSet()

        // Exercises
        val exercises = LinkedHashMap<Long, Exercise>()
        rows("exercises").forEach { r ->
            val id = r.long("_id") ?: return@forEach
            val bp = r.long("body_part_id")?.takeIf { it in bodyPartIds } ?: fallbackBodyPart
            exercises[id] = Exercise(id, r.string("name")?.takeIf { it.isNotBlank() } ?: "Exercise #$id", bp)
        }
        fun ensureExercise(id: Long) {
            if (id !in exercises) exercises[id] = Exercise(id, "Deleted exercise #$id", fallbackBodyPart)
        }

        // Routines
        val routines = rows("routines").mapIndexedNotNull { i, r ->
            val id = r.long("_id") ?: return@mapIndexedNotNull null
            Routine(id, r.string("name")?.takeIf { it.isNotBlank() } ?: "Routine $id", reuseRest = (r.long("reuse_rest") ?: 0L) == 1L, sortOrder = i)
        }
        val routineById = routines.associateBy { it.id }
        val routineExercises = mutableListOf<RoutineExercise>()
        rows("routine_exercises")
            .filter { r ->
                val ok = r.long("routine_id") in routineById && r.long("exercise_id") in exercises
                if (!ok) skipped++
                ok
            }
            .groupBy { it.long("routine_id")!! }
            .forEach { (routineId, list) ->
                list.sortedWith(compareBy({ it.long("order_id") ?: 0L }, { it.long("_id") ?: 0L })).forEachIndexed { pos, r ->
                    routineExercises += RoutineExercise(
                        id = r.long("_id") ?: (routineExercises.size + 1L),
                        routineId = routineId,
                        exerciseId = r.long("exercise_id")!!,
                        position = pos,
                        restSeconds = (r.long("rest_time") ?: 0L).toInt().coerceAtLeast(0),
                        comment = r.string("comment").orEmpty(),
                        supersetGroup = r.long("superset_id") ?: 0L,
                    )
                }
            }

        // Sets
        val rawSets = rows("logged_sets").mapNotNull { r ->
            val id = r.long("_id") ?: return@mapNotNull null
            val exerciseId = r.long("exercise_id") ?: return@mapNotNull null
            RawSet(
                id = id,
                exerciseId = exerciseId,
                routineId = r.long("routine_id") ?: 0L,
                order = (r.long("order_id") ?: 0L).toInt(),
                weight = r.double("weight") ?: 0.0,
                reps = (r.long("reps") ?: 0L).toInt(),
                rest = (r.long("rest_after") ?: 0L).toInt().coerceAtLeast(0),
                ts = toMillis(r.long("timestamp") ?: 0L),
                notes = r.string("notes").orEmpty(),
                sessionId = r.long("training_session_id")?.takeIf { it > 0 },
                difficulty = (r.long("difficulty") ?: 0L).toInt().coerceIn(0, 5),
                superset = r.long("superset_id") ?: 0L,
            )
        }

        // Sessions (real + synthetic for sets logged before sessions existed)
        val legacySessions = rows("training_sessions").mapNotNull { r -> r.long("_id")?.let { it to r } }.toMap()
        var nextSyntheticId = (legacySessions.keys.maxOrNull() ?: 0L) + 1
        val syntheticKeys = HashMap<Pair<LocalDate, Long>, Long>()
        val syntheticRoutine = HashMap<Long, Long>()
        val setsBySession = rawSets.groupBy { s ->
            if (s.sessionId != null && s.sessionId in legacySessions) s.sessionId
            else {
                val key = Instant.ofEpochMilli(s.ts).atZone(zone).toLocalDate() to s.routineId
                syntheticKeys.getOrPut(key) { (nextSyntheticId++).also { syntheticRoutine[it] = s.routineId } }
            }
        }

        val sessions = mutableListOf<Session>()
        val sets = mutableListOf<LoggedSet>()
        val sessionExercises = mutableListOf<SessionExercise>()
        val legacySessionExercises = rows("training_session_exercises").groupBy { it.long("trainingSessionId") ?: -1L }

        for ((sessionId, sessionSets) in setsBySession.entries.sortedBy { e -> e.value.minOf { it.ts } }) {
            val legacy = legacySessions[sessionId]
            val legacyRoutineId = legacy?.long("routineId") ?: syntheticRoutine[sessionId] ?: 0L
            val routine = routineById[legacyRoutineId]
            val title = when {
                routine != null -> routine.name
                legacyRoutineId > 0 -> DELETED_ROUTINE_TITLE
                else -> DYNAMIC_TITLE
            }
            val ordered = sessionSets.sortedWith(compareBy({ it.ts }, { it.id }))
            val firstTs = ordered.first().ts
            val legacyStart = legacy?.long("startTimestamp")?.takeIf { it > 0 }?.let(::toMillis)
            val start = minOf(legacyStart ?: firstTs, firstTs)
            val last = ordered.last()
            val computed = ((last.ts - start) / 1000 + last.rest).coerceAtLeast(60)
            val duration = legacy?.long("duration")?.takeIf { it > 0 } ?: computed
            sessions += Session(sessionId, routine?.id, title, start, duration, finished = true)

            val counters = HashMap<Long, Int>()
            for (s in ordered) {
                ensureExercise(s.exerciseId)
                val seq = counters.merge(s.exerciseId, 1, Int::plus)!!
                sets += LoggedSet(
                    id = s.id, sessionId = sessionId, exerciseId = s.exerciseId,
                    setNumber = if (s.order > 0) s.order else seq,
                    weight = s.weight, reps = s.reps, restSeconds = s.rest, timestamp = s.ts,
                    difficulty = s.difficulty, notes = s.notes, supersetGroup = s.superset,
                )
            }

            val fromTable = legacySessionExercises[sessionId].orEmpty()
                .filter { it.long("exerciseId") != null }
                .sortedWith(compareBy({ it.long("orderId") ?: 0L }, { it.long("_id") ?: 0L }))
            val seen = LinkedHashSet<Long>()
            val comments = HashMap<Long, String>()
            val supersets = HashMap<Long, Long>()
            fromTable.forEach { r ->
                val exId = r.long("exerciseId")!!
                ensureExercise(exId)
                if (seen.add(exId)) {
                    comments[exId] = r.string("comment").orEmpty()
                    supersets[exId] = r.long("superset_id") ?: 0L
                }
            }
            ordered.forEach { if (seen.add(it.exerciseId)) supersets[it.exerciseId] = it.superset }
            seen.forEachIndexed { pos, exId ->
                sessionExercises += SessionExercise(
                    id = sessionExercises.size + 1L, sessionId = sessionId, exerciseId = exId, position = pos,
                    supersetGroup = supersets[exId] ?: 0L, comment = comments[exId].orEmpty(),
                )
            }
        }

        // Measurements
        val measurements = rows("measurements").mapNotNull { r ->
            val type = r.long("type")?.toInt()?.let(MeasurementType::fromLegacyId)
            val id = r.long("_id")
            if (type == null || id == null) { skipped++; return@mapNotNull null }
            Measurement(
                id = id, type = type, timestamp = toMillis(r.long("measureTimestamp") ?: 0L),
                value = r.double("sizeRight") ?: 0.0,
                valueLeft = if (type.paired) (r.double("sizeLeft") ?: 0.0) else null,
            )
        }

        return ImportResult(
            DataBundle(
                bodyParts = bodyParts,
                exercises = exercises.values.toList(),
                routines = routines,
                routineExercises = routineExercises,
                sessions = sessions,
                sessionExercises = sessionExercises,
                sets = sets,
                measurements = measurements,
            ),
            skipped,
        )
    }

    /** Original timestamps are seconds; tolerate millisecond values just in case. */
    private fun toMillis(value: Long): Long = if (value > 100_000_000_000L) value else value * 1000

    private fun parseColor(raw: Any?): Long? = when (raw) {
        null -> null
        is Number -> 0xFF000000 or (raw.toLong() and 0xFFFFFF)
        else -> raw.toString().trim().removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16)?.let { 0xFF000000 or it }
    }

    private fun Map<String, Any?>.long(key: String): Long? = when (val v = this[key]) {
        is Number -> v.toLong()
        is String -> v.trim().toLongOrNull() ?: v.trim().toDoubleOrNull()?.toLong()
        else -> null
    }

    private fun Map<String, Any?>.double(key: String): Double? = when (val v = this[key]) {
        is Number -> v.toDouble()
        is String -> v.trim().replace(',', '.').toDoubleOrNull()
        else -> null
    }

    private fun Map<String, Any?>.string(key: String): String? = this[key]?.toString()
}
