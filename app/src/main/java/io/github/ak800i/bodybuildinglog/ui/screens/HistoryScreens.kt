package io.github.ak800i.bodybuildinglog.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bblog.core.model.ExerciseType
import io.github.ak800i.bblog.core.model.LoggedSet
import io.github.ak800i.bblog.core.model.Session
import io.github.ak800i.bblog.core.records.RecordScope
import io.github.ak800i.bblog.core.records.SessionSummarizer
import io.github.ak800i.bodybuildinglog.data.WeightUnit
import io.github.ak800i.bodybuildinglog.ui.Fmt
import io.github.ak800i.bodybuildinglog.ui.LocalSettings
import io.github.ak800i.bodybuildinglog.ui.Routes
import io.github.ak800i.bodybuildinglog.ui.components.AppTopBar
import io.github.ak800i.bodybuildinglog.ui.components.ColorDot
import io.github.ak800i.bodybuildinglog.ui.components.ConfirmDialog
import io.github.ak800i.bodybuildinglog.ui.components.DateTimePickerDialog
import io.github.ak800i.bodybuildinglog.ui.components.EmptyState
import io.github.ak800i.bodybuildinglog.ui.components.ExercisePickerDialog
import io.github.ak800i.bodybuildinglog.ui.components.InfoNote
import io.github.ak800i.bodybuildinglog.ui.components.LoadingBox
import io.github.ak800i.bodybuildinglog.ui.components.LocalContainer
import io.github.ak800i.bodybuildinglog.ui.components.SectionCard
import io.github.ak800i.bodybuildinglog.ui.components.SectionHeader
import io.github.ak800i.bodybuildinglog.ui.components.SetEditDialog
import io.github.ak800i.bodybuildinglog.ui.components.StatTile
import io.github.ak800i.bodybuildinglog.ui.components.TextInputDialog
import io.github.ak800i.bodybuildinglog.ui.components.TileGrid
import io.github.ak800i.bodybuildinglog.ui.components.rememberUiScope
import io.github.ak800i.bodybuildinglog.ui.components.toColor
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private data class SessionRow(val session: Session, val volume: Double, val sets: Int, val colors: List<Long>, val names: String)

@Composable
fun HistoryScreen(nav: NavController) {
    val data = rememberData()
    val settings = LocalSettings.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = {
        Column {
            AppTopBar("History", actions = {
                IconButton(onClick = { searching = !searching; if (!searching) query = "" }) { Icon(Icons.Filled.Search, "Search") }
            })
            if (searching) {
                OutlinedTextField(
                    query, { query = it }, placeholder = { Text("Workout or exercise name") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), shape = MaterialTheme.shapes.extraLarge,
                )
            }
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text("List") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Calendar") })
            }
        }
    }) { padding ->
        if (data == null) {
            LoadingBox(Modifier.padding(padding))
            return@Scaffold
        }
        val rows by rememberComputed(data) { sessionRows(data) }
        val list = rows ?: run { LoadingBox(Modifier.padding(padding)); return@Scaffold }
        val filtered = remember(list, query) {
            val q = query.trim().lowercase()
            if (q.isEmpty()) list else list.filter { q in it.session.title.lowercase() || q in it.names.lowercase() }
        }
        if (list.isEmpty()) {
            EmptyState(Icons.Filled.CalendarMonth, "No workouts yet", "Finished workouts appear here.", Modifier.padding(padding))
            return@Scaffold
        }
        if (tab == 0) HistoryList(filtered, settings.weightUnit, padding) { nav.navigate(Routes.session(it)) }
        else HistoryCalendar(filtered, settings.weightUnit, padding) { nav.navigate(Routes.session(it)) }
    }
}

private fun sessionRows(data: DataBundle): List<SessionRow> {
    val setsBySession = data.sets.groupBy { it.sessionId }
    val exercises = data.exercises.associateBy { it.id }
    val bodyParts = data.bodyParts.associateBy { it.id }
    return data.sessions.filter { it.finished }.sortedByDescending { it.startTime }.map { s ->
        val sets = setsBySession[s.id].orEmpty()
        val exIds = sets.map { it.exerciseId }.distinct()
        SessionRow(
            s, sets.sumOf { it.volume }, sets.size,
            exIds.mapNotNull { exercises[it]?.bodyPartId }.distinct().mapNotNull { bodyParts[it]?.color },
            exIds.mapNotNull { exercises[it]?.name }.joinToString(", "),
        )
    }
}

@Composable
private fun HistoryList(rows: List<SessionRow>, unit: WeightUnit, padding: PaddingValues, onOpen: (Long) -> Unit) {
    val byMonth = remember(rows) { rows.groupBy { YearMonth.from(Fmt.date(it.session.startTime)) } }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        byMonth.forEach { (month, list) ->
            item(key = "m$month") {
                SectionHeader("${Fmt.monthYear(month.atDay(1))} · ${list.size} workout${if (list.size == 1) "" else "s"}", Modifier.padding(start = 0.dp))
            }
            items(list, key = { it.session.id }) { row -> SessionCard(row, unit) { onOpen(row.session.id) } }
        }
        if (rows.isEmpty()) item { Text("No matching workouts.", modifier = Modifier.padding(16.dp)) }
    }
}

@Composable
private fun SessionCard(row: SessionRow, unit: WeightUnit, onClick: () -> Unit) {
    val s = row.session
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = MaterialTheme.shapes.large) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.width(48.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.secondaryContainer).padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val d = Fmt.date(s.startTime)
                Text(d.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(d.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(s.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${Fmt.time(s.startTime)} · ${Fmt.duration(s.durationSeconds)} · ${Fmt.count(row.sets, "set")} · ${Fmt.volume(row.volume, unit)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    row.colors.take(6).forEach { ColorDot(it.toColor(), 8); Spacer(Modifier.width(3.dp)) }
                    Spacer(Modifier.width(4.dp))
                    Text(row.names, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun HistoryCalendar(rows: List<SessionRow>, unit: WeightUnit, padding: PaddingValues, onOpen: (Long) -> Unit) {
    val byDay = remember(rows) { rows.groupBy { Fmt.date(it.session.startTime) } }
    var month by rememberSaveable { mutableStateOf(YearMonth.from(rows.firstOrNull()?.let { Fmt.date(it.session.startTime) } ?: LocalDate.now()).toString()) }
    val ym = YearMonth.parse(month)
    var selected by rememberSaveable { mutableStateOf(rows.firstOrNull()?.let { Fmt.date(it.session.startTime).toString() }) }
    val today = LocalDate.now()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            SectionCard(contentPadding = PaddingValues(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { month = ym.minusMonths(1).toString() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month") }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(Fmt.monthYear(ym.atDay(1)), style = MaterialTheme.typography.titleMedium)
                        val n = byDay.filterKeys { YearMonth.from(it) == ym }.values.sumOf { it.size }
                        Text("$n workout${if (n == 1) "" else "s"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { month = ym.plusMonths(1).toString() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month") }
                }
                Row(Modifier.fillMaxWidth()) {
                    listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su").forEach {
                        Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(4.dp))
                val first = ym.atDay(1)
                val offset = first.dayOfWeek.value - DayOfWeek.MONDAY.value
                val cells = (0 until offset).map { null } + (1..ym.lengthOfMonth()).map { ym.atDay(it) }
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                                if (day != null) {
                                    val count = byDay[day]?.size ?: 0
                                    val isSel = selected == day.toString()
                                    val bg = when {
                                        count > 0 -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                                    }
                                    Box(
                                        Modifier.fillMaxSize().clip(CircleShape).background(bg)
                                            .then(if (isSel) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else if (day == today) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                                            .clickable { selected = day.toString() },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            day.dayOfMonth.toString(), style = MaterialTheme.typography.bodyMedium,
                                            color = if (count > 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = if (count > 0) FontWeight.Bold else FontWeight.Normal,
                                        )
                                        if (count > 1) Text("×$count", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 1.dp))
                                    }
                                }
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        val day = selected?.let(LocalDate::parse)
        if (day != null) {
            val list = byDay[day].orEmpty()
            item { SectionHeader(Fmt.dateLong(day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()), Modifier.padding(start = 0.dp)) }
            if (list.isEmpty()) item { Text("No workout on this day.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(list, key = { it.session.id }) { row -> SessionCard(row, unit) { onOpen(row.session.id) } }
        }
    }
}

@Composable
fun SessionDetailScreen(nav: NavController, sessionId: Long) {
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val data = rememberData()
    val scope = rememberUiScope()
    val snackbar = remember { SnackbarHostState() }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var saveAs by remember { mutableStateOf(false) }
    val session = data?.sessions?.firstOrNull { it.id == sessionId }
    val summary by rememberComputed(data, sessionId, settings.formula, settings.excludeWarmups) {
        data?.takeIf { session != null }?.let { SessionSummarizer.summarize(it, sessionId, settings.formula, settings.excludeWarmups) }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            AppTopBar(session?.title ?: "Workout", onBack = { nav.popBackStack() }, actions = {
                IconButton(onClick = { nav.navigate(Routes.sessionEdit(sessionId)) }, enabled = session != null) { Icon(Icons.Filled.Edit, "Edit") }
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("Save as routine") }, leadingIcon = { Icon(Icons.Filled.BookmarkAdd, null) }, onClick = { menu = false; saveAs = true })
                    DropdownMenuItem(text = { Text("Delete workout", color = MaterialTheme.colorScheme.error) }, leadingIcon = { Icon(Icons.Filled.DeleteOutline, null) }, onClick = { menu = false; confirmDelete = true })
                }
            })
        },
    ) { padding ->
        if (data == null || session == null) {
            if (data != null) EmptyState(Icons.Filled.CalendarMonth, "Workout not found", "It may have been deleted.", Modifier.padding(padding)) else LoadingBox(Modifier.padding(padding))
            return@Scaffold
        }
        val unit = settings.weightUnit
        val sets = data.sets.filter { it.sessionId == sessionId }
        val exercises = data.exercises.associateBy { it.id }
        val bodyParts = data.bodyParts.associateBy { it.id }
        val order = data.sessionExercises.filter { it.sessionId == sessionId }.sortedBy { it.position }.map { it.exerciseId }
        val grouped = sets.groupBy { it.exerciseId }.entries.sortedBy { e -> order.indexOf(e.key).let { if (it < 0) Int.MAX_VALUE else it } }
        val volume = sets.sumOf { it.volume }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "${Fmt.dateLong(session.startTime)} · ${Fmt.time(session.startTime)}–${Fmt.time(session.startTime + session.durationSeconds * 1000)}",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                TileGrid(listOf(
                    { m -> StatTile("Training time", Fmt.duration(session.durationSeconds), m, sub = Fmt.clock(session.durationSeconds)) },
                    { m -> StatTile("Weight moved", Fmt.volume(volume, unit), m) },
                    { m -> StatTile("Weight / minute", if (session.durationSeconds > 0 && !settings.isOverlong(session.durationSeconds)) Fmt.weight(Math.round(volume / (session.durationSeconds / 60.0) * 10) / 10.0, unit) else "—", m) },
                    { m -> StatTile("Sets · reps", "${sets.size} · ${sets.sumOf { it.reps }}", m, sub = Fmt.count(grouped.size, "exercise")) },
                ))
            }
            if (settings.isOverlong(session.durationSeconds)) {
                item {
                    InfoNote(
                        "Longer than ${Fmt.hours(settings.longWorkoutMinutes)}, so this duration is left out of your statistics. Forgot to finish? Fix the duration.",
                        action = { TextButton(onClick = { nav.navigate(Routes.sessionEdit(sessionId)) }) { Text("Fix") } },
                    )
                }
            }
            if (session.notes.isNotBlank()) item { SectionCard(title = "Notes") { Text(session.notes) } }
            summary?.records?.takeIf { it.isNotEmpty() }?.let { recs ->
                item {
                    SectionCard(title = "Records", action = { Icon(Icons.Filled.EmojiEvents, null, tint = MaterialTheme.colorScheme.primary) }) {
                        recs.forEach { r ->
                            val (value, delta) = recordText(r, unit)
                            Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(r.exercise.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(recordKindLabel(r.kind) + if (r.scope == RecordScope.PAST_YEAR) " (past year)" else "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(8.dp))
                                Text(delta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            items(grouped, key = { it.key }) { (exId, list) ->
                val ex = exercises[exId]
                val type = ex?.type ?: ExerciseType.WEIGHT_REPS
                val weighted = type == ExerciseType.WEIGHT_REPS && list.any { it.weight != 0.0 }
                SectionCard(contentPadding = PaddingValues(start = 0.dp, end = 0.dp, top = 14.dp, bottom = 8.dp)) {
                    Row(Modifier.clickable { nav.navigate(Routes.exerciseProgress(exId)) }.padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        ColorDot(bodyParts[ex?.bodyPartId]?.color?.toColor() ?: MaterialTheme.colorScheme.outline, 10)
                        Spacer(Modifier.width(8.dp))
                        Text(ex?.name ?: "Exercise", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (weighted) {
                            Text("Volume ${Fmt.volume(list.sumOf { it.volume }, unit)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else if (type != ExerciseType.TIME) {
                            Text(Fmt.count(list.sumOf { it.reps }, "rep"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (weighted) {
                        val best = list.maxBy { settings.formula.estimate(it.weight, it.reps) }
                        Text(
                            "Best set ${Fmt.set(best, type)} · e1RM ${Fmt.weight(Math.round(settings.formula.estimate(best.weight, best.reps) * 10) / 10.0, unit)}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 34.dp, bottom = 4.dp),
                        )
                    }
                    list.sortedBy { it.setNumber }.forEach { SetLine(it, type, unit, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
                }
            }
            val skipped = data.sessionExercises.filter { it.sessionId == sessionId && it.skipped && it.exerciseId !in grouped.map { g -> g.key } }.sortedBy { it.position }
            if (skipped.isNotEmpty()) item(key = "skipped") { SkippedCard(skipped, exercises, bodyParts) }
        }
    }
    if (confirmDelete) {
        ConfirmDialog("Delete workout?", "\"${session?.title}\" and all its sets will be deleted.", "Delete", onConfirm = {
            scope.launch {
                container.repo.deleteSession(sessionId)
                nav.popBackStack()
            }
        }, onDismiss = { confirmDelete = false }, destructive = true)
    }
    if (saveAs) {
        TextInputDialog("Save as routine", session?.title?.takeIf { it != "Workout" } ?: "", "Routine name", onConfirm = { name ->
            scope.launch {
                container.repo.saveSessionAsRoutine(sessionId, name)
                snackbar.showSnackbar("Routine \"$name\" created")
            }
        }, onDismiss = { saveAs = false })
    }
}

@Composable
fun SessionEditScreen(nav: NavController, sessionId: Long) {
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val data = rememberData()
    val scope = rememberUiScope()
    val snackbar = remember { SnackbarHostState() }
    var updating by remember { mutableStateOf(false) }
    val session = data?.sessions?.firstOrNull { it.id == sessionId }
    var loaded by rememberSaveable { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf("") }
    var start by rememberSaveable { mutableLongStateOf(0L) }
    var minutes by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(session != null) {
        if (session != null && !loaded) {
            title = session.title
            start = session.startTime
            minutes = (session.durationSeconds / 60).toString()
            notes = session.notes
            loaded = true
        }
    }
    var pickDate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LoggedSet?>(null) }
    var adding by remember { mutableStateOf<Long?>(null) }
    var addExercise by remember { mutableStateOf(false) }
    var replacingExercise by remember { mutableStateOf<Long?>(null) }
    var movingSet by remember { mutableStateOf<LoggedSet?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    fun editWorkout(block: suspend () -> Unit) {
        if (updating) return
        updating = true
        scope.launch {
            try {
                block()
            } catch (error: IllegalArgumentException) {
                snackbar.showSnackbar(error.message ?: "Unable to edit this workout.")
            } finally {
                updating = false
            }
        }
    }
    val valid = title.isNotBlank() && minutes.toLongOrNull() != null
    fun save() = scope.launch {
        val s = session ?: return@launch
        val newDuration = minutes.toLongOrNull()?.times(60) ?: s.durationSeconds
        // Keep the seconds part when the minutes were not changed.
        val duration = if (newDuration / 60 == s.durationSeconds / 60) s.durationSeconds else newDuration
        container.repo.moveSession(sessionId, start, title.trim(), duration, notes.trim())
        nav.popBackStack()
    }
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, topBar = {
        AppTopBar("Edit workout", onBack = { nav.popBackStack() }, actions = {
            IconButton(onClick = { save() }, enabled = valid && loaded && !updating) { Icon(Icons.Filled.Check, "Save") }
        })
    }) { padding ->
        if (data == null || session == null || !loaded) {
            LoadingBox(Modifier.padding(padding))
            return@Scaffold
        }
        val unit = settings.weightUnit
        val sets = data.sets.filter { it.sessionId == sessionId }
        val exercises = data.exercises.associateBy { it.id }
        val order = data.sessionExercises.filter { it.sessionId == sessionId }.sortedBy { it.position }.map { it.exerciseId }
        val exIds = (order + sets.map { it.exerciseId }).distinct()
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SectionCard {
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.CalendarMonth, null); Spacer(Modifier.width(8.dp))
                        Text("${Fmt.dateLong(start)} · ${Fmt.time(start)}")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        minutes, { minutes = it.filter(Char::isDigit) }, label = { Text("Duration (minutes)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), maxLines = 4)
                    Text("Moving the date also moves the timestamps of all sets.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                }
            }
            item {
                Text(
                    "Use the exercise or set menus to replace or reorder. These changes save immediately; recorded values and timestamps are kept.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            itemsIndexed(exIds, key = { _, id -> id }) { exerciseIndex, exId ->
                val ex = exercises[exId]
                val type = ex?.type ?: ExerciseType.WEIGHT_REPS
                val list = sets.filter { it.exerciseId == exId }.sortedBy { it.setNumber }
                var exerciseMenu by remember { mutableStateOf(false) }
                fun moveExercise(delta: Int) {
                    exerciseMenu = false
                    val ids = exIds.toMutableList().apply { add(exerciseIndex + delta, removeAt(exerciseIndex)) }
                    editWorkout { container.repo.reorderSessionExercises(sessionId, ids) }
                }
                SectionCard(
                    modifier = Modifier.testTag("history-exercise:$exId"),
                    title = ex?.name ?: "Exercise",
                    action = {
                        Box {
                            IconButton(enabled = !updating, onClick = { exerciseMenu = true }) { Icon(Icons.Filled.MoreVert, "Exercise options: ${ex?.name ?: "Exercise"}") }
                            DropdownMenu(exerciseMenu, { exerciseMenu = false }) {
                                DropdownMenuItem(text = { Text("Replace exercise") }, leadingIcon = { Icon(Icons.Filled.SwapHoriz, null) }, onClick = { exerciseMenu = false; replacingExercise = exId })
                                DropdownMenuItem(text = { Text("Move exercise up") }, enabled = exerciseIndex > 0, leadingIcon = { Icon(Icons.Filled.KeyboardArrowUp, null) }, onClick = { moveExercise(-1) })
                                DropdownMenuItem(text = { Text("Move exercise down") }, enabled = exerciseIndex < exIds.lastIndex, leadingIcon = { Icon(Icons.Filled.KeyboardArrowDown, null) }, onClick = { moveExercise(1) })
                            }
                        }
                    },
                ) {
                    list.forEachIndexed { setIndex, s ->
                        var setMenu by remember(s.id) { mutableStateOf(false) }
                        fun moveSet(delta: Int) {
                            setMenu = false
                            val ids = list.map { it.id }.toMutableList().apply { add(setIndex + delta, removeAt(setIndex)) }
                            editWorkout { container.repo.reorderSets(sessionId, exId, ids) }
                        }
                        Row(Modifier.testTag("history-set:${s.id}"), verticalAlignment = Alignment.CenterVertically) {
                            SetLine(s, type, unit, Modifier.weight(1f).clickable { editing = s }.padding(vertical = 8.dp))
                            Box {
                                IconButton(enabled = !updating, onClick = { setMenu = true }) { Icon(Icons.Filled.MoreVert, "Set #${s.setNumber} options: ${ex?.name ?: "Exercise"}") }
                                DropdownMenu(setMenu, { setMenu = false }) {
                                    DropdownMenuItem(text = { Text("Edit set") }, onClick = { setMenu = false; editing = s })
                                    DropdownMenuItem(text = { Text("Change exercise for this set") }, onClick = { setMenu = false; movingSet = s })
                                    DropdownMenuItem(text = { Text("Move set up") }, enabled = setIndex > 0, leadingIcon = { Icon(Icons.Filled.KeyboardArrowUp, null) }, onClick = { moveSet(-1) })
                                    DropdownMenuItem(text = { Text("Move set down") }, enabled = setIndex < list.lastIndex, leadingIcon = { Icon(Icons.Filled.KeyboardArrowDown, null) }, onClick = { moveSet(1) })
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                    TextButton(onClick = { adding = exId }) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("Add set") }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { addExercise = true }) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("Add exercise") }
                    TextButton(onClick = { confirmDelete = true }) { Text("Delete workout", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
    if (data != null) {
        replacingExercise?.let { from ->
            val used = data.sessionExercises.filter { it.sessionId == sessionId }.map { it.exerciseId } +
                data.sets.filter { it.sessionId == sessionId }.map { it.exerciseId }
            ExercisePickerDialog(
                data, "Replace exercise", multi = false, exclude = used.toSet(),
                onDismiss = { replacingExercise = null },
                onPicked = { ids -> editWorkout { container.repo.replaceSessionExercise(sessionId, from, ids.first()) } },
            )
        }
        movingSet?.let { set ->
            ExercisePickerDialog(
                data, "Change set exercise", multi = false, exclude = setOf(set.exerciseId),
                onDismiss = { movingSet = null },
                onPicked = { ids -> editWorkout { container.repo.moveSetToExercise(set.id, ids.first()) } },
            )
        }
    }
    if (pickDate) DateTimePickerDialog(start, { start = it }, { pickDate = false })
    editing?.let { s ->
        val ex = data?.exercises?.firstOrNull { it.id == s.exerciseId }
        SetEditDialog(
            set = s, type = ex?.type ?: ExerciseType.WEIGHT_REPS, title = "Set #${s.setNumber} · ${ex?.name ?: ""}", unit = settings.weightUnit, weightStep = settings.weightStep,
            onDismiss = { editing = null },
            onSave = { v -> scope.launch { container.repo.updateSet(s.copy(weight = v.weight, reps = v.reps, durationSeconds = v.durationSeconds, restSeconds = v.restSeconds, difficulty = v.difficulty, notes = v.notes)) } },
            onDelete = { scope.launch { container.repo.deleteSet(s.id) } },
        )
    }
    adding?.let { exId ->
        val ex = data?.exercises?.firstOrNull { it.id == exId }
        val existing = data?.sets?.filter { it.sessionId == sessionId && it.exerciseId == exId }.orEmpty()
        SetEditDialog(
            set = null, type = ex?.type ?: ExerciseType.WEIGHT_REPS, title = "New set · ${ex?.name ?: ""}", unit = settings.weightUnit, weightStep = settings.weightStep,
            prefill = existing.maxByOrNull { it.setNumber },
            onDismiss = { adding = null },
            onSave = { v ->
                scope.launch {
                    val ts = (existing.maxOfOrNull { it.timestamp } ?: session?.startTime ?: System.currentTimeMillis()) + 1000
                    val logged = container.repo.logSet(sessionId, exId, v.weight, v.reps, v.durationSeconds, v.difficulty, v.notes, timestamp = ts)
                    if (v.restSeconds > 0) container.repo.setRest(logged.id, v.restSeconds)
                }
            },
        )
    }
    if (addExercise && data != null) {
        ExercisePickerDialog(data, "Add exercise", multi = false, onDismiss = { addExercise = false }, onPicked = { ids ->
            scope.launch { container.repo.addSessionExercises(sessionId, ids); adding = ids.first() }
        })
    }
    if (confirmDelete) {
        ConfirmDialog("Delete workout?", "This workout and all its sets will be deleted.", "Delete", onConfirm = {
            scope.launch {
                container.repo.deleteSession(sessionId)
                nav.popBackStack(Routes.HISTORY, false).let { if (!it) nav.popBackStack() }
            }
        }, onDismiss = { confirmDelete = false }, destructive = true)
    }
}
