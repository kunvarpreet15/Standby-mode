package com.kunvarpreet.standbymode.ui.duo

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kunvarpreet.standbymode.core.configuration.ClockAppearanceConfig
import com.kunvarpreet.standbymode.core.time.AnalogClockCalculator
import com.kunvarpreet.standbymode.core.time.FormattedTime
import com.kunvarpreet.standbymode.core.widget.DuoClockStyle
import com.kunvarpreet.standbymode.ui.theme.StandByNightText
import com.kunvarpreet.standbymode.ui.theme.StandByNightTextMuted
import com.kunvarpreet.standbymode.ui.theme.StandByTextMuted
import com.kunvarpreet.standbymode.ui.theme.StandByTextPrimary
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun StyledClock(
    style: DuoClockStyle,
    appearance: ClockAppearanceConfig,
    time: FormattedTime,
    accentColor: Color,
    night: Boolean,
    modifier: Modifier
) {
    val accent = if (night) StandByNightText else accentColor
    val ink = if (night) StandByNightText else StandByTextPrimary
    val muted = if (night) StandByNightTextMuted else StandByTextMuted
    val seconds = time.seconds.takeIf { appearance.showSeconds }
    val description = buildString {
        append(style.label).append(" clock, ").append(time.hours).append(':').append(time.minutes)
        seconds?.let { append(':').append(it) }
        time.amPm?.let { append(' ').append(it) }
        if (style.hasOwnDate && appearance.showDateCapsule) append(", ").append(time.formattedDate)
    }
    val shape = RoundedCornerShape(20.dp)
    val surface = if (night) Modifier.background(Color.Black, shape) else Modifier
        .background(Brush.linearGradient(listOf(Color(0xFF111A2A), Color(0xFF04070D))), shape)
        .border(1.dp, accent.copy(alpha = 0.18f), shape)
    Box(
        modifier.padding(6.dp).then(surface).clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        if (style.hasOwnDate) {
            DigitalDesign(style, time, seconds, appearance, ink, accent, muted)
        } else {
            val angles = AnalogClockCalculator.calculateAngles(
                time.hours.toIntOrNull() ?: 0, time.minutes.toIntOrNull() ?: 0, seconds?.toIntOrNull()
            )
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension * 0.45f
                if (r <= 0f) return@Canvas
                val chrono = style == DuoClockStyle.CHRONOGRAPH
                val bauhaus = style == DuoClockStyle.BAUHAUS
                dial(r, bauhaus, chrono, ink, accent)
                if (chrono && angles.secondAngle != null) {
                    val sub = center + Offset(0f, r * 0.39f)
                    drawCircle(accent.copy(alpha = 0.4f), r * 0.23f, sub, style = Stroke(r * 0.01f))
                    repeat(12) { i ->
                        rotate(i * 30f, sub) {
                            drawLine(ink.copy(alpha = 0.5f), sub - Offset(0f, r * 0.2f),
                                sub - Offset(0f, r * 0.16f), r * 0.012f)
                        }
                    }
                    rotate(angles.secondAngle, sub) {
                        drawLine(accent, sub, sub - Offset(0f, r * 0.18f), r * 0.022f)
                    }
                    drawCircle(accent, r * 0.025f, sub)
                }
                fun hand(angle: Float, length: Float, width: Float) {
                    rotate(angle) {
                        val tip = center - Offset(0f, length * r)
                        if (chrono) {
                            val half = width * r / 2
                            drawPath(Path().apply {
                                moveTo(tip.x, tip.y)
                                lineTo(center.x + half, tip.y + r * 0.14f)
                                lineTo(center.x + half, center.y + r * 0.09f)
                                lineTo(center.x - half, center.y + r * 0.09f)
                                lineTo(center.x - half, tip.y + r * 0.14f)
                                close()
                            }, ink)
                        } else {
                            drawLine(ink, center + Offset(0f, r * 0.09f), tip, width * r,
                                if (bauhaus) StrokeCap.Butt else StrokeCap.Round)
                        }
                    }
                }
                hand(angles.hourAngle, 0.51f, if (bauhaus) 0.105f else 0.076f)
                hand(angles.minuteAngle, 0.79f, if (bauhaus) 0.065f else 0.045f)
                angles.secondAngle?.let { angle ->
                    rotate(angle) {
                        drawLine(accent, center + Offset(0f, r * 0.21f), center - Offset(0f, r * 0.89f), r * 0.016f)
                        if (bauhaus) drawCircle(accent, r * 0.045f, center + Offset(0f, r * 0.21f))
                    }
                }
                drawCircle(accent, r * 0.064f)
                drawCircle(Color.Black, r * 0.027f)
            }
        }
    }
}

private fun DrawScope.dial(r: Float, bauhaus: Boolean, chrono: Boolean, ink: Color, accent: Color) {
    if (!bauhaus) {
        drawCircle(accent.copy(alpha = 0.55f), r, style = Stroke(r * 0.014f))
        drawCircle(ink.copy(alpha = 0.13f), r * (if (chrono) 0.76f else 0.84f), style = Stroke(r * 0.008f))
    }
    for (i in 0 until 60 step if (bauhaus) 5 else 1) {
        val hour = i % 5 == 0
        val cardinal = i % 15 == 0
        val length = when {
            bauhaus -> if (cardinal) 0.21f else 0.14f
            chrono && cardinal -> 0.16f
            hour -> 0.1f
            else -> 0.04f
        }
        val width = when {
            bauhaus -> if (cardinal) 0.075f else 0.047f
            chrono && cardinal -> 0.036f
            hour -> 0.022f
            else -> 0.009f
        }
        val color = when {
            cardinal && (bauhaus || chrono) -> accent
            hour -> ink
            else -> ink.copy(alpha = 0.4f)
        }
        rotate(i * 6f) {
            val outer = center - Offset(0f, r * 0.96f)
            drawLine(color, outer, outer + Offset(0f, r * length), r * width)
        }
    }
}

@Composable
private fun DigitalDesign(
    style: DuoClockStyle,
    time: FormattedTime,
    seconds: String?,
    appearance: ClockAppearanceConfig,
    ink: Color,
    accent: Color,
    muted: Color
) {
    val modern = style == DuoClockStyle.MODERN
    val large = style == DuoClockStyle.LARGE
    val date = appearance.showDateCapsule && time.formattedDate.isNotBlank()
    val locale = LocalLocale.current.platformLocale
    val day = time.timestamp.atZone(ZoneId.systemDefault()).toLocalDate()
    val labels = remember(day, locale, style, date) {
        fun label(pattern: String) = day.format(DateTimeFormatter.ofPattern(pattern, locale)).uppercase(locale)
        when {
            !date -> "" to ""
            modern -> label("EEEE") to label("d MMMM")
            large -> "" to time.formattedDate
            else -> "" to label("EEEE, d MMMM")
        }
    }
    val font = duoClockFontFamily(appearance.fontFamily)
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        val unit = minOf(maxWidth / 3.5f, maxHeight / 2.1f)
        val badge = Modifier.background(accent.copy(alpha = 0.14f), RoundedCornerShape(30))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(unit * 0.06f)) {
            if (labels.first.isNotBlank()) {
                ClockText(labels.first, accent, FontWeight.Bold, Modifier.height(unit * 0.3f)
                    .then(badge).padding(horizontal = 8.dp, vertical = 1.dp))
            }
            val side = large && (seconds != null || time.amPm != null)
            Row(Modifier.fillMaxWidth().height(unit * 1.24f), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center) {
                val main = buildAnnotatedString {
                    append(time.hours)
                    withStyle(SpanStyle(color = accent)) { append(':') }
                    append(time.minutes)
                    if (!large && seconds != null) {
                        withStyle(SpanStyle(color = accent)) { append(":$seconds") }
                    }
                }
                val weight = if (large) FontWeight.Black else if (modern) FontWeight.Bold else FontWeight.Light
                ClockText(main, if (modern) ink else accent, weight, Modifier.weight(1f, fill = false), font)
                if (side) {
                    Column(Modifier.padding(start = unit * 0.07f).width(unit * 0.48f),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        time.amPm?.let { ClockText(it, accent, FontWeight.Bold, Modifier.height(unit * 0.31f).then(badge)) }
                        seconds?.let { ClockText(it, muted, FontWeight.Bold, Modifier.height(unit * 0.42f), font) }
                    }
                } else if (time.amPm != null) {
                    ClockText(time.amPm, muted, FontWeight.Bold, Modifier.padding(start = unit * 0.07f)
                        .width(unit * 0.42f).height(unit * 0.28f))
                }
            }
            if (date) ClockText(labels.second, muted, FontWeight.Medium, Modifier.height(unit * 0.28f))
        }
    }
}

@Composable
private fun ClockText(
    text: String,
    color: Color,
    weight: FontWeight,
    modifier: Modifier,
    font: FontFamily = FontFamily.SansSerif
) = ClockText(AnnotatedString(text), color, weight, modifier, font)

@Composable
private fun ClockText(
    text: AnnotatedString,
    color: Color,
    weight: FontWeight,
    modifier: Modifier,
    font: FontFamily = FontFamily.SansSerif
) {
    BasicText(
        text = text,
        modifier = modifier,
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 3.sp, maxFontSize = 240.sp),
        style = TextStyle(color = color, fontFamily = font, fontWeight = weight,
            fontFeatureSettings = "tnum", textAlign = TextAlign.Center)
    )
}
