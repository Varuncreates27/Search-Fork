package com.search.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.model.BrowserState
import com.search.browser.model.Tab

private val VIDEO_SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 2.5f)

fun formatSpeed(speed: Float): String = when (speed) {
    0.5f -> "0.5×"
    0.75f -> "0.75×"
    1f -> "1×"
    1.25f -> "1.25×"
    1.5f -> "1.5×"
    2f -> "2×"
    2.5f -> "2.5×"
    else -> "${speed}×"
}

/**
 * Universal Video Assistant panel for all HTML5 web videos:
 * - Transport: -10s, Play/Pause, +10s, Mute, Fullscreen
 * - Speed selector: 0.5x to 2.5x
 * - Background audio playback quick toggle
 */
@Composable
fun VideoAssistantPanel(
    browser: BrowserState,
    tab: Tab,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSearchPalette.current
    val isPlaying = tab.isPlayingMedia || tab.isPlayingVideo
    val chipBg = palette.ink.copy(alpha = if (palette.isDark) 0.12f else 0.075f)

    Column(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .widthIn(max = 370.dp)
            .fillMaxWidth()
            .shadow(20.dp, RoundedCornerShape(22.dp), ambientColor = palette.ink.copy(alpha = 0.18f))
            .liquidGlass(palette, RoundedCornerShape(22.dp), strongTint = true)
            .clickable(enabled = false, onClick = {})
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header: title + Background Play pill + Close
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Video Assistant",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (browser.prefs.backgroundAudio) palette.ink else chipBg)
                    .clickable { browser.updateBackgroundAudio(!browser.prefs.backgroundAudio) }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (browser.prefs.backgroundAudio) "BG Play On" else "BG Play Off",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (browser.prefs.backgroundAudio) palette.ground else palette.muted
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(chipBg)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.ink, modifier = Modifier.size(14.dp))
            }
        }

        // Transport controls row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssistantChip("-10s", chipBg, palette.ink, Modifier.weight(1f)) {
                browser.seekVideo(tab, -10)
            }
            AssistantChip(
                label = if (isPlaying) "Pause" else "Play",
                bg = palette.ink,
                fg = palette.ground,
                modifier = Modifier.weight(1.15f)
            ) {
                browser.toggleVideoPlay(tab)
            }
            AssistantChip("+10s", chipBg, palette.ink, Modifier.weight(1f)) {
                browser.seekVideo(tab, 10)
            }
            AssistantChip(
                label = if (tab.videoMuted) "Unmute" else "Mute",
                bg = chipBg,
                fg = palette.ink,
                modifier = Modifier.weight(1.1f)
            ) {
                browser.toggleVideoMute(tab)
            }
            AssistantChip("Full", chipBg, palette.ink, Modifier.weight(0.95f)) {
                browser.toggleVideoFullscreen(tab)
                onDismiss()
            }
        }

        HorizontalDivider(color = palette.hairline.copy(alpha = 0.6f))

        // Speed selector row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Speed", fontSize = 12.sp, color = palette.muted, modifier = Modifier.padding(end = 2.dp))
            VIDEO_SPEEDS.forEach { spd ->
                val selected = tab.videoSpeed == spd
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) palette.ink else chipBg)
                        .clickable { browser.setVideoSpeed(tab, spd) }
                        .padding(horizontal = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formatSpeed(spd),
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) palette.ground else palette.ink
                    )
                }
            }
        }
    }
}

@Composable
private fun AssistantChip(
    label: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = fg, maxLines = 1)
    }
}
