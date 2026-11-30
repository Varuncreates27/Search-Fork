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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
 * Minimal floating "Peek at a link" preview:
 * Compact centered card with generous breathing room from the top bar,
 * clean [favicon] Title bar sitting directly over the smaller preview,
 * and a sleek floating action menu beneath it (including Open in Group).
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
    val curGroup = browser.active?.groupId?.let { gid -> browser.tabGroups.firstOrNull { it.id == gid } }
    val spaceGroups = browser.tabGroups.filter { g ->
        g.spaceId == browser.activeSpaceId && browser.tabs.any { it.groupId == g.id }
    }
    var pickingGroup by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.ground.copy(alpha = if (palette.isDark) 0.44f else 0.56f))
            .clickable { browser.dropPeek() }
            .windowInsetsPadding(
                WindowInsets.statusBars
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .clickable(enabled = false, onClick = {}),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Minimal [favicon] Title header resting neatly right above the preview card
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
                            .size(24.dp)
                            .clip(CircleShape)
                            .searchGlass(palette, CircleShape)
                            .clickable { wv.goBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            SearchIcons.ChevronLeft,
                            contentDescription = "Back",
                            tint = palette.ink,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Spacer(Modifier.width(7.dp))
                }
                if (tab.loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 1.6.dp,
                        color = palette.muted
                    )
                } else {
                    TabMark(icon = tab.icon, letter = tab.letter, size = 15.dp)
                }
                Spacer(Modifier.width(7.dp))
                Text(
                    text = tab.title.ifBlank { host.ifBlank { "Peek" } },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(7.dp))
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .searchGlass(palette, CircleShape)
                        .clickable { browser.dropPeek() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close Peek",
                        tint = palette.ink,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            // Compact, minimal floating scrollable preview card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.52f)
                    .heightIn(min = 250.dp, max = 420.dp)
                    .shadow(20.dp, RoundedCornerShape(22.dp), ambientColor = palette.ink.copy(alpha = 0.16f))
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.ground)
                    .border(0.75.dp, palette.hairline, RoundedCornerShape(22.dp))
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

            // Compact left-aligned floating Liquid Glass action card
            Column(
                modifier = Modifier
                    .widthIn(min = 216.dp, max = 256.dp)
                    .shadow(16.dp, RoundedCornerShape(18.dp), ambientColor = palette.ink.copy(alpha = 0.14f))
                    .liquidGlass(palette, RoundedCornerShape(18.dp), strongTint = true)
            ) {
                if (pickingGroup) {
                    PeekActionRow("Back", SearchIcons.ChevronLeft) {
                        pickingGroup = false
                    }
                    HorizontalDivider(color = palette.hairline.copy(alpha = 0.65f))
                    PeekActionRow("New Group (${browser.nextDefaultGroupName()})", Icons.Rounded.Add) {
                        browser.keepPeekInGroup(null, forceNew = true)
                    }
                    spaceGroups.take(4).forEach { g ->
                        HorizontalDivider(color = palette.hairline.copy(alpha = 0.65f))
                        PeekActionRow(g.name, SearchIcons.Deck) {
                            browser.keepPeekInGroup(g.id)
                        }
                    }
                } else {
                    PeekActionRow("Open in New Tab", Icons.Rounded.Add) {
                        browser.keepPeek(behind = false)
                    }
                    if (!tab.isPrivate) {
                        HorizontalDivider(color = palette.hairline.copy(alpha = 0.65f))
                        val groupLabel = if (curGroup != null) "Open in \"${curGroup.name}\"" else "Open in Group"
                        PeekActionRow(groupLabel, SearchIcons.Deck) {
                            when {
                                curGroup != null -> browser.keepPeekInGroup(curGroup.id)
                                spaceGroups.isNotEmpty() -> pickingGroup = true
                                else -> browser.keepPeekInGroup(null, forceNew = true)
                            }
                        }
                    }
                    HorizontalDivider(color = palette.hairline.copy(alpha = 0.65f))
                    PeekActionRow("Open Behind", SearchIcons.Tabs) {
                        browser.keepPeek(behind = true)
                    }
                    HorizontalDivider(color = palette.hairline.copy(alpha = 0.65f))
                    PeekActionRow("Queue Link", SearchIcons.Reader) {
                        browser.queuePeekLink()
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
            .height(39.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            color = palette.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Icon(icon, contentDescription = null, tint = palette.ink, modifier = Modifier.size(16.dp))
    }
}
