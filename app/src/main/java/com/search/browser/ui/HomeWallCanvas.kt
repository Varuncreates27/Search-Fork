package com.search.browser.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.search.browser.model.HomeWall
import java.io.File

/**
 * Port of Search macOS HomeTheme.swift + HomeWalls.swift:
 * Supports Plain, 7 calm scenic vector paintings, Solid Colour, and Your Own Picture.
 */
@Composable
fun HomeWallCanvas(
    wall: HomeWall,
    isDark: Boolean,
    solidColorArgb: Long = 0xFF1E293BL,
    customImagePath: String? = null,
    modifier: Modifier = Modifier
) {
    if (wall == HomeWall.PLAIN) return

    if (wall == HomeWall.SOLID) {
        Box(modifier = modifier.fillMaxSize().background(Color(solidColorArgb)))
        return
    }

    if (wall == HomeWall.CUSTOM && !customImagePath.isNullOrBlank()) {
        val bmp = remember(customImagePath) {
            try {
                val f = File(customImagePath)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
            } catch (_: Exception) {
                null
            }
        }
        if (bmp != null) {
            Box(modifier = modifier.fillMaxSize()) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (isDark) Color.Black.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.18f))
                )
            }
            return
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        fun poly(vararg pts: Pair<Float, Float>): Path = Path().apply {
            pts.forEachIndexed { i, (x, y) ->
                if (i == 0) moveTo(x * w, y * h) else lineTo(x * w, y * h)
            }
            close()
        }

        when (wall) {
            HomeWall.OPEN_ROAD -> {
                val sky = if (isDark) listOf(Color(0xFF1A2230), Color(0xFF2B3442)) else listOf(Color(0xFFE7EEF6), Color(0xFFF6EFE6))
                drawRect(Brush.verticalGradient(sky))
                drawCircle(if (isDark) Color(0x55FFD29D) else Color(0xAAFFE2B3), radius = w * 0.14f, center = Offset(w * 0.72f, h * 0.62f))
                drawPath(poly(0f to 0.74f, 0.25f to 0.67f, 0.55f to 0.71f, 0.85f to 0.65f, 1f to 0.72f, 1f to 1f, 0f to 1f),
                    color = if (isDark) Color(0xFF232C35) else Color(0xFFC8D3D8))
                drawPath(poly(0f to 0.80f, 0.4f to 0.76f, 0.75f to 0.79f, 1f to 0.76f, 1f to 1f, 0f to 1f),
                    color = if (isDark) Color(0xFF181F25) else Color(0xFF9EB0B8))
                drawPath(poly(0.46f to 0.77f, 0.54f to 0.77f, 0.70f to 1f, 0.30f to 1f),
                    color = if (isDark) Color(0xFF111519) else Color(0xFF5D6B73))
            }

            HomeWall.DESERT_HIGHWAY -> {
                val sky = if (isDark) listOf(Color(0xFF271B1E), Color(0xFF472C26)) else listOf(Color(0xFFF8E5D3), Color(0xFFF4CFAF))
                drawRect(Brush.verticalGradient(sky))
                drawCircle(if (isDark) Color(0x88FF9E66) else Color(0xCCFFF1D0), radius = w * 0.16f, center = Offset(w * 0.5f, h * 0.66f))
                drawPath(poly(0f to 0.72f, 0.18f to 0.64f, 0.32f to 0.64f, 0.42f to 0.73f, 0.68f to 0.70f, 0.80f to 0.61f, 0.92f to 0.61f, 1f to 0.72f, 1f to 1f, 0f to 1f),
                    color = if (isDark) Color(0xFF3A221D) else Color(0xFFD59B76))
                drawPath(poly(0f to 0.78f, 1f to 0.78f, 1f to 1f, 0f to 1f),
                    color = if (isDark) Color(0xFF231512) else Color(0xFFB87855))
            }

            HomeWall.COASTAL_CLIFFS -> {
                val sky = if (isDark) listOf(Color(0xFF15202B), Color(0xFF223442)) else listOf(Color(0xFFDCEBF2), Color(0xFFF3F7F8))
                drawRect(Brush.verticalGradient(sky))
                drawPath(poly(0f to 0.74f, 1f to 0.74f, 1f to 1f, 0f to 1f),
                    color = if (isDark) Color(0xFF1A3140) else Color(0xFF9AC0D1))
                drawPath(poly(0f to 0.62f, 0.22f to 0.65f, 0.34f to 0.78f, 0.28f to 1f, 0f to 1f),
                    color = if (isDark) Color(0xFF1F2A2E) else Color(0xFF6B858C))
                drawPath(poly(0.76f to 0.68f, 1f to 0.60f, 1f to 1f, 0.68f to 1f),
                    color = if (isDark) Color(0xFF161E22) else Color(0xFF536C73))
            }

            HomeWall.MOUNTAIN_LAKE -> {
                val sky = if (isDark) listOf(Color(0xFF141B26), Color(0xFF253244)) else listOf(Color(0xFFE1EBF5), Color(0xFFF2F5F8))
                drawRect(Brush.verticalGradient(sky))
                drawPath(poly(0f to 0.74f, 0.20f to 0.56f, 0.40f to 0.72f, 0.62f to 0.52f, 0.84f to 0.70f, 1f to 0.62f, 1f to 0.80f, 0f to 0.80f),
                    color = if (isDark) Color(0xFF2A394C) else Color(0xFFAEBFD1))
                drawPath(poly(0f to 0.78f, 0.30f to 0.66f, 0.55f to 0.77f, 0.80f to 0.64f, 1f to 0.76f, 1f to 0.84f, 0f to 0.84f),
                    color = if (isDark) Color(0xFF1D2836) else Color(0xFF7D95AB))
                drawRect(
                    brush = Brush.verticalGradient(
                        if (isDark) listOf(Color(0xFF16202C), Color(0xFF101720)) else listOf(Color(0xFFB9CEDE), Color(0xFF9AB4C8))
                    ),
                    topLeft = Offset(0f, h * 0.80f)
                )
            }

            HomeWall.NORTHERN_LIGHTS -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF0A111D), Color(0xFF132230))))
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color(0x4435E0A1), Color(0x33479BFF), Color.Transparent),
                        start = Offset(0f, h * 0.12f),
                        end = Offset(w, h * 0.65f)
                    )
                )
                drawPath(poly(0f to 0.78f, 0.25f to 0.70f, 0.55f to 0.77f, 0.82f to 0.68f, 1f to 0.76f, 1f to 1f, 0f to 1f),
                    color = Color(0xFF0D161E))
            }

            HomeWall.SATURN_RISE -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF0E0F19), Color(0xFF231E2E))))
                drawCircle(Color(0xFFE0C59B), radius = w * 0.22f, center = Offset(w * 0.74f, h * 0.64f))
                drawPath(poly(0f to 0.76f, 0.35f to 0.72f, 0.70f to 0.77f, 1f to 0.74f, 1f to 1f, 0f to 1f),
                    color = Color(0xFF15131E))
            }

            HomeWall.MONSOON_FOREST -> {
                val sky = if (isDark) listOf(Color(0xFF13201B), Color(0xFF1E322B)) else listOf(Color(0xFFDCEAE4), Color(0xFFEDF3F0))
                drawRect(Brush.verticalGradient(sky))
                drawPath(poly(0f to 0.68f, 0.28f to 0.63f, 0.62f to 0.69f, 1f to 0.62f, 1f to 1f, 0f to 1f),
                    color = if (isDark) Color(0xFF1C352C) else Color(0xFF9AC0B2))
                drawPath(poly(0f to 0.76f, 0.42f to 0.72f, 0.78f to 0.77f, 1f to 0.73f, 1f to 1f, 0f to 1f),
                    color = if (isDark) Color(0xFF12261F) else Color(0xFF6B9989))
            }

            HomeWall.PLAIN, HomeWall.SOLID, HomeWall.CUSTOM -> Unit
        }
    }
}
