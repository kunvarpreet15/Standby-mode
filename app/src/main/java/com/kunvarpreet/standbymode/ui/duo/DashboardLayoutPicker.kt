package com.kunvarpreet.standbymode.ui.duo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kunvarpreet.standbymode.core.configuration.DashboardLayout
import com.kunvarpreet.standbymode.core.configuration.DisplayProfile
import com.kunvarpreet.standbymode.core.configuration.DisplayProfile.Companion.LAYOUT_DUO
import com.kunvarpreet.standbymode.core.configuration.DisplayProfile.Companion.LAYOUT_QUAD
import com.kunvarpreet.standbymode.core.configuration.DisplayProfile.Companion.LAYOUT_SIX

@Composable
internal fun DashboardLayoutPicker(
    profile: DisplayProfile,
    quadFits: Boolean,
    saving: Boolean,
    failed: Boolean,
    onCancel: () -> Unit,
    onApply: (String) -> Unit,
    sixFits: Boolean = false
) {
    var choice by rememberSaveable(profile.id, profile.layoutMode) { mutableStateOf(profile.layoutMode) }
    val preview = remember(profile, choice) {
        DashboardLayout.resolve(DashboardLayout.preview(profile, choice), fits = true)
    }
    val tooSmall = (choice == LAYOUT_QUAD && !quadFits) || (choice == LAYOUT_SIX && !sixFits)
    AlertDialog(
        onDismissRequest = { if (!saving) onCancel() },
        title = { Text("Dashboard layout") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(choice == LAYOUT_DUO, { choice = LAYOUT_DUO }, { Text("Duo") }, enabled = !saving)
                    FilterChip(choice == LAYOUT_QUAD, { choice = LAYOUT_QUAD }, { Text("Quad · 2 × 2") }, enabled = !saving)
                    FilterChip(choice == LAYOUT_SIX, { choice = LAYOUT_SIX }, { Text("Six · 3 × 2") }, enabled = !saving)
                }
                preview.cells.chunked(if (preview.isGrid) preview.columns else 2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (cell in row) {
                            Column(Modifier.weight(1f).background(MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(12.dp)).padding(if (choice == LAYOUT_SIX) 6.dp else 10.dp)) {
                                Text(cell.label, style = MaterialTheme.typography.labelSmall)
                                Text(cell.selected?.widgetType?.displayName ?: "Empty",
                                    style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
                Text("Each layout keeps its own widgets and styles. Press and hold a cell to edit it.")
                if (tooSmall) Text("${preview.name} needs more space at this text size. Try rotating the device or widening the window.")
                if (failed) Text("Couldn’t save the layout. Review the preview and try again.",
                    color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onCancel) { Text("Cancel") } },
        confirmButton = {
            TextButton(enabled = !saving && !tooSmall && choice != profile.layoutMode,
                onClick = { onApply(choice) }) { Text("Apply") }
        }
    )
}
