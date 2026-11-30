package com.search.browser.ui

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Clean, hardware-accelerated iOS 26 Vibrancy Liquid Glass Backdrop Blur engine (Android 12+ / API 31+),
 * with clean frosted fallback on Android 8–11.
 *
 * No muddy grey blur and no artificial top/bottom white gradient bands:
 * uses a crisp single-pass GPU Gaussian blur chained with chromatic vibrancy saturation,
 * uniform crystal-clear glass tinting, and a live progressive bottom edge blur strip.
 */
@Stable
class LiquidBackdropState(
    val sourceLayer: GraphicsLayer,
    val blurredLayer: GraphicsLayer
) {
    var sourcePositionInWindow by mutableStateOf(Offset.Zero)
    var hasCapturedFrame by mutableStateOf(false)
    var frameVersion by mutableIntStateOf(0)
}

val LocalLiquidBackdrop = compositionLocalOf<LiquidBackdropState?> { null }
val LocalGlassEnabled = compositionLocalOf { true }

@Composable
fun rememberLiquidBackdropState(): LiquidBackdropState {
    val source = rememberGraphicsLayer()
    val blurred = rememberGraphicsLayer()
    return remember(source, blurred) {
        LiquidBackdropState(sourceLayer = source, blurredLayer = blurred)
    }
}

/**
 * Subtle optical depth-of-field backdrop blur behind overlays (AddressField, HoldMenu, Sidebar).
 * Intentionally lighter (~6dp) than foreground Liquid Glass (18dp) so foreground glass panels pop
 * with crisp two-tier spatial contrast while the page gently fades behind them.
 */
@RequiresApi(Build.VERSION_CODES.S)
fun buildSubtleBackdropEffect(blurRadiusPx: Float): AndroidRenderEffect {
    val safeRadius = blurRadiusPx.coerceAtLeast(1f)
    return AndroidRenderEffect.createBlurEffect(
        safeRadius,
        safeRadius,
        Shader.TileMode.CLAMP
    )
}

/**
 * Android 12+ GPU RenderEffect chain:
 * Smooth Gaussian blur (TileMode.CLAMP to prevent edge artifacts) + subtle chromatic vibrancy boost
 * so page colors bloom cleanly through the glass without turning grey or washed out.
 */
@RequiresApi(Build.VERSION_CODES.S)
fun buildIos26VibrancyEffect(
    blurRadiusPx: Float,
    isDark: Boolean
): AndroidRenderEffect {
    val safeRadius = blurRadiusPx.coerceAtLeast(1f)
    val blur = AndroidRenderEffect.createBlurEffect(
        safeRadius,
        safeRadius,
        Shader.TileMode.CLAMP
    )

    val satMatrix = ColorMatrix().apply {
        setSaturation(if (isDark) 1.48f else 1.42f)
    }

    val toneMatrix = if (isDark) {
        ColorMatrix(
            floatArrayOf(
                0.94f, 0f, 0f, 0f, 2f,
                0f, 0.94f, 0f, 0f, 2f,
                0f, 0f, 0.94f, 0f, 3f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    } else {
        ColorMatrix(
            floatArrayOf(
                0.98f, 0f, 0f, 0f, 5f,
                0f, 0.98f, 0f, 0f, 5f,
                0f, 0f, 0.98f, 0f, 5f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }
    satMatrix.postConcat(toneMatrix)

    val vibrancy = AndroidRenderEffect.createColorFilterEffect(
        ColorMatrixColorFilter(satMatrix)
    )
    return AndroidRenderEffect.createChainEffect(vibrancy, blur)
}

/**
 * Marks a container (WebView host, StartPage, or Tabs grid) as the live backdrop source
 * for all floating Liquid Glass chrome and progressive edge blur rendered above it.
 */
fun Modifier.liquidBackdropSource(
    state: LiquidBackdropState,
    isDark: Boolean,
    blurRadius: Dp = 15.dp,
    refreshKey: Int = -1,
    backdropColor: Color = Color.Unspecified
): Modifier = composed {
    val glassEnabled = LocalGlassEnabled.current
    val density = LocalDensity.current
    val radiusPx = with(density) { blurRadius.toPx() }
    val composeEffect = remember(radiusPx, isDark, glassEnabled) {
        if (glassEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            buildIos26VibrancyEffect(radiusPx, isDark).asComposeRenderEffect()
        } else {
            null
        }
    }

    var lastBlurredFrame by remember { mutableIntStateOf(Int.MIN_VALUE) }
    var lastBlurredW by remember { mutableIntStateOf(0) }
    var lastBlurredH by remember { mutableIntStateOf(0) }
    var lastBlurredEffect by remember { mutableStateOf<androidx.compose.ui.graphics.RenderEffect?>(null) }
    var lastBlurredColor by remember { mutableStateOf(Color.Unspecified) }

    this
        .onGloballyPositioned { coords ->
            state.sourcePositionInWindow = coords.positionInWindow()
        }
        .drawWithContent {
            val frame = refreshKey
            if (composeEffect == null || size.width < 1f || size.height < 1f) {
                state.hasCapturedFrame = false
                drawContent()
                return@drawWithContent
            }
            val iw = size.width.toInt()
            val ih = size.height.toInt()
            val alwaysLive = frame < 0
            val inputsChanged = !state.hasCapturedFrame ||
                lastBlurredFrame != frame ||
                lastBlurredW != iw ||
                lastBlurredH != ih ||
                lastBlurredEffect !== composeEffect ||
                lastBlurredColor != backdropColor

            if (alwaysLive || inputsChanged) {
                state.sourceLayer.record {
                    if (backdropColor != Color.Unspecified) {
                        drawRect(color = backdropColor)
                    }
                    this@drawWithContent.drawContent()
                }
                drawLayer(state.sourceLayer)

                state.blurredLayer.renderEffect = composeEffect
                state.blurredLayer.record {
                    drawLayer(state.sourceLayer)
                }
                state.hasCapturedFrame = true
                lastBlurredFrame = frame
                lastBlurredW = iw
                lastBlurredH = ih
                lastBlurredEffect = composeEffect
                lastBlurredColor = backdropColor
                if (inputsChanged) {
                    state.frameVersion++
                }
            } else {
                // Skip redundant offscreen GPU blur pass on static idle frames
                drawContent()
            }
        }
}

/**
 * Uniform, crisp iOS 26 Vibrancy Liquid Glass surface (zero artificial white gradient bands).
 * Refracts the live blurred backdrop behind the element with a crystal-clear translucent frost
 * and a delicate 0.75dp hairline glass rim.
 */
fun Modifier.liquidGlass(
    palette: SearchPalette,
    shape: Shape,
    strongTint: Boolean = false
): Modifier = composed {
    val glassEnabled = LocalGlassEnabled.current
    val backdrop = LocalLiquidBackdrop.current
    val useRealBackdrop = glassEnabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        backdrop != null

    if (!glassEnabled) {
        return@composed this
            .clip(shape)
            .background(palette.ground, shape)
            .border(0.75.dp, palette.hairline, shape)
    }

    var myPos by remember { mutableStateOf(Offset.Zero) }

    // Clean, transparent iOS 26 Liquid Glass tint — carries active Space tint softly, never milky or banded
    val uniformTint = if (useRealBackdrop) {
        if (palette.isDark) {
            palette.ground.copy(alpha = if (strongTint) 0.62f else 0.46f)
        } else {
            palette.ground.copy(alpha = if (strongTint) 0.68f else 0.50f)
        }
    } else {
        if (palette.isDark) {
            palette.glassFill.copy(alpha = 0.86f)
        } else {
            palette.ground.copy(alpha = 0.90f)
        }
    }

    val rimColor = if (palette.isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.White.copy(alpha = 0.78f)
    }

    this
        .onGloballyPositioned { coords ->
            myPos = coords.positionInWindow()
        }
        .clip(shape)
        .drawBehind {
            if (useRealBackdrop && backdrop.hasCapturedFrame) {
                @Suppress("UNUSED_VARIABLE")
                val v = backdrop.frameVersion
                val dx = backdrop.sourcePositionInWindow.x - myPos.x
                val dy = backdrop.sourcePositionInWindow.y - myPos.y
                translate(left = dx, top = dy) {
                    drawLayer(backdrop.blurredLayer)
                }
            }
        }
        .background(uniformTint, shape)
        .border(width = 0.75.dp, color = rimColor, shape = shape)
}

/**
 * Live progressive edge blur along the bottom of the screen (behind & beneath the URL pill trio).
 * Smoothly feathers from 0% blur above the pill to 100% live GPU vibrancy blur at the bottom edge,
 * updating dynamically as the webpage scrolls underneath.
 */
@Composable
fun BottomProgressiveBlur(
    modifier: Modifier = Modifier,
    height: Dp = 96.dp
) {
    val palette = LocalSearchPalette.current
    val glassEnabled = LocalGlassEnabled.current
    val backdrop = LocalLiquidBackdrop.current
    if (!glassEnabled) return

    var myPos by remember { mutableStateOf(Offset.Zero) }
    val hasRealBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && backdrop != null

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .onGloballyPositioned { coords ->
                myPos = coords.positionInWindow()
            }
    ) {
        if (hasRealBlur && backdrop.hasCapturedFrame) {
            // Offscreen alpha-masked live blurred backdrop that smoothly ramps 0 -> 1 toward bottom edge
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            ) {
                @Suppress("UNUSED_VARIABLE")
                val v = backdrop.frameVersion
                val dx = backdrop.sourcePositionInWindow.x - myPos.x
                val dy = backdrop.sourcePositionInWindow.y - myPos.y
                translate(left = dx, top = dy) {
                    drawLayer(backdrop.blurredLayer)
                }
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.28f to Color.Black.copy(alpha = 0.35f),
                            0.62f to Color.Black.copy(alpha = 0.85f),
                            1.00f to Color.Black
                        )
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
        }

        // Whisper-soft ambient mist fade right behind the gesture zone so pill legibility stays effortless
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.50f to palette.ground.copy(alpha = if (palette.isDark) 0.12f else 0.12f),
                            1.00f to palette.ground.copy(alpha = if (palette.isDark) 0.34f else 0.32f)
                        )
                    )
                )
        )
    }
}

/**
 * In-window Liquid Glass Bottom Sheet replacing opaque Material3 ModalBottomSheet popups.
 * Renders inside LocalLiquidBackdrop so Downloads, Bookmarks, History, Settings, This Site,
 * and Style Editor all refract the live 18dp vibrancy-blurred webpage behind them with
 * swipe-down-to-dismiss, soft fade scrim, and crisp floating 28dp rounded glass corners.
 */
@Composable
fun LiquidGlassSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalSearchPalette.current
    val sheetShape = RoundedCornerShape(28.dp)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(palette.ground.copy(alpha = if (palette.isDark) 0.28f else 0.16f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        val maxSheetHeight = maxHeight * 0.84f

        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .shadow(24.dp, sheetShape, ambientColor = palette.ink.copy(alpha = 0.20f))
                .searchGlass(palette, sheetShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            // Swipe-down drag handle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(onDismiss) {
                        var totalDy = 0f
                        detectVerticalDragGestures(
                            onDragStart = { totalDy = 0f },
                            onVerticalDrag = { _, dy -> totalDy += dy },
                            onDragEnd = { if (totalDy > 64f) onDismiss() }
                        )
                    }
                    .padding(top = 10.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(palette.ink.copy(alpha = 0.28f))
                )
            }

            content()
        }
    }
}
