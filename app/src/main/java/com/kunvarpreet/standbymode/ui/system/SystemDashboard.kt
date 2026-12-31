package com.kunvarpreet.standbymode.ui.system

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kunvarpreet.standbymode.StandByApplication
import com.kunvarpreet.standbymode.core.battery.BatteryState
import com.kunvarpreet.standbymode.core.system.Capacity
import com.kunvarpreet.standbymode.core.system.Connection
import com.kunvarpreet.standbymode.core.system.Dashboard
import com.kunvarpreet.standbymode.core.widget.DuoPanelStyle
import com.kunvarpreet.standbymode.ui.theme.StandByAccentOrange
import com.kunvarpreet.standbymode.ui.theme.StandByNightSurface
import com.kunvarpreet.standbymode.ui.theme.StandByNightText
import com.kunvarpreet.standbymode.ui.theme.StandByNightTextMuted
import com.kunvarpreet.standbymode.ui.theme.StandBySurfaceCard
import com.kunvarpreet.standbymode.ui.theme.StandByTextMuted
import com.kunvarpreet.standbymode.ui.theme.StandByTextPrimary

@Composable
internal fun LiveDashboard(
    active: Boolean, battery: BatteryState, style: DuoPanelStyle, accent: Color, night: Boolean, modifier: Modifier
) {
    val app = LocalContext.current.applicationContext as? StandByApplication
    val data = if (active && app != null) app.dashboard.collectAsState().value else Dashboard()
    SystemDashboard(data, battery, style, accent, modifier, night)
}

@Composable
internal fun DashboardSample(style: DuoPanelStyle) {
    val gb = 1_000_000_000L
    SystemDashboard(
        Dashboard(Capacity.from(8 * gb, 3 * gb), Capacity.from(128 * gb, 64 * gb), Connection.WIFI),
        BatteryState(82, isCharging = true, isAvailable = true), style, StandByAccentOrange
    )
}

private data class Metric(val title: String, val percent: Int?, val detail: String?) {
    val value get() = percent?.let { "$it%" } ?: "—"
}

@Composable
internal fun SystemDashboard(
    data: Dashboard,
    battery: BatteryState,
    style: DuoPanelStyle,
    accentColor: Color,
    modifier: Modifier = Modifier,
    night: Boolean = false
) {
    val accent = if (night) StandByNightText else accentColor
    val ink = if (night) StandByNightText else StandByTextPrimary
    val muted = if (night) StandByNightTextMuted else StandByTextMuted
    val surface = if (night) StandByNightSurface else StandBySurfaceCard
    val locale = LocalLocale.current.platformLocale
    fun capacity(title: String, bytes: Capacity?) = Metric(title, bytes?.percent, bytes?.let {
        String.format(locale, "%.1f / %.1f GB", it.used / 1e9, it.total / 1e9)
    })
    val metrics = listOf(
        capacity("RAM", data.ram), capacity("Storage", data.storage),
        Metric("Battery", battery.percentage?.takeIf { battery.isAvailable && it in 0..100 },
            if (battery.isCharging) "Charging" else null)
    )

    BoxWithConstraints(
        modifier.fillMaxSize().background(surface, RoundedCornerShape(24.dp)).padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val width = maxWidth.value / scale
        val height = maxHeight.value / scale
        val connection = data.connection?.label
        val rings = style == DuoPanelStyle.RINGS && width >= 246 && height >= 154
        val grid = style == DuoPanelStyle.GRID && width >= 252 && height >= 190

        @Composable
        fun tile(metric: Metric, modifier: Modifier, value: String = metric.value) {
            Column(modifier.background(accent.copy(alpha = 0.09f), RoundedCornerShape(14.dp)).padding(10.dp)) {
                Text(metric.title, color = muted, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1)
                Text(value, color = accent, fontSize = if (value.length > 6) 18.sp else 23.sp,
                    lineHeight = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(metric.detail.orEmpty(), color = ink, fontSize = 11.sp, lineHeight = 15.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                rings -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    metrics.forEach { metric ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(((width / 3 - 8).coerceAtMost(90f) * scale).dp), contentAlignment = Alignment.Center) {
                                Canvas(Modifier.fillMaxSize()) {
                                    val stroke = Stroke(6.dp.toPx(), cap = StrokeCap.Round)
                                    val inset = Offset(stroke.width / 2, stroke.width / 2)
                                    val bounds = Size(size.width - stroke.width, size.height - stroke.width)
                                    drawArc(accent.copy(alpha = 0.16f), 0f, 360f, false, inset, bounds, style = stroke)
                                    metric.percent?.takeIf { it > 0 }?.let {
                                        drawArc(accent, -90f, it * 3.6f, false, inset, bounds, style = stroke)
                                    }
                                }
                                Text(metric.value, color = ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(metric.title, color = muted, fontSize = 13.sp, lineHeight = 16.sp)
                        }
                    }
                }
                grid -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        tile(metrics[0], Modifier.weight(1f))
                        tile(metrics[1], Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        tile(metrics[2], Modifier.weight(1f))
                        if (connection != null) tile(Metric("Network", null, null), Modifier.weight(1f), connection)
                    }
                }
                else -> metrics.forEach { metric ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(metric.title, color = ink, fontSize = 16.sp, lineHeight = 20.sp)
                            if (height >= 165 && metric.detail != null) {
                                Text(metric.detail, color = muted, fontSize = 12.sp, lineHeight = 16.sp,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Text(metric.value, color = accent, fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp, lineHeight = 22.sp)
                    }
                }
            }
            if (!grid && connection != null && height >= 120) {
                Text(connection, color = muted, fontSize = 14.sp, lineHeight = 18.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}
