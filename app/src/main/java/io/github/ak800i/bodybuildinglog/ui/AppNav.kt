package io.github.ak800i.bodybuildinglog.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import io.github.ak800i.bodybuildinglog.ui.components.LocalOverlayHost
import io.github.ak800i.bodybuildinglog.ui.components.OverlayHost
import io.github.ak800i.bodybuildinglog.ui.components.OverlayLayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.ak800i.bblog.core.model.Session
import io.github.ak800i.bodybuildinglog.data.AppSettings
import io.github.ak800i.bodybuildinglog.ui.components.LocalContainer
import io.github.ak800i.bodybuildinglog.ui.components.rememberUiScope
import io.github.ak800i.bodybuildinglog.ui.screens.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val LocalSettings = compositionLocalOf { AppSettings() }

object Routes {
    const val HOME = "home"
    const val HISTORY = "history"
    const val PROGRESS = "progress"
    const val STATS = "stats"
    const val BODY = "body"
    const val EXERCISES = "exercises"
    const val ROUTINES = "routines"
    const val START = "start"
    const val WORKOUT = "workout"
    const val SETTINGS = "settings"
    const val DATA = "data"
    fun routine(id: Long) = "routine/$id"
    fun routineStats(id: Long) = "routineStats/$id"
    fun summary(id: Long) = "summary/$id"
    fun session(id: Long) = "session/$id"
    fun sessionEdit(id: Long) = "sessionEdit/$id"
    fun exerciseProgress(id: Long) = "exerciseProgress/$id"
    fun measurement(type: String) = "measurement/$type"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Home", Icons.Filled.Home),
    Tab(Routes.HISTORY, "History", Icons.Filled.CalendarMonth),
    Tab(Routes.PROGRESS, "Progress", Icons.AutoMirrored.Filled.ShowChart),
    Tab(Routes.STATS, "Stats", Icons.Filled.BarChart),
    Tab(Routes.BODY, "Body", Icons.Filled.MonitorWeight),
)

/** Navigates to a top-level tab, keeping one copy of each tab on the back stack. */
fun NavController.openTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun AppNav() {
    val nav = rememberNavController()
    val container = LocalContainer.current
    val data by container.repo.data.collectAsStateWithLifecycle()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val scope = rememberUiScope()
    val active = data?.sessions?.lastOrNull { !it.finished }

    // Offer to resume an unfinished workout once per app start.
    var resumePrompt by remember { mutableStateOf<Session?>(null) }
    var prompted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!prompted) {
            prompted = true
            delay(300)
            resumePrompt = container.repo.unfinishedSession()
        }
    }

    val overlay = remember { OverlayHost() }
    CompositionLocalProvider(LocalOverlayHost provides overlay) {
    Box(Modifier.fillMaxSize()) {
    androidx.compose.material3.Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (route in tabs.map { it.route }) {
                Column {
                    AnimatedVisibility(active != null && route != Routes.WORKOUT) {
                        WorkoutInProgressBar(active?.title ?: "", active?.startTime ?: 0L) { nav.navigate(Routes.WORKOUT) { launchSingleTop = true } }
                    }
                    NavigationBar {
                        tabs.forEach { t ->
                            NavigationBarItem(
                                selected = route == t.route,
                                onClick = { nav.openTab(t.route) },
                                icon = { Icon(t.icon, null) },
                                label = { Text(t.label) },
                                modifier = Modifier.testTag("tab:${t.label}"),
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            nav, startDestination = Routes.HOME,
            modifier = Modifier
                .padding(bottom = padding.calculateBottomPadding())
                .consumeWindowInsets(PaddingValues(bottom = padding.calculateBottomPadding())),
            enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 10 } },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 10 } },
        ) {
            composable(Routes.HOME, enterTransition = { fadeIn(tween(200)) }, exitTransition = { fadeOut(tween(150)) }) { HomeScreen(nav) }
            composable(Routes.HISTORY, enterTransition = { fadeIn(tween(200)) }, exitTransition = { fadeOut(tween(150)) }) { HistoryScreen(nav) }
            composable(Routes.PROGRESS, enterTransition = { fadeIn(tween(200)) }, exitTransition = { fadeOut(tween(150)) }) { ProgressListScreen(nav) }
            composable(Routes.STATS, enterTransition = { fadeIn(tween(200)) }, exitTransition = { fadeOut(tween(150)) }) { StatsScreen(nav) }
            composable(Routes.BODY, enterTransition = { fadeIn(tween(200)) }, exitTransition = { fadeOut(tween(150)) }) { MeasurementsScreen(nav) }
            composable(Routes.EXERCISES) { ExercisesScreen(nav) }
            composable(Routes.ROUTINES) { RoutinesScreen(nav) }
            composable("routine/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                RoutineEditorScreen(nav, it.arguments!!.getLong("id"))
            }
            composable("routineStats/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                RoutineStatsScreen(nav, it.arguments!!.getLong("id"))
            }
            composable(Routes.START) { StartWorkoutScreen(nav) }
            composable(Routes.WORKOUT) { WorkoutScreen(nav) }
            composable("summary/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                SummaryScreen(nav, it.arguments!!.getLong("id"))
            }
            composable("session/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                SessionDetailScreen(nav, it.arguments!!.getLong("id"))
            }
            composable("sessionEdit/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                SessionEditScreen(nav, it.arguments!!.getLong("id"))
            }
            composable("exerciseProgress/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                ExerciseProgressScreen(nav, it.arguments!!.getLong("id"))
            }
            composable("measurement/{type}", listOf(navArgument("type") { type = NavType.StringType })) {
                MeasurementDetailScreen(nav, it.arguments!!.getString("type")!!)
            }
            composable(Routes.SETTINGS) { SettingsScreen(nav) }
            composable(Routes.DATA) { DataScreen(nav) }
        }
    }
    OverlayLayer(overlay)
    }
    }

    resumePrompt?.let { s ->
        AlertDialog(
            onDismissRequest = { resumePrompt = null },
            title = { Text("Unfinished workout") },
            text = { Text("\"${s.title}\" from ${Fmt.dateLong(s.startTime)} at ${Fmt.time(s.startTime)} was not finished.") },
            confirmButton = {
                TextButton(onClick = {
                    resumePrompt = null
                    nav.navigate(Routes.WORKOUT) { launchSingleTop = true }
                }) { Text("Continue") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        resumePrompt = null
                        scope.launch { container.restTimer.cancel(); container.repo.deleteSession(s.id) }
                    }) { Text("Discard", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = {
                        resumePrompt = null
                        scope.launch {
                            container.restTimer.cancel()
                            if (container.repo.finishSession(s.id)) nav.navigate(Routes.summary(s.id))
                        }
                    }) { Text("Finish") }
                }
            },
        )
    }
}

@Composable
private fun WorkoutInProgressBar(title: String, start: Long, onClick: () -> Unit) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(start) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.FitnessCenter, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Workout in progress", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1)
            }
            Text(Fmt.clock((now - start) / 1000), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Filled.PlayArrow, "Open workout", tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}
