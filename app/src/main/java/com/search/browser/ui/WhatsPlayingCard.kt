package com.search.browser.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.model.Tab

/**
 * Compact visual primitives for Sidebar "What's Playing" rows:
 * rounded artwork thumbnail, animated 4-bar equalizer, and clean outlined play triangle.
 */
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
            tab.icon != null && !tab.icon!!.isRecycled -> {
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

@Composable
fun LiveEqualizerBars(color: Color, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "eq")
    val b1 by inf.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(tween(460, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b1"
    )
    val b2 by inf.animateFloat(
        initialValue = 0.90f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(380, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b2"
    )
    val b3 by inf.animateFloat(
        initialValue = 0.42f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b3"
    )
    val b4 by inf.animateFloat(
        initialValue = 0.72f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b4"
    )
    Canvas(modifier = modifier) {
        val bars = floatArrayOf(b1, b2, b3, b4)
        val count = bars.size
        val barW = size.width / (count * 1.9f)
        val gap = (size.width - barW * count) / (count - 1).coerceAtLeast(1)
        val r = CornerRadius(barW / 2f, barW / 2f)
        for (i in 0 until count) {
            val h = (size.height * bars[i]).coerceAtLeast(barW)
            val x = i * (barW + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(x, size.height - h),
                size = Size(barW, h),
                cornerRadius = r
            )
        }
    }
}

@Composable
fun OutlinedPlayTriangle(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val p = Path().apply {
            moveTo(size.width * 0.22f, size.height * 0.14f)
            lineTo(size.width * 0.86f, size.height * 0.50f)
            lineTo(size.width * 0.22f, size.height * 0.86f)
            close()
        }
        drawPath(
            path = p,
            color = color,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
