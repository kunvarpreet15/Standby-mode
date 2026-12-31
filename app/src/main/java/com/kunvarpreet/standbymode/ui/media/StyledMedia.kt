package com.kunvarpreet.standbymode.ui.media

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kunvarpreet.standbymode.core.media.MediaPlaybackInfo
import com.kunvarpreet.standbymode.core.widget.DuoPanelStyle

@Composable
internal fun StyledMedia(
    info: MediaPlaybackInfo,
    style: DuoPanelStyle,
    ink: Color,
    muted: Color,
    accent: Color,
    night: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier
) {
    val compact = style == DuoPanelStyle.COMPACT
    val minimal = style == DuoPanelStyle.MINIMAL
    val shape = RoundedCornerShape(22.dp)
    val card = if (minimal || night) Modifier else Modifier
        .background(Brush.linearGradient(listOf(Color(0xFF1E222E), Color(0xFF0B101B))), shape)
        .border(1.dp, accent.copy(alpha = 0.18f), shape)
    BoxWithConstraints(
        modifier.widthIn(max = 580.dp).fillMaxWidth().padding(6.dp).then(card).padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        val horizontal = maxWidth >= 312.dp
        val expanded = maxWidth >= 152.dp && maxHeight >= 130.dp
        val artSize = if (compact) 44.dp else minOf(maxWidth * 0.36f, maxHeight, 178.dp)
        val centered = minimal || (!compact && !horizontal)

        @Composable
        fun artwork() {
            // Keep bright covers out of the monochrome night display.
            AlbumArtwork(info.albumArt, accent,
                Modifier.size(artSize).clip(RoundedCornerShape(if (compact) 10.dp else 16.dp)), night = night)
        }

        @Composable
        fun metadata(mod: Modifier = Modifier) {
            val align = if (centered) TextAlign.Center else TextAlign.Start
            val titleSize = when {
                compact || maxHeight < 165.dp -> 16.sp
                minimal -> 26.sp
                else -> 21.sp
            }
            Column(mod, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(info.displayTitle, Modifier.fillMaxWidth(), color = ink, fontSize = titleSize,
                    lineHeight = titleSize * 1.15f, fontWeight = FontWeight.Bold, textAlign = align,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(info.displayArtist, Modifier.fillMaxWidth(), color = if (minimal) accent else muted,
                    fontSize = 13.sp, lineHeight = 16.sp, textAlign = align,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        @Composable
        fun controls() {
            TransportControls(info, ink, accent, onPlayPause, onPrevious, onNext, expanded)
        }

        @Composable
        fun progress() {
            if (info.hasValidProgress) MediaProgressRow(info, ink, muted, accent, onSeek)
        }

        val stackArt = !minimal && maxHeight >= artSize + 150.dp
        val gap = if (maxHeight >= 164.dp) 10.dp else 3.dp
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(gap), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    artwork()
                    metadata(Modifier.weight(1f))
                    if (horizontal) controls()
                }
                if (!horizontal) controls()
                progress()
            }
        } else if (!minimal && horizontal) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                artwork()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(gap),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    metadata()
                    progress()
                    controls()
                }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(gap)) {
                if (stackArt) artwork()
                metadata()
                progress()
                controls()
            }
        }
    }
}
