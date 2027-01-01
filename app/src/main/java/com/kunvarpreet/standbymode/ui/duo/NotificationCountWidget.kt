package com.kunvarpreet.standbymode.ui.duo

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.view.ViewTreeObserver
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kunvarpreet.standbymode.core.media.MediaNotificationListenerService
import com.kunvarpreet.standbymode.core.media.MediaSessionPolicy
import com.kunvarpreet.standbymode.core.media.NotificationCounts
import com.kunvarpreet.standbymode.core.preferences.ClockThemePalette
import kotlinx.coroutines.delay

@Composable
internal fun NotificationCountWidget(
    visible: Boolean,
    palette: ClockThemePalette,
    openSettings: () -> Unit,
    counts: NotificationCounts = MediaNotificationListenerService.counts,
    hasAccess: (Context) -> Boolean = MediaSessionPolicy::isNotificationListenerGranted
) {
    if (!visible) return
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val view = LocalView.current
    val keyguard = remember(context) { context.getSystemService(KeyguardManager::class.java) }
    val power = remember(context) { context.getSystemService(PowerManager::class.java) }
    fun unlocked() = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
        power?.isInteractive == true && keyguard?.isKeyguardLocked == false && !keyguard.isDeviceLocked

    // Intentionally not saveable. Pager disposal, rotation and process recreation end consent.
    var asking by remember { mutableStateOf(false) }
    var confirmed by remember { mutableStateOf(false) }
    var count by remember { mutableStateOf<Int?>(null) }
    var unavailable by remember { mutableStateOf(false) }
    val session = remember(view, lifecycle, counts) {
        counts.Session(
            allowed = { confirmed && view.hasWindowFocus() && unlocked() && hasAccess(context) },
            display = {
                count = it
                if (it == null) {
                    unavailable = confirmed
                    confirmed = false
                }
            }
        )
    }
    fun stop() {
        asking = false
        confirmed = false
        session.stop()
        count = null
    }

    if (asking || confirmed) {
        DisposableEffect(session) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_PAUSE) stop()
            }
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) = stop()
            }
            lifecycle.addObserver(observer)
            context.registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_OFF), Context.RECEIVER_NOT_EXPORTED)
            onDispose {
                lifecycle.removeObserver(observer)
                context.unregisterReceiver(receiver)
                stop()
            }
        }
    }

    // Wait until Android returns focus from the consent dialog before making any query.
    if (confirmed && LocalWindowInfo.current.isWindowFocused) {
        DisposableEffect(session) {
            val listener = ViewTreeObserver.OnWindowFocusChangeListener { if (!it) stop() }
            val tree = view.viewTreeObserver
            tree.addOnWindowFocusChangeListener(listener)
            session.start()
            onDispose {
                if (tree.isAlive) tree.removeOnWindowFocusChangeListener(listener)
                stop()
            }
        }
        // Cover an access change with no listener callback. This never enumerates notifications.
        LaunchedEffect(session) {
            while (confirmed) {
                delay(1000)
                session.checkVisibility()
            }
        }
    }

    val total = count
    if (total != null && confirmed) {
        Box(Modifier.fillMaxSize().drawWithContent {
            if (confirmed && view.hasWindowFocus() && unlocked()) drawContent()
        }) {
            CompactAction(if (total == 1) "1 alert" else "$total alerts", "Hide", palette, ::stop)
        }
    } else {
        CompactAction(if (unavailable) "Unavailable" else "Notifications", "Show count", palette) {
            unavailable = !unlocked()
            asking = !unavailable
        }
    }

    if (asking) {
        val granted = hasAccess(context)
        AlertDialog(
            onDismissRequest = ::stop,
            title = { Text("Show notification count?") },
            text = {
                Text(
                    "Android notification access also supports media controls. Counting uses only the posting app, category and flags. It skips StandBy Mode, media controls, ongoing alerts and group summaries. No message text is read and no records are saved or sent.\n\n" +
                        if (granted) "Show the total until you tap Hide, leave this widget or lock the device?"
                        else "Allow notification access in Android Settings, then return here to confirm counting separately.",
                    Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    asking = false
                    if (!granted) openSettings()
                    else if (unlocked()) confirmed = true
                }) { Text(if (granted) "Show until hidden" else "Open settings") }
            },
            dismissButton = { TextButton(onClick = ::stop) { Text("Cancel") } }
        )
    }
}
