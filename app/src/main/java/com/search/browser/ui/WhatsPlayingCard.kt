package com.search.browser.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.model.Address
import com.search.browser.model.BrowserState
import com.search.browser.model.Tab

/**
 * "What's playing — Sound in other tabs, in one place."
 * Floating card matching Search's clean aesthetic: rounded thumbnails, title + host · Space name
 * (or "Paused"), animated live equalizer bars when playing, and crisp play triangle when paused.
 */
@Composable
fun WhatsPlayingOverlay(browser: BrowserState) {
    val palette = LocalSearchPalette.current
    val mediaTabs = browser.whatsPlayingTabs
    val visible = browser.whatsPlayingExpanded && mediaTabs.isNotEmpty()

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.96f, animationSpec = tween(200, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.96f, animationSpec = tween(160))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.24f))
                .clickable { browser.whatsPlayingExpanded = false }
                .padding(horizontal = 18.dp, vertical = 64.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .shadow(22.dp, RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(palette.ground)
                    .border(0.75.dp, palette.hairline, RoundedCornerShape(24.dp))
                    .clickable(enabled = false, onClick = {})
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Subtle section header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "What's playing",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.muted,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${mediaTabs.size} ${if (mediaTabs.size == 1) "tab" else "tabs"}",
                        fontSize = 11.5.sp,
                        color = palette.muted
                    )
                }

                mediaTabs.forEach { tab ->
                    WhatsPlayingRow(
                        browser = browser,
                        tab = tab,
                        onJump = {
                            browser.whatsPlayingExpanded = false
                            browser.select(tab)
                        },
                        onTogglePlay = { browser.toggleWhatsPlaying(tab) },
                        onDismiss = {
                            browser.dismissWhatsPlaying(tab)
                            if (browser.whatsPlayingTabs.isEmpty()) {
                                browser.whatsPlayingExpanded = false
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WhatsPlayingRow(
    browser: BrowserState,
    tab: Tab,
    onJump: () -> Unit,
    onTogglePlay: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSearchPalette.current
    val host = Address.host(tab.address ?: "")
    val spaceName = browser.spaceNameFor(tab)
    val subtitle = if (tab.isPlayingMedia) {
        buildString {
            if (host.isNotBlank()) append(host)
            if (host.isNotBlank()) append(" · ")
            append("Space \"$spaceName\"")
        }
    } else {
        "Paused"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.wash.copy(alpha = 0.72f))
            .border(0.5.dp, palette.hairline.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .clickable(onClick = onJump)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Rounded thumbnail artwork (snapshot → favicon → clean monogram)
        MediaArtworkThumb(tab = tab, size = 44.dp)

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tab.title.ifBlank { tab.short },
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.width(8.dp))

        // Right control: Animated equalizer bars when playing, outlined Play triangle when paused
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .clickable(onClick = onTogglePlay),
            contentAlignment = Alignment.Center
        ) {
            if (tab.isPlayingMedia) {
                LiveEqualizerBars(color = palette.ink, modifier = Modifier.size(20.dp))
            } else {
                OutlinedPlayTriangle(color = palette.muted, modifier = Modifier.size(18.dp))
            }
        }

        // Subtle dismiss for paused tabs (or quick silence)
        if (!tab.isPlayingMedia) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = palette.muted.copy(alpha = 0.75f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun MediaArtworkThumb(tab: Tab, size: Dp) {
    val palette = LocalSearchPalette.current
    val radius = (size.value * 0.23f).dp
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(radius))
            .background(palette.ground)
            .border(0.5.dp, palette.hairline, RoundedCornerShape(radius)),
        contentAlignment = Alignment.Center
    ) {
        val snap = tab.snapshot
        when {
            snap != null && !snap.isRecycled -> {
                Image(
                    bitmap = snap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            tab.icon != null -> {
                Image(
                    bitmap = tab.icon!!.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(size * 0.56f)
                )
            }
            else -> {
                Text(
                    text = tab.letter,
                    fontSize = (size.value * 0.42f).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink
                )
            }
        }
    }
}

/**
 * Crisp 4-bar live equalizer matching Search's What's Playing indicator.
 */
@Composable
fun LiveEqualizerBars(color: Color, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "eq")
    val b1 by inf.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b1"
    )
    val b2 by inf.animateFloat(
        initialValue = 0.88f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b2"
    )
    val b3 by inf.animateFloat(
        initialValue = 0.40f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(380, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b3"
    )
    val b4 by inf.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.24f,
        animationSpec = infiniteRepeatable(tween(470, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b4"
    )

    Canvas(modifier = modifier) {
        val heights = listOf(b1, b2, b3, b4)
        val count = heights.size
        val barW = size.width * 0.14f
        val gap = (size.width - barW * count) / (count + 1)
        val maxH = size.height * 0.84f
        val bottomY = size.height * 0.92f
        heights.forEachIndexed { idx, frac ->
            val h = (maxH * frac).coerceAtLeast(barW)
            val left = gap + idx * (barW + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(left, bottomY - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

@Composable
fun OutlinedPlayTriangle(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val p = Path().apply {
            moveTo(size.width * 0.22f, size.height * 0.14f)
            lineTo(size.width * 0.84f, size.height * 0.50f)
            lineTo(size.width * 0.22f, size.height * 0.86f)
            close()
        }
        drawPath(
            path = p,
            color = color,
            style = Stroke(
                width = size.minDimension * 0.10f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}
