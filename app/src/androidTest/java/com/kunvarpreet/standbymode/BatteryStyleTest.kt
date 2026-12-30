package com.kunvarpreet.standbymode

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.kunvarpreet.standbymode.core.battery.BatteryState
import com.kunvarpreet.standbymode.core.configuration.DisplayProfile
import com.kunvarpreet.standbymode.core.configuration.DisplayProfileRepository
import com.kunvarpreet.standbymode.core.configuration.PaneConfig
import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig
import com.kunvarpreet.standbymode.core.widget.BatteryStyle
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import com.kunvarpreet.standbymode.core.widget.WidgetCatalog
import com.kunvarpreet.standbymode.ui.battery.BatteryWidgetView
import com.kunvarpreet.standbymode.ui.duo.BatteryStyleDialog
import com.kunvarpreet.standbymode.ui.duo.PaneEditor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BatteryStyleTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val folder = TemporaryFolder()

    @Test fun editorSavesOnlyTheSelectedBattery() {
        val job = Job()
        val repo = DisplayProfileRepository(
            PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
                File(folder.root, "test.preferences_pb")
            }
        )
        val id = PaneConfig.PANE_RIGHT
        val first = WidgetInstanceConfig("first", DuoWidgetType.BATTERY_STATUS)
        val original = DisplayProfile.createDefaultProfile().updatePane(id) {
            PaneConfig(id, listOf(first, first.copy(instanceId = "second")), 1)
        }
        try {
            runBlocking { repo.saveProfile(original) }
            compose.setContent {
                val profile = repo.profileFlow.collectAsState(original).value
                PaneEditor(profile.panes.getValue(id), repo, rememberCoroutineScope()) {}
            }
            compose.onNodeWithText("Battery style · Original").performScrollTo().performClick()
            compose.onNodeWithText("Bar").performScrollTo().performClick()
            compose.onNodeWithText("Apply").performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodes(androidx.compose.ui.test.hasText("Battery style · Bar"))
                    .fetchSemanticsNodes().isNotEmpty()
            }
            val pane = runBlocking { repo.profileFlow.first() }.panes.getValue(id)
            assertEquals(first, pane.widgets.first())
            assertEquals(BatteryStyle.BAR, WidgetCatalog.batteryStyle(pane.activeWidget!!))
        } finally {
            runBlocking { job.cancelAndJoin() }
        }
    }

    @Test fun previewRestoresAndOnlyApplyCommits() {
        val restoration = StateRestorationTester(compose)
        var saved = BatteryStyle.ORIGINAL
        restoration.setContent { BatteryStyleDialog(saved, {}, { saved = it }) }
        compose.onNodeWithText("Apply").assertIsNotEnabled()
        compose.onNodeWithText("Ring").performScrollTo().performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Ring").assertIsSelected()
        assertEquals(BatteryStyle.ORIGINAL, saved)
        compose.onNodeWithText("Apply").performClick()
        compose.runOnIdle { assertEquals(BatteryStyle.RING, saved) }
    }

    @Test fun cancelLeavesOriginalIntact() {
        var dismissed = false
        compose.setContent { BatteryStyleDialog(BatteryStyle.ORIGINAL, { dismissed = true }, { error("Unexpected save") }) }
        compose.onNodeWithText("Minimal").performScrollTo().performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertEquals(true, dismissed) }
    }

    @Test fun allDesignsExposeLiveBatteryState() {
        val state = mutableStateOf(BatteryState())
        val style = mutableStateOf(BatteryStyle.ORIGINAL)
        compose.setContent {
            BatteryWidgetView(batteryState = state.value, accentColor = Color.Green,
                isNightMode = true, style = style.value)
        }
        for (design in BatteryStyle.entries) {
            compose.runOnIdle { style.value = design; state.value = BatteryState() }
            compose.onNodeWithContentDescription("Battery status unavailable").assertExists()
            compose.runOnIdle { state.value = BatteryState(100, true, true) }
            compose.onNodeWithContentDescription("Battery status: 100 percent, Fully Charged").assertExists()
            compose.runOnIdle { state.value = BatteryState(0, false, true) }
            compose.onNodeWithContentDescription("Battery status: 0 percent, On Battery").assertExists()
        }
    }
}
