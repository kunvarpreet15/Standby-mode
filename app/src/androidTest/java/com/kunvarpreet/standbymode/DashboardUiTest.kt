package com.kunvarpreet.standbymode

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.kunvarpreet.standbymode.core.battery.BatteryState
import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig
import com.kunvarpreet.standbymode.core.system.Capacity
import com.kunvarpreet.standbymode.core.system.Connection
import com.kunvarpreet.standbymode.core.system.Dashboard
import com.kunvarpreet.standbymode.core.widget.DuoPanelStyle
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import com.kunvarpreet.standbymode.ui.duo.PanelStylePicker
import com.kunvarpreet.standbymode.ui.system.SystemDashboard
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DashboardUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun stylesShowSharedValuesAndAdaptToSpaceAndUnavailableMetrics() {
        val data = mutableStateOf(Dashboard(Capacity.from(8, 3), Capacity.from(32, 16), Connection.WIFI))
        val style = mutableStateOf(DuoPanelStyle.MINIMAL)
        val size = mutableStateOf(310.dp)
        val battery = mutableStateOf(BatteryState(81, isAvailable = true))
        compose.setContent {
            SystemDashboard(data.value, battery.value, style.value, Color.Green,
                night = true, modifier = Modifier.size(size.value))
        }
        for (choice in DuoPanelStyle.choices(DuoWidgetType.SYSTEM_DASHBOARD)) {
            compose.runOnIdle { style.value = choice }
            for (text in listOf("RAM", "Storage", "Battery", "63%", "50%", "81%", "Wi-Fi")) {
                compose.onNodeWithText(text).assertExists()
            }
        }
        compose.onNodeWithText("Network").assertExists()
        compose.runOnIdle { size.value = 185.dp }
        compose.onNodeWithText("Network").assertDoesNotExist()
        compose.onNodeWithText("Wi-Fi").assertExists()
        compose.runOnIdle {
            data.value = Dashboard()
            battery.value = BatteryState()
        }
        compose.onNodeWithText("Wi-Fi").assertDoesNotExist()
        compose.onAllNodesWithText("—").assertCountEquals(3)
    }

    @Test fun pickerAppliesOnlyConfirmedStyles() {
        val saved = mutableListOf<DuoPanelStyle>()
        val widget = WidgetInstanceConfig(widgetType = DuoWidgetType.SYSTEM_DASHBOARD)
        compose.setContent { PanelStylePicker(widget) { saved.add(it) } }
        compose.onNodeWithText("System Dashboard style · Minimal").performClick()
        compose.onNodeWithText("Rings").performScrollTo().performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("System Dashboard style · Minimal").performClick()
        compose.onNodeWithText("Grid").performScrollTo().performClick()
        compose.onNodeWithText("Apply").performClick()
        compose.runOnIdle { assertEquals(listOf(DuoPanelStyle.GRID), saved) }
    }
}
