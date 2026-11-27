package com.search.browser.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.model.BrowserState
import com.search.browser.model.ZappingState

/**
 * Search v1.0.1 Liquid Glass Element Zapper Bar (modeled on ios-tour-v3):
 * Floating 3-piece glass trio: [↩ Undo]  [Tap what to hide]  [✓ Done],
 * with floating Wider / Narrower / Hide controls popping above when an element is targeted.
 */
@Composable
fun ZapBar(
    browser: BrowserState,
    zap: ZappingState,
    modifier: Modifier = Modifier
) {
    val palette = LocalSearchPalette.current
    val canUndo = zap.undoStack.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Floating element adjustment strip (appears only when an element is selected)
        AnimatedVisibility(
            visible = zap.label != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(14.dp, RoundedCornerShape(50), ambientColor = palette.ink.copy(alpha = 0.12f))
                    .searchGlass(palette, RoundedCornerShape(50))
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZapPillChip("Wider", enabled = zap.canWider, modifier = Modifier.weight(1f)) {
                    browser.zapWider()
                }
                ZapPillChip("Narrower", enabled = zap.canNarrower, modifier = Modifier.weight(1f)) {
                    browser.zapNarrower()
                }
                ZapPillChip("Hide", enabled = true, emphasized = true, modifier = Modifier.weight(1f)) {
                    browser.zapHide()
                }
            }
        }

        // Signature 3-piece Liquid Glass bottom trio: [↩]  [Tap what to hide]  [✓]
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left circular Undo button
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .shadow(10.dp, CircleShape, ambientColor = palette.ink.copy(alpha = 0.12f))
                    .searchGlass(palette, CircleShape)
                    .clickable(enabled = canUndo) { browser.zapUndo() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Undo",
                    tint = palette.ink,
                    modifier = Modifier
                        .size(19.dp)
                        .alpha(if (canUndo) 1f else 0.35f)
                )
            }

            // Center frosted glass status capsule
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .shadow(12.dp, RoundedCornerShape(50), ambientColor = palette.ink.copy(alpha = 0.12f))
                    .searchGlass(palette, RoundedCornerShape(50))
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                val prompt = when {
                    zap.label != null -> buildString {
                        append(zap.label)
                        if (!zap.note.isNullOrBlank()) append(" · ${zap.note}")
                    }
                    zap.undoStack.isNotEmpty() -> "Tap what to hide (${zap.undoStack.size} hidden)"
                    else -> "Tap what to hide"
                }
                Text(
                    text = prompt,
                    fontSize = 14.5.sp,
                    fontWeight = if (zap.label != null) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (zap.label != null) palette.ink else palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Right circular Done (✓) button
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .shadow(10.dp, CircleShape, ambientColor = palette.ink.copy(alpha = 0.12f))
                    .searchGlass(palette, CircleShape)
                    .clickable { browser.stopZap() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Done",
                    tint = palette.ink,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ZapPillChip(
    label: String,
    enabled: Boolean,
    emphasized: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalSearchPalette.current
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(50))
            .background(if (emphasized) palette.ink else palette.wash)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = when {
                emphasized -> palette.ground
                enabled -> palette.ink
                else -> palette.faint
            }
        )
    }
}
