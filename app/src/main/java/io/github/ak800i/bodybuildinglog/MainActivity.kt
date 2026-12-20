package io.github.ak800i.bodybuildinglog

import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ak800i.bodybuildinglog.ui.AppNav
import io.github.ak800i.bodybuildinglog.ui.LocalSettings
import io.github.ak800i.bodybuildinglog.ui.components.LocalContainer
import io.github.ak800i.bodybuildinglog.ui.theme.BodybuildingLogTheme
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as BodybuildingLogApp).container
        // Settings are tiny; reading them up front avoids a theme flash on start.
        val initial = runBlocking { container.settings.current() }
        setContent {
            val settings by container.settings.flow.collectAsStateWithLifecycle(initial)
            val data by container.repo.data.collectAsStateWithLifecycle()
            val workoutActive = data?.sessions?.any { !it.finished } == true
            LaunchedEffect(settings.keepScreenOn, settings.showOnLockScreen, workoutActive) {
                applyWindowFlags(settings.keepScreenOn && workoutActive, settings.showOnLockScreen && workoutActive)
            }
            CompositionLocalProvider(LocalContainer provides container, LocalSettings provides settings) {
                BodybuildingLogTheme(settings.theme, settings.dynamicColor) {
                    AppNav()
                }
            }
        }
    }

    private val restTimer get() = (application as BodybuildingLogApp).container.restTimer

    // Seeing or touching the app acknowledges a repeating rest-over alert.
    override fun onResume() {
        super.onResume()
        restTimer.acknowledge()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) restTimer.acknowledge()
        return super.dispatchTouchEvent(ev)
    }

    private fun applyWindowFlags(keepOn: Boolean, overLock: Boolean) {
        if (keepOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(overLock)
        } else {
            @Suppress("DEPRECATION")
            if (overLock) window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
    }
}
