package com.search.browser.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.model.BrowserState
import com.search.browser.model.PinFolder
import com.search.browser.model.Space
import com.search.browser.model.Tab

/**
 * Unified Tabs Sheet porting both Search-iOS (Sheet.swift) and Search macOS:
 * - Spaces bar (colored workspaces)
 * - Pinned tiles with Unread Count badges (UnreadBadge.swift)
 * - Pin Folders & Live RSS/Atom Folders (LiveFolders.swift)
 * - Collapsible Tab Groups (TabGroups.swift)
 * - 3 layouts: 2x2 Card Grid, Swipeable Deck, Compact List
 * - Normal / Private switcher + Split View launch
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TabsSheet(
    browser: BrowserState
) {
    val palette = LocalSearchPalette.current
    val curSpace = browser.activeSpaceId
    val pinned = browser.tabs.filter { it.isPinned && !it.isPrivate && it.spaceId == curSpace }
    val loose = browser.tabs.filter { !it.isPinned && it.isPrivate == browser.privateView && (browser.privateView || it.spaceId == curSpace) }
    val spaceFolders = browser.pinFolders.filter { it.spaceId == curSpace }
    val spaceGroups = browser.tabGroups.filter { it.spaceId == curSpace }

    var moreExpanded by remember { mutableStateOf(false) }
    var contextTab by remember { mutableStateOf<Tab?>(null) }
    var creatingSpace by remember { mutableStateOf(false) }
    var editingSpaceColour by remember { mutableStateOf<Space?>(null) }
    var deletingSpace by remember { mutableStateOf<Space?>(null) }
    var creatingFolder by remember { mutableStateOf(false) }
    var expandedFolder by remember { mutableStateOf<PinFolder?>(null) }
    var creatingGroupForTab by remember { mutableStateOf<Tab?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.ground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // iPhone Search-style Top Bar: [×] [Tabs | Private icon pill] [...]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .shadow(4.dp, CircleShape, ambientColor = palette.ink.copy(alpha = 0.08f))
                        .searchGlass(palette, CircleShape)
                        .clickable { browser.showingTabs = false },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.ink, modifier = Modifier.size(18.dp))
                }

                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .shadow(4.dp, RoundedCornerShape(50), ambientColor = palette.ink.copy(alpha = 0.08f))
                        .searchGlass(palette, RoundedCornerShape(50))
                        .padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconSegmentChip(
                        icon = SearchIcons.Tabs,
                        description = "Tabs",
                        selected = !browser.privateView
                    ) { browser.privateView = false }
                    IconSegmentChip(
                        icon = SearchIcons.PrivateEye,
                        description = "Private",
                        selected = browser.privateView
                    ) { browser.privateView = true }
                }

                Box {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .shadow(4.dp, CircleShape, ambientColor = palette.ink.copy(alpha = 0.08f))
                            .searchGlass(palette, CircleShape)
                            .clickable { moreExpanded = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(SearchIcons.MoreDots, contentDescription = "More", tint = palette.ink, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(
                        expanded = moreExpanded,
                        onDismissRequest = { moreExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Grid view") },
                            leadingIcon = { Icon(SearchIcons.Grid, null) },
                            onClick = {
                                browser.prefs.updateTabCards(true)
                                browser.prefs.updateTabDeck(false)
                                moreExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Deck view") },
                            leadingIcon = { Icon(SearchIcons.Deck, null) },
                            onClick = {
                                browser.prefs.updateTabCards(true)
                                browser.prefs.updateTabDeck(true)
                                moreExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("List view") },
                            leadingIcon = { Icon(SearchIcons.ListLines, null) },
                            onClick = {
                                browser.prefs.updateTabCards(false)
                                moreExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(if (browser.prefs.faviconsAsLetters) "Show website favicons" else "Favicons as letters")
                            },
                            onClick = {
                                browser.prefs.updateFaviconsAsLetters(!browser.prefs.faviconsAsLetters)
                                moreExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Sleep other tabs") },
                            onClick = {
                                browser.sleepOtherTabs()
                                moreExpanded = false
                            }
                        )
                        if (!browser.privateView) {
                            DropdownMenuItem(
                                text = { Text("New Space…") },
                                leadingIcon = { Icon(Icons.Rounded.Add, null) },
                                onClick = {
                                    creatingSpace = true
                                    moreExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("New Folder / Live RSS Feed…") },
                                leadingIcon = { Icon(SearchIcons.Bookmark, null) },
                                onClick = {
                                    creatingFolder = true
                                    moreExpanded = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("History") },
                            leadingIcon = { Icon(SearchIcons.ListLines, null) },
                            onClick = {
                                browser.historyOpen = true
                                moreExpanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Downloads") },
                            leadingIcon = { Icon(SearchIcons.Download, null) },
                            onClick = {
                                browser.downloadsOpen = true
                                moreExpanded = false
                            }
                        )
                        if (loose.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Close all tabs", color = Color(0xFFD32F2F)) },
                                onClick = {
                                    browser.askingCloseAll = true
                                    moreExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.weight(1f))
            }

            // Spaces Bar + Space Colour Picker + Sleeping Tabs count (normal mode)
            if (!browser.privateView) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    browser.spaces.forEach { space ->
                        val active = space.id == curSpace
                        val dotColor = space.tint ?: palette.muted
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) palette.ground else palette.wash)
                                .border(
                                    width = if (active) 1.dp else 0.5.dp,
                                    color = if (active) dotColor else palette.hairline,
                                    shape = RoundedCornerShape(50)
                                )
                                .combinedClickable(
                                    onClick = { browser.selectSpace(space) },
                                    onLongClick = { editingSpaceColour = space }
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Text(
                                text = space.name,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = palette.ink
                            )
                        }
                    }
                    // + New Space chip
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(palette.wash)
                            .clickable { creatingSpace = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "New Space", tint = palette.muted, modifier = Modifier.size(16.dp))
                    }
                    // Pick colour for active space (matching searchbrowser.app "Pick the colour")
                    val activeSp = browser.activeSpace
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.wash)
                            .border(0.5.dp, palette.hairline, RoundedCornerShape(50))
                            .clickable {
                                editingSpaceColour = if (editingSpaceColour?.id == activeSp.id) null else activeSp
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(activeSp.tint ?: palette.muted)
                        )
                        Text("Colour", fontSize = 12.sp, color = palette.muted)
                    }
                    // Subtle Sleeping Tabs badge
                    val asleepCount = browser.asleepTabCount
                    if (asleepCount > 0) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.wash)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("☾ $asleepCount asleep", fontSize = 12.sp, color = palette.muted)
                        }
                    }
                }

                // Inline Space colour swatch strip (just like searchbrowser.app!)
                editingSpaceColour?.let { targetSpace ->
                    val liveSpace = browser.spaces.firstOrNull { it.id == targetSpace.id } ?: targetSpace
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.ground)
                            .border(0.75.dp, palette.hairline, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${liveSpace.name} colour",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.muted,
                            modifier = Modifier.weight(1f)
                        )
                        Space.COLOURS.forEachIndexed { idx, c ->
                            val selected = liveSpace.colourIndex == idx
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(
                                        width = if (selected) 2.dp else 0.75.dp,
                                        color = if (selected) palette.ink else palette.hairline,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        browser.updateSpaceColour(liveSpace.id, idx)
                                        editingSpaceColour = null
                                    }
                            )
                        }
                        if (browser.spaces.size > 1 && liveSpace.id != Space.FIRST_ID) {
                            Text(
                                text = "Delete",
                                fontSize = 11.5.sp,
                                color = Color(0xFFD32F2F),
                                modifier = Modifier
                                    .clickable {
                                        deletingSpace = liveSpace
                                        editingSpaceColour = null
                                    }
                                    .padding(start = 4.dp)
                            )
                        }
                    }
                }
            }

            // Pin Folders & Live RSS/Atom Folders strip
            if (!browser.privateView && spaceFolders.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        spaceFolders.forEach { folder ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.wash)
                                    .clickable {
                                        if (folder.isLive) browser.refreshLiveFolder(folder.id)
                                        expandedFolder = folder
                                    }
                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(if (folder.isLive) "RSS" else "DIR", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.muted)
                                Text(folder.name, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = palette.ink)
                                if (folder.items.isNotEmpty()) {
                                    Text("${folder.items.size}", fontSize = 11.5.sp, color = palette.muted)
                                }
                            }
                        }
                    }
                }

                // Tab Groups strip (collapsible headers)
                if (!browser.privateView && spaceGroups.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        spaceGroups.forEach { group ->
                            val groupTabs = loose.filter { it.groupId == group.id }
                            if (groupTabs.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.wash)
                                        .clickable { browser.toggleTabGroup(group.id) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${if (group.collapsed) "▸" else "▾"} ${group.name}",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.ink,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text("${groupTabs.size}", fontSize = 12.sp, color = palette.muted)
                                }
                            }
                        }
                    }
                }

                // Filter out tabs belonging to collapsed groups
                val collapsedGroupIds = spaceGroups.filter { it.collapsed }.map { it.id }.toSet()
                val visibleLoose = loose.filter { it.groupId == null || it.groupId !in collapsedGroupIds }

                // Main Tabs area: Deck, 2x2 Grid, or List
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (visibleLoose.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (browser.privateView) "No private tabs" else "No tabs in this Space",
                                fontSize = 16.sp,
                                color = palette.muted
                            )
                        }
                    } else if (!browser.prefs.tabCards) {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(visibleLoose, key = { it.id }) { tab ->
                                val live = tab.id == browser.activeId
                                val asleep = tab.isAsleep && !live
                                val grpName = spaceGroups.firstOrNull { it.id == tab.groupId }?.name
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 62.dp)
                                        .alpha(if (asleep) 0.52f else 1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (live) palette.ground else palette.wash)
                                        .border(
                                            width = if (live) 1.dp else 0.5.dp,
                                            color = if (live) palette.hairline else Color.Transparent,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .combinedClickable(
                                            onClick = { browser.select(tab) },
                                            onLongClick = { contextTab = tab }
                                        )
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TabMark(icon = tab.icon, letter = tab.letter, size = 32.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = tab.title.ifBlank { tab.short },
                                                fontSize = 15.sp,
                                                lineHeight = 19.sp,
                                                fontWeight = if (live) FontWeight.SemiBold else FontWeight.Medium,
                                                color = palette.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (asleep) {
                                                Spacer(Modifier.width(6.dp))
                                                Text("☾", fontSize = 12.sp, color = palette.muted)
                                            }
                                        }
                                        Text(
                                            text = buildString {
                                                if (grpName != null) append("$grpName · ")
                                                append(tab.short)
                                                if (asleep) append(" · Asleep")
                                            },
                                            fontSize = 12.5.sp,
                                            lineHeight = 16.sp,
                                            color = palette.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .clickable { browser.close(tab) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.muted, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    } else if (browser.prefs.tabDeck) {
                        val initialIdx = visibleLoose.indexOfFirst { it.id == browser.activeId }.coerceAtLeast(0)
                        val pagerState = rememberPagerState(initialPage = initialIdx) { visibleLoose.size }
                        HorizontalPager(
                            state = pagerState,
                            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 16.dp),
                            pageSpacing = 16.dp,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val tab = visibleLoose[page]
                            TabCard(
                                tab = tab,
                                live = tab.id == browser.activeId,
                                groupLabel = spaceGroups.firstOrNull { it.id == tab.groupId }?.name,
                                onSelect = { browser.select(tab) },
                                onClose = { browser.close(tab) },
                                onLongPress = { contextTab = tab },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(visibleLoose, key = { it.id }) { tab ->
                                TabCard(
                                    tab = tab,
                                    live = tab.id == browser.activeId,
                                    groupLabel = spaceGroups.firstOrNull { it.id == tab.groupId }?.name,
                                    onSelect = { browser.select(tab) },
                                    onClose = { browser.close(tab) },
                                    onLongPress = { contextTab = tab },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Pinned tiles down by your thumb (matching searchbrowser.app/ios!)
                if (!browser.privateView && pinned.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pinned.chunked(4).forEach { rowPins ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowPins.forEach { tab ->
                                    val live = tab.id == browser.activeId
                                    val unread = tab.unread
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (live) palette.ground else palette.wash)
                                            .border(
                                                width = if (live) 1.5.dp else 0.75.dp,
                                                color = if (live) palette.ink else palette.hairline,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .combinedClickable(
                                                onClick = { browser.select(tab) },
                                                onLongClick = { contextTab = tab }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        TabMark(icon = tab.icon, letter = tab.letter, size = 22.dp)
                                        if (unread != null) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(Color(0xFFD94040))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = unread,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                                if (pinned.size < 3) {
                                    repeat(3 - rowPins.size) { Spacer(Modifier.weight(1f)) }
                                } else if (rowPins.size < 4 && pinned.size > 4) {
                                    repeat(4 - rowPins.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }

            // Bottom Morph Bar: [Bookmarks] [New tab / New private tab] [Settings]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(Metrics.pill)
                        .shadow(6.dp, CircleShape)
                        .searchGlass(palette, CircleShape)
                        .clickable { browser.bookmarksOpen = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(SearchIcons.Bookmark, contentDescription = "Bookmarks", tint = palette.ink)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(Metrics.pill)
                        .shadow(8.dp, RoundedCornerShape(50))
                        .searchGlass(palette, RoundedCornerShape(50))
                        .clickable { browser.newTab(isPrivate = browser.privateView, openField = true) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (browser.privateView) SearchIcons.PrivateEye else Icons.Rounded.Add,
                        contentDescription = null,
                        tint = palette.ink,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = if (browser.privateView) "New private tab" else "New tab",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.ink
                    )
                }

                Box(
                    modifier = Modifier
                        .size(Metrics.pill)
                        .shadow(6.dp, CircleShape)
                        .searchGlass(palette, CircleShape)
                        .clickable { browser.settingsOpen = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = palette.ink)
                }
            }
        }
    }

    // Tab long-press actions dialog (includes Split View, Tab Groups, Move to Space!)
    contextTab?.let { tab ->
        AlertDialog(
            onDismissRequest = { contextTab = null },
            title = { Text(tab.title.ifBlank { tab.short }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(
                        onClick = {
                            browser.openInSplit(tab)
                            contextTab = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Open in Split View", modifier = Modifier.weight(1f)) }

                    if (tab.isPlayingVideo) {
                        TextButton(
                            onClick = {
                                browser.floatVideoTab(tab)
                                browser.showingTabs = false
                                contextTab = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Float video (PiP)", modifier = Modifier.weight(1f)) }
                    }

                    if (!tab.isBlank && tab.id != browser.activeId && !tab.isAsleep) {
                        TextButton(
                            onClick = {
                                browser.sleepTab(tab)
                                contextTab = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Put tab to sleep", modifier = Modifier.weight(1f)) }
                    }

                    if (!tab.isPrivate) {
                        TextButton(
                            onClick = { browser.pin(tab); contextTab = null },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (tab.isPinned) "Unpin" else "Pin", modifier = Modifier.weight(1f)) }

                        TextButton(
                            onClick = {
                                creatingGroupForTab = tab
                                contextTab = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (tab.groupId == null) "Add to Tab Group…" else "Change / Remove Group…", modifier = Modifier.weight(1f)) }

                        if (browser.spaces.size > 1) {
                            browser.spaces.filter { it.id != tab.spaceId }.forEach { target ->
                                TextButton(
                                    onClick = {
                                        browser.moveTabToSpace(tab, target.id)
                                        contextTab = null
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Move to Space \"${target.name}\"", modifier = Modifier.weight(1f)) }
                            }
                        }
                    }

                    val u = tab.address
                    if (u != null && !tab.isPrivate) {
                        TextButton(
                            onClick = {
                                browser.bookmarks.add(u, tab.title)
                                browser.say("Added to Bookmarks")
                                contextTab = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Add to Bookmarks", modifier = Modifier.weight(1f)) }
                        TextButton(
                            onClick = { browser.copyUrl(u); contextTab = null },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Copy Link", modifier = Modifier.weight(1f)) }
                    }
                    TextButton(
                        onClick = { browser.close(tab); contextTab = null },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Close Tab", color = Color(0xFFD32F2F), modifier = Modifier.weight(1f)) }
                }
            },
            confirmButton = { TextButton(onClick = { contextTab = null }) { Text("Cancel") } }
        )
    }

    // Create Space dialog
    if (creatingSpace) {
        var name by remember { mutableStateOf("") }
        var selectedColour by remember { mutableStateOf(1) }
        AlertDialog(
            onDismissRequest = { creatingSpace = false },
            title = { Text("New Space") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Space name (e.g. Work, Reading)") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Space.COLOURS.forEachIndexed { idx, c ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(
                                        width = if (selectedColour == idx) 2.5.dp else 0.dp,
                                        color = palette.ink,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedColour = idx }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    browser.createSpace(name, selectedColour)
                    creatingSpace = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { creatingSpace = false }) { Text("Cancel") } }
        )
    }

    // Delete Space confirmation
    deletingSpace?.let { sp ->
        AlertDialog(
            onDismissRequest = { deletingSpace = null },
            title = { Text("Delete Space \"${sp.name}\"?") },
            text = { Text("Its tabs will move to your default Space.") },
            confirmButton = {
                TextButton(onClick = {
                    browser.deleteSpace(sp)
                    deletingSpace = null
                }) { Text("Delete", color = Color(0xFFD32F2F)) }
            },
            dismissButton = { TextButton(onClick = { deletingSpace = null }) { Text("Cancel") } }
        )
    }

    // Create Pin Folder / Live RSS Feed dialog
    if (creatingFolder) {
        var name by remember { mutableStateOf("") }
        var feedUrl by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { creatingFolder = false },
            title = { Text("New Folder or Live RSS Feed") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Folder name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = feedUrl,
                        onValueChange = { feedUrl = it },
                        label = { Text("RSS / Atom feed URL (optional)") },
                        singleLine = true
                    )
                    Text(
                        "Leave Feed URL blank for a regular pin folder, or paste an RSS/Atom URL for a Live Folder.",
                        fontSize = 12.sp,
                        color = palette.muted
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    browser.createPinFolder(name, feedUrl.trim().ifBlank { null })
                    creatingFolder = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { creatingFolder = false }) { Text("Cancel") } }
        )
    }

    // Expanded Folder / Live Feed items dialog
    expandedFolder?.let { folderSnapshot ->
        val liveFolder = browser.pinFolders.firstOrNull { it.id == folderSnapshot.id } ?: folderSnapshot
        AlertDialog(
            onDismissRequest = { expandedFolder = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(liveFolder.name, modifier = Modifier.weight(1f))
                    if (liveFolder.isLive) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { browser.refreshLiveFolder(liveFolder.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (liveFolder.items.isEmpty()) {
                        Text(
                            if (liveFolder.isLive) "Fetching feed items…" else "Empty folder. Add the active page below.",
                            fontSize = 13.5.sp,
                            color = palette.muted
                        )
                    } else {
                        liveFolder.items.take(12).forEach { item ->
                            TextButton(
                                onClick = {
                                    browser.newTab(isPrivate = false, openField = false, url = item.url)
                                    expandedFolder = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    if (!liveFolder.isLive) {
                        val cur = browser.active
                        val curUrl = cur?.address
                        if (cur != null && curUrl != null) {
                            TextButton(onClick = {
                                browser.addCurrentTabToFolder(liveFolder.id)
                            }) { Text("+ Current Page") }
                        }
                    }
                    TextButton(onClick = {
                        browser.deletePinFolder(liveFolder.id)
                        expandedFolder = null
                    }) { Text("Delete", color = Color(0xFFD32F2F)) }
                    TextButton(onClick = { expandedFolder = null }) { Text("Done") }
                }
            }
        )
    }

    // Add / change Tab Group dialog
    creatingGroupForTab?.let { tab ->
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { creatingGroupForTab = null },
            title = { Text("Tab Group") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (tab.groupId != null) {
                        TextButton(
                            onClick = {
                                browser.assignTabToGroup(tab, null)
                                creatingGroupForTab = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Remove from group", color = Color(0xFFD32F2F), modifier = Modifier.weight(1f)) }
                    }
                    spaceGroups.forEach { g ->
                        TextButton(
                            onClick = {
                                browser.assignTabToGroup(tab, g.id)
                                creatingGroupForTab = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Add to \"${g.name}\"", modifier = Modifier.weight(1f)) }
                    }
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Or create new group…") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newName.isNotBlank()) {
                        val g = browser.createTabGroup(newName)
                        browser.assignTabToGroup(tab, g.id)
                    }
                    creatingGroupForTab = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { creatingGroupForTab = null }) { Text("Cancel") } }
        )
    }

    if (browser.askingCloseAll) {
        AlertDialog(
            onDismissRequest = { browser.askingCloseAll = false },
            title = { Text("Close all tabs?") },
            text = { Text("Pinned tabs will stay open.") },
            confirmButton = {
                TextButton(onClick = { browser.closeAllCurrentSide() }) {
                    Text("Close All", color = Color(0xFFD32F2F))
                }
            },
            dismissButton = {
                TextButton(onClick = { browser.askingCloseAll = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun IconSegmentChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalSearchPalette.current
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) palette.wash else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (selected) palette.ink else palette.muted,
            modifier = Modifier.size(17.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabCard(
    tab: Tab,
    live: Boolean,
    groupLabel: String?,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSearchPalette.current
    val asleep = tab.isAsleep && !live
    Column(
        modifier = modifier
            .alpha(if (asleep) 0.55f else 1f)
            .combinedClickable(
                onClick = onSelect,
                onLongClick = onLongPress
            ),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // iPhone Search-style frameless rounded preview card with floating top-right × pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.80f)
                .shadow(
                    elevation = if (live) 8.dp else 4.dp,
                    shape = RoundedCornerShape(18.dp),
                    ambientColor = palette.ink.copy(alpha = 0.12f)
                )
                .clip(RoundedCornerShape(18.dp))
                .background(palette.wash)
                .border(
                    width = if (live) 2.dp else 0.75.dp,
                    color = if (live) palette.ink else palette.hairline,
                    shape = RoundedCornerShape(18.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            val snap = tab.snapshot
            if (snap != null) {
                Image(
                    bitmap = snap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = tab.short,
                    fontSize = 13.sp,
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(12.dp)
                )
            }

            // Floating circular × close pill in top-right corner of the card
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(palette.ground.copy(alpha = 0.84f))
                    .border(0.5.dp, palette.hairline, CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = palette.ink,
                    modifier = Modifier.size(13.dp)
                )
            }

            if (groupLabel != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.ground.copy(alpha = 0.88f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(groupLabel, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, color = palette.ink)
                }
            }
        }

        // Clean 1-line caption BELOW the card: [favicon] Title…
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TabMark(icon = tab.icon, letter = tab.letter, size = 15.dp)
            Text(
                text = (if (asleep) "☾ " else "") + tab.title.ifBlank { tab.short },
                fontSize = 12.sp,
                fontWeight = if (live) FontWeight.SemiBold else FontWeight.Normal,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
