package io.github.ak800i.bodybuildinglog.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.ak800i.bblog.core.model.ExerciseType
import io.github.ak800i.bblog.core.model.LoggedSet
import io.github.ak800i.bodybuildinglog.data.WeightUnit
import io.github.ak800i.bodybuildinglog.ui.Fmt
import io.github.ak800i.bodybuildinglog.ui.screens.parseDuration
import io.github.ak800i.bodybuildinglog.ui.screens.parseNumber
import io.github.ak800i.bodybuildinglog.ui.theme.DifficultyColors
import io.github.ak800i.bodybuildinglog.ui.theme.DifficultyNames

/** Difficulty 0 (warm-up / not rated) to 5. */
@Composable
fun DifficultySelector(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        DifficultyNames.forEachIndexed { i, name ->
            FilterChip(
                selected = selected == i,
                onClick = { onSelect(i) },
                label = { Text(name) },
                leadingIcon = { ColorDot(DifficultyColors[i], 10) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = DifficultyColors[i].copy(alpha = 0.25f)),
            )
        }
    }
}

data class SetValues(val weight: Double, val reps: Int, val durationSeconds: Int, val restSeconds: Int, val difficulty: Int, val notes: String)

/** Edits a logged set, or creates one when [set] is null ([prefill] supplies the starting values). */
@Composable
fun SetEditDialog(
    set: LoggedSet?,
    type: ExerciseType,
    title: String,
    unit: WeightUnit,
    weightStep: Double,
    onDismiss: () -> Unit,
    onSave: (SetValues) -> Unit,
    onDelete: (() -> Unit)? = null,
    prefill: LoggedSet? = null,
) {
    val src = set ?: prefill
    var weight by remember { mutableStateOf(src?.let { Fmt.plain(it.weight) } ?: if (type == ExerciseType.WEIGHT_REPS) "" else "0") }
    var reps by remember { mutableStateOf(src?.reps?.toString() ?: "") }
    var duration by remember { mutableStateOf(src?.durationSeconds?.takeIf { it > 0 }?.let { Fmt.clock(it.toLong()) } ?: "") }
    var rest by remember { mutableStateOf(set?.restSeconds?.takeIf { it > 0 }?.toString() ?: "") }
    var difficulty by remember { mutableIntStateOf(src?.difficulty ?: 0) }
    var notes by remember { mutableStateOf(set?.notes ?: "") }
    val w = parseNumber(weight.ifBlank { "0" })
    val r = reps.ifBlank { "0" }.toIntOrNull()
    val d = if (duration.isBlank()) 0 else parseDuration(duration)
    val restValue = if (rest.isBlank()) 0 else rest.toIntOrNull()
    val valid = w != null && r != null && r >= 0 && d != null && restValue != null && restValue >= 0 && when (type) {
        ExerciseType.WEIGHT_REPS, ExerciseType.REPS_ONLY -> r > 0
        ExerciseType.TIME -> d > 0
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (type == ExerciseType.TIME) {
                    NumberStepper("Duration (m:ss)", duration, { duration = it }, { step ->
                        duration = Fmt.clock(((parseDuration(duration) ?: 0) + step * 5).coerceAtLeast(0).toLong())
                    }, decimal = false, style = MaterialTheme.typography.titleLarge)
                }
                NumberStepper(
                    if (type == ExerciseType.WEIGHT_REPS) "Weight" else "Added weight", weight, { weight = it },
                    { step -> weight = Fmt.plain((parseNumber(weight) ?: 0.0) + step * weightStep) },
                    suffix = unit.label, style = MaterialTheme.typography.titleLarge,
                )
                if (type != ExerciseType.TIME) {
                    NumberStepper("Reps", reps, { reps = it.filter(Char::isDigit) }, { step ->
                        reps = ((reps.toIntOrNull() ?: 0) + step).coerceAtLeast(0).toString()
                    }, decimal = false, style = MaterialTheme.typography.titleLarge)
                }
                OutlinedTextField(
                    rest, { rest = it.filter(Char::isDigit) }, label = { Text("Rest after set (seconds)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                )
                Text("Difficulty", style = MaterialTheme.typography.labelLarge)
                DifficultySelector(difficulty, { difficulty = it })
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                onSave(SetValues(w!!, if (type == ExerciseType.TIME) r ?: 0 else r!!, d ?: 0, restValue ?: 0, difficulty, notes.trim()))
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = { onDelete(); onDismiss() }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
