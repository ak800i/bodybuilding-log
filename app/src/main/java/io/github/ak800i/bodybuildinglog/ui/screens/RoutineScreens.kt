package io.github.ak800i.bodybuildinglog.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.ak800i.bblog.core.model.Routine
import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bblog.core.model.RoutineExercise
import io.github.ak800i.bblog.core.training.TrainingLogic
import io.github.ak800i.bodybuildinglog.data.AppSettings
import io.github.ak800i.bodybuildinglog.data.RoutineListEntry
import io.github.ak800i.bodybuildinglog.data.RoutineSort
import io.github.ak800i.bodybuildinglog.data.routineList
import io.github.ak800i.bodybuildinglog.ui.Fmt
import io.github.ak800i.bodybuildinglog.ui.LocalSettings
import io.github.ak800i.bodybuildinglog.ui.Routes
import io.github.ak800i.bodybuildinglog.ui.components.AppTopBar
import io.github.ak800i.bodybuildinglog.ui.components.ColorDot
import io.github.ak800i.bodybuildinglog.ui.components.ConfirmDialog
import io.github.ak800i.bodybuildinglog.ui.components.EmptyState
import io.github.ak800i.bodybuildinglog.ui.components.ExercisePickerDialog
import io.github.ak800i.bodybuildinglog.ui.components.LoadingBox
import io.github.ak800i.bodybuildinglog.ui.components.LocalContainer
import io.github.ak800i.bodybuildinglog.ui.components.TextInputDialog
import io.github.ak800i.bodybuildinglog.ui.components.rememberUiScope
import io.github.ak800i.bodybuildinglog.ui.components.toColor
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.time.LocalDate

@Composable
fun RoutinesScreen(nav: NavController) {
    val data = rememberData()
    val container = LocalContainer.current
    val scope = rememberUiScope()
    val sort = LocalSettings.current.routineSort
    val listState = rememberLazyListState()
    var sortMenu by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Routine?>(null) }
    Scaffold(
        topBar = {
            AppTopBar("Routines", subtitle = sort.label, onBack = { nav.popBackStack() }, actions = {
                Box {
                    IconButton(onClick = { sortMenu = true }) { Icon(Icons.AutoMirrored.Filled.Sort, "Sort routines") }
                    DropdownMenu(sortMenu, { sortMenu = false }) {
                        RoutineSort.entries.forEach { option ->
                            DropdownMenuItem(text = { Text(option.label) }, trailingIcon = {
                                if (option == sort) Icon(Icons.Filled.Check, "Selected")
                            }, onClick = {
                                sortMenu = false
                                if (option != sort) scope.launch {
                                    container.settings.update { it.copy(routineSort = option) }
                                    listState.scrollToItem(0)
                                }
                            })
                        }
                    }
                }
            })
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { nav.navigate(Routes.routine(0)) }, icon = { Icon(Icons.Filled.Add, "New routine") }, text = { Text("New routine") })
        },
    ) { padding ->
        if (data == null) {
            LoadingBox(Modifier.padding(padding))
            return@Scaffold
        }
        val saved = remember(data.routines, data.sessions, sort) { data.routineList(sort) }
        var routines by remember(saved, sort) { mutableStateOf(saved) }
        var saving by remember(saved, sort) { mutableStateOf(false) }
        if (routines.isEmpty()) {
            EmptyState(
                Icons.AutoMirrored.Filled.PlaylistAdd, "No routines yet",
                "A routine is a saved workout plan: exercises in order, planned rest times, comments and supersets.",
                Modifier.padding(padding),
            ) {
                OutlinedButton(onClick = { scope.launch { container.repo.addPopularExercises(withRoutines = true) } }) { Text("Add sample routines") }
            }
            return@Scaffold
        }
        fun move(from: Int, to: Int) {
            routines = routines.toMutableList().apply { add(to, removeAt(from)) }
        }
        fun saveOrder() {
            if (sort == RoutineSort.CUSTOM && routines != saved && !saving) {
                saving = true
                val ids = routines.map { it.routine.id }
                container.scope.launch { container.repo.reorderRoutines(ids) }
            }
        }
        val onDrop by rememberUpdatedState(::saveOrder)
        val reorder = rememberReorderableLazyListState(listState) { from, to -> move(from.index, to.index) }
        val custom = sort == RoutineSort.CUSTOM
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(routines, key = { _, item -> item.routine.id }) { index, entry ->
                val r = entry.routine
                ReorderableItem(reorder, r.id, enabled = custom) { dragging ->
                    RoutineListCard(
                        data, entry, dragging, onEdit = { nav.navigate(Routes.routine(r.id)) },
                        dragHandle = {
                            if (custom && routines.size > 1) Box(
                                Modifier.size(48.dp).draggableHandle(enabled = !saving, onDragStopped = { onDrop() }),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Filled.DragHandle, "Drag ${r.name}") }
                        },
                    ) { close ->
                        DropdownMenuItem(text = { Text("Start workout") }, leadingIcon = { Icon(Icons.Filled.PlayArrow, null) }, onClick = {
                            close()
                            val active = data.sessions.lastOrNull { !it.finished }
                            if (active != null && data.sets.any { it.sessionId == active.id }) nav.navigate(Routes.START)
                            else scope.launch {
                                container.restTimer.cancel()
                                container.repo.startSession(r.id)
                                container.settings.update { it.copy(activeExerciseId = 0) }
                                nav.navigate(Routes.WORKOUT)
                            }
                        })
                        DropdownMenuItem(text = { Text("Statistics") }, leadingIcon = { Icon(Icons.Filled.Insights, null) }, onClick = { close(); nav.navigate(Routes.routineStats(r.id)) })
                        DropdownMenuItem(text = { Text("Edit") }, leadingIcon = { Icon(Icons.Filled.Edit, null) }, onClick = { close(); nav.navigate(Routes.routine(r.id)) })
                        if (custom && routines.size > 1) {
                            DropdownMenuItem(text = { Text("Move up") }, enabled = !saving && index > 0, leadingIcon = { Icon(Icons.Filled.KeyboardArrowUp, null) }, onClick = { close(); move(index, index - 1); saveOrder() })
                            DropdownMenuItem(text = { Text("Move down") }, enabled = !saving && index < routines.lastIndex, leadingIcon = { Icon(Icons.Filled.KeyboardArrowDown, null) }, onClick = { close(); move(index, index + 1); saveOrder() })
                        }
                        DropdownMenuItem(text = { Text("Duplicate") }, leadingIcon = { Icon(Icons.Filled.ContentCopy, null) }, onClick = { close(); scope.launch { container.repo.duplicateRoutine(r.id) } })
                        DropdownMenuItem(text = { Text("Delete") }, leadingIcon = { Icon(Icons.Filled.Delete, null) }, onClick = { close(); deleting = r })
                    }
                }
            }
        }
    }
    deleting?.let { r ->
        ConfirmDialog(
            "Delete \"${r.name}\"?", "The routine is removed. Workouts you already logged with it stay in your history.", "Delete",
            onConfirm = { scope.launch { container.repo.deleteRoutine(r.id) } }, onDismiss = { deleting = null }, destructive = true,
        )
    }
}

@Composable
private fun RoutineListCard(
    data: DataBundle, entry: RoutineListEntry, dragging: Boolean, onEdit: () -> Unit,
    dragHandle: @Composable () -> Unit, options: @Composable (close: () -> Unit) -> Unit,
) {
    val (routine, last, times) = entry
    val items = remember(data.routineExercises, routine.id) { data.routineExercises.filter { it.routineId == routine.id }.sortedBy { it.position } }
    val exercises = remember(data.exercises) { data.exercises.associateBy { it.id } }
    val bodyParts = remember(data.bodyParts) { data.bodyParts.associateBy { it.id } }
    var menu by remember { mutableStateOf(false) }
    Card(
        onClick = onEdit, shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = if (dragging) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(top = 8.dp)) {
                Text(routine.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${Fmt.count(items.size, "exercise")} · " +
                        (last?.let { "done ${times}× · last ${TrainingLogic.relativeDay(Fmt.date(it), LocalDate.now())}" } ?: "not done yet"),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                items.take(8).forEach { item ->
                    val ex = exercises[item.exerciseId]
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 1.dp)) {
                        ColorDot(bodyParts[ex?.bodyPartId]?.color?.toColor() ?: MaterialTheme.colorScheme.outline, 8)
                        Spacer(Modifier.width(8.dp))
                        Text(ex?.name ?: "?", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (items.size > 8) Text("+${items.size - 8} more", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Routine options") }
                    DropdownMenu(menu, { menu = false }) { options { menu = false } }
                }
                dragHandle()
            }
        }
    }
}

private data class EditorState(val name: String, val reuseRest: Boolean, val notes: String, val items: List<RoutineExercise>)

@Composable
fun RoutineEditorScreen(nav: NavController, routineId: Long) {
    val data = rememberData()
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val scope = rememberUiScope()
    var loaded by remember { mutableStateOf(false) }
    var initial by remember { mutableStateOf(EditorState("", false, "", emptyList())) }
    var name by remember { mutableStateOf("") }
    var reuseRest by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }
    val items = remember { mutableStateListOf<RoutineExercise>() }
    var nextTempId by remember { mutableStateOf(-1L) }
    var picking by remember { mutableStateOf(false) }
    var replacing by remember { mutableStateOf<Int?>(null) }
    var restFor by remember { mutableStateOf<Int?>(null) }
    var commentFor by remember { mutableStateOf<Int?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showErrors by remember { mutableStateOf(false) }

    LaunchedEffect(data != null) {
        if (data != null && !loaded) {
            val r = data.routines.firstOrNull { it.id == routineId }
            val list = data.routineExercises.filter { it.routineId == routineId }.sortedBy { it.position }
            name = r?.name ?: ""
            reuseRest = r?.reuseRest ?: false
            notes = r?.notes ?: ""
            items.clear(); items.addAll(list)
            initial = EditorState(name, reuseRest, notes, list)
            loaded = true
        }
    }
    val dirty = loaded && EditorState(name, reuseRest, notes, items.toList()) != initial
    BackHandler(enabled = dirty) { confirmLeave = true }

    fun save() {
        if (name.isBlank() || items.isEmpty()) { showErrors = true; return }
        val existing = data?.routines?.firstOrNull { it.id == routineId }
        val routine = (existing ?: Routine(0, "")).copy(name = name.trim(), reuseRest = reuseRest, notes = notes.trim())
        container.scope.launch { container.repo.saveRoutine(routine, items.toList()) }
        nav.popBackStack()
    }

    fun normalizeGroups() {
        val counts = items.filter { it.supersetGroup != 0L }.groupingBy { it.supersetGroup }.eachCount()
        items.forEachIndexed { i, it -> if (it.supersetGroup != 0L && (counts[it.supersetGroup] ?: 0) < 2) items[i] = it.copy(supersetGroup = 0) }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                if (routineId == 0L) "New routine" else "Edit routine",
                onBack = { if (dirty) confirmLeave = true else nav.popBackStack() },
            ) {
                if (routineId != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete routine") }
                TextButton(onClick = { save() }) { Text("Save", fontWeight = FontWeight.Bold) }
            }
        },
    ) { padding ->
        if (data == null || !loaded) {
            LoadingBox(Modifier.padding(padding))
            return@Scaffold
        }
        val exercises = data.exercises.associateBy { it.id }
        val bodyParts = data.bodyParts.associateBy { it.id }
        val letters = remember(items.toList()) {
            items.filter { it.supersetGroup != 0L }.groupBy { it.supersetGroup }.filterValues { it.size > 1 }
                .keys.sortedBy { g -> items.indexOfFirst { it.supersetGroup == g } }
                .mapIndexed { i, g -> g to ('A' + i).toString() }.toMap()
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                OutlinedTextField(
                    name, { name = it }, label = { Text("Routine name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    isError = showErrors && name.isBlank(), supportingText = if (showErrors && name.isBlank()) ({ Text("Enter a name") }) else null,
                )
            }
            item {
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 1, maxLines = 4)
            }
            item {
                ListItem(
                    headlineContent = { Text("Reuse rest from last workout") },
                    supportingContent = { Text("Suggest the rest times you actually took last time instead of the planned ones") },
                    trailingContent = { Switch(reuseRest, { reuseRest = it }) },
                    modifier = Modifier.clickable { reuseRest = !reuseRest },
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Exercises", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                    if (items.isNotEmpty()) TextButton(onClick = { restFor = -1 }) { Icon(Icons.Filled.Timer, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Rest for all") }
                }
                if (showErrors && items.isEmpty()) Text("Add at least one exercise", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            itemsIndexed(items, key = { _, it -> it.id }) { i, item ->
                val ex = exercises[item.exerciseId]
                val letter = letters[item.supersetGroup]
                val groupedWithNext = letter != null && items.getOrNull(i + 1)?.supersetGroup == item.supersetGroup
                var menu by remember { mutableStateOf(false) }
                val stripColor = if (letter != null) MaterialTheme.colorScheme.tertiary else bodyParts[ex?.bodyPartId]?.color?.toColor() ?: MaterialTheme.colorScheme.outline
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(
                        Modifier.fillMaxWidth().drawBehind { drawRect(stripColor, size = Size(6.dp.toPx(), size.height)) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(start = 18.dp, top = 4.dp, bottom = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${i + 1}.", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(6.dp))
                                    Text(ex?.name ?: "Unknown exercise", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                    if (letter != null) {
                                        Spacer(Modifier.width(6.dp))
                                        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.tertiaryContainer) {
                                            Text("Superset $letter", style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                }
                                Box {
                                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Options") }
                                    DropdownMenu(menu, { menu = false }) {
                                        if (i < items.lastIndex && !groupedWithNext) DropdownMenuItem(
                                            text = { Text("Superset with next") }, leadingIcon = { Icon(Icons.Filled.Link, null) },
                                            onClick = {
                                                menu = false
                                                val next = items[i + 1]
                                                val g = item.supersetGroup.takeIf { it != 0L } ?: next.supersetGroup.takeIf { it != 0L }
                                                    ?: ((items.maxOfOrNull { it.supersetGroup } ?: 0L) + 1)
                                                val old = next.supersetGroup
                                                items.forEachIndexed { k, it ->
                                                    if (k == i || k == i + 1 || (old != 0L && it.supersetGroup == old)) items[k] = it.copy(supersetGroup = g)
                                                }
                                            },
                                        )
                                        if (letter != null) DropdownMenuItem(
                                            text = { Text("Remove from superset") }, leadingIcon = { Icon(Icons.Filled.LinkOff, null) },
                                            onClick = { menu = false; items[i] = item.copy(supersetGroup = 0); normalizeGroups() },
                                        )
                                        DropdownMenuItem(text = { Text("Replace exercise") }, leadingIcon = { Icon(Icons.Filled.SwapHoriz, null) }, onClick = { menu = false; replacing = i })
                                        DropdownMenuItem(text = { Text("Remove") }, leadingIcon = { Icon(Icons.Filled.Delete, null) }, onClick = {
                                            menu = false
                                            items.removeAt(i)
                                            normalizeGroups()
                                        })
                                    }
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = item.restSeconds > 0, onClick = { restFor = i },
                                    label = { Text(if (item.restSeconds > 0) "Rest ${Fmt.rest(item.restSeconds)}" else "Rest: default") },
                                    leadingIcon = { Icon(Icons.Filled.Timer, null, Modifier.size(16.dp)) },
                                )
                                FilterChip(
                                    selected = item.comment.isNotBlank(), onClick = { commentFor = i },
                                    label = { Text(item.comment.ifBlank { "Comment" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Notes, null, Modifier.size(16.dp)) },
                                )
                            }
                        }
                        Column {
                            IconButton(enabled = i > 0, onClick = { items.add(i - 1, items.removeAt(i)); normalizeGroups() }) { Icon(Icons.Filled.KeyboardArrowUp, "Move up") }
                            IconButton(enabled = i < items.lastIndex, onClick = { items.add(i + 1, items.removeAt(i)); normalizeGroups() }) { Icon(Icons.Filled.KeyboardArrowDown, "Move down") }
                        }
                    }
                }
            }
            item {
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Icon(Icons.Filled.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add exercises")
                }
            }
        }

        if (picking) ExercisePickerDialog(
            data, "Add exercises", multi = true, onDismiss = { picking = false },
            onPicked = { ids ->
                ids.forEach { id ->
                    items.add(RoutineExercise(nextTempId, routineId, id, items.size, restSeconds = 0))
                    nextTempId -= 1
                }
            },
        )
        replacing?.let { i ->
            ExercisePickerDialog(
                data, "Replace exercise", multi = false, onDismiss = { replacing = null },
                onPicked = { ids -> ids.firstOrNull()?.let { id -> if (i in items.indices) items[i] = items[i].copy(exerciseId = id) } },
            )
        }
    }

    restFor?.let { i ->
        RestDialog(
            settings, current = if (i >= 0) items.getOrNull(i)?.restSeconds ?: 0 else 0, allExercises = i < 0,
            onPick = { sec -> if (i < 0) items.indices.forEach { k -> items[k] = items[k].copy(restSeconds = sec) } else if (i in items.indices) items[i] = items[i].copy(restSeconds = sec) },
            onDismiss = { restFor = null },
        )
    }
    commentFor?.let { i ->
        TextInputDialog(
            "Comment", items.getOrNull(i)?.comment ?: "", "e.g. seat height 4, slow negatives",
            onConfirm = { c -> if (i in items.indices) items[i] = items[i].copy(comment = c) }, onDismiss = { commentFor = null },
        )
    }
    if (confirmLeave) ConfirmDialog(
        "Discard changes?", "Your changes to this routine have not been saved.", "Discard",
        onConfirm = { nav.popBackStack() }, onDismiss = { confirmLeave = false }, destructive = true,
    )
    if (confirmDelete) ConfirmDialog(
        "Delete routine?", "\"${name.ifBlank { "This routine" }}\" will be removed. Logged workouts stay in your history.", "Delete",
        onConfirm = {
            container.scope.launch { container.repo.deleteRoutine(routineId) }
            nav.popBackStack()
        },
        onDismiss = { confirmDelete = false }, destructive = true,
    )
}

/** Rest picker used by the routine editor: presets, custom value or "default". */
@Composable
private fun RestDialog(settings: AppSettings, current: Int, allExercises: Boolean, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    var custom by remember { mutableStateOf(if (current > 0) Fmt.clock(current.toLong()) else "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (allExercises) "Rest for all exercises" else "Rest after each set") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                settings.restPresets.zip(AppSettings.PRESET_NAMES).chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (sec, label) ->
                            FilterChip(
                                selected = sec == current, onClick = { onPick(sec); onDismiss() },
                                label = { Column { Text(Fmt.rest(sec)); Text(label, style = MaterialTheme.typography.labelSmall) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    custom, { custom = it }, label = { Text("Custom (m:ss or seconds)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Text(
                    "\"Default\" uses the rest you choose during the workout (last used or ${Fmt.rest(TrainingLogic.DEFAULT_REST_SECONDS)}).",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = parseDuration(custom) != null, onClick = { onPick(parseDuration(custom)!!.coerceIn(0, 3600)); onDismiss() }) { Text("Set") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onPick(0); onDismiss() }) { Text("Default") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
