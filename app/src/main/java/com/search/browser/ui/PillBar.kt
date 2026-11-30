package com.search.browser.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.model.Address
import com.search.browser.model.BrowserState
import com.search.browser.model.Tab
import kotlin.math.abs

/**
 * Port of Search-iOS Pill.swift with unified, symmetrical smooth animations:
 * - Unfolded: [Back]  [Address Pill]  [Tabs]
 * - Folded while scrolling: compact domain-hugging capsule
 * - Smooth continuous interpolation in BOTH directions (Expanded <-> Compact) with zero jitter.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PillBar(
    browser: BrowserState,
    tab: Tab,
    modifier: Modifier = Modifier
) {
    val palette = LocalSearchPalette.current
    val haptic = LocalHapticFeedback.current
    val folded = browser.pillFolded

    var rawDragX by remember { mutableFloatStateOf(0f) }
    var rawDragY by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var walkHeading by remember { mutableStateOf<String?>(null) }

    val smoothDragX by animateFloatAsState(
        targetValue = if (dragging) rawDragX * 0.26f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 620f),
        label = "pillDragX"
    )
    val smoothDragY by animateFloatAsState(
        targetValue = if (dragging) (rawDragY * 0.22f).coerceAtMost(0f) else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 620f),
        label = "pillDragY"
    )

    // Unified symmetrical animation curve for BOTH Expanded -> Compact and Compact -> Expanded
    val animSpecFloat = tween<Float>(durationMillis = 240, easing = FastOutSlowInEasing)
    val animSpecDp = tween<androidx.compose.ui.unit.Dp>(durationMillis = 240, easing = FastOutSlowInEasing)

    val sideAlpha by animateFloatAsState(
        targetValue = if (folded) 0f else 1f,
        animationSpec = animSpecFloat,
        label = "pillSideAlpha"
    )
    val sideScale by animateFloatAsState(
        targetValue = if (folded) 0.55f else 1f,
        animationSpec = animSpecFloat,
        label = "pillSideScale"
    )
    val sideSize by animateDpAsState(
        targetValue = if (folded) 0.dp else 46.dp,
        animationSpec = animSpecDp,
        label = "pillSideSize"
    )
    val sideGap by animateDpAsState(
        targetValue = if (folded) 0.dp else 10.dp,
        animationSpec = animSpecDp,
        label = "pillSideGap"
    )
    val pillHeight by animateDpAsState(
        targetValue = if (folded) 28.dp else 46.dp,
        animationSpec = animSpecDp,
        label = "pillHeight"
    )
    val textScale by animateFloatAsState(
        targetValue = if (folded) 0.80f else 1f,
        animationSpec = animSpecFloat,
        label = "pillTextScale"
    )

    val canGoBackOrClose = tab.canGoBack || (browser.prefs.swipeBackCloses && tab.openerTabId != null && !tab.isPinned)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 18.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        val fullPillWidth = (maxWidth - 46.dp * 2 - 20.dp).coerceAtLeast(140.dp)
        // Tight ios-tour-v3 domain-hugging compact micro-capsule width (clean domain text only)
        val compactTargetWidth = (34.dp + (tab.short.length * 6.8f).dp).coerceIn(84.dp, minOf(196.dp, fullPillWidth))
        val pillWidth by animateDpAsState(
            targetValue = if (folded) compactTargetWidth else fullPillWidth,
            animationSpec = animSpecDp,
            label = "pillWidth"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            // Back button (smoothly collapses/expands symmetrically)
            if (sideSize > 1.dp) {
                Box(
                    modifier = Modifier
                        .size(sideSize)
                        .graphicsLayer {
                            alpha = sideAlpha
                            scaleX = sideScale
                            scaleY = sideScale
                        }
                        .shadow(6.dp * sideAlpha, CircleShape, ambientColor = palette.ink.copy(alpha = 0.08f))
                        .searchGlass(palette, CircleShape)
                        .combinedClickable(
                            enabled = !folded && canGoBackOrClose,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                browser.navigateBackOrCloseChild(tab)
                                browser.scheduleAutoFoldPill(2500L)
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                browser.cancelAutoFoldPill()
                                browser.holding = true
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SearchIcons.ChevronLeft,
                        contentDescription = "Back",
                        tint = palette.ink.copy(alpha = if (canGoBackOrClose) 1f else 0.32f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            if (sideGap > 0.5.dp) {
                Spacer(modifier = Modifier.width(sideGap))
            }

            // Center Address Pill (continuous width & height interpolation in both directions)
            Box(
                modifier = Modifier
                    .width(pillWidth)
                    .height(pillHeight)
                    .graphicsLayer {
                        translationX = smoothDragX
                        translationY = smoothDragY
                    }
                    .shadow(if (folded) 6.dp else 8.dp, RoundedCornerShape(50), ambientColor = palette.ink.copy(alpha = 0.10f))
                    .searchGlass(palette, RoundedCornerShape(50))
                    .pointerInput(tab.id, folded) {
                        if (folded) return@pointerInput
                        var axis = 0
                        detectDragGestures(
                            onDragStart = {
                                browser.cancelAutoFoldPill()
                                axis = 0
                                rawDragX = 0f
                                rawDragY = 0f
                                dragging = true
                                walkHeading = null
                            },
                            onDragEnd = {
                                dragging = false
                                if (axis == 1) {
                                    if (rawDragX < -90f) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        browser.walkBy(+1)
                                    } else if (rawDragX > 90f) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        browser.walkBy(-1)
                                    }
                                } else if (axis == 2 && rawDragY < -70f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    browser.active?.captureSnapshot(force = true)
                                    browser.showingTabs = true
                                }
                                rawDragX = 0f
                                rawDragY = 0f
                                walkHeading = null
                                axis = 0
                                if (!browser.pillFolded && !browser.showingTabs) {
                                    browser.scheduleAutoFoldPill(2500L)
                                }
                            },
                            onDragCancel = {
                                dragging = false
                                rawDragX = 0f
                                rawDragY = 0f
                                walkHeading = null
                                axis = 0
                                if (!browser.pillFolded) {
                                    browser.scheduleAutoFoldPill(2500L)
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                rawDragX += dragAmount.x
                                rawDragY += dragAmount.y
                                if (axis == 0 && (abs(rawDragX) > 10f || abs(rawDragY) > 10f)) {
                                    axis = if (abs(rawDragX) > abs(rawDragY)) 1 else if (rawDragY < 0f) 2 else -1
                                }
                                if (axis == 1) {
                                    walkHeading = when {
                                        rawDragX < -90f -> browser.neighbour(+1)?.short ?: "New tab"
                                        rawDragX > 90f -> browser.neighbour(-1)?.short
                                        else -> null
                                    }
                                }
                            }
                        )
                    }
                    .combinedClickable(
                        onClick = {
                            if (folded) browser.unfoldPill() else browser.startEditing()
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (folded) browser.unfoldPill(autoFold = false) else browser.cancelAutoFoldPill()
                            browser.holding = true
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .graphicsLayer {
                            scaleX = textScale
                            scaleY = textScale
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (walkHeading == null) {
                        if (tab.isPrivate && !folded) {
                            Icon(
                                imageVector = SearchIcons.PrivateEye,
                                contentDescription = "Private",
                                tint = palette.muted,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        if (!tab.isBlank && !folded) {
                            if (tab.loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 1.6.dp,
                                    color = palette.muted
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                            } else {
                                TabMark(icon = tab.icon, letter = tab.letter, size = 15.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                        }
                        if (!folded && Address.isHttp(tab.address)) {
                            Text(
                                text = "Not secure",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.muted
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                    }

                    Text(
                        text = walkHeading ?: tab.short,
                        fontSize = 15.sp,
                        fontWeight = if (tab.isBlank && walkHeading == null) FontWeight.Normal else FontWeight.Medium,
                        color = if (tab.isBlank && walkHeading == null) palette.muted else palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Bottom-edge loading hairline inside the capsule
                if (!folded && tab.loading && tab.progress > 0f && tab.progress < 1f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(tab.progress.coerceIn(0.05f, 1f))
                            .height(2.dp)
                            .clip(RoundedCornerShape(bottomStart = 50.dp, bottomEnd = 50.dp))
                            .background(palette.ink.copy(alpha = 0.45f))
                    )
                }
            }

            if (sideGap > 0.5.dp) {
                Spacer(modifier = Modifier.width(sideGap))
            }

            // Tabs button (smoothly collapses/expands symmetrically)
            if (sideSize > 1.dp) {
                Box(
                    modifier = Modifier
                        .size(sideSize)
                        .graphicsLayer {
                            alpha = sideAlpha
                            scaleX = sideScale
                            scaleY = sideScale
                        }
                        .shadow(6.dp * sideAlpha, CircleShape, ambientColor = palette.ink.copy(alpha = 0.08f))
                        .searchGlass(palette, CircleShape)
                        .combinedClickable(
                            enabled = !folded,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                browser.active?.captureSnapshot(force = true)
                                browser.showingTabs = true
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                browser.newTab(isPrivate = tab.isPrivate, openField = true)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SearchIcons.Tabs,
                        contentDescription = "Tabs (${browser.visibleCount})",
                        tint = palette.ink,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
