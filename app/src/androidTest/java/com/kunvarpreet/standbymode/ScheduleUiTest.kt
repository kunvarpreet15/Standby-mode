package com.kunvarpreet.standbymode

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.kunvarpreet.standbymode.core.calendar.CalendarAgendaUiState
import com.kunvarpreet.standbymode.core.calendar.CalendarEventItem
import com.kunvarpreet.standbymode.core.calendar.CalendarLogic
import com.kunvarpreet.standbymode.core.widget.DuoPanelStyle
import com.kunvarpreet.standbymode.ui.calendar.ScheduleWidget
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

class ScheduleUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun designsClearTitlesOnRevocationAndHandleEmptyAndRetry() {
        val month = CalendarLogic.buildMonthData(YearMonth.now(), LocalDate.now(), Locale.US, emptySet())
        val event = CalendarEventItem(1, "Private appointment", 100, 200)
        val second = CalendarEventItem(2, "", 300, 400, isAllDay = true)
        val state = mutableStateOf<CalendarAgendaUiState>(
            CalendarAgendaUiState.Loaded(month, event, upcoming = listOf(event, second))
        )
        val style = mutableStateOf(DuoPanelStyle.LARGE_EVENT)
        var grant = false
        var retry = false
        compose.setContent {
            ScheduleWidget(state.value, style.value, Color.Green, Modifier.size(310.dp, 300.dp),
                onOpenPermissionSettings = { grant = true }, onRetry = { retry = true })
        }
        compose.onNodeWithText("Private appointment").assertExists()
        compose.onNodeWithText("Untitled event").assertDoesNotExist()
        for (choice in listOf(DuoPanelStyle.COMPACT_AGENDA, DuoPanelStyle.TIMELINE)) {
            compose.runOnIdle { style.value = choice }
            compose.onNodeWithText("Untitled event").assertExists()
        }
        compose.runOnIdle { state.value = CalendarAgendaUiState.PermissionRequired() }
        compose.onNodeWithText("Private appointment").assertDoesNotExist()
        compose.onNodeWithText("Untitled event").assertDoesNotExist()
        compose.onNodeWithText("Grant Access").performClick()
        compose.runOnIdle { state.value = CalendarAgendaUiState.Error("Unavailable") }
        compose.onNodeWithText("Retry").performClick()
        compose.runOnIdle {
            assertTrue(grant && retry)
            state.value = CalendarAgendaUiState.Loading
        }
        compose.onNodeWithText("Loading calendar...").assertExists()
        compose.runOnIdle { state.value = CalendarAgendaUiState.Loaded(month, null) }
        compose.onNodeWithText("No upcoming events").assertExists()
        compose.runOnIdle { state.value = CalendarAgendaUiState.Empty(month) }
        compose.onNodeWithText("No upcoming events").assertExists()
    }
}
