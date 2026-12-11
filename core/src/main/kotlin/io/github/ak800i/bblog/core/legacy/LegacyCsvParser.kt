package io.github.ak800i.bblog.core.legacy

import io.github.ak800i.bblog.core.csv.CsvTokenizer
import io.github.ak800i.bblog.core.model.*
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeParseException

class LegacyFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class ImportResult(val bundle: DataBundle, val skippedRows: Int = 0)

/**
 * Parses `bodybuilding_log.csv` exported by the original app.
 * Columns (by position; the header is localised): Date, Exercise, Set #, Weight, Reps, Rest, Routine.
 */
object LegacyCsvParser {
    const val DYNAMIC_TITLE = "Workout"
    private const val SET_SECONDS = 30L

    private data class Row(val date: LocalDate, val exercise: String, val setNumber: Int, val weight: Double, val reps: Int, val rest: Int, val routine: String)

    fun parse(text: String, zone: ZoneId): ImportResult {
        val records = CsvTokenizer.parse(text)
        val rows = mutableListOf<Row>()
        var skipped = 0
        records.forEachIndexed { index, rec ->
            val row = parseRow(rec)
            if (row == null) {
                val isHeader = index == 0 && rec.size >= 6
                if (!isHeader && rec.any { it.isNotBlank() }) skipped++
            } else {
                rows += row
            }
        }
        if (rows.isEmpty()) throw LegacyFormatException("No workout rows found. Is this the CSV exported by Bodybuilding Workout Log?")

        val exerciseIds = LinkedHashMap<String, Long>()
        rows.forEach { exerciseIds.getOrPut(it.exercise) { exerciseIds.size + 1L } }
        val exercises = exerciseIds.map { (name, id) -> Exercise(id, name, DefaultBodyParts.OTHER_ID) }

        val routineIds = LinkedHashMap<String, Long>()
        rows.filter { it.routine.isNotBlank() }.sortedBy { it.date }.forEach { routineIds.getOrPut(it.routine) { routineIds.size + 1L } }

        val groups = rows.groupBy { it.date to it.routine }.entries.sortedWith(compareBy({ it.key.first }, { it.key.second }))
        val sessions = mutableListOf<Session>()
        val sessionExercises = mutableListOf<SessionExercise>()
        val sets = mutableListOf<LoggedSet>()
        val perDayCount = HashMap<LocalDate, Int>()
        val latestRoutineOrder = HashMap<Long, List<Long>>()
        for ((key, groupRows) in groups) {
            val (date, routine) = key
            val dayIndex = perDayCount.merge(date, 1, Int::plus)!! - 1
            val start = date.atTime(LocalTime.NOON).plusHours(dayIndex.toLong()).atZone(zone).toInstant().toEpochMilli()
            val sessionId = sessions.size + 1L
            val routineId = routineIds[routine]
            var offset = 0L
            val orderedRows = groupRows.sortedWith(compareBy({ exerciseIds.getValue(it.exercise) }, { it.setNumber }))
                .let { r -> val firstSeen = groupRows.map { it.exercise }.distinct(); r.sortedBy { firstSeen.indexOf(it.exercise) } }
            val exerciseOrder = orderedRows.map { exerciseIds.getValue(it.exercise) }.distinct()
            exerciseOrder.forEachIndexed { pos, exId ->
                sessionExercises += SessionExercise(sessionExercises.size + 1L, sessionId, exId, pos)
            }
            for (r in orderedRows) {
                offset += SET_SECONDS
                sets += LoggedSet(
                    id = sets.size + 1L,
                    sessionId = sessionId,
                    exerciseId = exerciseIds.getValue(r.exercise),
                    setNumber = r.setNumber,
                    weight = r.weight,
                    reps = r.reps,
                    restSeconds = r.rest,
                    timestamp = start + offset * 1000,
                )
                offset += r.rest.coerceAtLeast(0)
            }
            sessions += Session(sessionId, routineId, routine.ifBlank { DYNAMIC_TITLE }, start, offset, finished = true)
            if (routineId != null) latestRoutineOrder[routineId] = exerciseOrder
        }

        val routines = routineIds.map { (name, id) -> Routine(id, name, sortOrder = id.toInt() - 1) }
        val routineExercises = mutableListOf<RoutineExercise>()
        routines.forEach { r ->
            latestRoutineOrder[r.id].orEmpty().forEachIndexed { pos, exId ->
                routineExercises += RoutineExercise(routineExercises.size + 1L, r.id, exId, pos)
            }
        }

        return ImportResult(
            DataBundle(
                bodyParts = DefaultBodyParts.all,
                exercises = exercises,
                routines = routines,
                routineExercises = routineExercises,
                sessions = sessions,
                sessionExercises = sessionExercises,
                sets = sets,
            ),
            skipped,
        )
    }

    private fun parseRow(rec: List<String>): Row? {
        if (rec.size < 6) return null
        val date = try { LocalDate.parse(rec[0].trim()) } catch (e: DateTimeParseException) { return null }
        val name = rec[1].trim().ifEmpty { return null }
        val setNumber = rec[2].trim().toIntOrNull() ?: return null
        val weight = rec[3].trim().replace(',', '.').toDoubleOrNull() ?: return null
        val reps = rec[4].trim().toIntOrNull() ?: rec[4].trim().replace(',', '.').toDoubleOrNull()?.toInt() ?: return null
        val rest = rec[5].trim().toIntOrNull() ?: 0
        val routine = rec.getOrNull(6)?.trim().orEmpty()
        return Row(date, name, setNumber, weight, reps, rest, routine)
    }
}
