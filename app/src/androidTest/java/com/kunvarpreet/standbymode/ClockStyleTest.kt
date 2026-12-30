package com.kunvarpreet.standbymode

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.kunvarpreet.standbymode.core.configuration.ClockAppearanceConfig
import com.kunvarpreet.standbymode.core.configuration.DisplayProfile
import com.kunvarpreet.standbymode.core.configuration.DisplayProfileRepository
import com.kunvarpreet.standbymode.core.configuration.PaneConfig
import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig
import com.kunvarpreet.standbymode.core.preferences.ClockFaceType
import com.kunvarpreet.standbymode.core.time.FormattedTime
import com.kunvarpreet.standbymode.core.widget.DuoClockStyle
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import com.kunvarpreet.standbymode.core.widget.duoClockStyle
import com.kunvarpreet.standbymode.ui.duo.ClockStylePicker
import com.kunvarpreet.standbymode.ui.duo.DuoClockFace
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

class ClockStyleTest {
    @get:Rule val compose = createComposeRule()

    @Test fun previewRestoresCancelDoesNotSaveAndApplyCommitsOnce() {
        val restoration = StateRestorationTester(compose)
        val widget = WidgetInstanceConfig(widgetType = DuoWidgetType.CLOCK)
        val saves = mutableListOf<DuoClockStyle>()
        restoration.setContent { ClockStylePicker(widget) { saves.add(it) } }
        compose.onNodeWithText("Clock style · Original").performClick()
        compose.onNodeWithText("Modern").performScrollTo().performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Modern").assertIsSelected()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Clock style · Original").performClick()
        compose.onNodeWithText("Original").assertIsSelected()
        compose.onNodeWithText("Large").performScrollTo().performClick()
        compose.onNodeWithText("Apply").performClick()
        compose.runOnIdle { assertEquals(listOf(DuoClockStyle.LARGE), saves) }
    }

    @Test fun analogChoicesAreSeparateAndRetroFlipHasNoPicker() {
        val face = mutableStateOf(ClockFaceType.ANALOG)
        val saves = mutableListOf<DuoClockStyle>()
        compose.setContent {
            ClockStylePicker(WidgetInstanceConfig("one", DuoWidgetType.CLOCK, ClockAppearanceConfig(face.value))) {
                saves.add(it)
            }
        }
        compose.onNodeWithText("Clock style · Original").performClick()
        compose.onNodeWithText("Modern").assertDoesNotExist()
        compose.onNodeWithText("Bauhaus").performScrollTo().performClick()
        compose.onNodeWithText("Apply").performClick()
        compose.runOnIdle {
            assertEquals(listOf(DuoClockStyle.BAUHAUS), saves)
            face.value = ClockFaceType.RETRO_FLIP
        }
        compose.onNodeWithText("Clock style · Original").assertDoesNotExist()
    }

    @Test fun everyFaceHandlesBothTimeFormatsAndHiddenDetailsInNarrowNightMode() {
        val selected = mutableStateOf(DuoClockStyle.MINIMAL)
        val compact = mutableStateOf(false)
        compose.setContent {
            val style = selected.value
            val simple = compact.value
            val appearance = ClockAppearanceConfig(
                clockFaceType = requireNotNull(style.family), showSeconds = !simple,
                showDateCapsule = !simple, use24HourFormat = simple
            )
            val time = if (simple) FormattedTime("22", "08", null, null, "SUN")
                else FormattedTime("10", "08", "36", "PM", "SUN")
            Box(Modifier.size(if (simple) 160.dp else 300.dp, 180.dp)) {
                DuoClockFace(appearance, time, Color.Green, isNightMode = simple, style = style)
            }
        }
        for (style in DuoClockStyle.entries.filter { it.family != null }) {
            compose.runOnIdle { selected.value = style; compact.value = false }
            val date = if (style.hasOwnDate) ", SUN" else ""
            compose.onNodeWithContentDescription("${style.label} clock, 10:08:36 PM$date").assertExists()
            compose.runOnIdle { compact.value = true }
            compose.onNodeWithContentDescription("${style.label} clock, 22:08").assertExists()
        }
    }

    @get:Rule val folder = TemporaryFolder()

    @Test fun editorSavesOnlyTheSelectedClock() {
        val job = Job()
        val repo = DisplayProfileRepository(
            PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
                File(folder.root, "test.preferences_pb")
            }
        )
        val id = PaneConfig.PANE_RIGHT
        val first = WidgetInstanceConfig("first", DuoWidgetType.CLOCK)
        val original = DisplayProfile.createDefaultProfile().updatePane(id) {
            PaneConfig(id, listOf(first, first.copy(instanceId = "second")), 1)
        }
        try {
            runBlocking { repo.saveProfile(original) }
            compose.setContent {
                val profile = repo.profileFlow.collectAsState(original).value
                PaneEditor(profile.panes.getValue(id), repo, rememberCoroutineScope()) {}
            }
            compose.onNodeWithText("Clock style · Original").performScrollTo().performClick()
            compose.onNodeWithText("Modern").performScrollTo().performClick()
            compose.onNodeWithText("Apply").performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodes(androidx.compose.ui.test.hasText("Clock style · Modern"))
                    .fetchSemanticsNodes().isNotEmpty()
            }
            fun changeFace(face: String, expected: String) {
                compose.onNodeWithText(face).performScrollTo().performClick()
                compose.waitUntil(5000) {
                    compose.onAllNodes(androidx.compose.ui.test.hasText("Clock style · " + expected))
                        .fetchSemanticsNodes().isNotEmpty()
                }
            }
            changeFace("Analog", "Original")
            compose.onNodeWithText("Clock style · Original").performScrollTo().performClick()
            compose.onNodeWithText("Chronograph").performScrollTo().performClick()
            compose.onNodeWithText("Apply").performClick()
            compose.waitUntil(5000) {
                compose.onAllNodes(androidx.compose.ui.test.hasText("Clock style · Chronograph"))
                    .fetchSemanticsNodes().isNotEmpty()
            }
            changeFace("Bold Digital", "Modern")
            val pane = runBlocking { repo.profileFlow.first() }.panes.getValue(id)
            assertEquals(first, pane.widgets.first())
            assertEquals(DuoClockStyle.MODERN, pane.activeWidget!!.duoClockStyle)
        } finally {
            runBlocking { job.cancelAndJoin() }
        }
    }
}
