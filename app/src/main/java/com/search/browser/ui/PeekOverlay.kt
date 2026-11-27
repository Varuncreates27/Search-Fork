package com.search.browser.ui

import android.view.ViewGroup
import android.widget.FrameLayout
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.search.browser.model.Address
import com.search.browser.model.BrowserState
import com.search.browser.model.PeekState

/**
 * "Peek at a link" modeled on render-peek-light:
 * Bright, airy vibrancy-blurred backdrop, clean [favicon] Title line above the live scrollable
 * preview card, and compact left-aligned floating glass 4-row menu beneath it.
 */
@Composable
fun PeekOverlay(
    browser: BrowserState,
    peek: PeekState
) {
    val palette = LocalSearchPalette.current
    val tab = peek.tab
    val wv = browser.ensureWebView(tab)
    val host = Address.host(tab.address ?: peek.url)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.ground.copy(alpha = if (palette.isDark) 0.44f else 0.56f))
            .clickable { browser.dropPeek() }
            .then(if (!browser.prefs.showStatusBar) Modifier.statusBarsPadding() else Modifier)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .clickable(enabled = false, onClick = {}),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Clean [favicon] Title header line above the preview card (matching render-peek-light)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { browser.keepPeek(behind = false) }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (tab.canGoBack) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .searchGlass(palette, CircleShape)
                            .clickable { wv.goBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            SearchIcons.ChevronLeft,
                            contentDescription = "Back",
                            tint = palette.ink,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                if (tab.loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 1.6.dp,
                        color = palette.muted
                    )
                } else {
                    TabMark(icon = tab.icon, letter = tab.letter, size = 16.dp)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = tab.title.ifBlank { host.ifBlank { "Peek" } },
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .searchGlass(palette, CircleShape)
                        .clickable { browser.dropPeek() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close Peek",
                        tint = palette.ink,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // Rounded live scrollable preview card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .shadow(22.dp, RoundedCornerShape(24.dp), ambientColor = palette.ink.copy(alpha = 0.16f))
                    .clip(RoundedCornerShape(24.dp))
                    .background(palette.ground)
                    .border(0.75.dp, palette.hairline, RoundedCornerShape(24.dp))
            ) {
                if (tab.loading) {
                    LinearProgressIndicator(
                        progress = { tab.progress.coerceIn(0.06f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = palette.ink,
                        trackColor = palette.wash
                    )
                }
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            (wv.parent as? ViewGroup)?.removeView(wv)
                            addView(
                                wv,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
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
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Left-aligned floating Liquid Glass 4-row action card (matching render-peek-light)
            Column(
                modifier = Modifier
                    .widthIn(min = 230.dp, max = 276.dp)
                    .shadow(18.dp, RoundedCornerShape(20.dp), ambientColor = palette.ink.copy(alpha = 0.14f))
                    .liquidGlass(palette, RoundedCornerShape(20.dp), strongTint = true)
            ) {
                PeekActionRow("Open in New Tab", Icons.Rounded.Add) {
                    browser.keepPeek(behind = false)
                }
                HorizontalDivider(color = palette.hairline.copy(alpha = 0.65f))
                PeekActionRow("Open Behind", SearchIcons.Tabs) {
                    browser.keepPeek(behind = true)
                }
                HorizontalDivider(color = palette.hairline.copy(alpha = 0.65f))
                PeekActionRow("Copy Link", SearchIcons.Link) {
                    browser.copyUrl(tab.address ?: peek.url)
                    browser.dropPeek()
                }
                HorizontalDivider(color = palette.hairline.copy(alpha = 0.65f))
                PeekActionRow("Share…", Icons.Rounded.Share) {
                    val u = tab.address ?: peek.url
                    browser.dropPeek()
                    browser.shareUrl(u)
                }
            }
        }
    }
}

@Composable
private fun PeekActionRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val palette = LocalSearchPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 14.5.sp, color = palette.ink, modifier = Modifier.weight(1f))
        Icon(icon, contentDescription = null, tint = palette.ink, modifier = Modifier.size(17.dp))
    }
}
