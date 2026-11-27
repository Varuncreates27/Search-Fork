package com.search.browser.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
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
 * Port of Search-iOS Pill.swift:
 * - Unfolded: [Back]  [Address Pill]  [Tabs]
 * - Folded while scrolling: compact, adaptive-width capsule hugging the current domain
 *   (e.g. "google.com" takes compact space, longer domains size proportionally) with zero text distortion.
 * - Tap Pill: open AddressField (or unfold if folded)
 * - Long-press Pill: HoldMenu
 * - Drag Pill sideways: walk tabs (past last -> New tab)
 * - Swipe Pill up: open TabsSheet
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

    val canGoBackOrClose = tab.canGoBack || (browser.prefs.swipeBackCloses && tab.openerTabId != null && !tab.isPinned)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedContent(
            targetState = folded,
            transitionSpec = {
                (fadeIn(tween(150, easing = FastOutSlowInEasing)) +
                    scaleIn(spring(Spring.DampingRatioNoBouncy, 520f), initialScale = 0.92f))
                    .togetherWith(
                        fadeOut(tween(110, easing = FastOutSlowInEasing)) +
                            scaleOut(tween(110), targetScale = 0.94f)
                    )
            },
            contentAlignment = Alignment.BottomCenter,
            label = "pillMode"
        ) { isFolded ->
            if (isFolded) {
                // Compact adaptive-width folded capsule hugging the current website's domain
                Box(
                    modifier = Modifier
                        .wrapContentWidth()
                        .widthIn(min = 84.dp, max = 230.dp)
                        .height(32.dp)
                        .shadow(6.dp, RoundedCornerShape(50), ambientColor = palette.ink.copy(alpha = 0.12f))
                        .searchGlass(palette, RoundedCornerShape(50))
                        .combinedClickable(
                            onClick = { browser.unfoldPill() },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                browser.unfoldPill()
                                browser.holding = true
                            }
                        )
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!tab.isBlank && tab.icon != null) {
                            TabMark(icon = tab.icon, letter = tab.letter, size = 13.dp)
                        }
                        Text(
                            text = tab.short,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                // Full unfolded bottom bar: [Back] [Adaptive/Expanded Pill] [Tabs]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    // Back button
                    Box(
                        modifier = Modifier
                            .size(Metrics.pill)
                            .shadow(6.dp, CircleShape, ambientColor = palette.ink.copy(alpha = 0.08f))
                            .searchGlass(palette, CircleShape)
                            .combinedClickable(
                                enabled = canGoBackOrClose,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    browser.navigateBackOrCloseChild(tab)
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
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

                    Spacer(modifier = Modifier.width(8.dp))

                    // Center Address Pill (crisp 1:1 proportions, GPU drag translation)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(Metrics.pill)
                            .graphicsLayer {
                                translationX = smoothDragX
                                translationY = smoothDragY
                            }
                            .shadow(8.dp, RoundedCornerShape(50), ambientColor = palette.ink.copy(alpha = 0.1f))
                            .searchGlass(palette, RoundedCornerShape(50))
                            .pointerInput(tab.id) {
                                var axis = 0
                                detectDragGestures(
                                    onDragStart = {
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
                                            browser.showingTabs = true
                                        }
                                        rawDragX = 0f
                                        rawDragY = 0f
                                        walkHeading = null
                                        axis = 0
                                    },
                                    onDragCancel = {
                                        dragging = false
                                        rawDragX = 0f
                                        rawDragY = 0f
                                        walkHeading = null
                                        axis = 0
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
                                onClick = { browser.startEditing() },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    browser.holding = true
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (walkHeading == null) {
                                if (tab.isPrivate) {
                                    Icon(
                                        imageVector = SearchIcons.PrivateEye,
                                        contentDescription = "Private",
                                        tint = palette.muted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                if (!tab.isBlank) {
                                    if (tab.loading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(13.dp),
                                            strokeWidth = 1.6.dp,
                                            color = palette.muted
                                        )
                                    } else {
                                        TabMark(icon = tab.icon, letter = tab.letter, size = 16.dp)
                                    }
                                    Spacer(modifier = Modifier.width(7.dp))
                                }
                                if (Address.isHttp(tab.address)) {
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
                        if (tab.loading && tab.progress > 0f && tab.progress < 1f) {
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

                    Spacer(modifier = Modifier.width(8.dp))

                    // Tabs button
                    Box(
                        modifier = Modifier
                            .size(Metrics.pill)
                            .shadow(6.dp, CircleShape, ambientColor = palette.ink.copy(alpha = 0.08f))
                            .searchGlass(palette, CircleShape)
                            .combinedClickable(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
}
