package com.kunvarpreet.standbymode

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import com.kunvarpreet.standbymode.core.configuration.DashboardLayout
import com.kunvarpreet.standbymode.core.configuration.DisplayProfile
import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig
import com.kunvarpreet.standbymode.core.media.MediaPlaybackInfo
import com.kunvarpreet.standbymode.core.media.MediaWidgetUiState
import com.kunvarpreet.standbymode.core.preferences.UserClockPreferences
import com.kunvarpreet.standbymode.core.time.FormattedTime
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import com.kunvarpreet.standbymode.ui.duo.DashboardLayoutPicker
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class QuadLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun previewRequiresApplyAndRoomForAllCells() {
        val profile = DisplayProfile.createDefaultProfile()
        val fits = mutableStateOf(false)
        var dismissed = false
        val changes = mutableListOf<String>()
        compose.setContent {
            if (!dismissed) DashboardLayoutPicker(profile, fits.value, false, false,
                { dismissed = true }, { changes.add(it) })
        }
        compose.onNodeWithText("Quad · 2 × 2").performScrollTo().performClick()
        compose.onNodeWithText("Row 2, column 2").assertExists()
        compose.onNodeWithText("Apply").assertIsNotEnabled()
        compose.runOnIdle { fits.value = true }
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle {
            assertEquals(true, dismissed)
            assertEquals(emptyList<String>(), changes)
        }
    }

    @Test fun quadTargetsAndGesturesStayIndependent() {
        val profile = mutableStateOf(DashboardLayout.preview(DisplayProfile.createDefaultProfile(), DisplayProfile.LAYOUT_QUAD)
            .updatePane("quad_2") { it.copy(widgets = listOf(
                WidgetInstanceConfig("music", DuoWidgetType.MEDIA), WidgetInstanceConfig("power", DuoWidgetType.BATTERY_STATUS)
            )) })
        val edits = mutableListOf<String>()
        var plays = 0
        lateinit var pager: PagerState
        compose.setContent {
            pager = rememberPagerState { 3 }
            Box(Modifier.requiredSize(360.dp, 460.dp)) {
                FullscreenClockScreen(
                    preferences = UserClockPreferences(isBurnInProtectionEnabled = false),
                    formattedTime = FormattedTime("12", "35", null, null, "FRI"),
                    mediaWidgetUiState = MediaWidgetUiState.ActiveSession(MediaPlaybackInfo(title = "Test", canPlayPause = true)),
                    pagerState = pager,
                    panes = DashboardLayout.resolve(profile.value, true),
                    onMediaPlayPause = { plays++ },
                    onEditPane = { edits.add(it) },
                    onPaneWidgetChanged = { id, instance ->
                        profile.value = profile.value.updatePane(id) { pane ->
                            pane.withSafeIndex(pane.widgets.indexOfFirst { it.instanceId == instance })
                        }
                    },
                    onOpenSettings = {}
                )
            }
        }
        compose.onNodeWithText("Add widget to row 2, column 2").performClick()
        compose.onNodeWithContentDescription("Edit row 1, column 2").performClick()
        compose.onNodeWithContentDescription("Row 1, column 1 stack displaying Clock").performTouchInput { longClick() }
        compose.onNodeWithContentDescription("Play").performClick()
        compose.onNodeWithContentDescription("Row 2, column 1 stack displaying Media").performTouchInput {
            swipe(Offset(width * 0.4f, height * 0.9f), Offset(width * 0.6f, height * 0.1f))
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Row 2, column 1 stack displaying Battery").assertExists()
        compose.runOnIdle {
            assertEquals(0, pager.settledPage)
            assertEquals(1, plays)
            assertEquals(listOf("quad_3", "quad_1", "quad_0"), edits)
        }
        compose.onNodeWithContentDescription("Row 2, column 1 stack displaying Battery").performTouchInput { swipeLeft() }
        compose.runOnIdle { assertEquals(1, pager.settledPage) }
    }
}
