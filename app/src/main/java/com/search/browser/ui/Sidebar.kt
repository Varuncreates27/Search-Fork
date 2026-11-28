package com.search.browser.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.search.browser.model.Address
import com.search.browser.model.BrowseMode
import com.search.browser.model.BrowserState
import com.search.browser.model.Space
import com.search.browser.model.Tab
import com.search.browser.model.TabGroup

/**
 * Port of Search-iOS / macOS Sidebar:
 * - Full 264dp column OR sleek 58dp "Icons only" rail (toggleable in 1 tap or Settings)
 * - Shows Tab Groups as collapsible `<Group Name>` sections with nested tabs underneath,
 *   and normal ungrouped tabs below (or just normal tabs when no groups exist)
 * - Inline "Space colour" 6-swatch picker ("A colour per space")
 * - Dimmed sleeping tabs with ☾ indicator
 * - Pinned tiles with unread count badges
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Sidebar(browser: BrowserState) {
    val palette = LocalSearchPalette.current
    val curSpace = browser.activeSpaceId
    val iconsOnly = browser.prefs.sidebarIconsOnly
    val mode = browser.browseMode
    val isNormalMode = mode == BrowseMode.TABS
    val pinned = browser.tabs.filter { it.isPinned && !it.isPrivate && !it.isGhost && it.spaceId == curSpace }
    val loose = when (mode) {
        BrowseMode.TABS -> browser.tabs.filter { !it.isPinned && !it.isPrivate && !it.isGhost && it.spaceId == curSpace }
        BrowseMode.PRIVATE -> browser.tabs.filter { !it.isPinned && it.isPrivate && !it.isGhost }
        BrowseMode.GHOST -> browser.tabs.filter { !it.isPinned && it.isGhost }
    }
    val spaceGroups = if (!isNormalMode) {
        emptyList()
    } else {
        browser.tabGroups.filter { g -> g.spaceId == curSpace && loose.any { it.groupId == g.id } }
    }
    val playingBg = browser.sidebarPlayingTabs
    val groupIds = spaceGroups.map { it.id }.toSet()
    val ungrouped = loose.filter { it.groupId == null || it.groupId !in groupIds }
    val activeSpaceObj = browser.activeSpace
    var pickingSpaceColour by remember { mutableStateOf(false) }
    var renamingGroup by remember { mutableStateOf<TabGroup?>(null) }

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

                        // Grouped tabs clustered cleanly with subtle dividers
                        spaceGroups.forEach { group ->
                            val groupTabs = loose.filter { it.groupId == group.id }
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(idleTileBg)
                                    .padding(vertical = 3.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                groupTabs.forEach { tab ->
                                    val live = tab.id == browser.activeId
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .alpha(if (tab.isAsleep && !live) 0.45f else 1f)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (live) activeTileBg else Color.Transparent)
                                            .border(
                                                if (live) 1.dp else 0.dp,
                                                if (live) palette.hairline else Color.Transparent,
                                                RoundedCornerShape(9.dp)
                                            )
                                            .clickable { browser.select(tab) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        TabMark(icon = tab.icon, letter = tab.letter, size = 22.dp)
                                    }
                                }
                            }
                        }

                        if (spaceGroups.isNotEmpty() && ungrouped.isNotEmpty()) {
                            Box(modifier = Modifier.width(20.dp).height(0.75.dp).background(palette.hairline))
                        }

                        ungrouped.forEach { tab ->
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
                            icon = when (mode) {
                                BrowseMode.TABS -> SearchIcons.PrivateEye
                                BrowseMode.PRIVATE -> SearchIcons.Ghost
                                BrowseMode.GHOST -> SearchIcons.Eye
                            },
                            description = when (mode) {
                                BrowseMode.TABS -> "Private"
                                BrowseMode.PRIVATE -> "Ghost"
                                BrowseMode.GHOST -> "Tabs"
                            }
                        ) {
                            val next = when (mode) {
                                BrowseMode.TABS -> BrowseMode.PRIVATE
                                BrowseMode.PRIVATE -> BrowseMode.GHOST
                                BrowseMode.GHOST -> BrowseMode.TABS
                            }
                            browser.setBrowseModeSection(next)
                        }
                    }

                    // Scrollable What's Playing + Queue + pins + groups (if any) + normal tabs + New tab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        // Ultra-compact, minimal What's Playing card inside Sidebar
                        if (playingBg.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(if (palette.isDark) palette.ground.copy(alpha = 0.52f) else Color.White.copy(alpha = 0.72f))
                                    .border(0.5.dp, palette.hairline.copy(alpha = 0.75f), RoundedCornerShape(13.dp))
                                    .padding(vertical = 2.dp)
                            ) {
                                playingBg.forEachIndexed { idx, pt ->
                                    val isActivelyPlaying = (browser.activeAudioTabId == pt.id) && (pt.isPlayingMedia || pt.isPlayingVideo)
                                    val hostLabel = Address.host(pt.address ?: "").removePrefix("m.")
                                    val spaceName = browser.spaceNameFor(pt)
                                    val subtitle = if (isActivelyPlaying) {
                                        if (hostLabel.isNotBlank()) "$hostLabel · $spaceName" else spaceName
                                    } else {
                                        "Paused"
                                    }
                                    if (idx > 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 9.dp)
                                                .height(0.5.dp)
                                                .background(palette.hairline.copy(alpha = 0.5f))
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = {
                                                    browser.phoneSidebarOpen = false
                                                    browser.select(pt)
                                                },
                                                onLongClick = {
                                                    browser.dismissWhatsPlaying(pt)
                                                    browser.say("Removed from What's Playing")
                                                }
                                            )
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MediaArtworkThumb(tab = pt, size = 26.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = pt.title.ifBlank { pt.short },
                                                fontSize = 12.sp,
                                                lineHeight = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = subtitle,
                                                fontSize = 10.sp,
                                                lineHeight = 12.sp,
                                                color = palette.muted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .clickable { browser.toggleWhatsPlaying(pt) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isActivelyPlaying) {
                                                LiveEqualizerBars(color = palette.ink, modifier = Modifier.size(13.dp))
                                            } else {
                                                OutlinedPlayTriangle(color = palette.muted, modifier = Modifier.size(11.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Reading Queue entry when links are queued from Peek
                        if (browser.queuedLinks.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 4.dp)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(idleTileBg)
                                    .clickable {
                                        browser.phoneSidebarOpen = false
                                        browser.queueReaderOpen = true
                                    }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(SearchIcons.Reader, contentDescription = null, tint = palette.ink, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(9.dp))
                                Text(
                                    text = "Reading Queue",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.ink,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${browser.queuedLinks.size} pages",
                                    fontSize = 11.5.sp,
                                    color = palette.muted
                                )
                            }
                        }

                        if (isNormalMode && pinned.isNotEmpty()) {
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

                        // Tab Groups (<Group Name> with nested tabs underneath)
                        spaceGroups.forEach { group ->
                            val groupTabs = loose.filter { it.groupId == group.id }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(idleTileBg)
                                        .combinedClickable(
                                            onClick = { browser.toggleTabGroup(group.id) },
                                            onLongClick = { renamingGroup = group }
                                        )
                                        .padding(start = 10.dp, end = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (group.collapsed) "▸" else "▾",
                                        fontSize = 11.5.sp,
                                        color = palette.muted
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = group.name,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${groupTabs.size}",
                                        fontSize = 11.sp,
                                        color = palette.muted,
                                        modifier = Modifier.padding(end = 4.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                browser.phoneSidebarOpen = false
                                                browser.newTab(isPrivate = false, openField = true, groupId = group.id)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = "New tab in ${group.name}",
                                            tint = palette.muted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }

                                if (!group.collapsed) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Min)
                                            .padding(start = 10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(1.5.dp)
                                                .fillMaxHeight()
                                                .padding(vertical = 4.dp)
                                                .clip(RoundedCornerShape(1.dp))
                                                .background(palette.hairline)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            groupTabs.forEach { tab ->
                                                SidebarTabRow(
                                                    tab = tab,
                                                    live = tab.id == browser.activeId,
                                                    activeTileBg = activeTileBg,
                                                    onSelect = { browser.select(tab) },
                                                    onClose = { browser.close(tab) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (spaceGroups.isNotEmpty() && ungrouped.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .height(0.75.dp)
                                    .background(palette.hairline)
                            )
                        }

                        // Normal (ungrouped) tabs
                        ungrouped.forEach { tab ->
                            SidebarTabRow(
                                tab = tab,
                                live = tab.id == browser.activeId,
                                activeTileBg = activeTileBg,
                                onSelect = { browser.select(tab) },
                                onClose = { browser.close(tab) }
                            )
                        }

                        // New tab row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    browser.newTab(
                                        isPrivate = mode == BrowseMode.PRIVATE,
                                        isGhost = mode == BrowseMode.GHOST,
                                        openField = true
                                    )
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.muted, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = when (mode) {
                                    BrowseMode.GHOST -> "New ghost tab"
                                    BrowseMode.PRIVATE -> "New private tab"
                                    BrowseMode.TABS -> "New tab"
                                },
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

    // Long-press group header to rename (e.g. "Default 1" -> custom name)
    renamingGroup?.let { g ->
        var text by remember(g.id) { mutableStateOf(g.name) }
        AlertDialog(
            onDismissRequest = { renamingGroup = null },
            title = { Text("Rename Group") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("Group name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (text.isNotBlank()) browser.renameTabGroup(g.id, text)
                    renamingGroup = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingGroup = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SidebarTabRow(
    tab: Tab,
    live: Boolean,
    activeTileBg: Color,
    onSelect: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalSearchPalette.current
    val asleep = tab.isAsleep && !live
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .alpha(if (asleep) 0.48f else 1f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (live) activeTileBg else Color.Transparent)
            .clickable(onClick = onSelect)
            .padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TabMark(icon = tab.icon, letter = tab.letter, size = 21.dp)
        Spacer(Modifier.width(9.dp))
        Text(
            text = tab.title.ifBlank { tab.short },
            fontSize = 13.8.sp,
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
                .clickable(onClick = onClose),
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
