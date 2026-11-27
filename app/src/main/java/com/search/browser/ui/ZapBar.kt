package com.search.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.model.BrowserState
import com.search.browser.model.ZappingState

/**
 * Port of Search-iOS ZapBar (Site.swift):
 * Floating bar while Hide Elements is active: shows outlined element label & size,
 * Wider, Narrower, Hide, Undo, and Done.
 */
@Composable
fun ZapBar(
    browser: BrowserState,
    zap: ZappingState,
    modifier: Modifier = Modifier
) {
    val palette = LocalSearchPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .shadow(16.dp, RoundedCornerShape(22.dp))
            .searchGlass(palette, RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = zap.label ?: "Tap anything on the page",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!zap.note.isNullOrBlank()) {
                    Text(
                        text = zap.note,
                        fontSize = 12.sp,
                        color = palette.muted
                    )
                }
            }
            if (zap.undoStack.isNotEmpty()) {
                ZapChip("Undo", enabled = true) { browser.zapUndo() }
                Spacer(Modifier.width(6.dp))
            }
            ZapChip("Done", enabled = true, emphasized = true) { browser.stopZap() }
        }

        if (zap.label != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ZapChip("Wider", enabled = zap.canWider, modifier = Modifier.weight(1f)) {
                    browser.zapWider()
                }
                ZapChip("Narrower", enabled = zap.canNarrower, modifier = Modifier.weight(1f)) {
                    browser.zapNarrower()
                }
                ZapChip("Hide", enabled = true, emphasized = true, modifier = Modifier.weight(1f)) {
                    browser.zapHide()
                }
            }
        }
    }
}

@Composable
private fun ZapChip(
    label: String,
    enabled: Boolean,
    emphasized: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalSearchPalette.current
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (emphasized) palette.ink else palette.wash)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = when {
                emphasized -> palette.ground
                enabled -> palette.ink
                else -> palette.faint
            }
        )
    }
}
