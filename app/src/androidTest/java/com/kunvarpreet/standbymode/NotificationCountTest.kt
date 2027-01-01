package com.kunvarpreet.standbymode

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kunvarpreet.standbymode.core.media.NotificationCounts
import com.kunvarpreet.standbymode.core.preferences.ClockThemePalette
import com.kunvarpreet.standbymode.core.preferences.UserClockPreferences
import com.kunvarpreet.standbymode.ui.duo.NotificationCountWidget
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NotificationCountTest {
    @get:Rule val compose = createComposeRule()

    @Test fun grantingAccessDoesNotConsentAndHiddenSessionsNeverRestartAutomatically() {
        val source = NotificationCounts()
        val visible = mutableStateOf(true)
        var queries = 0
        var granted = false
        val query = { queries++; 7 }
        source.connect(query)
        compose.setContent {
            NotificationCountWidget(visible.value,
                ClockThemePalette.resolve(false, UserClockPreferences().accentColor),
                { granted = true }, source, { granted })
        }
        fun click(text: String) = compose.onNodeWithText(text).performClick()
        fun confirm() {
            click("Show count")
            click("Show until hidden")
            compose.onNodeWithText("7 alerts").assertExists()
        }
        click("Show count")
        click("Open settings")
        click("Show count")
        click("Cancel")
        compose.runOnIdle { source.changed(); assertEquals(0, queries) }
        confirm()
        click("Hide")
        compose.runOnIdle { source.changed(); assertEquals(1, queries) }
        confirm()
        compose.runOnIdle { granted = false; source.changed() }
        compose.onNodeWithText("7 alerts").assertDoesNotExist()
        compose.runOnIdle { granted = true; source.changed(); assertEquals(2, queries) }
        confirm()
        compose.runOnIdle { source.disconnect(query); source.connect(query) }
        compose.onNodeWithText("7 alerts").assertDoesNotExist()
        compose.runOnIdle { source.changed(); assertEquals(3, queries) }
        confirm()
        compose.runOnIdle { visible.value = false }
        compose.runOnIdle { source.changed(); visible.value = true }
        compose.onNodeWithText("7 alerts").assertDoesNotExist()
        compose.runOnIdle { assertEquals(4, queries) }
    }
}
