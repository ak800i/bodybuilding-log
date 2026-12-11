package io.github.ak800i.bodybuildinglog.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.ak800i.bblog.core.model.BodyPart
import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bblog.core.model.DefaultBodyParts
import io.github.ak800i.bblog.core.model.Exercise
import io.github.ak800i.bodybuildinglog.ui.Fmt
import io.github.ak800i.bodybuildinglog.ui.Routes
import io.github.ak800i.bodybuildinglog.ui.components.AppTopBar
import io.github.ak800i.bodybuildinglog.ui.components.ColorDot
import io.github.ak800i.bodybuildinglog.ui.components.ConfirmDialog
import io.github.ak800i.bodybuildinglog.ui.components.EmptyState
import io.github.ak800i.bodybuildinglog.ui.components.ExerciseEditDialog
import io.github.ak800i.bodybuildinglog.ui.components.LoadingBox
import io.github.ak800i.bodybuildinglog.ui.components.LocalContainer
import io.github.ak800i.bodybuildinglog.ui.components.label
import io.github.ak800i.bodybuildinglog.ui.components.rememberUiScope
import io.github.ak800i.bodybuildinglog.ui.components.toColor
import kotlinx.coroutines.launch

private val BodyPartColors = listOf(
    0xFF8D2B16, 0xFF8D8816, 0xFF558D16, 0xFF168D8A, 0xFF16468D, 0xFF59168D, 0xFF8D1653, 0xFFB4C71F,
    0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF00ACC1, 0xFF1E88E5, 0xFF8E24AA, 0xFF6D4C41,
)

private fun isProtected(bp: BodyPart) = bp.id == DefaultBodyParts.OTHER_ID || bp.name.equals("Other", true)

@Composable
fun ExercisesScreen(nav: NavController) {
    val data = rememberData()
    val container = LocalContainer.current
    val scope = rememberUiScope()
    val snackbar = remember { SnackbarHostState() }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Exercise?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Pair<Exercise, Int>?>(null) }
    var managingParts by remember { mutableStateOf(false) }
    var addingPopular by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            AppTopBar("Exercises", onBack = { nav.popBackStack() }) {
                IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                    Icon(if (searching) Icons.Filled.Close else Icons.Filled.Search, "Search")
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text("Manage body parts") }, leadingIcon = { Icon(Icons.Filled.Category, null) }, onClick = { menu = false; managingParts = true })
                        DropdownMenuItem(text = { Text("Add popular exercises") }, leadingIcon = { Icon(Icons.Filled.LibraryAdd, null) }, onClick = { menu = false; addingPopular = true })
                    }
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { creating = true }, icon = { Icon(Icons.Filled.Add, "New exercise") }, text = { Text("New exercise") })
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (data == null) {
            LoadingBox(Modifier.padding(padding))
            return@Scaffold
        }
        if (data.exercises.isEmpty()) {
            EmptyState(
                Icons.Filled.FitnessCenter, "No exercises", "Create your own or add the popular exercise catalogue.", Modifier.padding(padding),
            ) { TextButton(onClick = { addingPopular = true }) { Text("Add popular exercises") } }
            return@Scaffold
        }
        val usage = remember(data) {
            val sessionOf = data.sessions.associateBy { it.id }
            data.sets.groupBy { it.exerciseId }.mapValues { (_, sets) ->
                sets.map { it.sessionId }.distinct().size to (sets.maxOfOrNull { sessionOf[it.sessionId]?.startTime ?: it.timestamp } ?: 0L)
            }
        }
        val q = query.trim().lowercase()
        val groups = remember(data, q) {
            data.bodyParts.sortedBy { it.sortOrder }.mapNotNull { bp ->
                val list = data.exercises.filter { it.bodyPartId == bp.id && (q.isEmpty() || q in it.name.lowercase()) }.sortedBy { it.name.lowercase() }
                if (list.isEmpty()) null else bp to list
            } + listOfNotNull(
                data.exercises.filter { e -> data.bodyParts.none { it.id == e.bodyPartId } && (q.isEmpty() || q in e.name.lowercase()) }
                    .takeIf { it.isNotEmpty() }?.let { BodyPart(-1, "Unassigned", 0xFF9E9E9E) to it },
            )
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 96.dp),
        ) {
            if (searching) item {
                OutlinedTextField(
                    query, { query = it }, placeholder = { Text("Search exercises") }, singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), shape = MaterialTheme.shapes.extraLarge,
                )
            }
            groups.forEach { (bp, list) ->
                item(key = "bp${bp.id}") {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        ColorDot(bp.color.toColor(), 12)
                        Spacer(Modifier.width(10.dp))
                        Text(bp.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                        Text("${list.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(list, key = { it.id }) { ex ->
                    val u = usage[ex.id]
                    Row(
                        Modifier.fillMaxWidth().clickable { editing = ex }.padding(start = 38.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(ex.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                ex.type.label + (u?.let { " · ${it.first} session${if (it.first == 1) "" else "s"} · last ${Fmt.dateMed(it.second)}" } ?: " · never done"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (u != null) IconButton(onClick = { nav.navigate(Routes.exerciseProgress(ex.id)) }) {
                            Icon(Icons.AutoMirrored.Filled.ShowChart, "Progress", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            if (groups.isEmpty()) item { Text("No exercises match \"$query\".", modifier = Modifier.padding(16.dp)) }
        }
    }

    val bodyParts = data?.bodyParts?.sortedBy { it.sortOrder }.orEmpty()
    if (creating) ExerciseEditDialog(
        null, bodyParts, onDismiss = { creating = false },
        onSave = { e -> scope.launch { container.repo.saveExercise(e); snackbar.showSnackbar("Created \"${e.name}\"") } },
        initialName = query.trim(),
    )
    editing?.let { ex ->
        ExerciseEditDialog(
            ex, bodyParts, onDismiss = { editing = null },
            onSave = { e -> scope.launch { container.repo.saveExercise(e) } },
            onDelete = {
                editing = null
                scope.launch { deleting = ex to container.repo.exerciseSetCount(ex.id) }
            },
        )
    }
    deleting?.let { (ex, count) ->
        ConfirmDialog(
            "Delete \"${ex.name}\"?",
            if (count > 0) "This exercise has $count logged set${if (count == 1) "" else "s"} in your history. They will be deleted too, and it will be removed from all routines."
            else "It will also be removed from all routines.",
            "Delete",
            onConfirm = { scope.launch { container.repo.deleteExercise(ex.id); snackbar.showSnackbar("Deleted \"${ex.name}\"") } },
            onDismiss = { deleting = null }, destructive = true,
        )
    }
    if (managingParts && data != null) BodyPartsDialog(data, onDismiss = { managingParts = false })
    if (addingPopular) {
        var withRoutines by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { addingPopular = false },
            title = { Text("Add popular exercises") },
            text = {
                Column {
                    Text("Adds the built-in catalogue of common exercises. Exercises you already have (same name) are skipped.")
                    Row(Modifier.fillMaxWidth().clickable { withRoutines = !withRoutines }.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(withRoutines, { withRoutines = it })
                        Text("Also add sample routines")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    addingPopular = false
                    container.scope.launch { container.repo.addPopularExercises(withRoutines) }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { addingPopular = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun BodyPartsDialog(data: DataBundle, onDismiss: () -> Unit) {
    val container = LocalContainer.current
    var editing by remember { mutableStateOf<BodyPart?>(null) }
    var deleting by remember { mutableStateOf<BodyPart?>(null) }
    val parts = data.bodyParts.sortedBy { it.sortOrder }
    val counts = remember(data) { data.exercises.groupingBy { it.bodyPartId }.eachCount() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Body parts") },
        text = {
            LazyColumn(Modifier.heightIn(max = 440.dp)) {
                items(parts, key = { it.id }) { bp ->
                    Row(Modifier.fillMaxWidth().clickable { editing = bp }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ColorDot(bp.color.toColor(), 18)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(bp.name, style = MaterialTheme.typography.bodyLarge)
                            Text(Fmt.count(counts[bp.id] ?: 0, "exercise"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!isProtected(bp)) IconButton(onClick = { deleting = bp }) { Icon(Icons.Filled.Delete, "Delete ${bp.name}") }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        dismissButton = { TextButton(onClick = { editing = BodyPart(0, "", BodyPartColors[(parts.size) % BodyPartColors.size]) }) { Text("Add") } },
    )
    editing?.let { bp ->
        BodyPartEditDialog(bp, onDismiss = { editing = null }, onSave = { container.scope.launch { container.repo.saveBodyPart(it) } })
    }
    deleting?.let { bp ->
        ConfirmDialog(
            "Delete \"${bp.name}\"?", "Its ${Fmt.count(counts[bp.id] ?: 0, "exercise")} will be moved to \"Other\". No workout data is lost.", "Delete",
            onConfirm = { container.scope.launch { container.repo.deleteBodyPart(bp.id) } }, onDismiss = { deleting = null }, destructive = true,
        )
    }
}

@Composable
private fun BodyPartEditDialog(bp: BodyPart, onDismiss: () -> Unit, onSave: (BodyPart) -> Unit) {
    var name by remember { mutableStateOf(bp.name) }
    var color by remember { mutableLongStateOf(bp.color) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (bp.id == 0L) "New body part" else "Edit body part") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Colour", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    (listOf(bp.color).filter { it !in BodyPartColors && it != 0L } + BodyPartColors).forEach { c ->
                        Box(
                            Modifier.size(36.dp).clip(CircleShape).background(c.toColor())
                                .border(if (c == color) 3.dp else 0.dp, if (c == color) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                                .clickable { color = c },
                            contentAlignment = Alignment.Center,
                        ) { if (c == color) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onSave(bp.copy(name = name.trim(), color = color)); onDismiss() }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
