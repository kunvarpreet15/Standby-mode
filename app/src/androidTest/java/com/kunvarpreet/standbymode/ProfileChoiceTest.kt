package com.kunvarpreet.standbymode

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.kunvarpreet.standbymode.core.configuration.DisplayProfile
import com.kunvarpreet.standbymode.core.configuration.ProfileSlot
import com.kunvarpreet.standbymode.core.configuration.ProfileState
import com.kunvarpreet.standbymode.ui.settings.ProfileChoiceDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ProfileChoiceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun oldAndNewSelectionsAreDistinctAndDismissalDoesNotSelect() {
        val original = DisplayProfile.createDefaultProfile()
        val state = ProfileState(original.copy(name = "New", isReadOnly = true), ProfileSlot.EXTENDED,
            original.copy(name = "Old"), conflict = true)
        val choices = mutableListOf<ProfileSlot>()
        var dismissed = 0
        compose.setContent { ProfileChoiceDialog(state, { choices.add(it) }, { dismissed++ }) }
        compose.onNodeWithText("Decide later").performClick()
        compose.runOnIdle {
            assertEquals(1, dismissed)
            assertEquals(emptyList<ProfileSlot>(), choices)
        }
        compose.onNodeWithText("Older app").performScrollTo().performClick()
        compose.onNodeWithText("Current app").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf(ProfileSlot.COMPATIBLE, ProfileSlot.EXTENDED), choices) }
    }

    @Test fun protectedLayoutDoesNotOfferDestructiveChoices() {
        var dismissed = false
        compose.setContent {
            ProfileChoiceDialog(ProfileState.protected(), { error("Unexpected selection") }, { dismissed = true })
        }
        compose.onNodeWithText("Layout unavailable").assertExists()
        compose.onNodeWithText("Older app").assertDoesNotExist()
        compose.onNodeWithText("Current app").assertDoesNotExist()
        compose.onNodeWithText("OK").performClick()
        compose.runOnIdle { assertEquals(true, dismissed) }
    }
}
