package io.github.ak800i.bodybuildinglog.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bblog.core.model.ExerciseType
import io.github.ak800i.bblog.core.model.LoggedSet
import io.github.ak800i.bblog.core.model.Session
import io.github.ak800i.bblog.core.model.SessionExercise
import io.github.ak800i.bblog.core.training.TrainingLogic
import io.github.ak800i.bodybuildinglog.ui.Fmt
import io.github.ak800i.bodybuildinglog.ui.LocalSettings
import io.github.ak800i.bodybuildinglog.ui.Routes
import io.github.ak800i.bodybuildinglog.ui.components.ColorDot
import io.github.ak800i.bodybuildinglog.ui.components.ConfirmDialog
import io.github.ak800i.bodybuildinglog.ui.components.DifficultySelector
import io.github.ak800i.bodybuildinglog.ui.components.EmptyState
import io.github.ak800i.bodybuildinglog.ui.components.ExercisePickerDialog
import io.github.ak800i.bodybuildinglog.ui.components.LoadingBox
import io.github.ak800i.bodybuildinglog.ui.components.LocalContainer
import io.github.ak800i.bodybuildinglog.ui.components.NumberStepper
import io.github.ak800i.bodybuildinglog.ui.components.SectionCard
import io.github.ak800i.bodybuildinglog.ui.components.TextInputDialog
import io.github.ak800i.bodybuildinglog.ui.components.SetEditDialog
import io.github.ak800i.bodybuildinglog.ui.components.rememberUiScope
import io.github.ak800i.bodybuildinglog.ui.components.toColor
import io.github.ak800i.bodybuildinglog.ui.theme.DifficultyColors
import kotlinx.coroutines.launch
import java.time.LocalDate

private data class RestRequest(val setId: Long, val suggested: Int, val nextLabel: String)

@Composable
fun WorkoutScreen(nav: NavController) {
    val data = rememberData()
    var finishing by remember { mutableStateOf(false) }
    // Owned by this outer screen: WorkoutContent leaves the composition as soon as finishing starts.
    val finishScope = rememberUiScope()
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    if (data == null || finishing) {
        LoadingBox()
        return
    }
    val session = data.sessions.lastOrNull { !it.finished }
    if (session == null) {
        Scaffold(topBar = { TopAppBar(title = { Text("Workout") }, navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }) }) { p ->
            EmptyState(Icons.Filled.FitnessCenter, "No workout in progress", "Start a workout from a routine or pick exercises as you go.", Modifier.padding(p)) {
                Button(onClick = { nav.navigate(Routes.START) { popUpTo(Routes.WORKOUT) { inclusive = true } } }) { Text("Start workout") }
            }
        }
        return
    }
    WorkoutContent(nav, data, session) { block ->
        finishing = true
        finishScope.launch { block() }
    }
}

@Composable
private fun WorkoutContent(nav: NavController, data: DataBundle, session: Session, onFinishing: (suspend () -> Unit) -> Unit) {
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val scope = rememberUiScope()
    val focus = LocalFocusManager.current
    val window = LocalWindowInfo.current
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { focus.clearFocus(force = true) }
    LaunchedEffect(window.isWindowFocused) {
        // A sheet or another window must not restore the previous field's keyboard on return.
        if (!window.isWindowFocused) focus.clearFocus(force = true)
    }
    val snackbar = remember { SnackbarHostState() }
    val unit = settings.weightUnit

    val items = remember(data, session.id) { data.sessionExercises.filter { it.sessionId == session.id }.sortedBy { it.position } }
    val exercises = remember(data) { data.exercises.associateBy { it.id } }
    val bodyParts = remember(data) { data.bodyParts.associateBy { it.id } }
    val sessionSets = remember(data, session.id) { data.sets.filter { it.sessionId == session.id } }
    val routine = session.routineId?.let { id -> data.routines.firstOrNull { it.id == id } }
    val routineItems = remember(data, routine?.id) { routine?.let { r -> data.routineExercises.filter { it.routineId == r.id } } ?: emptyList() }
    val setCounts = remember(sessionSets) { sessionSets.groupingBy { it.exerciseId }.eachCount() }
    val letters = remember(items) { supersetLetters(items) }

    var currentId by rememberSaveable { mutableLongStateOf(settings.activeExerciseId) }
    val current: SessionExercise? = items.firstOrNull { it.exerciseId == currentId }
        ?: items.firstOrNull { se -> (setCounts[se.exerciseId] ?: 0) == 0 } ?: items.firstOrNull()
    fun select(id: Long) {
        focus.clearFocus(force = true)
        currentId = id
        scope.launch { container.settings.update { it.copy(activeExerciseId = id) } }
    }
    LaunchedEffect(current?.exerciseId) { current?.let { if (it.exerciseId != currentId) select(it.exerciseId) } }

    var showPicker by rememberSaveable { mutableStateOf(items.isEmpty()) }
    var replacing by remember { mutableStateOf(false) }
    var showOverview by remember { mutableStateOf(false) }
    var showCalc by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var lastDone by remember { mutableStateOf<List<Long>?>(null) }
    var skipping by remember { mutableStateOf<Long?>(null) }
    var editing by remember { mutableStateOf<LoggedSet?>(null) }
    var removing by remember { mutableStateOf<Long?>(null) }
    var restRequest by remember { mutableStateOf<RestRequest?>(null) }
    val rest by container.restTimer.state.collectAsStateWithLifecycle()

    fun finish() {
        onFinishing {
            container.restTimer.cancel()
            container.settings.update { it.copy(activeExerciseId = 0) }
            if (container.repo.finishSession(session.id)) {
                nav.navigate(Routes.summary(session.id)) { popUpTo(Routes.WORKOUT) { inclusive = true } }
            } else nav.popBackStack()
        }
    }

    BackHandler(enabled = showOverview || menu) { showOverview = false; menu = false }

    Scaffold(
        modifier = Modifier.imePadding(),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(session.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val usual = remember(data.sessions, session.routineId, settings.longWorkoutMinutes) {
                            session.routineId?.let { rid ->
                                data.sessions.filter { it.finished && it.routineId == rid && it.durationSeconds > 0 && !settings.isOverlong(it.durationSeconds) }
                                    .takeIf { it.isNotEmpty() }?.let { l -> l.sumOf { it.durationSeconds } / l.size }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ElapsedText(session.startTime)
                            if (usual != null) {
                                Text(
                                    " · usually ${Fmt.duration(usual)}", style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { showOverview = true }) { Icon(Icons.AutoMirrored.Filled.FormatListBulleted, "Workout overview") }
                    IconButton(onClick = { showCalc = true }, enabled = current != null) { Icon(Icons.Filled.Calculate, "Calculator") }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text("Add exercises") }, onClick = { menu = false; showPicker = true })
                        DropdownMenuItem(text = { Text("Replace exercise") }, enabled = current != null, onClick = { menu = false; replacing = true })
                        if (current?.skipped == true) {
                            DropdownMenuItem(text = { Text("Undo skip") }, onClick = {
                                menu = false
                                scope.launch { container.repo.setSkipped(session.id, current.exerciseId, null) }
                            })
                        } else {
                            DropdownMenuItem(
                                text = { Text("Skip exercise") },
                                enabled = current != null && (setCounts[current.exerciseId] ?: 0) == 0,
                                onClick = { menu = false; skipping = current?.exerciseId },
                            )
                        }
                        val lastOfCurrent = sessionSets.filter { it.exerciseId == current?.exerciseId }.maxByOrNull { it.setNumber }
                        DropdownMenuItem(text = { Text("Delete last set") }, enabled = lastOfCurrent != null, onClick = {
                            menu = false
                            lastOfCurrent?.let { s -> scope.launch { container.repo.deleteSet(s.id); snackbar.showSnackbar("Set #${s.setNumber} deleted") } }
                        })
                        DropdownMenuItem(text = { Text("Start rest timer") }, enabled = sessionSets.isNotEmpty() && rest == null, onClick = {
                            menu = false
                            sessionSets.maxByOrNull { it.timestamp }?.let { last -> restRequest = RestRequest(last.id, settings.lastRest.takeIf { it > 0 } ?: TrainingLogic.DEFAULT_REST_SECONDS, current?.let { exercises[it.exerciseId]?.name } ?: "next set") }
                        })
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text("Finish workout") }, onClick = { menu = false; confirmFinish = true })
                        DropdownMenuItem(text = { Text("Discard workout", color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; confirmDiscard = true })
                    }
                },
            )
        },
        bottomBar = {
            if (current != null) {
                Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
                    Column(Modifier.navigationBarsPadding()) {
                        AnimatedVisibility(rest?.sessionId == session.id) {
                            rest?.let { r -> RestPanel(r, { container.restTimer.adjust(it) }, { container.restTimer.finish() }) }
                        }
                        SaveBar(
                            nav = nav, data = data, session = session, current = current, items = items, sessionSets = sessionSets,
                            routineItems = routineItems, onSelect = ::select, onRest = { restRequest = it },
                            onLastDone = { skipped -> if (session.routineId != null && skipped.isEmpty()) finish() else lastDone = skipped },
                        )
                    }
                }
            }
        },
    ) { padding ->
        if (current == null) {
            EmptyState(
                Icons.Filled.FitnessCenter, "Add your first exercise", "Pick the exercises you want to do. You can add more at any time.",
                Modifier.padding(padding),
            ) { Button(onClick = { showPicker = true }) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("Add exercises") } }
        } else {
            val currentIndex = items.indexOf(current).coerceAtLeast(0)
            val pager = rememberPagerState(initialPage = currentIndex) { items.size }
            // Buttons, "Save & next" and the overview move the pager; a finished swipe selects the exercise it landed on.
            LaunchedEffect(currentIndex) { if (pager.currentPage != currentIndex) pager.animateScrollToPage(currentIndex) }
            val latestItems by rememberUpdatedState(items)
            LaunchedEffect(pager) {
                snapshotFlow { pager.settledPage }.collect { p ->
                    latestItems.getOrNull(p)?.let { if (it.exerciseId != currentId) select(it.exerciseId) }
                }
            }
            HorizontalPager(pager, key = { items[it].exerciseId }) { page ->
                val se = items[page]
                ExercisePane(
                    data = data, session = session, current = se, items = items, sessionSets = sessionSets,
                    routineComment = routineItems.firstOrNull { it.exerciseId == se.exerciseId }?.comment.orEmpty().ifBlank { se.comment },
                    letter = letters[se.supersetGroup], padding = padding,
                    onPrev = { items.getOrNull(page - 1)?.let { select(it.exerciseId) } },
                    onNext = { items.getOrNull(page + 1)?.let { select(it.exerciseId) } },
                    onEdit = { editing = it },
                )
            }
        }
    }

    if (showPicker) {
        ExercisePickerDialog(data, "Add exercises", multi = true, onDismiss = { showPicker = false }, exclude = items.map { it.exerciseId }.toSet(), onPicked = { ids ->
            scope.launch {
                val wasEmpty = items.isEmpty()
                container.repo.addSessionExercises(session.id, ids)
                if (wasEmpty || current == null || (setCounts[current.exerciseId] ?: 0) > 0 && ids.isNotEmpty()) ids.firstOrNull()?.let { select(it) }
            }
        })
    }
    if (replacing && current != null) {
        ExercisePickerDialog(data, "Replace ${exercises[current.exerciseId]?.name ?: "exercise"}", multi = false, onDismiss = { replacing = false },
            exclude = items.map { it.exerciseId }.toSet(), onPicked = { ids ->
                val to = ids.first()
                scope.launch {
                    container.repo.replaceSessionExercise(session.id, current.exerciseId, to)
                    select(to)
                }
            })
    }
    if (showOverview) {
        OverviewSheet(
            items = items, exercises = exercises, bodyParts = bodyParts, setCounts = setCounts, currentId = current?.exerciseId ?: 0,
            onDismiss = { showOverview = false },
            onSelect = { select(it); showOverview = false },
            onMove = { id, delta ->
                val order = items.map { it.exerciseId }.toMutableList()
                val i = order.indexOf(id)
                val j = i + delta
                if (i >= 0 && j in order.indices) {
                    order[i] = order[j].also { order[j] = order[i] }
                    scope.launch { container.repo.reorderSessionExercises(session.id, order) }
                }
            },
            onRemove = { id -> if ((setCounts[id] ?: 0) > 0) removing = id else scope.launch { container.repo.removeSessionExercise(session.id, id) } },
            onAdd = { showOverview = false; showPicker = true },
            onGroup = { ids -> scope.launch { container.repo.setSessionSuperset(session.id, ids, (items.maxOfOrNull { it.supersetGroup } ?: 0) + 1) } },
            onUngroup = { ids ->
                scope.launch {
                    val groups = items.filter { it.exerciseId in ids }.map { it.supersetGroup }.toSet()
                    container.repo.setSessionSuperset(session.id, items.filter { it.supersetGroup in groups && it.supersetGroup != 0L }.map { it.exerciseId }.toSet(), 0)
                }
            },
        )
    }
    removing?.let { id ->
        ConfirmDialog(
            "Remove exercise?", "${exercises[id]?.name} and its ${setCounts[id] ?: 0} logged sets will be removed from this workout.", "Remove",
            onConfirm = { scope.launch { container.repo.removeSessionExercise(session.id, id) } }, onDismiss = { removing = null }, destructive = true,
        )
    }
    if (showCalc && current != null) {
        val draft = WorkoutDraft.forExercise(current.exerciseId)
        CalculatorDialog(
            initialWeight = parseNumber(draft.weight) ?: 0.0, initialReps = draft.reps.toIntOrNull() ?: 1,
            formula = settings.formula, unit = unit, weightStep = settings.weightStep, barWeight = settings.barWeight,
            onUse = { WorkoutDraft.forExercise(current.exerciseId).weight = Fmt.plain(it) }, onDismiss = { showCalc = false },
        )
    }
    editing?.let { set ->
        val ex = exercises[set.exerciseId]
        SetEditDialog(
            set = set, type = ex?.type ?: ExerciseType.WEIGHT_REPS, title = "Set #${set.setNumber} · ${ex?.name ?: ""}", unit = unit, weightStep = settings.weightStep,
            onDismiss = { editing = null },
            onSave = { v -> scope.launch { container.repo.updateSet(set.copy(weight = v.weight, reps = v.reps, durationSeconds = v.durationSeconds, restSeconds = v.restSeconds, difficulty = v.difficulty, notes = v.notes)) } },
            onDelete = { scope.launch { container.repo.deleteSet(set.id) } },
        )
    }
    restRequest?.let { req ->
        RestPickerSheet(settings, req.suggested, req.nextLabel, onPick = { seconds ->
            restRequest = null
            if (seconds > 0) container.restTimer.start(session.id, req.setId, seconds, req.nextLabel)
            else scope.launch { container.repo.setRest(req.setId, 0) }
        }, onDismiss = { restRequest = null })
    }
    if (confirmFinish) {
        val n = sessionSets.size
        ConfirmDialog(
            "Finish workout?",
            if (n == 0) "No sets were logged, so this workout will be discarded." else "${Fmt.count(n, "set")} in ${Fmt.count(setCounts.size, "exercise")} will be saved.",
            "Finish", onConfirm = ::finish, onDismiss = { confirmFinish = false },
        )
    }
    if (confirmDiscard) {
        ConfirmDialog(
            "Discard workout?", "This workout and its ${sessionSets.size} logged sets will be deleted.", "Discard",
            onConfirm = {
                onFinishing {
                    container.restTimer.cancel()
                    container.settings.update { it.copy(activeExerciseId = 0) }
                    container.repo.deleteSession(session.id)
                    nav.popBackStack()
                }
            },
            onDismiss = { confirmDiscard = false }, destructive = true,
        )
    }
    skipping?.let { exId ->
        TextInputDialog(
            "Skip ${exercises[exId]?.name ?: "exercise"}?", "", "Reason (optional)",
            onConfirm = { reason ->
                scope.launch {
                    container.repo.setSkipped(session.id, exId, reason)
                    val me = items.firstOrNull { it.exerciseId == exId } ?: return@launch
                    val next = items.firstOrNull { it.position > me.position && !it.skipped }
                    if (next != null) select(next.exerciseId)
                    else lastDone = items.filter { it.exerciseId != exId && !it.skipped && (setCounts[it.exerciseId] ?: 0) == 0 }.map { it.exerciseId }
                }
            },
            onDismiss = { skipping = null }, confirm = "Skip", allowBlank = true,
        )
    }
    lastDone?.let { skipped ->
        if (skipped.isEmpty()) {
            AlertDialog(
                onDismissRequest = { lastDone = null },
                title = { Text("That was the last exercise") },
                text = { Text("Finish the workout, or add another exercise?") },
                confirmButton = { TextButton(onClick = { lastDone = null; finish() }) { Text("Finish workout") } },
                dismissButton = {
                    Row {
                        TextButton(onClick = { lastDone = null; showPicker = true }) { Text("Add exercise") }
                        TextButton(onClick = { lastDone = null }) { Text("Not yet") }
                    }
                },
            )
        } else {
            val names = skipped.mapNotNull { exercises[it]?.name }
            AlertDialog(
                onDismissRequest = { lastDone = null },
                title = { Text("Finish workout?") },
                text = { Text("${if (names.size == 1) "This exercise has" else "These exercises have"} no sets yet: ${names.joinToString(", ")}.") },
                confirmButton = { TextButton(onClick = { lastDone = null; finish() }) { Text("Finish anyway") } },
                dismissButton = {
                    Row {
                        TextButton(onClick = { lastDone = null }) { Text("Not yet") }
                        TextButton(onClick = { lastDone = null; select(skipped.first()) }) { Text("Go to skipped") }
                    }
                },
            )
        }
    }
}

/**
 * Input state per exercise, kept while the workout screen lives so switching exercises does not lose typed values.
 */
private class WorkoutDraft {
    var key by mutableStateOf("")
    var weight by mutableStateOf("")
    var reps by mutableStateOf("")
    var duration by mutableStateOf("")
    var difficulty by mutableIntStateOf(0)
    var notes by mutableStateOf("")

    companion object {
        private val drafts = HashMap<Long, WorkoutDraft>()
        fun forExercise(id: Long): WorkoutDraft = drafts.getOrPut(id) { WorkoutDraft() }
    }
}

@Composable
private fun ExercisePane(
    data: DataBundle,
    session: Session,
    current: SessionExercise,
    items: List<SessionExercise>,
    sessionSets: List<LoggedSet>,
    routineComment: String,
    letter: String?,
    padding: PaddingValues,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onEdit: (LoggedSet) -> Unit,
) {
    val settings = LocalSettings.current
    val unit = settings.weightUnit
    val exId = current.exerciseId
    val exercise = data.exercises.firstOrNull { it.id == exId }
    val type = exercise?.type ?: ExerciseType.WEIGHT_REPS
    val bodyPart = data.bodyParts.firstOrNull { it.id == exercise?.bodyPartId }
    val done = sessionSets.filter { it.exerciseId == exId }.sortedBy { it.setNumber }
    val nextSetNumber = (done.maxOfOrNull { it.setNumber } ?: 0) + 1
    val position = items.indexOf(current)
    val subtitle = listOfNotNull(
        bodyPart?.name,
        if (session.routineId != null) "Exercise ${position + 1}/${items.size}" else null,
        "Set $nextSetNumber",
    ).joinToString(" · ")
    val draft = WorkoutDraft.forExercise(exId)
    val history = remember(data, exId) {
        val finished = data.sessions.filter { it.finished }.map { it.id }.toHashSet()
        data.sets.filter { it.exerciseId == exId && (it.sessionId in finished || it.sessionId == session.id) }
    }
    val key = "${session.id}:$exId:$nextSetNumber"
    LaunchedEffect(key) {
        if (draft.key != key) {
            val s = TrainingLogic.suggestSet(history, session.id, nextSetNumber)
            draft.weight = s?.weight?.let(Fmt::plain) ?: if (type == ExerciseType.WEIGHT_REPS) "" else "0"
            draft.reps = s?.reps?.takeIf { it > 0 }?.toString() ?: ""
            draft.duration = s?.durationSeconds?.takeIf { it > 0 }?.let { Fmt.clock(it.toLong()) } ?: ""
            draft.difficulty = done.lastOrNull()?.difficulty ?: 0
            draft.notes = ""
            draft.key = key
        }
    }
    val counted = history.filter { !settings.excludeWarmups || it.difficulty > 0 }
    val best = remember(counted, type, settings.formula) {
        when (type) {
            ExerciseType.WEIGHT_REPS -> counted.maxByOrNull { settings.formula.estimate(it.weight, it.reps) }
            ExerciseType.REPS_ONLY -> counted.maxByOrNull { it.reps }
            ExerciseType.TIME -> counted.maxByOrNull { it.durationSeconds }
        }
    }
    var heaviestOnly by rememberSaveable { mutableStateOf(false) }
    var sameRoutine by rememberSaveable { mutableStateOf(false) }
    val past = remember(data, exId, heaviestOnly, sameRoutine) {
        val byId = data.sessions.associateBy { it.id }
        val skippedIn = data.sessionExercises.filter { it.exerciseId == exId && it.skipped && it.sessionId != session.id }
            .associate { it.sessionId to it.skipReason }
        val withSets = history.filter { it.sessionId != session.id }.groupBy { it.sessionId }
        (withSets.keys + skippedIn.keys.filter { byId[it]?.finished == true })
            .mapNotNull { sid -> byId[sid]?.let { s -> Triple(s, withSets[sid].orEmpty().sortedBy { it.setNumber }, skippedIn[sid]) } }
            .filter { !sameRoutine || it.first.routineId == session.routineId }
            .filter { !heaviestOnly || it.second.isNotEmpty() }
            .sortedByDescending { it.first.startTime }
            .take(25)
            .map { (s, sets, skip) ->
                if (sets.isEmpty()) return@map Triple(s, sets, skip)
                val top = if (type == ExerciseType.TIME) sets.maxOf { it.durationSeconds }.toDouble() else sets.maxOf { it.weight }
                Triple(s, if (heaviestOnly) sets.filter { (if (type == ExerciseType.TIME) it.durationSeconds.toDouble() else it.weight) == top } else sets, skip)
            }
    }
    val today = LocalDate.now()
    // Not saveable: the pager drops off-screen pages, so arriving at an exercise always starts at its title.
    val listState = remember { LazyListState() }

    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onPrev, enabled = position > 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous exercise") }
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    exercise?.name ?: "Exercise", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                                )
                                if (letter != null) {
                                    Spacer(Modifier.width(8.dp))
                                    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.tertiaryContainer) {
                                        Text("Superset $letter", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ColorDot(bodyPart?.color?.toColor() ?: MaterialTheme.colorScheme.outline, 8)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(onClick = onNext, enabled = position < items.lastIndex) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next exercise") }
                    }
                    if (current.skipped) {
                        Text(
                            skipLabel(current.skipReason), style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                    if (routineComment.isNotBlank()) Text(routineComment, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, modifier = Modifier.padding(start = 12.dp))
                    if (!exercise?.notes.isNullOrBlank()) Text(exercise!!.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp))
                    if (best != null) {
                        Row(Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.EmojiEvents, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 6.dp))
                            Text(
                                when (type) {
                                    ExerciseType.WEIGHT_REPS -> "Best 1RM ${Fmt.weight(Math.round(settings.formula.estimate(best.weight, best.reps) * 10) / 10.0, unit)} (${Fmt.set(best, type)})"
                                    ExerciseType.REPS_ONLY -> "Best ${Fmt.set(best, type)}"
                                    ExerciseType.TIME -> "Longest ${Fmt.set(best, type)}"
                                } + " · ${Fmt.dateMed(best.timestamp)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }
        item(key = "input") {
            SectionCard {
                if (type == ExerciseType.TIME) {
                    NumberStepper("Duration (m:ss)", draft.duration, { draft.duration = it }, { s ->
                        draft.duration = Fmt.clock(((parseDuration(draft.duration) ?: 0) + s * 5).coerceAtLeast(0).toLong())
                    }, decimal = false)
                    Spacer(Modifier.height(8.dp))
                    Stopwatch({ draft.duration = Fmt.clock(it.toLong()) }, Modifier.align(Alignment.CenterHorizontally))
                    Spacer(Modifier.height(10.dp))
                }
                val weightLabel = when (type) {
                    ExerciseType.WEIGHT_REPS -> "Weight"
                    ExerciseType.REPS_ONLY -> "Added weight (negative = assisted)"
                    ExerciseType.TIME -> "Added weight"
                }
                NumberStepper(
                    weightLabel, draft.weight, { draft.weight = it },
                    { s -> draft.weight = Fmt.plain((parseNumber(draft.weight) ?: 0.0) + s * settings.weightStep) },
                    suffix = unit.label,
                    style = if (type == ExerciseType.WEIGHT_REPS) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                )
                if (type != ExerciseType.TIME) {
                    Spacer(Modifier.height(10.dp))
                    NumberStepper("Reps", draft.reps, { draft.reps = it.filter(Char::isDigit) }, { s ->
                        draft.reps = ((draft.reps.toIntOrNull() ?: 0) + s).coerceAtLeast(0).toString()
                    }, decimal = false)
                }
                if (type == ExerciseType.WEIGHT_REPS) {
                    val w = parseNumber(draft.weight)
                    val r = draft.reps.toIntOrNull()
                    if (w != null && r != null && r > 0 && w > 0) {
                        val e = settings.formula.estimate(w, r)
                        val bestE = best?.let { settings.formula.estimate(it.weight, it.reps) } ?: 0.0
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "≈ 1RM ${Fmt.weight(Math.round(e * 10) / 10.0, unit)}" + if (best != null && e > bestE + 1e-9) "  ·  new record!" else "",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (best != null && e > bestE + 1e-9) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Difficulty", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DifficultySelector(draft.difficulty, { draft.difficulty = it })
                OutlinedTextField(
                    draft.notes, { draft.notes = it }, label = { Text("Set comment") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }
        }
        if (done.isNotEmpty()) {
            item(key = "done") {
                SectionCard(title = "This workout", subtitle = "Tap a set to edit or delete it", contentPadding = PaddingValues(start = 0.dp, end = 0.dp, top = 16.dp, bottom = 8.dp), titleInset = 16.dp) {
                    done.asReversed().forEach { s -> SetLine(s, type, unit, Modifier.clickable { onEdit(s) }.padding(horizontal = 16.dp, vertical = 8.dp)) }
                }
            }
        }
        item(key = "historyHeader") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("History", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                FilterChip(heaviestOnly, { heaviestOnly = !heaviestOnly }, label = { Text(if (type == ExerciseType.TIME) "Longest only" else "Heaviest only") })
                Spacer(Modifier.width(6.dp))
                FilterChip(sameRoutine, { sameRoutine = !sameRoutine }, label = { Text("Same routine") })
            }
        }
        if (past.isEmpty()) {
            item(key = "noHistory") {
                Text(
                    if (sameRoutine) "No earlier sets in this routine." else "First time doing this exercise — no history yet.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(past, key = { "p${it.first.id}" }) { (s, sets, skip) ->
            SectionCard(contentPadding = PaddingValues(start = 0.dp, end = 0.dp, top = 12.dp, bottom = 6.dp)) {
                Text(
                    "${Fmt.dateLong(s.startTime)} · ${TrainingLogic.relativeDay(Fmt.date(s.startTime), today)}",
                    style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 16.dp),
                )
                Text(s.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
                Spacer(Modifier.height(4.dp))
                if (sets.isEmpty()) {
                    Text(
                        skipLabel(skip), style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
                sets.asReversed().forEach { SetLine(it, type, unit, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
            }
        }
    }
}

/** "#1  80 kg × 8   ⏱1:30  note" with a difficulty dot. */
@Composable
fun SetLine(s: LoggedSet, type: ExerciseType, unit: io.github.ak800i.bodybuildinglog.data.WeightUnit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("#${s.setNumber}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(32.dp))
        ColorDot(DifficultyColors[s.difficulty.coerceIn(0, 5)], 8)
        Spacer(Modifier.width(8.dp))
        Text(setText(s, type, unit), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        if (s.restSeconds > 0) {
            Spacer(Modifier.width(10.dp))
            Icon(Icons.Filled.Timer, null, Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(2.dp))
            Text(Fmt.rest(s.restSeconds), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (s.notes.isNotBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(s.notes, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        }
    }
}

@Composable
private fun SaveBar(
    nav: NavController,
    data: DataBundle,
    session: Session,
    current: SessionExercise,
    items: List<SessionExercise>,
    sessionSets: List<LoggedSet>,
    routineItems: List<io.github.ak800i.bblog.core.model.RoutineExercise>,
    onSelect: (Long) -> Unit,
    onRest: (RestRequest) -> Unit,
    onLastDone: (skipped: List<Long>) -> Unit,
) {
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val scope = rememberUiScope()
    val focus = LocalFocusManager.current
    val exId = current.exerciseId
    val type = data.exercises.firstOrNull { it.id == exId }?.type ?: ExerciseType.WEIGHT_REPS
    val draft = WorkoutDraft.forExercise(exId)
    val weight = parseNumber(draft.weight.ifBlank { "0" })
    val reps = draft.reps.toIntOrNull()
    val duration = parseDuration(draft.duration)
    val valid = weight != null && when (type) {
        ExerciseType.WEIGHT_REPS, ExerciseType.REPS_ONLY -> reps != null && reps > 0
        ExerciseType.TIME -> duration != null && duration > 0
    }
    val group = items.filter { current.supersetGroup != 0L && it.supersetGroup == current.supersetGroup }.takeIf { it.size > 1 }
    val members = group?.map { it.exerciseId }?.toSet() ?: setOf(exId)
    val lastPos = items.filter { it.exerciseId in members }.maxOf { it.position }
    val following = items.firstOrNull { it.position > lastPos && it.exerciseId !in members && !it.skipped }
    var saving by remember { mutableStateOf(false) }

    fun save(finishExercise: Boolean) {
        if (!valid || saving) return
        focus.clearFocus(force = true)
        saving = true
        scope.launch {
            try {
                val timer = container.restTimer
                if (timer.state.value != null) timer.finish()
                else {
                    // No timer ran: still record the time since the previous set as its rest.
                    val last = container.repo.lastSetIn(session.id)
                    if (last != null && last.restSeconds == 0) {
                        val gap = ((System.currentTimeMillis() - last.timestamp) / 1000).toInt()
                        if (gap in 1..1800) container.repo.setRest(last.id, gap)
                    }
                }
                val logged = container.repo.logSet(
                    session.id, exId, weight!!, if (type == ExerciseType.TIME) reps ?: 0 else reps!!, duration ?: 0, draft.difficulty, draft.notes,
                )
                draft.notes = ""
                val counts = (sessionSets + logged).groupingBy { it.exerciseId }.eachCount()
                var nextId = exId
                var restNeeded = true
                if (group != null && !finishExercise) {
                    val next = TrainingLogic.nextInSuperset(group, exId)
                    nextId = next.exerciseId
                    restNeeded = next.exerciseId == group.minBy { it.position }.exerciseId
                } else if (finishExercise) {
                    if (following == null) {
                        onLastDone(items.filter { it.exerciseId !in members && !it.skipped && (counts[it.exerciseId] ?: 0) == 0 }.map { it.exerciseId })
                        return@launch
                    }
                    nextId = following.exerciseId
                }
                val nextEx = data.exercises.firstOrNull { it.id == nextId }
                val nextPos = items.indexOfFirst { it.exerciseId == nextId }
                val nextLabel = TrainingLogic.title(
                    if (session.routineId != null) nextPos else null, if (session.routineId != null) items.size else null,
                    (counts[nextId] ?: 0) + 1, nextEx?.name ?: "",
                )
                if (nextId != exId) onSelect(nextId)
                if (restNeeded) {
                    val prevSessionId = data.sets.filter { it.exerciseId == exId && it.sessionId != session.id }.maxByOrNull { it.timestamp }?.sessionId
                    val prevSets = data.sets.filter { it.sessionId == prevSessionId && it.exerciseId == exId }.sortedBy { it.setNumber }
                    val routine = data.routines.firstOrNull { it.id == session.routineId }
                    val suggested = TrainingLogic.suggestRest(
                        routineRest = routineItems.firstOrNull { it.exerciseId == exId }?.restSeconds ?: 0,
                        reuseRest = routine?.reuseRest == true,
                        previousSessionSets = prevSets,
                        setNumber = logged.setNumber,
                        lastUsed = settings.lastRest.takeIf { it > 0 },
                        default = TrainingLogic.DEFAULT_REST_SECONDS,
                    )
                    if (settings.askRest) onRest(RestRequest(logged.id, suggested, nextLabel))
                    else container.restTimer.start(session.id, logged.id, suggested, nextLabel)
                }
            } finally {
                saving = false
            }
        }
    }

    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = { save(true) }, enabled = valid && !saving, modifier = Modifier.weight(1f).height(52.dp), contentPadding = PaddingValues(horizontal = 8.dp)) {
            Text(
                when {
                    following == null && session.routineId != null -> "Save & finish"
                    group != null -> "Save & end superset"
                    else -> "Save & next"
                },
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Button(onClick = { save(false) }, enabled = valid && !saving, modifier = Modifier.weight(1.3f).height(52.dp)) {
            Icon(Icons.Filled.Check, null)
            Spacer(Modifier.width(8.dp))
            Text("Save set", style = MaterialTheme.typography.titleMedium)
        }
    }
}
