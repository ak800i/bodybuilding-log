package io.github.ak800i.bodybuildinglog.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * Hosts one full-screen layer drawn inside the activity window, above every screen.
 *
 * Full-screen Compose dialogs get their own window, which Compose UI 1.7 sizes to the whole display; on Android 15+
 * that window is placed below the status bar and its bottom is cut off. A layer in the activity window gets the same
 * reliable system-bar and keyboard insets as the rest of the app.
 */
class OverlayHost {
    private var owner: Any? = null
    var content by mutableStateOf<(@Composable () -> Unit)?>(null)
        private set

    fun show(token: Any, layer: @Composable () -> Unit) {
        owner = token
        content = layer
    }

    fun hide(token: Any) {
        if (owner === token) {
            owner = null
            content = null
        }
    }
}

val LocalOverlayHost = staticCompositionLocalOf<OverlayHost> { error("No OverlayHost") }

/** Draws the host's current layer; place it last inside a full-size Box so it covers the screens. */
@Composable
fun OverlayLayer(host: OverlayHost) {
    host.content?.let { layer -> Box(Modifier.fillMaxSize()) { layer() } }
}

/** Shows [content] full screen above all screens while this composable is in the composition. Back calls [onDismiss]. */
@Composable
fun FullScreenOverlay(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val host = LocalOverlayHost.current
    val latestContent by rememberUpdatedState(content)
    val latestDismiss by rememberUpdatedState(onDismiss)
    val token = remember { Any() }
    DisposableEffect(host, token) {
        host.show(token) {
            BackHandler { latestDismiss() }
            latestContent()
        }
        onDispose { host.hide(token) }
    }
}
