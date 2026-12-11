package io.github.ak800i.bblog.core.csv

import io.github.ak800i.bblog.core.model.DataBundle
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Writes the same CSV layout as the original app so the file can be opened anywhere and re-imported. */
object CsvExporter {
    const val FILE_NAME = "bodybuilding_log.csv"
    private val header = listOf("Date", "Exercise", "Set #", "Weight", "Reps", "Rest", "Routine")
    private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun export(bundle: DataBundle, zone: ZoneId): String {
        val exercises = bundle.exercises.associateBy { it.id }
        val sessions = bundle.sessions.associateBy { it.id }
        val routines = bundle.routines.associateBy { it.id }
        val sb = StringBuilder()
        sb.append(header.joinToString(",") { CsvTokenizer.quote(it) }).append('\n')
        val sorted = bundle.sets.filter { sessions.containsKey(it.sessionId) }
            .sortedWith(compareBy({ sessions.getValue(it.sessionId).startTime }, { it.sessionId }, { it.timestamp }, { it.id }))
        for (set in sorted) {
            val session = sessions.getValue(set.sessionId)
            val routineName = session.routineId?.let { routines[it]?.name } ?: ""
            val fields = listOf(
                dateFormat.format(Instant.ofEpochMilli(session.startTime).atZone(zone)),
                exercises[set.exerciseId]?.name ?: "",
                set.setNumber.toString(),
                formatWeight(set.weight),
                set.reps.toString(),
                set.restSeconds.toString(),
                routineName,
            )
            sb.append(fields.joinToString(",") { CsvTokenizer.quote(it) }).append('\n')
        }
        return sb.toString()
    }

    fun formatWeight(value: Double): String {
        if (value == Math.floor(value) && !value.isInfinite()) return "${value.toLong()}.0"
        return BigDecimal.valueOf(value).setScale(3, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    }
}
