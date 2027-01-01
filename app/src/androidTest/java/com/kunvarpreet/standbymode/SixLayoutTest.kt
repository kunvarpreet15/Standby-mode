package com.kunvarpreet.standbymode

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.kunvarpreet.standbymode.core.configuration.DashboardLayout
import com.kunvarpreet.standbymode.core.configuration.DisplayProfile
import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig
import com.kunvarpreet.standbymode.core.preferences.UserClockPreferences
import com.kunvarpreet.standbymode.core.time.FormattedTime
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import com.kunvarpreet.standbymode.ui.duo.DashboardLayoutPicker
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SixLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun sixPreviewOnlyCommitsWhenThereIsRoomAndApplyIsPressed() {
        val fits = mutableStateOf(false)
        val choices = mutableListOf<String>()
        val profile = DisplayProfile.createDefaultProfile()
        compose.setContent {
            DashboardLayoutPicker(profile, quadFits = true, sixFits = fits.value, saving = false,
                failed = false, onCancel = {}, onApply = { choices.add(it) })
        }
        compose.onNodeWithText("Six · 3 × 2").performScrollTo().performClick()
        compose.onNodeWithText("Row 2, column 3").assertExists()
        compose.onNodeWithText("Apply").assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(emptyList<String>(), choices)
            fits.value = true
        }
        compose.onNodeWithText("Apply").performClick()
        compose.runOnIdle { assertEquals(listOf(DisplayProfile.LAYOUT_SIX), choices) }
    }

    @Test fun sixRoutesEditsAndSwipesByCellAndRestoresSelectionAfterFallback() {
        val stack = listOf(WidgetInstanceConfig("power", DuoWidgetType.BATTERY_STATUS),
            WidgetInstanceConfig("clock", DuoWidgetType.CLOCK))
        val profile = mutableStateOf(DashboardLayout.preview(DisplayProfile.createDefaultProfile(), DisplayProfile.LAYOUT_SIX)
            .updatePane("six_4") { it.withWidgets(stack) }
            .updatePane("six_5") { it.withWidgets(stack) })
        val fits = mutableStateOf(true)
        val edits = mutableListOf<String>()
        val changes = mutableListOf<String>()
        lateinit var pager: PagerState
        compose.setContent {
            pager = rememberPagerState { 3 }
            Box(Modifier.requiredSize(540.dp, 340.dp)) {
                FullscreenClockScreen(
                    preferences = UserClockPreferences(isBurnInProtectionEnabled = false),
                    formattedTime = FormattedTime("08", "30", null, null, "MON"),
                    pagerState = pager,
                    panes = DashboardLayout.resolve(profile.value, fits.value),
                    onEditPane = { edits.add(it) },
                    onPaneWidgetChanged = { id, instance ->
                        changes.add(id)
                        profile.value = profile.value.updatePane(id) { pane ->
                            pane.withSafeIndex(pane.widgets.indexOfFirst { it.instanceId == instance })
                        }
                    },
                    onOpenSettings = {}
                )
            }
        }
        compose.onNodeWithText("Add widget to row 1, column 3").performClick()
        compose.onNodeWithText("Add widget to row 2, column 1").performClick()
        compose.onNodeWithContentDescription("Edit row 2, column 2").performClick()
        compose.onNodeWithContentDescription("Row 2, column 3 stack displaying Battery")
            .performTouchInput { longClick() }
        compose.onNodeWithContentDescription("Row 2, column 3 stack displaying Battery")
            .performTouchInput { swipeUp() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Row 2, column 2 stack displaying Battery").assertExists()
        compose.onNodeWithContentDescription("Row 2, column 3 stack displaying Clock").assertExists()
        compose.runOnIdle {
            assertEquals(listOf("six_2", "six_3", "six_4", "six_5"), edits)
            assertEquals(listOf("six_5"), changes)
            fits.value = false
        }
        compose.onNodeWithContentDescription("Edit left pane").assertExists()
        compose.runOnIdle { fits.value = true }
        compose.onNodeWithContentDescription("Row 2, column 3 stack displaying Clock")
            .performTouchInput { swipeLeft() }
        compose.runOnIdle {
            assertEquals(1, pager.settledPage)
            assertEquals(listOf("six_5"), changes)
        }
    }
}
