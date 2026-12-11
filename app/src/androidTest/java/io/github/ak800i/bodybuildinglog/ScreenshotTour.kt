package io.github.ak800i.bodybuildinglog

import android.Manifest
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import io.github.ak800i.bblog.core.model.DataBundle
import io.github.ak800i.bblog.core.model.DefaultBodyParts
import io.github.ak800i.bodybuildinglog.data.AppSettings
import io.github.ak800i.bodybuildinglog.data.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.After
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
        waitText("Superset")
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
        compose.onAllNodes(hasClickAction() and (hasText(LegacyFixture.PUSH) or hasText(LegacyFixture.PULL) or hasText(LegacyFixture.LEGS)))[0].performClick()
        compose.waitForIdle()
        shot("session-detail")
        back()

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
        tab("Body")
        waitText("Weight")
        shot("body")
        swipe()
        shot("body-scrolled")
        compose.onAllNodes(hasClickAction() and hasText("Biceps"))[0].performClick()
        compose.waitForIdle()
        shot("measurement-biceps")
        back()
        click("Add")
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

    // ------------------------------------------------------------------ helpers

    private fun waitText(text: String, substring: Boolean = false, timeout: Long = 15_000) {
        try {
            compose.waitUntil(timeout) { compose.onAllNodesWithText(text, substring).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: Throwable) {
            shot("FAILED-waiting-for-${text.filter(Char::isLetterOrDigit)}")
            throw e
        }
    }

    private fun click(text: String, substring: Boolean = false) {
        waitText(text, substring)
        compose.onAllNodesWithText(text, substring)[0].performClick()
        compose.waitForIdle()
    }

    private fun clickDesc(description: String) {
        compose.waitUntil(15_000) { compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithContentDescription(description)[0].performClick()
        compose.waitForIdle()
    }

    private fun tab(label: String) {
        compose.onNodeWithTag("tab:$label").performClick()
        compose.waitForIdle()
    }

    private val verticalScroll = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    private fun scrollTo(text: String) {
        compose.onAllNodes(verticalScroll)[0].performScrollToNode(hasText(text))
        compose.waitForIdle()
    }

    private fun swipe() {
        val nodes = compose.onAllNodes(verticalScroll)
        if (nodes.fetchSemanticsNodes().isEmpty()) return
        nodes[0].performTouchInput { swipeUp(startY = bottom * 0.8f, endY = bottom * 0.2f) }
        compose.waitForIdle()
    }

    private fun back() {
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
    }

    private fun shot(name: String) {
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
