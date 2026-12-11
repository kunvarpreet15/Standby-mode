package com.kunvarpreet.standbymode.ui.duo

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kunvarpreet.standbymode.core.configuration.PaneConfig
import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig
import kotlinx.coroutines.flow.drop

/**
 * Reusable vertical widget stack container for Duo Layout panes.
 *
 * Hosts a native VerticalPager allowing vertical swipe navigation between
 * available widgets in this pane, without affecting the other pane or horizontal paging.
 */
@Composable
fun DuoWidgetStackView(
    pane: PaneConfig,
    onEdit: () -> Unit,
    onWidgetSelected: (String) -> Unit,
    paneLabel: String,
    accentColor: Color,
    isNightMode: Boolean,
    modifier: Modifier = Modifier,
    indicatorAlignment: Alignment = Alignment.CenterEnd,
    isPortrait: Boolean = false,
    content: @Composable (WidgetInstanceConfig) -> Unit
) {
    val edit = rememberUpdatedState(onEdit)
    val paneModifier = modifier.fillMaxSize().pointerInput(pane.paneId) {
        detectTapGestures(onLongPress = { edit.value() })
    }
    val availableWidgets = pane.widgets
    if (availableWidgets.isEmpty()) {
        Box(paneModifier, contentAlignment = Alignment.Center) {
            TextButton(onClick = onEdit) { Text("Add widget to ${paneLabel.lowercase()}") }
        }
        return
    }
    val selectedIndex = pane.selectedIndex.coerceIn(availableWidgets.indices)
    val pagerState = rememberPagerState(initialPage = selectedIndex) { availableWidgets.size }
    val notifySelection = rememberUpdatedState(onWidgetSelected)
    LaunchedEffect(pane, pagerState) {
        pagerState.scrollToPage(selectedIndex)
        snapshotFlow { pagerState.settledPage }.drop(1).collect { index ->
            availableWidgets.getOrNull(index)?.let { notifySelection.value(it.instanceId) }
        }
    }
    val currentWidget = availableWidgets.getOrElse(pagerState.currentPage) { availableWidgets[selectedIndex] }
    val editButtonSize = 48.dp
    // Clear the widget cards' 16 dp outer padding and rounded corners.
    val editButtonInset = if (isPortrait) 28.dp else 0.dp

    Box(
        modifier = paneModifier
            .semantics {
                contentDescription = "$paneLabel stack displaying ${currentWidget.widgetType.displayName}"
            }
    ) {
        // Vertical Pager: finite, bounded navigation between available widgets
        VerticalPager(
            state = pagerState,
            key = { availableWidgets[it].instanceId },
            userScrollEnabled = availableWidgets.size > 1,
            modifier = Modifier.fillMaxSize()
        ) { pageIndex ->
            val widgetType = availableWidgets[pageIndex]
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                content(widgetType)
            }
        }

        // Keep both edit actions clear of the dashboard pager controls at bottom center.
        val editAlignment = when {
            isPortrait -> Alignment.BottomEnd
            pane.paneId == PaneConfig.PANE_LEFT -> Alignment.BottomStart
            else -> Alignment.BottomEnd
        }
        IconButton(
            onClick = onEdit,
            modifier = Modifier
                .align(editAlignment)
                .padding(end = editButtonInset, bottom = editButtonInset)
                .size(editButtonSize)
        ) {
            Icon(Icons.Default.Edit, contentDescription = "Edit ${paneLabel.lowercase()}", tint = accentColor)
        }

        // Unobtrusive Vertical Stack Affordance Indicator
        VerticalStackIndicator(
            count = availableWidgets.size,
            currentIndex = pagerState.currentPage,
            accentColor = accentColor,
            isNightMode = isNightMode,
            paneLabel = paneLabel,
            currentWidgetName = currentWidget.widgetType.displayName,
            modifier = Modifier
                .align(indicatorAlignment)
                .padding(end = 4.dp)
        )
    }
}
