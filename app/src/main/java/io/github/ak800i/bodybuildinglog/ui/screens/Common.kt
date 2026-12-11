package io.github.ak800i.bodybuildinglog.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bblog.core.model.ExerciseType
import io.github.ak800i.bblog.core.model.LoggedSet
import io.github.ak800i.bblog.core.model.MeasurementType
import io.github.ak800i.bblog.core.model.MeasurementUnitKind
import io.github.ak800i.bblog.core.records.Record
import io.github.ak800i.bblog.core.records.RecordKind
import io.github.ak800i.bodybuildinglog.data.AppSettings
import io.github.ak800i.bodybuildinglog.data.WeightUnit
import io.github.ak800i.bodybuildinglog.ui.Fmt
import io.github.ak800i.bodybuildinglog.ui.components.LocalContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun rememberData(): DataBundle? {
    val data by LocalContainer.current.repo.data.collectAsStateWithLifecycle()
    return data
}

/** Runs [compute] off the main thread whenever [keys] change; keeps the previous result while recomputing. */
@Composable
fun <T> rememberComputed(vararg keys: Any?, compute: () -> T): State<T?> =
    produceState<T?>(null, *keys) { value = withContext(Dispatchers.Default) { compute() } }

enum class Period(val label: String, val days: Long?) {
    W4("4 weeks", 28), M3("3 months", 91), M6("6 months", 182), Y1("1 year", 365), ALL("All time", null);

    fun from(now: Long = System.currentTimeMillis()): Long? = days?.let {
        LocalDate.now().minusDays(it - 1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli().coerceAtMost(now)
    }
}

fun MeasurementType.unit(s: AppSettings): String = when (kind) {
    MeasurementUnitKind.BODY_WEIGHT -> s.weightUnit.label
    MeasurementUnitKind.PERCENT -> "%"
    MeasurementUnitKind.LENGTH -> s.lengthUnit.label
}

fun parseNumber(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

/** Accepts "90", "1:30" or "1:02:03". */
fun parseDuration(text: String): Int? {
    val parts = text.trim().split(':')
    if (parts.any { it.isBlank() || it.toIntOrNull() == null }) return null
    return parts.fold(0) { acc, p -> acc * 60 + p.toInt() }.takeIf { it >= 0 }
}

fun recordKindLabel(kind: RecordKind): String = when (kind) {
    RecordKind.BEST_ONE_RM -> "Best est. 1RM"
    RecordKind.MAX_WEIGHT -> "Heaviest weight"
    RecordKind.VOLUME -> "Most volume"
    RecordKind.REPS_AT_WEIGHT -> "More reps"
    RecordKind.MAX_REPS -> "Most reps"
    RecordKind.MAX_DURATION -> "Longest set"
}

/** Value and improvement text for a record, e.g. "105 kg" / "+2.5 kg". */
fun recordText(r: Record, unit: WeightUnit): Pair<String, String> = when (r.kind) {
    RecordKind.BEST_ONE_RM ->
        "${Fmt.num1(r.value)} ${unit.label}" to (r.previous?.let { Fmt.delta(Math.round((r.value - it) * 10) / 10.0, " ${unit.label}") } ?: "first time")
    RecordKind.MAX_WEIGHT, RecordKind.VOLUME ->
        Fmt.weight(r.value, unit) to (r.previous?.let { Fmt.delta(r.value - it, " ${unit.label}") } ?: "first time")
    RecordKind.REPS_AT_WEIGHT -> "${r.value.toInt()} reps @ ${Fmt.weight(r.weight ?: 0.0, unit)}" to "+${r.extraReps ?: 0} reps"
    RecordKind.MAX_REPS -> "${r.value.toInt()} reps" to (r.previous?.let { Fmt.delta(r.value - it, " reps") } ?: "first time")
    RecordKind.MAX_DURATION -> Fmt.clock(r.value.toLong()) to (r.previous?.let { "+" + Fmt.clock((r.value - it).toLong()) } ?: "first time")
}

/** Short description of a set for an exercise type, including the unit when weight matters. */
fun setText(s: LoggedSet, type: ExerciseType, unit: WeightUnit): String = when (type) {
    ExerciseType.WEIGHT_REPS -> if (s.weight == 0.0) "${s.reps} reps" else "${Fmt.num(s.weight)} ${unit.label} × ${s.reps}"
    else -> Fmt.set(s, type)
}
