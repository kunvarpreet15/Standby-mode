package com.kunvarpreet.standbymode.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kunvarpreet.standbymode.core.configuration.DashboardLayout
import com.kunvarpreet.standbymode.core.configuration.DisplayProfile
import com.kunvarpreet.standbymode.core.configuration.ProfileSlot
import com.kunvarpreet.standbymode.core.configuration.ProfileState

@Composable
internal fun ProfileChoiceDialog(
    state: ProfileState,
    onSelect: (ProfileSlot) -> Unit,
    onDismiss: () -> Unit
) {
    val other = state.alternative
    if (other == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Layout unavailable") },
            text = { Text("A saved layout could not be read. Editing is paused to protect your data. Try updating the app.") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } }
        )
        return
    }
    val extended = if (state.slot == ProfileSlot.EXTENDED) state.profile else other
    val compatible = if (state.slot == ProfileSlot.COMPATIBLE) state.profile else other
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a saved layout") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(if (state.conflict) {
                    "Two versions of your layout were found. Choose which one to edit. Both copies will be kept."
                } else {
                    "Both copies are saved separately. Switching layouts keeps your other settings."
                })
                LayoutOption("Current app", extended) { onSelect(ProfileSlot.EXTENDED) }
                LayoutOption("Older app", compatible) { onSelect(ProfileSlot.COMPATIBLE) }
                Text("Changes to the current app layout won’t appear in older versions. You can switch again in Settings.")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (state.conflict) "Decide later" else "Cancel") }
        }
    )
}

@Composable
private fun LayoutOption(label: String, profile: DisplayProfile, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            Text(label)
            val cells = DashboardLayout.resolve(profile, fits = true).cells
            Text(profile.name + " · " + cells.sumOf { it.pane.widgets.size } + " widgets")
            cells.forEach { cell ->
                Text(cell.label + " · " + (cell.selected?.widgetType?.displayName ?: "Empty"))
            }
        }
    }
}
