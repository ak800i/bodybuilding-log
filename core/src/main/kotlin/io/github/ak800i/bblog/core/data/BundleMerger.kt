package io.github.ak800i.bblog.core.data

import io.github.ak800i.bblog.core.model.*

/** Merges imported data into existing data, matching body parts, exercises and routines by name and skipping duplicate workouts. */
object BundleMerger {
    private fun key(name: String) = name.trim().lowercase()

    fun merge(existing: DataBundle, incoming: DataBundle): DataBundle {
        val bodyParts = existing.bodyParts.toMutableList()
        val bpMap = HashMap<Long, Long>()
        var nextBp = (bodyParts.maxOfOrNull { it.id } ?: 0L) + 1
        for (bp in incoming.bodyParts) {
            val match = bodyParts.firstOrNull { key(it.name) == key(bp.name) }
            bpMap[bp.id] = match?.id ?: (nextBp++).also { bodyParts += bp.copy(id = it, sortOrder = bodyParts.size) }
        }
        val fallbackBp = bodyParts.firstOrNull { key(it.name) == "other" }?.id ?: bodyParts.firstOrNull()?.id ?: DefaultBodyParts.OTHER_ID

        val exercises = existing.exercises.toMutableList()
        val exMap = HashMap<Long, Long>()
        var nextEx = (exercises.maxOfOrNull { it.id } ?: 0L) + 1
        for (ex in incoming.exercises) {
            val match = exercises.firstOrNull { key(it.name) == key(ex.name) }
            exMap[ex.id] = match?.id ?: (nextEx++).also { exercises += ex.copy(id = it, name = ex.name.trim(), bodyPartId = bpMap[ex.bodyPartId] ?: fallbackBp) }
        }

        val routines = existing.routines.toMutableList()
        val routineExercises = existing.routineExercises.toMutableList()
        val routineMap = HashMap<Long, Long>()
        var nextRoutine = (routines.maxOfOrNull { it.id } ?: 0L) + 1
        var nextRe = (routineExercises.maxOfOrNull { it.id } ?: 0L) + 1
        for (r in incoming.routines) {
            val match = routines.firstOrNull { key(it.name) == key(r.name) }
            if (match != null) { routineMap[r.id] = match.id; continue }
            val id = nextRoutine++
            routineMap[r.id] = id
            routines += r.copy(id = id, sortOrder = routines.size)
            incoming.routineExercises.filter { it.routineId == r.id && it.exerciseId in exMap }.forEach { re ->
                routineExercises += re.copy(id = nextRe++, routineId = id, exerciseId = exMap.getValue(re.exerciseId))
            }
        }

        val sessions = existing.sessions.toMutableList()
        val sessionExercises = existing.sessionExercises.toMutableList()
        val sets = existing.sets.toMutableList()
        val existingKeys = existing.sessions.map { it.startTime to key(it.title) }.toHashSet()
        var nextSession = (sessions.maxOfOrNull { it.id } ?: 0L) + 1
        var nextSe = (sessionExercises.maxOfOrNull { it.id } ?: 0L) + 1
        var nextSet = (sets.maxOfOrNull { it.id } ?: 0L) + 1
        val incomingSets = incoming.sets.groupBy { it.sessionId }
        val incomingSe = incoming.sessionExercises.groupBy { it.sessionId }
        for (s in incoming.sessions) {
            if ((s.startTime to key(s.title)) in existingKeys) continue
            val id = nextSession++
            sessions += s.copy(id = id, routineId = s.routineId?.let { routineMap[it] })
            incomingSe[s.id].orEmpty().filter { it.exerciseId in exMap }.forEach {
                sessionExercises += it.copy(id = nextSe++, sessionId = id, exerciseId = exMap.getValue(it.exerciseId))
            }
            incomingSets[s.id].orEmpty().filter { it.exerciseId in exMap }.forEach {
                sets += it.copy(id = nextSet++, sessionId = id, exerciseId = exMap.getValue(it.exerciseId))
            }
        }

        val measurements = existing.measurements.toMutableList()
        val mKeys = measurements.map { it.type to it.timestamp }.toHashSet()
        var nextM = (measurements.maxOfOrNull { it.id } ?: 0L) + 1
        incoming.measurements.filter { (it.type to it.timestamp) !in mKeys }.forEach { measurements += it.copy(id = nextM++) }

        return DataBundle(bodyParts, exercises, routines, routineExercises, sessions, sessionExercises, sets, measurements)
    }
}

object UnitConversion {
    const val KG_TO_LB = 2.20462262
    const val LB_TO_KG = 1 / KG_TO_LB
    const val CM_TO_IN = 1 / 2.54
    const val IN_TO_CM = 2.54

    /** Multiplies every lifted weight and body-weight measurement by [factor]. */
    fun convertWeights(data: DataBundle, factor: Double): DataBundle = data.copy(
        sets = data.sets.map { it.copy(weight = round(it.weight * factor)) },
        measurements = data.measurements.map {
            if (it.type.kind == MeasurementUnitKind.BODY_WEIGHT) it.copy(value = round(it.value * factor)) else it
        },
    )

    fun convertLengths(data: DataBundle, factor: Double): DataBundle = data.copy(
        measurements = data.measurements.map {
            if (it.type.kind == MeasurementUnitKind.LENGTH) it.copy(value = round(it.value * factor), valueLeft = it.valueLeft?.let { v -> round(v * factor) }) else it
        },
    )

    private fun round(v: Double) = Math.round(v * 1000) / 1000.0
}
