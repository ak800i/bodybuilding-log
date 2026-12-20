package io.github.ak800i.bodybuildinglog.timer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import io.github.ak800i.bodybuildinglog.BodybuildingLogApp
import io.github.ak800i.bodybuildinglog.MainActivity
import io.github.ak800i.bodybuildinglog.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Keeps the rest countdown alive while the app is in the background and mirrors it in a notification. */
class RestTimerService : LifecycleService() {
    private var wakeLock: PowerManager.WakeLock? = null
    private var observer: Job? = null

    private val timer get() = (application as BodybuildingLogApp).container.restTimer

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_SKIP -> timer.finish()
            ACTION_ADD -> timer.adjust(15)
            ACTION_ACK -> timer.acknowledge()
        }
        // startForegroundService() requires startForeground() even if the rest already ended.
        ServiceCompat.startForeground(this, NOTIFICATION_ID, foregroundNotification(timer.state.value, timer.nag.value), type())
        if (observer == null) {
            observer = lifecycleScope.launch {
                combine(timer.state, timer.nag, ::Pair).collect { (state, nag) ->
                    when {
                        nag != null -> {
                            runCatching { NotificationManagerCompat.from(this@RestTimerService).notify(NOTIFICATION_ID, doneNotification(this@RestTimerService, nag.label, nagging = true)) }
                            acquireWakeLock(15 * 60_000L)
                        }
                        state == null || state.done -> stopSelfCleanly()
                        else -> {
                            runCatching { NotificationManagerCompat.from(this@RestTimerService).notify(NOTIFICATION_ID, countdownNotification(this@RestTimerService, state)) }
                            acquireWakeLock(state.endsAt - System.currentTimeMillis() + 30_000)
                        }
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun foregroundNotification(state: RestState?, nag: RestTimer.Nag?) =
        if (nag != null) doneNotification(this, nag.label, nagging = true) else countdownNotification(this, state)

    private fun type() = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0

    private fun acquireWakeLock(timeout: Long) {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BodybuildingLog:rest")
            .apply { acquire(timeout.coerceIn(10_000, 3_600_000)) }
    }

    private fun stopSelfCleanly() {
        observer?.cancel()
        observer = null
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        wakeLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_TIMER = "rest_timer"
        const val CHANNEL_DONE = "rest_done"
        private const val NOTIFICATION_ID = 1
        private const val DONE_NOTIFICATION_ID = 2
        private const val ACTION_SKIP = "io.github.ak800i.bodybuildinglog.SKIP_REST"
        private const val ACTION_ADD = "io.github.ak800i.bodybuildinglog.ADD_REST"
        private const val ACTION_ACK = "io.github.ak800i.bodybuildinglog.ACK_REST"

        fun createChannels(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_TIMER, context.getString(R.string.channel_timer), NotificationManager.IMPORTANCE_LOW).apply {
                    description = context.getString(R.string.channel_timer_desc)
                    setShowBadge(false)
                },
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_DONE, context.getString(R.string.channel_done), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = context.getString(R.string.channel_done_desc)
                    setSound(null, null)
                    enableVibration(false)
                },
            )
        }

        fun notifyDone(context: Context, nextLabel: String) {
            runCatching { NotificationManagerCompat.from(context).notify(DONE_NOTIFICATION_ID, doneNotification(context, nextLabel, nagging = false)) }
        }

        /**
         * While [nagging] this is the service's foreground notification: re-posting it peeks it again,
         * and tapping, swiping or "Stop" acknowledges it.
         */
        private fun doneNotification(context: Context, nextLabel: String, nagging: Boolean) =
            NotificationCompat.Builder(context, CHANNEL_DONE)
                .setSmallIcon(R.drawable.ic_stat_alert)
                .setContentTitle(context.getString(R.string.rest_over))
                .setContentText(nextLabel)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(openApp(context))
                .apply {
                    if (nagging) {
                        setDeleteIntent(action(context, ACTION_ACK, 3))
                        addAction(0, context.getString(R.string.stop_reminders), action(context, ACTION_ACK, 3))
                    } else {
                        setAutoCancel(true)
                        setTimeoutAfter(60_000)
                    }
                }
                .build()

        fun clearDone(context: Context) = NotificationManagerCompat.from(context).cancel(DONE_NOTIFICATION_ID)

        private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun action(context: Context, action: String, code: Int) = PendingIntent.getService(
            context, code, Intent(context, RestTimerService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun countdownNotification(context: Context, state: RestState?) =
            NotificationCompat.Builder(context, CHANNEL_TIMER)
                .setSmallIcon(R.drawable.ic_stat_timer)
                .setContentTitle(context.getString(R.string.resting))
                .setContentText(state?.nextLabel.orEmpty())
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(openApp(context))
                .apply {
                    if (state != null && !state.done) {
                        setUsesChronometer(true)
                        setChronometerCountDown(true)
                        setShowWhen(true)
                        setWhen(state.endsAt)
                        addAction(0, context.getString(R.string.add_15s), action(context, ACTION_ADD, 1))
                        addAction(0, context.getString(R.string.skip_rest), action(context, ACTION_SKIP, 2))
                    }
                }
                .build()
    }
}
