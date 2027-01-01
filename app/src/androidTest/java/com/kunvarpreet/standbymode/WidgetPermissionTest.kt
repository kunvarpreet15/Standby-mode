package com.kunvarpreet.standbymode

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kunvarpreet.standbymode.core.preferences.UserClockPreferences
import com.kunvarpreet.standbymode.core.time.FormattedTime
import com.kunvarpreet.standbymode.ui.settings.SettingsScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class WidgetPermissionTest {
    @get:Rule val compose = createComposeRule()

    private val changes = mutableListOf<String>()
    private val denied = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>,
                input: I, options: ActivityOptionsCompat?) {
                if (contract is ActivityResultContracts.RequestPermission) dispatchResult(requestCode, false)
                else dispatchResult(requestCode, ActivityResult(0, null))
            }
        }
    }

    private fun settings(preferences: UserClockPreferences): LifecycleRegistry {
        lateinit var owner: LifecycleOwner
        compose.runOnIdle {
            owner = object : LifecycleOwner {
                override val lifecycle = LifecycleRegistry(this).apply { currentState = Lifecycle.State.RESUMED }
            }
        }
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides denied, LocalLifecycleOwner provides owner) {
                SettingsScreen(preferences = preferences, formattedTime = FormattedTime("07", "30", null, null, "MON"),
                    onClockFaceChanged = {}, on24HourChanged = {}, onShowSecondsChanged = {},
                    onShowDateChanged = {}, onAccentColorChanged = {}, onNightModeChanged = {},
                    onShowChargingNotificationChanged = {}, onDismiss = {},
                    onShowMediaPlayerChanged = { changes.add("duo $it") },
                    onFullscreenMediaChanged = { changes.add("clock $it") },
                    onShowCalendarAgendaChanged = { changes.add("calendar $it") },
                    onShowWeatherWidgetChanged = { changes.add("weather $it") })
            }
        }
        return owner.lifecycle as LifecycleRegistry
    }

    private fun click(label: String) = compose.onNodeWithText(label).performScrollTo().performClick()

    @Test fun resumeDoesNotWriteAndSwitchesHaveIndependentTargets() {
        val lifecycle = settings(UserClockPreferences(showMediaPlayer = true))
        compose.runOnIdle {
            lifecycle.currentState = Lifecycle.State.STARTED
            lifecycle.currentState = Lifecycle.State.RESUMED
            assertEquals(emptyList<String>(), changes)
        }
        click("Media on fullscreen clock")
        click("Media in Duo")
        compose.runOnIdle { assertEquals(listOf("clock false", "duo false"), changes) }
    }

    @Test fun deniedRequestsDoNotRemoveWidgets() {
        settings(UserClockPreferences())
        click("Show calendar agenda")
        compose.onNodeWithText("Grant Access").performClick()
        compose.onNodeWithText("OK").performClick()
        click("Show weather")
        compose.onNodeWithText("Continue").performClick()
        compose.onNodeWithText("OK").performClick()
        click("Media in Duo")
        compose.onNodeWithText("Open Settings").performClick()
        compose.onNodeWithText("Media Access Not Granted").assertExists()
        compose.runOnIdle { assertEquals(emptyList<String>(), changes) }
    }
}
