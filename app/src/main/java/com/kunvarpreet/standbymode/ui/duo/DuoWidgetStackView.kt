package com.kunvarpreet.standbymode.ui.duo

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    onWidgetSelected: (String) -> Unit,
    paneLabel: String,
    accentColor: Color,
    isNightMode: Boolean,
    modifier: Modifier = Modifier,
    indicatorAlignment: Alignment = Alignment.CenterEnd,
    content: @Composable (WidgetInstanceConfig) -> Unit
) {
    val availableWidgets = pane.widgets
    if (availableWidgets.isEmpty()) {
        Box(modifier = modifier.fillMaxSize())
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

    Box(
        modifier = modifier
            .fillMaxSize()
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
