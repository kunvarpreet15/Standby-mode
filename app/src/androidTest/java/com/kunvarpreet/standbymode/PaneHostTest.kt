package com.kunvarpreet.standbymode

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.kunvarpreet.standbymode.core.configuration.ActivePanes
import com.kunvarpreet.standbymode.core.configuration.DisplayProfile
import com.kunvarpreet.standbymode.core.configuration.PaneConfig
import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig
import com.kunvarpreet.standbymode.core.preferences.UserClockPreferences
import com.kunvarpreet.standbymode.core.time.FormattedTime
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PaneHostTest {
    @get:Rule val compose = createComposeRule()

    @Test fun stackGesturesAndEditTargetsSurviveOrientationChanges() {
        val portrait = mutableStateOf(true)
        val edits = mutableListOf<String>()
        val changes = mutableListOf<Pair<String, String>>()
        val first = PaneConfig.PANE_LEFT
        val second = PaneConfig.PANE_RIGHT
        val profile = mutableStateOf(DisplayProfile(panes = listOf(second, first).associateWith { id ->
            PaneConfig(id, listOf(
                WidgetInstanceConfig("one", DuoWidgetType.BATTERY_STATUS),
                WidgetInstanceConfig("two", DuoWidgetType.CLOCK)
            ))
        }))
        lateinit var pager: PagerState
        compose.setContent {
            pager = rememberPagerState { 3 }
            val size = if (portrait.value) Modifier.requiredSize(300.dp, 440.dp)
                else Modifier.requiredSize(340.dp, 240.dp)
            Box(size) {
                FullscreenClockScreen(
                    preferences = UserClockPreferences(isBurnInProtectionEnabled = false),
                    formattedTime = FormattedTime("09", "42", null, null, "MON"),
                    pagerState = pager,
                    panes = ActivePanes.resolve(profile.value),
                    onEditPane = { edits.add(it) },
                    onPaneWidgetChanged = { id, instance ->
                        changes.add(id to instance)
                        profile.value = profile.value.updatePane(id) { pane ->
                            pane.withSafeIndex(pane.widgets.indexOfFirst { it.instanceId == instance })
                        }
                    },
                    onOpenSettings = {}
                )
            }
        }
        compose.onNodeWithContentDescription("Edit top pane").performClick()
        compose.onNodeWithContentDescription("Edit bottom pane").performClick()
        compose.onNodeWithContentDescription("Top pane stack displaying Battery").performTouchInput { swipeUp() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Top pane stack displaying Clock").assertExists()
        compose.onNodeWithContentDescription("Bottom pane stack displaying Battery").assertExists()
        compose.runOnIdle { portrait.value = false }
        compose.onNodeWithContentDescription("Edit right pane").performClick()
        compose.onNodeWithContentDescription("Edit left pane").performClick()
        compose.onNodeWithContentDescription("Left pane stack displaying Clock").assertExists()
        compose.onNodeWithContentDescription("Right pane stack displaying Battery").performTouchInput { swipeLeft() }
        compose.runOnIdle {
            assertEquals(1, pager.settledPage)
            assertEquals(listOf(first, second, second, first), edits)
            assertEquals(listOf(first to "two"), changes)
        }
    }
}
