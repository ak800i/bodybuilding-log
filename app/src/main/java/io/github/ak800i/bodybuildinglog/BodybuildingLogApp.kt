package io.github.ak800i.bodybuildinglog

import android.app.Application
import android.content.Context
import io.github.ak800i.bodybuildinglog.data.DataTransfer
import io.github.ak800i.bodybuildinglog.data.Repository
import io.github.ak800i.bodybuildinglog.data.SettingsStore
import io.github.ak800i.bodybuildinglog.data.db.AppDatabase
import io.github.ak800i.bodybuildinglog.timer.RestTimer
import io.github.ak800i.bodybuildinglog.timer.RestTimerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db = AppDatabase.create(context)
    val repo = Repository(db, scope)
    val settings = SettingsStore(context)
    val transfer = DataTransfer(context, repo)
    val restTimer = RestTimer(context, repo, settings, scope)
}

class BodybuildingLogApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        RestTimerService.createChannels(this)
        container.scope.launch {
            if (!container.settings.current().seeded) {
                container.repo.seedIfEmpty()
                container.settings.update { it.copy(seeded = true) }
            }
        }
    }
}
