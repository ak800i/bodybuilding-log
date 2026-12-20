package io.github.ak800i.bodybuildinglog.timer

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import io.github.ak800i.bodybuildinglog.data.AppSettings
import io.github.ak800i.bodybuildinglog.data.Repository
import io.github.ak800i.bodybuildinglog.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RestState(
    val sessionId: Long,
    /** The set the rest follows; the actual rest is stored on it. */
    val setId: Long,
    val totalSeconds: Int,
    val startedAt: Long,
    val endsAt: Long,
    val nextLabel: String,
    /** Countdown elapsed but the user has not continued yet (auto-continue off). */
    val done: Boolean = false,
)

/** Rest countdown between sets. A foreground service keeps it alive and shows a notification while it runs. */
class RestTimer(
    private val context: Context,
    private val repo: Repository,
    private val settings: SettingsStore,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _state = MutableStateFlow<RestState?>(null)
    val state: StateFlow<RestState?> = _state.asStateFlow()
    private var job: Job? = null

    /** Set while the rest-over alert repeats; [Nag.count] grows with every repeat. */
    data class Nag(val label: String, val count: Int)

    private val _nag = MutableStateFlow<Nag?>(null)
    val nag: StateFlow<Nag?> = _nag.asStateFlow()
    private var nagJob: Job? = null

    /** The user has seen that the rest is over: stop repeating the alert. */
    fun acknowledge() {
        nagJob?.cancel()
        nagJob = null
        _nag.value = null
    }

    fun start(sessionId: Long, setId: Long, seconds: Int, nextLabel: String) {
        acknowledge()
        if (seconds <= 0) return
        val now = clock()
        _state.value = RestState(sessionId, setId, seconds, now, now + seconds * 1000L, nextLabel)
        scope.launch {
            repo.setRest(setId, seconds)
            settings.update { it.copy(lastRest = seconds) }
        }
        schedule()
        ContextCompat.startForegroundService(context, Intent(context, RestTimerService::class.java))
    }

    fun adjust(deltaSeconds: Int) {
        val s = _state.value ?: return
        if (s.done) return
        val total = (s.totalSeconds + deltaSeconds).coerceAtLeast(1)
        val ends = s.startedAt + total * 1000L
        if (ends <= clock()) {
            finish()
            return
        }
        _state.value = s.copy(totalSeconds = total, endsAt = ends)
        schedule()
    }

    /**
     * Ends the rest (skip / continue / next set) and stores the rest actually taken on the previous set.
     * With [planned] the selected rest is stored (auto-continue at the end of the countdown).
     */
    fun finish(planned: Boolean = false) {
        if (!planned) acknowledge()
        val s = _state.value ?: return
        job?.cancel()
        _state.value = null
        val actual = if (planned) s.totalSeconds else ((clock() - s.startedAt) / 1000).toInt()
        scope.launch { repo.setRest(s.setId, actual.coerceAtLeast(0)) }
    }

    /** Drops the timer without touching the stored rest (workout finished or discarded). */
    fun cancel() {
        acknowledge()
        job?.cancel()
        _state.value = null
    }

    private fun schedule() {
        job?.cancel()
        job = scope.launch {
            val s = _state.value ?: return@launch
            delay((s.endsAt - clock()).coerceAtLeast(0))
            onElapsed()
        }
    }

    private suspend fun onElapsed() {
        val s = _state.value ?: return
        val prefs = settings.current()
        alert(prefs)
        if (prefs.nag) {
            // The service shows the repeating alert as its own notification and stays alive (with a wake lock) for the repeats.
            _nag.value = Nag(s.nextLabel, 0)
            nagJob = scope.launch {
                while (true) {
                    delay(prefs.nagSeconds.coerceAtLeast(MIN_NAG_SECONDS) * 1000L)
                    val n = _nag.value ?: break
                    alert(settings.current())
                    _nag.value = n.copy(count = n.count + 1)
                }
            }
        } else {
            RestTimerService.notifyDone(context, s.nextLabel)
        }
        if (prefs.autoContinue) finish(planned = true) else _state.value = s.copy(done = true)
    }

    private fun alert(prefs: AppSettings) {
        if (prefs.sound) playSound(prefs.soundUri)
        if (prefs.vibrate) vibrate()
    }

    companion object {
        const val MIN_NAG_SECONDS = 5
    }

    private fun playSound(uri: String) {
        runCatching {
            val u = uri.takeIf { it.isNotBlank() }?.let(Uri::parse) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(context, u)?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                play()
            }
        }
    }

    private fun vibrate() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= 31) {
                context.getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Vibrator::class.java)
            }
            vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 350, 150, 350, 150, 600), -1))
        }
    }
}
