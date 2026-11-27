package com.search.browser.ui

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.search.browser.model.BrowserState
import com.search.browser.model.Tab
import com.search.browser.web.MediaTracker
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * In-app Floating Video PiP ("Leave the tab. The video follows — right inside Search.")
 * Stays strictly inside the browser (never pops outside onto the launcher), keeps playback
 * running seamlessly across WebView reparenting, and provides crisp icon-based controls.
 */
@Composable
fun FloatingVideoOverlay(
    browser: BrowserState,
    tab: Tab,
    modifier: Modifier = Modifier
) {
    val palette = LocalSearchPalette.current
    val wv = tab.webView ?: return

    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var showControls by remember { mutableStateOf(true) }

    // Keep playback running cleanly after WebView reparenting (re-applies PiP CSS + play guard)
    LaunchedEffect(tab.id) {
        tab.isPlayingMedia = true
        tab.isPlayingVideo = true
        wv.onResume()
        wv.resumeTimers()
        wv.evaluateJavascript(MediaTracker.ENTER_PIP_VIEW_SCRIPT, null)
        delay(220L)
        wv.onResume()
        wv.resumeTimers()
        wv.evaluateJavascript(MediaTracker.ENTER_PIP_VIEW_SCRIPT, null)
        delay(480L)
        wv.onResume()
        wv.evaluateJavascript(MediaTracker.ENTER_PIP_VIEW_SCRIPT, null)
    }

    Box(
        modifier = modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .width(248.dp)
            .height(140.dp)
            .shadow(18.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black)
            .border(1.dp, palette.hairline, RoundedCornerShape(18.dp))
            .pointerInput(tab.id) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX = (offsetX + dragAmount.x).coerceIn(-680f, 40f)
                    offsetY = (offsetY + dragAmount.y).coerceIn(-1200f, 40f)
                }
            }
    ) {
        // Live full-bleed video WebView
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    (wv.parent as? ViewGroup)?.removeView(wv)
                    addView(
                        wv,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                    wv.onResume()
                    wv.resumeTimers()
                    wv.evaluateJavascript(MediaTracker.ENTER_PIP_VIEW_SCRIPT, null)
                    wv.postDelayed({
                        wv.onResume()
                        wv.resumeTimers()
                        wv.evaluateJavascript(MediaTracker.ENTER_PIP_VIEW_SCRIPT, null)
                    }, 180L)
                }
            },
            update = { container ->
                if (wv.parent !== container) {
                    (wv.parent as? ViewGroup)?.removeView(wv)
                    container.removeAllViews()
                    container.addView(
                        wv,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                    wv.onResume()
                    wv.resumeTimers()
                    wv.evaluateJavascript(MediaTracker.ENTER_PIP_VIEW_SCRIPT, null)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Tap surface to toggle HUD cleanly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable { showControls = !showControls }
        )

        // Compact floating controls HUD
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.36f))
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top bar: title + Return to tab + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = tab.title.ifBlank { tab.short },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    MiniHudPill("↗") { browser.returnToFloatingVideo() }
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.62f))
                            .clickable { browser.closeFloatingVideo() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Close video",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                // Bottom playback bar: -10s / Icon Play-Pause button / +10s
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiniHudPill("-10") { browser.seekFloatingVideo(-10) }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.68f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                            .clickable { browser.toggleFloatingVideoPlay() },
                        contentAlignment = Alignment.Center
                    ) {
                        MiniPlayPauseGlyph(
                            isPlaying = tab.isPlayingMedia,
                            color = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    MiniHudPill("+10") { browser.seekFloatingVideo(10) }
                }
            }
        }
    }
}

@Composable
private fun MiniPlayPauseGlyph(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (isPlaying) {
            val barW = size.width * 0.28f
            val barH = size.height * 0.78f
            val top = (size.height - barH) / 2f
            val gap = size.width * 0.16f
            val left1 = (size.width - barW * 2 - gap) / 2f
            val r = CornerRadius(barW / 2f, barW / 2f)
            drawRoundRect(color = color, topLeft = Offset(left1, top), size = Size(barW, barH), cornerRadius = r)
            drawRoundRect(color = color, topLeft = Offset(left1 + barW + gap, top), size = Size(barW, barH), cornerRadius = r)
        } else {
            val p = Path().apply {
                moveTo(size.width * 0.24f, size.height * 0.14f)
                lineTo(size.width * 0.86f, size.height * 0.50f)
                lineTo(size.width * 0.24f, size.height * 0.86f)
                close()
            }
            drawPath(path = p, color = color)
        }
    }
}

@Composable
private fun MiniHudPill(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
    }
}
