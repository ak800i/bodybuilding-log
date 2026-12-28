package io.github.ak800i.bodybuildinglog

import androidx.compose.ui.test.hasTestTag
import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bblog.core.model.DefaultBodyParts
import io.github.ak800i.bblog.core.model.Exercise
import io.github.ak800i.bblog.core.model.ExerciseType
import io.github.ak800i.bblog.core.model.Routine
import io.github.ak800i.bblog.core.model.Session
import io.github.ak800i.bblog.core.model.SessionExercise
import io.github.ak800i.bblog.core.model.LoggedSet
import io.github.ak800i.bodybuildinglog.data.AppSettings
import io.github.ak800i.bodybuildinglog.data.SettingsStore
import io.github.ak800i.bodybuildinglog.data.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Drives every screen with realistic imported data and saves screenshots to [DIR]
 * (pulled by CI as an artifact). Doubles as an end-to-end smoke test of the main flows.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class ScreenshotTour {
    @get:Rule(order = 0)
    val permissions: TestRule = if (Build.VERSION.SDK_INT >= 33) GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS) else TestRule { base, _ -> base }

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<BodybuildingLogApp>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var scenario: ActivityScenario<MainActivity>? = null
    private var prefix = ""
    private var counter = 0

    @After
    fun tearDown() {
        scenario?.close()
        runBlocking { app.container.restTimer.cancel() }
    }

    private fun quietSettings(s: AppSettings) = s.copy(sound = false, vibrate = false)

    private fun start(prefix: String) {
        this.prefix = prefix
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
    }

    @Test
    fun a_workoutFlow() {
        TestData.loadFixture(app, ::quietSettings)
        start("a")
        waitText("Start workout")
        shot("home")
        swipe()
        shot("home-scrolled")

        click("Start workout")
        waitText(LegacyFixture.PUSH)
        shot("start-workout")

        click(LegacyFixture.PUSH)
        waitText("Save set")
        shot("workout")

        click("Save set")
        waitText("Rest before next set")
        shot("rest-picker")
        click("Suggested", substring = true)
        waitText("Next:", substring = true)
        shot("rest-running")

        click("Save set")
        waitText("Rest before next set")
        click("No rest")

        clickDesc("Calculator")
        waitText("% of 1RM")
        shot("calculator-percent")
        click("Plates")
        shot("calculator-plates")
        click("Close")

        clickDesc("Workout overview")
        waitText("Supersets")
        shot("overview")
        back()

        click("Save & next")
        waitText("Rest before next set")
        click("No rest")
        waitText("Incline Dumbbell Press", substring = true)
        shot("workout-second-exercise")

        clickDesc("More")
        click("Finish workout")
        click("Finish")
        waitText("Workout complete")
        shot("summary")
        swipe()
        shot("summary-scrolled")
        click("Done")
        waitText("Start workout")
        shot("home-after-workout")
    }

    @Test
    fun b_historyAndProgress() {
        TestData.loadFixture(app, ::quietSettings)
        start("b")
        tab("History")
        waitText("Calendar")
        shot("history")
        click("Calendar")
        shot("history-calendar")
        click("List")
        waitText(LegacyFixture.LEGS)
        compose.onAllNodes(hasClickAction() and (hasText(LegacyFixture.PUSH) or hasText(LegacyFixture.PULL) or hasText(LegacyFixture.LEGS)))[0].performClick()
        compose.waitForIdle()
        waitText("Training time")
        shot("session-detail")
        swipe()
        shot("session-detail-scrolled")
        back()
        waitText("Calendar")

        tab("Progress")
        waitText(LegacyFixture.BENCH)
        shot("progress")
        click(LegacyFixture.BENCH)
        waitText("Records")
        shot("exercise-charts")
        swipe()
        shot("exercise-charts-scrolled")
        click("Records")
        shot("exercise-records")
        click("Data")
        shot("exercise-data")
        back()
    }

    @Test
    fun c_statisticsAndBody() {
        TestData.loadFixture(app, ::quietSettings)
        start("c")
        tab("Stats")
        waitText("Workouts", substring = true)
        shot("stats-1")
        repeat(5) { i ->
            swipe()
            shot("stats-${i + 2}")
        }
        scrollToKey("routines")
        shot("stats-routines")
        tab("Body")
        waitText("Weight")
        shot("body")
        swipe()
        shot("body-scrolled")
        waitText("Biceps")
        compose.onAllNodes(hasClickAction() and hasText("Biceps"))[0].apply { runCatching { performScrollTo() } }.performClick()
        compose.waitForIdle()
        waitText("Entries")
        shot("measurement-biceps")
        back()
        waitText("Body measurements")
        clickDesc("Add")
        waitText("Save")
        shot("measurement-add")
        back()
    }

    @Test
    fun d_manage() {
        TestData.loadFixture(app, ::quietSettings)
        start("d")
        waitText("Start workout")
        click("Routines")
        waitText(LegacyFixture.LEGS)
        shot("routines")
        click(LegacyFixture.PUSH)
        waitText("Pause the first rep", substring = true)
        shot("routine-editor")
        back()
        back()

        scrollTo("Exercises")
        click("Exercises")
        waitText(LegacyFixture.BENCH)
        shot("exercises")
        click(LegacyFixture.BENCH)
        shot("exercise-edit")
        back()
        back()

        clickDesc("Settings")
        waitText("Units", substring = true)
        shot("settings-1")
        swipe()
        shot("settings-2")
        swipe()
        shot("settings-3")
        swipe()
        shot("settings-4")
        back()

        scrollTo("Import / Export")
        click("Import / Export")
        waitText("Import file", substring = true)
        shot("data")
        swipe()
        shot("data-scrolled")
    }

    @Test
    fun e_darkTheme() {
        TestData.loadFixture(app) { quietSettings(it).copy(theme = ThemeMode.DARK) }
        start("e")
        waitText("Start workout")
        shot("dark-home")
        tab("Stats")
        waitText("Workouts", substring = true)
        shot("dark-stats")
        tab("Progress")
        click(LegacyFixture.BENCH)
        waitText("Records")
        shot("dark-exercise")
        back()
        tab("History")
        click("Calendar")
        shot("dark-calendar")
    }

    @Test
    fun f_newUser() {
        TestData.awaitFirstLaunchSeeding(app)
        runBlocking {
            app.container.repo.replaceAll(DataBundle(bodyParts = DefaultBodyParts.all))
            app.container.settings.update { quietSettings(AppSettings(seeded = true)) }
        }
        start("f")
        waitText("Start workout")
        shot("empty-home")
        tab("History")
        shot("empty-history")
        tab("Stats")
        shot("empty-stats")
        tab("Progress")
        shot("empty-progress")
        tab("Body")
        shot("empty-body")
    }

    @Test
    fun g_routineStats() {
        TestData.loadFixture(app, ::quietSettings)
        start("g")
        click("Start workout")
        waitText("avg ", substring = true)
        shot("start-workout-durations")
        clickDesc("Routine stats")
        waitText("on average")
        shot("routine-stats")
        listOf("last", "exercises", "muscles", "habits", "recent").forEach {
            scrollToKey(it)
            shot("routine-stats-$it")
        }
        click("Start workout")
        waitText("usually", substring = true)
        shot("workout-usually")
    }

    @Test
    fun h_longWorkouts() {
        TestData.loadFixture(app, ::quietSettings)
        start("h")
        // One Push Day in the fixture ran ~11h; the default 5h cutoff leaves its duration out.
        waitText("Start workout")
        tab("Stats")
        waitText("longer than 5h", substring = true)
        shot("stats-ignored")

        tab("Home")
        clickDesc("Settings")
        click("Ignore long workouts")
        waitText("Custom…")
        shot("settings-cutoff")
        click("Over 12h")
        waitText("Over 12h")
        back()
        tab("Stats")
        waitText("Training time")
        compose.waitUntil(10_000) { !exists("longer than", true) }
        runBlocking { app.container.settings.update { it.copy(longWorkoutMinutes = 300) } }

        tab("Home")
        click("Start workout")
        clickDesc("Routine stats")
        waitText("longer than 5h left out", substring = true)
        shot("routine-stats-ignored")
        scrollToKey("recent")
        waitText("ignored")
        shot("routine-stats-recent-ignored")
        click("ignored")
        waitText("Forgot to finish", substring = true)
        shot("session-overlong")

        click("Fix")
        waitText("Duration (minutes)")
        compose.onNodeWithText("Duration (minutes)").performTextReplacement("62")
        clickDesc("Save")
        waitText("1h 02m", substring = true)
        compose.waitUntil(10_000) { !exists("Forgot to finish", true) }
        shot("session-fixed")
        back()
        waitText("on average")
        compose.waitUntil(10_000) { !exists("left out", true) }
    }

    @Test
    fun i_customLongWorkoutCutoff() {
        TestData.loadFixture(app, ::quietSettings)
        start("i")
        waitText("Start workout")
        clickDesc("Settings")
        click("Ignore long workouts")
        click("Custom…")
        compose.onNodeWithText("Hours, e.g. 4.5 or 4:30").performTextReplacement("4:30")
        click("Save")
        waitText("Over 4h 30m")

        requireNotNull(scenario).recreate()
        compose.waitForIdle()
        waitText("Over 4h 30m")
        val saved = runBlocking { SettingsStore(app).current() }
        assertEquals(270, saved.longWorkoutMinutes)
        val data = runBlocking { app.container.repo.snapshot() }
        assertEquals(1, saved.analytics(data).overview().ignoredDurations)
        shot("custom-cutoff-persisted")
        back()
        tab("Stats")
        waitText("longer than 4h 30m", substring = true)
        shot("custom-cutoff-stats")

        tab("Home")
        clickDesc("Settings")
        click("Ignore long workouts")
        click("Never")
        back()
        tab("Stats")
        waitText("Training time")
        compose.waitUntil(10_000) { !exists("longer than", true) }
        val uncapped = runBlocking { SettingsStore(app).current() }.analytics(data)
        assertEquals(0, uncapped.overview().ignoredDurations)
        assertEquals(data.sessions.sumOf { it.durationSeconds }, uncapped.overview().totalDurationSeconds)
    }

    @Test
    fun j_dragRoutineAndSwitchSort() {
        TestData.awaitFirstLaunchSeeding(app)
        runBlocking {
            val now = System.currentTimeMillis()
            app.container.repo.replaceAll(DataBundle(
                routines = listOf(Routine(1, "Alpha"), Routine(2, "Bravo", sortOrder = 1), Routine(3, "Charlie", sortOrder = 2)),
                sessions = listOf(Session(1, 1, "Alpha", now - 86_400_000), Session(2, 3, "Charlie", now)),
            ))
            app.container.settings.update { quietSettings(AppSettings(seeded = true)) }
        }
        start("j")
        click("Routines")
        fun assertOrder(vararg names: String) {
            compose.waitUntil(10_000) {
                val tops = names.map { name ->
                    compose.onNodeWithText(name).fetchSemanticsNode().boundsInRoot.top
                }
                tops.zipWithNext().all { (a, b) -> a < b }
            }
        }
        assertOrder("Alpha", "Bravo", "Charlie")
        fun handle(name: String) = compose.onNodeWithContentDescription("Drag $name", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.center
        val from = handle("Bravo")
        val to = handle("Alpha")
        val root = compose.onRoot()
        root.performTouchInput { down(from); moveTo(from + (to - from) * 0.3f) }
        compose.waitForIdle()
        root.performTouchInput { moveTo(to) }
        assertOrder("Bravo", "Alpha", "Charlie")
        root.performTouchInput { up() }
        compose.waitUntil(10_000) {
            runBlocking { app.container.repo.snapshot().routines.map { it.id } } == listOf(2L, 1L, 3L)
        }
        clickDesc("Sort routines")
        click("Last used")
        assertOrder("Charlie", "Alpha", "Bravo")
        requireNotNull(scenario).recreate()
        waitText("Charlie")
        assertOrder("Charlie", "Alpha", "Bravo")
        back()
        click("Start workout")
        waitText("Charlie")
        assertOrder("Charlie", "Alpha", "Bravo")
        clickDesc("Edit routines")
        clickDesc("Sort routines")
        click("Custom")
        assertOrder("Bravo", "Alpha", "Charlie")
    }

    @Test
    fun k_confirmFilteredExerciseSelectionInRoutineEditor() {
        TestData.loadFixture(app, ::quietSettings)
        runBlocking {
            val back = app.container.repo.snapshot().bodyParts.first { it.name == "Back" }
            app.container.repo.saveExercise(Exercise(0, "Rows technogym", back.id))
        }
        start("k")
        waitText("Start workout")
        click("Routines")
        click(LegacyFixture.PUSH)
        click("Add exercises")
        waitText("Search exercises")
        compose.onNodeWithText("Search exercises").performTextReplacement("row")
        click("Rows technogym")

        shot("picker-selected-confirm-with-keyboard")
        val actionBottom = compose.onNodeWithText("Add 1 exercise").fetchSemanticsNode().boundsInWindow.bottom
        val screenHeight = app.resources.displayMetrics.heightPixels.toFloat()
        assertTrue("The add action must remain above the open keyboard", actionBottom < screenHeight * 0.7f)
        back()
        waitText("Add 1 exercise")
        val restingBottom = compose.onNodeWithText("Add 1 exercise").fetchSemanticsNode().boundsInWindow.bottom
        var windowHeight = 0
        requireNotNull(scenario).onActivity { windowHeight = it.window.decorView.height }
        assertTrue("The add action must be fully inside the window ($restingBottom > $windowHeight)", restingBottom <= windowHeight)
        shot("picker-selected-confirm-visible")
        click("Add 1 exercise")
        waitText("Rows technogym")
        click("Save")
        waitText("Routines")
        val saved = runBlocking { app.container.repo.snapshot() }
        val routineId = saved.routines.first { it.name == LegacyFixture.PUSH }.id
        val exerciseId = saved.exercises.first { it.name == "Rows technogym" }.id
        assertEquals(
            1,
            saved.routineExercises.count {
                it.routineId == routineId && it.exerciseId == exerciseId
            },
        )
    }

    @Test
    fun l_keyboardOnlyOpensAfterTappingAnInput() {
        TestData.loadFixture(app, ::quietSettings)
        start("l")
        click("Start workout")
        click(LegacyFixture.PUSH)
        waitText("Save set")
        val fields = compose.onAllNodes(hasSetTextAction())
        fields[0].performTouchInput { click() }
        waitForKeyboard(true)
        fields[0].performTextReplacement("81")
        fields[1].performTextReplacement("9")
        click("Save set")
        click("Suggested", substring = true)
        waitText("Next:", substring = true)
        waitForKeyboard(false)
        assertEquals(0, compose.onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().size)

        fields[1].performTouchInput { click() }
        waitForKeyboard(true)
        requireNotNull(scenario).moveToState(Lifecycle.State.CREATED)
        requireNotNull(scenario).moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        waitForKeyboard(false)
        assertEquals(0, compose.onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().size)
        fields[1].performTouchInput { click() }
        waitForKeyboard(true)
        fields[1].performTextReplacement("10")
        back()
        shot("keyboard-explicit-input-only")
    }

    private fun waitForKeyboard(visible: Boolean) {
        compose.waitUntil(10_000) {
            var shown = false
            requireNotNull(scenario).onActivity {
                shown = ViewCompat.getRootWindowInsets(it.window.decorView)?.isVisible(WindowInsetsCompat.Type.ime()) == true
            }
            shown == visible
        }
    }

    @Test
    fun m_reorderAndReplaceHistoricalExercisesAndSets() {
        TestData.awaitFirstLaunchSeeding(app)
        val now = System.currentTimeMillis()
        val original = DataBundle(
            bodyParts = DefaultBodyParts.all,
            exercises = listOf(Exercise(101, "Row", 2), Exercise(102, "Curl", 3), Exercise(103, "Press", 1)),
            sessions = listOf(Session(1, title = "History editing", startTime = now, durationSeconds = 3600)),
            sessionExercises = listOf(SessionExercise(1, 1, 101, 0), SessionExercise(2, 1, 102, 1)),
            sets = listOf(
                LoggedSet(1, 1, 101, 1, 40.0, 10, restSeconds = 90, timestamp = now + 1000, notes = "Keep this note"),
                LoggedSet(2, 1, 101, 2, 50.0, 8, timestamp = now + 2000),
                LoggedSet(3, 1, 102, 1, 20.0, 12, timestamp = now + 3000),
            ),
        )
        runBlocking {
            app.container.repo.replaceAll(original)
            app.container.settings.update { quietSettings(AppSettings(seeded = true)) }
        }
        fun snapshot() = runBlocking { app.container.repo.snapshot() }
        start("m")
        tab("History")
        click("History editing")
        clickDesc("Edit")
        scrollToKey(101L)
        clickDesc("Set #1 options: Row")
        click("Move set down")
        compose.waitUntil(10_000) { snapshot().sets.first { it.id == 1L }.setNumber == 2 }
        compose.waitUntil(10_000) {
            compose.onNodeWithTag("history-set:2").fetchSemanticsNode().boundsInRoot.top <
                compose.onNodeWithTag("history-set:1").fetchSemanticsNode().boundsInRoot.top
        }
        clickDesc("Exercise options: Row")
        click("Move exercise down")
        compose.waitUntil(10_000) { snapshot().sessionExercises.map { it.exerciseId } == listOf(102L, 101L) }
        scrollToKey(101L)
        clickDesc("Exercise options: Row")
        click("Replace exercise")
        click("Press")
        compose.waitUntil(10_000) { snapshot().sets.first { it.id == 1L }.exerciseId == 103L }
        scrollToKey(103L)
        clickDesc("Set #2 options: Press")
        click("Change exercise for this set")
        compose.onAllNodes(hasText("Curl") and hasAnyAncestor(hasTestTag("exercise-picker")))[0].performClick()
        compose.waitForIdle()
        compose.waitUntil(10_000) { snapshot().sets.first { it.id == 1L }.exerciseId == 102L }
        requireNotNull(scenario).recreate()
        waitText("Edit workout")
        scrollToKey(102L)
        shot("history-reordered-replaced")
        val saved = snapshot()
        assertEquals(listOf(102L, 103L), saved.sessionExercises.map { it.exerciseId })
        assertEquals(original.sets[0].copy(exerciseId = 102, setNumber = 2), saved.sets.first { it.id == 1L })
        assertEquals(original.sets[1].copy(exerciseId = 103, setNumber = 1), saved.sets.first { it.id == 2L })
        assertEquals(original.sets[2], saved.sets.first { it.id == 3L })
        assertEquals(original.sessions, saved.sessions)
        clickDesc("Save")
        waitText("Training time")
    }

    @Test
    fun n_latestSetFirstWithinEachWorkout() {
        TestData.awaitFirstLaunchSeeding(app)
        val now = System.currentTimeMillis()
        val data = DataBundle(
            bodyParts = DefaultBodyParts.all,
            exercises = listOf(Exercise(1, "Row", 2)),
            sessions = listOf(
                Session(1, title = "Previous", startTime = now - 86400000, durationSeconds = 600),
                Session(2, title = "Current", startTime = now, finished = false),
            ),
            sessionExercises = listOf(SessionExercise(1, 1, 1, 0), SessionExercise(2, 2, 1, 0)),
            sets = listOf(
                LoggedSet(1, 1, 1, 1, 24.0, 12, timestamp = now - 86400000, notes = "First previous"),
                LoggedSet(2, 1, 1, 2, 30.0, 8, timestamp = now - 86300000, notes = "Second previous"),
                LoggedSet(3, 1, 1, 3, 30.0, 6, timestamp = now - 86200000, notes = "Third previous"),
                LoggedSet(4, 2, 1, 1, 24.0, 12, timestamp = now, notes = "First current"),
                LoggedSet(5, 2, 1, 2, 30.0, 8, timestamp = now + 1000, notes = "Second current"),
            ),
        )
        runBlocking {
            app.container.repo.replaceAll(data)
            app.container.settings.update { quietSettings(AppSettings(seeded = true)) }
        }
        start("n")
        click("Continue")
        waitText("Save set")
        scrollToKey("done")
        fun top(note: String) = compose.onNodeWithText(note).fetchSemanticsNode().boundsInRoot.top
        assertTrue(top("Second current") < top("First current"))
        assertTrue(top("Third previous") < top("Second previous"))
        assertTrue(top("Second previous") < top("First previous"))
        click("Heaviest only")
        assertTrue(top("Third previous") < top("Second previous"))
        compose.onNodeWithText("First previous").assertDoesNotExist()
        click("Second current")
        waitText("Set #2 · Row")
        assertWeightAboveReps("Weight", inDialog = true)
        shot("edit-weight-reps")
    }

    @Test
    fun o_addedWeightAboveRepsWhenLoggingAndEditing() {
        TestData.awaitFirstLaunchSeeding(app)
        val now = System.currentTimeMillis()
        val data = DataBundle(
            bodyParts = DefaultBodyParts.all,
            exercises = listOf(Exercise(1, "Pull-up", 2, ExerciseType.REPS_ONLY)),
            sessions = listOf(Session(1, title = "Current", startTime = now, finished = false)),
            sessionExercises = listOf(SessionExercise(1, 1, 1, 0)),
            sets = listOf(LoggedSet(1, 1, 1, 1, -10.0, 8, timestamp = now, notes = "Assisted set")),
        )
        runBlocking {
            app.container.repo.replaceAll(data)
            app.container.settings.update { quietSettings(AppSettings(seeded = true)) }
        }
        start("o")
        click("Continue")
        waitText("Save set")
        assertWeightAboveReps("Added weight (negative = assisted)")
        scrollToKey("done")
        click("Assisted set")
        waitText("Set #1 · Pull-up")
        assertWeightAboveReps("Added weight", inDialog = true)
    }

    // ------------------------------------------------------------------ helpers

    private fun assertWeightAboveReps(weightLabel: String, inDialog: Boolean = false) {
        fun top(label: String): Float {
            val matcher = if (inDialog) hasText(label) and hasAnyAncestor(isDialog()) else hasText(label)
            return compose.onNode(matcher).fetchSemanticsNode().boundsInRoot.top
        }
        assertTrue("$weightLabel must appear above Reps", top(weightLabel) < top("Reps"))
    }

    private fun exists(text: String, substring: Boolean) =
        compose.onAllNodesWithText(text, substring).fetchSemanticsNodes().isNotEmpty()

    /** Waits for [text], scrolling scrollable containers towards it when it is not composed yet. */
    private fun waitText(text: String, substring: Boolean = false, timeout: Long = 15_000) {
        val deadline = System.currentTimeMillis() + timeout
        while (true) {
            dismissSystemDialogs()
            if (runCatching { compose.waitUntil(2_000) { exists(text, substring) } }.isSuccess) return
            scrollTo(text, substring)
            if (exists(text, substring)) return
            if (System.currentTimeMillis() > deadline) {
                shot("FAILED-waiting-for-${text.filter(Char::isLetterOrDigit)}")
                throw AssertionError("Timed out waiting for text '$text'")
            }
        }
    }

    private fun click(text: String, substring: Boolean = false) {
        waitText(text, substring)
        val node = compose.onAllNodesWithText(text, substring)[0]
        runCatching { node.performScrollTo() }
        node.performClick()
        compose.waitForIdle()
    }

    private fun clickDesc(description: String) {
        dismissSystemDialogs()
        compose.waitUntil(15_000) { compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithContentDescription(description)[0].performClick()
        compose.waitForIdle()
    }

    private fun tab(label: String) {
        dismissSystemDialogs()
        compose.onNodeWithTag("tab:$label").performClick()
        compose.waitForIdle()
    }

    private val verticalScroll = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    /** Tries every vertically scrollable container until one of them contains [text]. */
    private fun scrollTo(text: String, substring: Boolean = false) {
        val count = compose.onAllNodes(verticalScroll).fetchSemanticsNodes().size
        for (i in 0 until count) {
            if (runCatching { compose.onAllNodes(verticalScroll)[i].performScrollToNode(hasText(text, substring)) }.isSuccess) break
        }
        compose.waitForIdle()
    }

    /** Scrolls the lazy list holding the item with [key] so that the item is at the top. */
    private fun scrollToKey(key: Any) {
        val count = compose.onAllNodes(verticalScroll).fetchSemanticsNodes().size
        val ok = (0 until count).any { i -> runCatching { compose.onAllNodes(verticalScroll)[i].performScrollToKey(key) }.isSuccess }
        if (!ok) throw AssertionError("No list item with key '$key'")
        compose.waitForIdle()
    }

    private fun swipe() {
        dismissSystemDialogs()
        val nodes = compose.onAllNodes(verticalScroll)
        if (nodes.fetchSemanticsNodes().isEmpty()) return
        nodes[0].performTouchInput { swipeUp(startY = bottom * 0.8f, endY = bottom * 0.2f) }
        compose.waitForIdle()
    }

    private fun back() {
        dismissSystemDialogs()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
    }

    /**
     * Slow CI emulators sometimes show "<app> isn't responding" for the launcher, which covers the
     * screen and swallows input. Tap "Wait" on any such system dialog.
     */
    private fun dismissSystemDialogs() {
        val ua = instrumentation.uiAutomation
        val info = ua.serviceInfo
        if (info.flags and AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS == 0) {
            info.flags = info.flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            ua.serviceInfo = info
        }
        repeat(3) {
            val dialog = ua.windows.mapNotNull { it.root }.firstOrNull { root ->
                root.packageName?.toString() != app.packageName && root.findAccessibilityNodeInfosByText("isn't responding").isNotEmpty()
            } ?: return
            Log.w("ScreenshotTour", "Dismissing system dialog")
            var target = dialog.findAccessibilityNodeInfosByText("Wait").firstOrNull()
            while (target != null && !target.isClickable) target = target.parent
            target?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            Thread.sleep(500)
        }
    }

    private fun shot(name: String) {
        if (!name.startsWith("FAILED")) dismissSystemDialogs()
        compose.waitForIdle()
        Thread.sleep(600)
        shell("mkdir -p $DIR")
        val file = "$DIR/$prefix${"%02d".format(++counter)}-$name.png"
        shell("screencap -p $file")
        Log.i("ScreenshotTour", "Saved $file")
    }

    private fun shell(command: String) {
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }
    }

    companion object {
        const val DIR = "/data/local/tmp/screenshots"
    }
}
