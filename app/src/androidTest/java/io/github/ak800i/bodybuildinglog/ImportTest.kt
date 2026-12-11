package io.github.ak800i.bodybuildinglog

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ak800i.bblog.core.backup.JsonBackup
import io.github.ak800i.bblog.core.csv.CsvExporter
import io.github.ak800i.bblog.core.legacy.WrongPasswordException
import io.github.ak800i.bblog.core.model.MeasurementType
import io.github.ak800i.bodybuildinglog.data.ImportKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class ImportTest {
    private val app = ApplicationProvider.getApplicationContext<BodybuildingLogApp>()
    private val container get() = app.container
    private lateinit var fixture: LegacyFixture.Built

    @Before
    fun setUp() {
        TestData.awaitFirstLaunchSeeding(app)
        fixture = LegacyFixture.build(app)
    }

    @Test
    fun importsEncryptedBackupOfTheOriginalApp() = runBlocking {
        val parsed = container.transfer.parseBytes(LegacyFixture.encrypted(fixture))
        assertEquals(ImportKind.LEGACY_BACKUP, parsed.kind)
        assertEquals(fixture.exercises, parsed.bundle.exercises.size)
        assertEquals(fixture.routines, parsed.bundle.routines.size)
        assertEquals(fixture.sessions, parsed.bundle.sessions.size)
        assertEquals(fixture.sets, parsed.bundle.sets.size)
        assertEquals(fixture.measurements, parsed.bundle.measurements.size)

        container.transfer.apply(parsed, merge = false)
        val stored = container.repo.snapshot()
        assertEquals(fixture.sessions, stored.sessions.size)
        assertEquals(fixture.sets, stored.sets.size)
        assertEquals(fixture.measurements, stored.measurements.size)
        assertTrue(stored.sessions.all { it.finished })
        val push = stored.routines.first { it.name == LegacyFixture.PUSH }
        val pushItems = stored.routineExercises.filter { it.routineId == push.id }.sortedBy { it.position }
        assertEquals(LegacyFixture.BENCH, stored.exercises.first { it.id == pushItems.first().exerciseId }.name)
        assertEquals("Pause the first rep", pushItems.first().comment)
        assertEquals(2, pushItems.count { it.supersetGroup != 0L })
        val biceps = stored.measurements.first { it.type == MeasurementType.BICEPS }
        assertTrue(biceps.valueLeft != null && biceps.valueLeft!! > 30)
    }

    @Test
    fun importsThePlainDatabaseFile() {
        val parsed = container.transfer.parseBytes(fixture.sqlite)
        assertEquals(ImportKind.LEGACY_DATABASE, parsed.kind)
        assertEquals(fixture.sets, parsed.bundle.sets.size)
    }

    @Test
    fun backupWithAnotherPasswordAsksForIt() {
        val bytes = LegacyFixture.encrypted(fixture, "my secret".toCharArray())
        assertThrows(WrongPasswordException::class.java) { container.transfer.parseBytes(bytes) }
        assertThrows(WrongPasswordException::class.java) { container.transfer.parseBytes(bytes, "wrong") }
        assertEquals(fixture.sets, container.transfer.parseBytes(bytes, "my secret").bundle.sets.size)
    }

    @Test
    fun csvExportAndJsonBackupRoundTrip() = runBlocking {
        container.transfer.apply(container.transfer.parseBytes(fixture.sqlite), merge = false)
        val snapshot = container.repo.snapshot()

        val csv = container.transfer.parseBytes(CsvExporter.export(snapshot, ZoneId.systemDefault()).encodeToByteArray())
        assertEquals(ImportKind.LEGACY_CSV, csv.kind)
        assertEquals(snapshot.sets.size, csv.bundle.sets.size)
        assertEquals(snapshot.sets.sumOf { it.weight * it.reps }, csv.bundle.sets.sumOf { it.weight * it.reps }, 0.01)

        val json = container.transfer.parseBytes(JsonBackup.encode(snapshot).encodeToByteArray())
        assertEquals(ImportKind.JSON_BACKUP, json.kind)
        assertEquals(snapshot, json.bundle)
    }

    @Test
    fun mergingTheSameBackupTwiceDoesNotDuplicate() = runBlocking {
        val parsed = container.transfer.parseBytes(fixture.sqlite)
        container.transfer.apply(parsed, merge = false)
        container.transfer.apply(parsed, merge = true)
        val stored = container.repo.snapshot()
        assertEquals(fixture.sessions, stored.sessions.size)
        assertEquals(fixture.sets, stored.sets.size)
        assertEquals(fixture.exercises, stored.exercises.size)
    }
}
