package io.github.ak800i.bodybuildinglog

import io.github.ak800i.bodybuildinglog.data.AppSettings
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

object TestData {
    /** The app seeds sample exercises on first launch; wait for it so it can't race with test data. */
    fun awaitFirstLaunchSeeding(app: BodybuildingLogApp) = runBlocking {
        withTimeout(20_000) {
            while (!app.container.settings.current().seeded) kotlinx.coroutines.delay(100)
        }
    }

    /** Replaces all data with the legacy fixture (imported through the encrypted-backup path) and resets settings. */
    fun loadFixture(app: BodybuildingLogApp, settings: (AppSettings) -> AppSettings = { it }): LegacyFixture.Built = runBlocking {
        awaitFirstLaunchSeeding(app)
        val c = app.container
        c.restTimer.cancel()
        val fixture = LegacyFixture.build(app)
        c.transfer.apply(c.transfer.parseBytes(LegacyFixture.encrypted(fixture)), merge = false)
        c.settings.update { settings(AppSettings(seeded = true)) }
        withTimeout(10_000) {
            while (c.repo.data.value?.sessions?.size != fixture.sessions) kotlinx.coroutines.delay(50)
        }
        fixture
    }
}
