package com.kunvarpreet.standbymode

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.kunvarpreet.standbymode.core.calendar.CalendarAgendaUiState
import com.kunvarpreet.standbymode.core.calendar.CalendarEventItem
import com.kunvarpreet.standbymode.core.calendar.CalendarLogic
import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig
import com.kunvarpreet.standbymode.core.media.MediaPlaybackInfo
import com.kunvarpreet.standbymode.core.media.MediaWidgetUiState
import com.kunvarpreet.standbymode.core.widget.DuoPanelStyle
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import com.kunvarpreet.standbymode.ui.calendar.CalendarMiniWidget
import com.kunvarpreet.standbymode.ui.duo.PanelStylePicker
import com.kunvarpreet.standbymode.ui.media.MediaMiniWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

class PanelStyleUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun pickerRestoresDraftAndOnlySavesOnApply() {
        val restoration = StateRestorationTester(compose)
        val widget = WidgetInstanceConfig(widgetType = DuoWidgetType.MEDIA)
        val saved = mutableListOf<DuoPanelStyle>()
        restoration.setContent { PanelStylePicker(widget) { saved.add(it) } }
        compose.onNodeWithText("Media style · Original").performClick()
        compose.onNodeWithText("Apply").assertIsNotEnabled()
        compose.onNodeWithText("Album Art").performScrollTo().performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Album Art").assertIsSelected()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Media style · Original").performClick()
        compose.onNodeWithText("Original").assertIsSelected()
        compose.onNodeWithText("Compact").performScrollTo().performClick()
        compose.onNodeWithText("Apply").performClick()
        compose.runOnIdle { assertEquals(listOf(DuoPanelStyle.COMPACT), saved) }
    }

    @Test fun mediaControlsHonorSessionCapabilitiesAndSeek() {
        val selected = mutableStateOf(DuoPanelStyle.ORIGINAL)
        val info = MediaPlaybackInfo(title = "Test song", canPlayPause = true, canSkipNext = true,
            canSeek = true, durationMillis = 100000L)
        val state = mutableStateOf<MediaWidgetUiState>(MediaWidgetUiState.ActiveSession(info))
        var play = 0
        var next = 0
        var seek = -1L
        var permission = false
        compose.setContent {
            Box(Modifier.size(310.dp, 270.dp)) {
                MediaMiniWidget(uiState = state.value, accentColor = Color.Green, isNightMode = false,
                    style = selected.value, onPlayPause = { play++ }, onNext = { next++ },
                    onPrevious = { error("Previous disabled") }, onSeek = { seek = it },
                    onOpenPermissionSettings = { permission = true })
            }
        }
        DuoPanelStyle.choices(DuoWidgetType.MEDIA).forEachIndexed { index, style ->
            compose.runOnIdle { selected.value = style; seek = -1L }
            compose.onNodeWithText("Test song").assertExists()
            compose.onNodeWithContentDescription("Previous track").assertIsNotEnabled()
            compose.onNodeWithContentDescription("Play").performClick()
            compose.onNodeWithContentDescription("Next track").performClick()
            compose.onNodeWithContentDescription("Playback scrubber").performTouchInput { click(center) }
            compose.runOnIdle {
                assertEquals(index + 1, play)
                assertEquals(index + 1, next)
                assertTrue("$style seek=$seek", seek in 48000L..52000L)
            }
        }
        compose.runOnIdle { state.value = MediaWidgetUiState.ActiveSession(info.copy(canSeek = false, isPlaying = true)) }
        compose.onNodeWithContentDescription("Pause").assertExists()
        compose.onNodeWithContentDescription("Playback scrubber").assertDoesNotExist()
        compose.runOnIdle { state.value = MediaWidgetUiState.NoActiveMedia }
        compose.onNodeWithText("No media playing").assertExists()
        compose.runOnIdle { state.value = MediaWidgetUiState.UnavailableAccess }
        compose.onNodeWithText("Settings").performClick()
        compose.runOnIdle { assertTrue(permission) }
    }

    @Test fun calendarDaySelectionAndAccessChanges() {
        val day = LocalDate.of(2026, 8, 16)
        val month = CalendarLogic.buildMonthData(YearMonth.from(day), day, Locale.US, setOf(17))
        val item = CalendarEventItem(42, "Workshop", 1L, 2L, isAllDay = true)
        val state = mutableStateOf<CalendarAgendaUiState>(CalendarAgendaUiState.Loaded(month, item, mapOf(17 to listOf(item))))
        val selected = mutableStateOf(DuoPanelStyle.AGENDA)
        var permission = false
        var retry = false
        compose.setContent {
            Box(Modifier.size(280.dp, 300.dp)) {
                CalendarMiniWidget(uiState = state.value, accentColor = Color.Green, style = selected.value,
                    onOpenPermissionSettings = { permission = true }, onRetry = { retry = true })
            }
        }
        compose.onNodeWithText("No events").assertExists()
        compose.onNodeWithContentDescription("AUGUST 2026 17, has events").performClick()
        compose.onNodeWithText("Workshop").assertExists()
        compose.onNodeWithText("All day").assertExists()
        for (style in listOf(DuoPanelStyle.MINIMAL, DuoPanelStyle.CLASSIC)) {
            compose.runOnIdle { selected.value = style }
            compose.onNodeWithContentDescription("AUGUST 2026 17, has events").performClick()
            compose.onNodeWithText("Workshop").assertExists()
            compose.onNodeWithText("Done").performClick()
        }
        compose.runOnIdle { state.value = CalendarAgendaUiState.Empty(month) }
        compose.onNodeWithText("No upcoming events").assertExists()
        compose.runOnIdle { state.value = CalendarAgendaUiState.PermissionRequired() }
        compose.onNodeWithText("Workshop").assertDoesNotExist()
        compose.onNodeWithText("Grant Access").performClick()
        compose.runOnIdle { state.value = CalendarAgendaUiState.Error("Unavailable") }
        compose.onNodeWithText("Retry").performClick()
        compose.runOnIdle { assertTrue(permission && retry) }
    }
}
