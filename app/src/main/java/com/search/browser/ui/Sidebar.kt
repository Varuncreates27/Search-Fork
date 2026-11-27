package com.search.browser.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.model.BrowserState
import com.search.browser.model.Space

/**
 * Port of Search-iOS / macOS Sidebar:
 * - Full 264dp column OR sleek 58dp "Icons only" rail (toggleable in 1 tap or Settings)
 * - Inline "Space colour" 6-swatch picker ("A colour per space")
 * - Dimmed sleeping tabs with ☾ indicator & asleep count
 * - Pinned tiles with unread count badges
 */
@Composable
fun Sidebar(browser: BrowserState) {
    val palette = LocalSearchPalette.current
    val curSpace = browser.activeSpaceId
    val iconsOnly = browser.prefs.sidebarIconsOnly
    val pinned = browser.tabs.filter { it.isPinned && !it.isPrivate && it.spaceId == curSpace }
    val loose = browser.tabs.filter { !it.isPinned && it.isPrivate == browser.privateView && (browser.privateView || it.spaceId == curSpace) }
    val activeSpaceObj = browser.activeSpace
    var pickingSpaceColour by remember { mutableStateOf(false) }

    val targetWidth by animateDpAsState(
        targetValue = if (iconsOnly) Metrics.sidebarRailWidth else Metrics.sidebarWidth,
        animationSpec = spring(Spring.DampingRatioNoBouncy, 480f),
        label = "sidebarWidth"
    )

    val isFloatingOverlay = !browser.roomy
    val sidebarShape = if (isFloatingOverlay) {
        RoundedCornerShape(28.dp)
    } else {
        RoundedCornerShape(0.dp)
    }
    val activeTileBg = palette.ink.copy(alpha = if (palette.isDark) 0.14f else 0.09f)
    val idleTileBg = palette.ink.copy(alpha = if (palette.isDark) 0.07f else 0.045f)
    val spaceGlassWash = if (!browser.privateView && browser.prefs.spaceColourEnabled && activeSpaceObj.tint != null) {
        activeSpaceObj.tint!!.copy(alpha = if (palette.isDark) 0.10f else 0.11f)
    } else {
        Color.Transparent
    }

    // Floating phone sidebar is inset ~2cm from both top and bottom for effortless one-handed reach
    Box(
        modifier = Modifier
            .then(
                if (isFloatingOverlay) {
                    Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(start = 10.dp, top = 62.dp, bottom = 76.dp)
                } else {
                    Modifier.fillMaxHeight()
                }
            )
    ) {
    Row(
        modifier = Modifier
            .width(targetWidth)
            .fillMaxHeight()
            .then(
                if (isFloatingOverlay) {
                    Modifier.shadow(22.dp, sidebarShape, ambientColor = palette.ink.copy(alpha = 0.20f))
                } else {
                    Modifier
                }
            )
            .searchGlass(palette, sidebarShape)
            .background(spaceGlassWash, sidebarShape)
    ) {
        if (iconsOnly) {
            // Sleek Icons-only vertical rail (matching searchbrowser.app "Icons only")
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(if (!isFloatingOverlay) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SidebarIconButton(SearchIcons.Sidebar, "Expand Sidebar") {
                    browser.prefs.updateSidebarIconsOnly(false)
                }

                // Compact Back / Forward / Reload navigation stack
                val curTab = browser.active
                SidebarSmallIconButton(SearchIcons.ChevronLeft, "Back", enabled = curTab?.canGoBack == true) {
                    curTab?.back()
                }
                SidebarSmallIconButton(SearchIcons.ChevronRight, "Forward", enabled = curTab?.canGoForward == true) {
                    curTab?.forward()
                }
                SidebarSmallIconButton(Icons.Rounded.Refresh, "Reload", enabled = curTab != null && !curTab.isBlank) {
                    curTab?.reload()
                }

                Box(modifier = Modifier.width(24.dp).height(0.75.dp).background(palette.hairline))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!browser.privateView) {
                        pinned.forEach { tab ->
                            val live = tab.id == browser.activeId
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .alpha(if (tab.isAsleep && !live) 0.45f else 1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (live) activeTileBg else idleTileBg)
                                    .border(
                                        if (live) 1.dp else 0.dp,
                                        if (live) palette.ink.copy(alpha = 0.25f) else Color.Transparent,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { browser.select(tab) },
                                contentAlignment = Alignment.Center
                            ) {
                                TabMark(icon = tab.icon, letter = tab.letter, size = 22.dp)
                            }
                        }
                    }

                    loose.forEach { tab ->
                        val live = tab.id == browser.activeId
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .alpha(if (tab.isAsleep && !live) 0.45f else 1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (live) activeTileBg else Color.Transparent)
                                .border(
                                    if (live) 1.dp else 0.dp,
                                    if (live) palette.hairline else Color.Transparent,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { browser.select(tab) },
                            contentAlignment = Alignment.Center
                        ) {
                            TabMark(icon = tab.icon, letter = tab.letter, size = 24.dp)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(idleTileBg)
                            .clickable { browser.newTab(isPrivate = browser.privateView, openField = true) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "New tab", tint = palette.muted, modifier = Modifier.size(18.dp))
                    }
                }

                // Bottom rail actions
                SidebarIconButton(SearchIcons.Bookmark, "Bookmarks") {
                    browser.phoneSidebarOpen = false
                    browser.bookmarksOpen = true
                }
                SidebarIconButton(Icons.Rounded.Settings, "Settings") {
                    browser.phoneSidebarOpen = false
                    browser.settingsOpen = true
                }
                if (!browser.privateView && browser.spaces.size > 1) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        browser.spaces.forEach { sp ->
                            val active = sp.id == curSpace
                            val c = sp.tint ?: palette.muted
                            Box(
                                modifier = Modifier
                                    .size(if (active) 10.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(c.copy(alpha = if (active) 1f else 0.45f))
                                    .clickable { browser.selectSpace(sp) }
                            )
                        }
                    }
                }
            }
        } else {
            // Full 264dp sidebar
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(if (!isFloatingOverlay) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
                    .padding(vertical = if (isFloatingOverlay) 6.dp else 0.dp)
            ) {
                // Header: Fold Sidebar + Icons-Only toggle + Private toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SidebarIconButton(SearchIcons.Sidebar, "Fold Sidebar") {
                        if (browser.roomy) browser.prefs.updateSidebar(false)
                        else browser.phoneSidebarOpen = false
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { browser.prefs.updateSidebarIconsOnly(true) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text("Icons only", fontSize = 11.5.sp, color = palette.muted)
                    }
                    Spacer(Modifier.weight(1f))
                    SidebarIconButton(
                        icon = if (browser.privateView) SearchIcons.Eye else SearchIcons.PrivateEye,
                        description = if (browser.privateView) "Tabs" else "Private"
                    ) {
                        browser.privateView = !browser.privateView
                    }
                }

                // Scrollable pins + tabs + New tab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (!browser.privateView && pinned.isNotEmpty()) {
                        pinned.chunked(4).forEach { rowPins ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowPins.forEach { tab ->
                                    val live = tab.id == browser.activeId
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .alpha(if (tab.isAsleep && !live) 0.48f else 1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (live) activeTileBg else idleTileBg)
                                            .border(
                                                if (live) 1.dp else 0.dp,
                                                if (live) palette.hairline else Color.Transparent,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable { browser.select(tab) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        TabMark(icon = tab.icon, letter = tab.letter, size = 24.dp)
                                        tab.unread?.let { badge ->
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(3.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(Color(0xFFD94040))
                                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                            ) {
                                                Text(badge, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }
                                    }
                                }
                                if (pinned.size < 3) {
                                    repeat(3 - rowPins.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }

                    loose.forEach { tab ->
                        val live = tab.id == browser.activeId
                        val asleep = tab.isAsleep && !live
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .alpha(if (asleep) 0.48f else 1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (live) activeTileBg else Color.Transparent)
                                .clickable { browser.select(tab) }
                                .padding(start = 10.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TabMark(icon = tab.icon, letter = tab.letter, size = 22.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = tab.title.ifBlank { tab.short },
                                fontSize = 14.sp,
                                fontWeight = if (live) FontWeight.Medium else FontWeight.Normal,
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (asleep) {
                                Text("☾", fontSize = 11.sp, color = palette.muted, modifier = Modifier.padding(end = 4.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable { browser.close(tab) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = palette.muted,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    // New tab row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { browser.newTab(isPrivate = browser.privateView, openField = true) }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.muted, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (browser.privateView) "New private tab" else "New tab",
                            fontSize = 14.5.sp,
                            color = palette.muted
                        )
                    }
                }

                // Inline Space colour picker (matching searchbrowser.app "Pick the colour")
                if (pickingSpaceColour && !browser.privateView) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.ground)
                            .border(0.75.dp, palette.hairline, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Space colour · ${activeSpaceObj.name}", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = palette.muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Space.COLOURS.forEachIndexed { idx, c ->
                                val selected = activeSpaceObj.colourIndex == idx
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                        .border(
                                            width = if (selected) 2.dp else 0.75.dp,
                                            color = if (selected) palette.ink else palette.hairline,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            browser.updateSpaceColour(activeSpaceObj.id, idx)
                                            pickingSpaceColour = false
                                        }
                                )
                            }
                        }
                    }
                }

                // Footer: Bookmarks, History, Downloads, Settings + Space dots & colour dot
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SidebarIconButton(SearchIcons.Bookmark, "Bookmarks") {
                        browser.phoneSidebarOpen = false
                        browser.bookmarksOpen = true
                    }
                    SidebarIconButton(SearchIcons.ListLines, "History") {
                        browser.phoneSidebarOpen = false
                        browser.historyOpen = true
                    }
                    SidebarIconButton(SearchIcons.Download, "Downloads") {
                        browser.phoneSidebarOpen = false
                        browser.downloadsOpen = true
                    }
                    SidebarIconButton(Icons.Rounded.Settings, "Settings") {
                        browser.phoneSidebarOpen = false
                        browser.settingsOpen = true
                    }
                    Spacer(Modifier.weight(1f))
                    if (!browser.privateView) {
                        browser.spaces.forEach { sp ->
                            val active = sp.id == curSpace
                            val c = sp.tint ?: palette.muted
                            Box(
                                modifier = Modifier
                                    .size(if (active) 14.dp else 10.dp)
                                    .clip(CircleShape)
                                    .background(c.copy(alpha = if (active) 1f else 0.45f))
                                    .border(
                                        width = if (active) 1.5.dp else 0.dp,
                                        color = if (active) palette.ink else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        if (active) pickingSpaceColour = !pickingSpaceColour
                                        else browser.selectSpace(sp)
                                    }
                            )
                            Spacer(Modifier.width(3.dp))
                        }
                    }
                }
            }
        }
        // Subtle right hairline only when docked side-by-side on wide tablets
        if (!isFloatingOverlay) {
            Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(palette.hairline))
        }
    }
    }
}

@Composable
private fun SidebarIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    val palette = LocalSearchPalette.current
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = palette.muted, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SidebarSmallIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalSearchPalette.current
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (enabled) palette.ink else palette.faint,
            modifier = Modifier.size(16.dp)
        )
    }
}
