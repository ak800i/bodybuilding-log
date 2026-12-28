package io.github.ak800i.bodybuildinglog.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ak800i.bblog.core.model.BodyPart
import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bblog.core.model.Exercise
import io.github.ak800i.bblog.core.model.ExerciseType
import kotlinx.coroutines.launch

val ExerciseType.label: String
    get() = when (this) {
        ExerciseType.WEIGHT_REPS -> "Weight & reps"
        ExerciseType.REPS_ONLY -> "Reps"
        ExerciseType.TIME -> "Time"
    }

/**
 * Full screen exercise chooser grouped by body part. In [multi] mode exercises are checked and confirmed together;
 * otherwise tapping one picks it immediately.
 */
@Composable
fun ExercisePickerDialog(
    data: DataBundle,
    title: String,
    multi: Boolean,
    onDismiss: () -> Unit,
    onPicked: (List<Long>) -> Unit,
    exclude: Set<Long> = emptySet(),
) {
    val container = LocalContainer.current
    val scope = rememberUiScope()
    var query by remember { mutableStateOf("") }
    val checked = remember { mutableStateListOf<Long>() }
    var creating by remember { mutableStateOf(false) }
    val lastUsed = remember(data) {
        val sessionStart = data.sessions.associate { it.id to it.startTime }
        data.sets.groupBy { it.exerciseId }.mapValues { (_, v) -> v.maxOf { sessionStart[it.sessionId] ?: it.timestamp } }
    }

    FullScreenOverlay(onDismiss = onDismiss) {
        // Edge-to-edge like the rest of the app: the bottom action sits above the navigation bar and the keyboard.
        val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars)
        Surface(Modifier.fillMaxSize().testTag("exercise-picker"), color = MaterialTheme.colorScheme.surface) {
            Scaffold(
                contentWindowInsets = WindowInsets(0),
                topBar = {
                    TopAppBar(
                        title = { Text(title) },
                        navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "Close") } },
                        actions = { TextButton(onClick = { creating = true }) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(4.dp)); Text("New") } },
                    )
                },
                bottomBar = {
                    if (multi) {
                        Surface(tonalElevation = 3.dp) {
                            Button(
                                onClick = { onPicked(checked.toList()); onDismiss() },
                                enabled = checked.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().windowInsetsPadding(bottomInsets).padding(16.dp),
                            ) { Text(if (checked.isEmpty()) "Select exercises" else "Add ${checked.size} exercise" + if (checked.size == 1) "" else "s") }
                        }
                    } else {
                        Spacer(Modifier.windowInsetsBottomHeight(bottomInsets))
                    }
                },
            ) { padding ->
                Column(Modifier.padding(padding)) {
                    OutlinedTextField(
                        query, { query = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        placeholder = { Text("Search exercises") },
                        leadingIcon = { Icon(Icons.Filled.Search, null) },
                        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "Clear") } },
                        singleLine = true,
                        shape = MaterialTheme.shapes.extraLarge,
                    )
                    val q = query.trim().lowercase()
                    val groups = data.bodyParts.sortedBy { it.sortOrder }.map { bp ->
                        bp to data.exercises.filter { it.bodyPartId == bp.id && it.id !in exclude && (q.isEmpty() || q in it.name.lowercase()) }
                            .sortedBy { it.name.lowercase() }
                    }.filter { it.second.isNotEmpty() }
                    val orphans = data.exercises.filter { e -> data.bodyParts.none { it.id == e.bodyPartId } && e.id !in exclude && (q.isEmpty() || q in e.name.lowercase()) }
                    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                        if (q.isEmpty() && lastUsed.isNotEmpty()) {
                            val recent = lastUsed.entries.sortedByDescending { it.value }.mapNotNull { e -> data.exercises.firstOrNull { it.id == e.key } }
                                .filter { it.id !in exclude }.take(5)
                            if (recent.isNotEmpty()) {
                                item { SectionHeader("Recently used") }
                                items(recent, key = { "r${it.id}" }) { ex ->
                                    PickerRow(ex, data.bodyParts.firstOrNull { it.id == ex.bodyPartId }, multi, ex.id in checked) {
                                        if (multi) { if (ex.id in checked) checked.remove(ex.id) else checked.add(ex.id) } else { onPicked(listOf(ex.id)); onDismiss() }
                                    }
                                }
                            }
                        }
                        groups.forEach { (bp, list) ->
                            item(key = "h${bp.id}") { SectionHeader(bp.name, color = bp.color.toColor()) }
                            items(list, key = { it.id }) { ex ->
                                PickerRow(ex, bp, multi, ex.id in checked) {
                                    if (multi) { if (ex.id in checked) checked.remove(ex.id) else checked.add(ex.id) } else { onPicked(listOf(ex.id)); onDismiss() }
                                }
                            }
                        }
                        if (orphans.isNotEmpty()) {
                            item { SectionHeader("Uncategorised") }
                            items(orphans, key = { it.id }) { ex ->
                                PickerRow(ex, null, multi, ex.id in checked) {
                                    if (multi) { if (ex.id in checked) checked.remove(ex.id) else checked.add(ex.id) } else { onPicked(listOf(ex.id)); onDismiss() }
                                }
                            }
                        }
                        if (groups.isEmpty() && orphans.isEmpty()) {
                            item {
                                EmptyState(Icons.Filled.Search, "No exercises found", "Create \"${query.trim()}\" as a new exercise.") {
                                    Button(onClick = { creating = true }) { Text("Create exercise") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (creating) {
        ExerciseEditDialog(
            exercise = null,
            initialName = query.trim(),
            bodyParts = data.bodyParts,
            onDismiss = { creating = false },
            onSave = { ex ->
                scope.launch {
                    val id = container.repo.saveExercise(ex)
                    if (multi) checked.add(id) else { onPicked(listOf(id)); onDismiss() }
                }
            },
        )
    }
}

@Composable
private fun PickerRow(ex: Exercise, bp: BodyPart?, multi: Boolean, checked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ColorDot(bp?.color?.toColor() ?: MaterialTheme.colorScheme.outline, 12)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(ex.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (ex.type != ExerciseType.WEIGHT_REPS) Text(ex.type.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (multi) Checkbox(checked = checked, onCheckedChange = { onClick() })
    }
}

@Composable
fun ExerciseEditDialog(
    exercise: Exercise?,
    bodyParts: List<BodyPart>,
    onDismiss: () -> Unit,
    onSave: (Exercise) -> Unit,
    initialName: String = "",
    initialBodyPartId: Long? = null,
    onDelete: (() -> Unit)? = null,
) {
    var name by remember { mutableStateOf(exercise?.name ?: initialName) }
    var bodyPartId by remember {
        mutableStateOf(exercise?.bodyPartId ?: initialBodyPartId ?: bodyParts.firstOrNull { it.name.equals("Other", true) }?.id ?: bodyParts.firstOrNull()?.id ?: 0L)
    }
    var type by remember { mutableStateOf(exercise?.type ?: ExerciseType.WEIGHT_REPS) }
    var notes by remember { mutableStateOf(exercise?.notes ?: "") }
    var expanded by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (exercise == null) "New exercise" else "Edit exercise") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded, { expanded = it }) {
                    val bp = bodyParts.firstOrNull { it.id == bodyPartId }
                    OutlinedTextField(
                        value = bp?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Body part") },
                        leadingIcon = { ColorDot(bp?.color?.toColor() ?: MaterialTheme.colorScheme.outline, 12) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(expanded, { expanded = false }) {
                        bodyParts.sortedBy { it.sortOrder }.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p.name) },
                                leadingIcon = { ColorDot(p.color.toColor(), 12) },
                                onClick = { bodyPartId = p.id; expanded = false },
                            )
                        }
                    }
                }
                Text("Logged as", style = MaterialTheme.typography.labelMedium)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ExerciseType.entries.forEachIndexed { i, t ->
                        SegmentedButton(
                            selected = type == t, onClick = { type = t },
                            shape = SegmentedButtonDefaults.itemShape(i, ExerciseType.entries.size),
                            icon = {},
                        ) { Text(if (t == ExerciseType.WEIGHT_REPS) "Weight" else t.label, maxLines = 1) }
                    }
                }
                Text(
                    when (type) {
                        ExerciseType.WEIGHT_REPS -> "Weight × reps, e.g. 80 kg × 8."
                        ExerciseType.REPS_ONLY -> "Body weight reps. Optional added load (negative = assisted)."
                        ExerciseType.TIME -> "Duration, e.g. plank or cardio. Optional load."
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 1, maxLines = 3)
                if (onDelete != null) {
                    HorizontalDivider()
                    TextButton(onClick = { onDelete(); onDismiss() }) { Text("Delete exercise", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && bodyPartId != 0L,
                onClick = {
                    onSave((exercise ?: Exercise(0, "", bodyPartId)).copy(name = name.trim(), bodyPartId = bodyPartId, type = type, notes = notes.trim()))
                    onDismiss()
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
