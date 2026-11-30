package com.search.browser.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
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
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.search.browser.model.BrowseMode
import com.search.browser.model.BrowserState
import com.search.browser.model.PinFolder
import com.search.browser.model.Space
import com.search.browser.model.Tab
import com.search.browser.model.TabViewMode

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
    browser: BrowserState,
    tabsBackdrop: LiquidBackdropState = rememberLiquidBackdropState()
) {
    val palette = LocalSearchPalette.current
    val curSpace = browser.activeSpaceId
    val mode = browser.browseMode
    val isNormalMode = mode == BrowseMode.TABS
    val isGhostMode = mode == BrowseMode.GHOST
    val pinned = browser.tabs.filter { it.isPinned && !it.isPrivate && !it.isGhost && it.spaceId == curSpace }
    val loose = when (mode) {
        BrowseMode.TABS -> browser.tabs.filter { !it.isPinned && !it.isPrivate && !it.isGhost && it.spaceId == curSpace }
        BrowseMode.PRIVATE -> browser.tabs.filter { !it.isPinned && it.isPrivate && !it.isGhost }
        BrowseMode.GHOST -> browser.tabs.filter { !it.isPinned && it.isGhost }
    }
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

    val density = LocalDensity.current
    val bottomDockClearance = if (!browser.privateView && pinned.isNotEmpty()) 136.dp else 78.dp
    val menuBackdropBlurDp by animateDpAsState(
        targetValue = if (moreExpanded && browser.prefs.glass) 5.dp else 0.dp,
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        label = "tabsMenuBackdropBlur"
    )
    val menuBackdropBlurPx = with(density) { menuBackdropBlurDp.toPx() }

    BackHandler(enabled = moreExpanded) {
        moreExpanded = false
    }

    CompositionLocalProvider(LocalLiquidBackdrop provides tabsBackdrop) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.ground)
            .windowInsetsPadding(
                WindowInsets.statusBars
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
            .navigationBarsPadding()
    ) {
        // Layer 1: Scrolling Spaces + Tab Cards backdrop source (opaque ground inside sourceLayer prevents any blur/shadow cutout artifacts)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && menuBackdropBlurPx > 1f) {
                        renderEffect = buildSubtleBackdropEffect(menuBackdropBlurPx).asComposeRenderEffect()
                    }
                }
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .liquidBackdropSource(
                    state = tabsBackdrop,
                    isDark = palette.isDark,
                    blurRadius = if (browser.isLowRamDevice) 14.dp else 18.dp,
                    refreshKey = -1,
                    backdropColor = palette.ground
                )
                .background(palette.ground)
        ) {
            Spacer(Modifier.height(60.dp))

            // Ghost Mode zero-data status strip
            if (isGhostMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.wash)
                        .border(0.75.dp, palette.hairline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(SearchIcons.Ghost, contentDescription = null, tint = palette.ink, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Ghost Mode · Zero data saved",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.ink,
                        modifier = Modifier.weight(1f)
                    )
                    if (loose.isNotEmpty()) {
                        Text(
                            text = "Vanish all",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.ink,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.ground)
                                .clickable { browser.vanishGhostTabs() }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Spaces Bar + Space Colour Picker + Sleeping Tabs count (normal mode)
            if (isNormalMode) {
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
                    // Reading Queue chip (3D page-turn reader)
                    if (browser.queuedLinks.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.ink)
                                .clickable {
                                    browser.showingTabs = false
                                    browser.queueReaderOpen = true
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Queue (${browser.queuedLinks.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.ground)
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
                    } else if (browser.prefs.tabViewMode == TabViewMode.LIST) {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = bottomDockClearance),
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
                    } else if (browser.prefs.tabViewMode == TabViewMode.PAGE) {
                        // Page View (matching spot-three-phones.webp):
                        // Full-height rounded phone pages, [favicon] Title… above the front page only,
                        // generous shadow-safe internal padding + clip=false so rich shadows never clip while swiping!
                        val initialIdx = visibleLoose.indexOfFirst { it.id == browser.activeId }.coerceAtLeast(0)
                        val pagerState = rememberPagerState(initialPage = initialIdx) { visibleLoose.size }
                        HorizontalPager(
                            state = pagerState,
                            contentPadding = PaddingValues(
                                start = 30.dp,
                                end = 30.dp,
                                top = 0.dp,
                                bottom = (bottomDockClearance - 18.dp).coerceAtLeast(0.dp)
                            ),
                            pageSpacing = (-18).dp,
                            beyondViewportPageCount = 3,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val tab = visibleLoose[page]
                            val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                            val absOff = kotlin.math.abs(pageOffset).coerceIn(0f, 3f)
                            val isLeftStacked = pageOffset > 0f
                            val scale = if (isLeftStacked) {
                                (1f - (pageOffset.coerceAtMost(2.5f) * 0.055f)).coerceAtLeast(0.84f)
                            } else {
                                (1f - (absOff * 0.03f)).coerceAtLeast(0.92f)
                            }
                            val cardDimAlpha = if (isLeftStacked) {
                                (pageOffset * 0.14f).coerceIn(0f, 0.30f)
                            } else {
                                (absOff * 0.08f).coerceIn(0f, 0.16f)
                            }
                            val pageZ = if (absOff < 0.5f) 10f - absOff else if (isLeftStacked) 5f - pageOffset else 4f - absOff
                            // Only the front centered tab displays its title; tucked/back tabs hide theirs cleanly until brought forward
                            val headerAlpha = (1f - (absOff * 2.2f)).coerceIn(0f, 1f)

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(pageZ)
                                    .graphicsLayer {
                                        clip = false
                                        scaleX = scale
                                        scaleY = scale
                                        if (isLeftStacked) {
                                            // Tuck previous pages cleanly behind the left edge of the active page
                                            translationX = pageOffset.coerceAtMost(2.5f) * size.width * 0.72f
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // [favicon] Title… cleanly aligned right above the front page card only
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(22.dp)
                                        .padding(horizontal = 4.dp)
                                        .graphicsLayer { alpha = headerAlpha },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    TabMark(icon = tab.icon, letter = tab.letter, size = 16.dp)
                                    Text(
                                        text = tab.title.ifBlank { tab.short },
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                TabCard(
                                    tab = tab,
                                    live = tab.id == browser.activeId,
                                    groupLabel = spaceGroups.firstOrNull { it.id == tab.groupId }?.name,
                                    onSelect = { browser.select(tab) },
                                    onClose = { browser.close(tab) },
                                    onLongPress = { contextTab = tab },
                                    showCaption = false,
                                    cornerRadius = 26.dp,
                                    dimAlpha = cardDimAlpha,
                                    modifier = Modifier.weight(1f).fillMaxWidth()
                                )
                            }
                        }
                    } else if (browser.prefs.tabViewMode == TabViewMode.DECK) {
                        // Deck View: 3D tilted fanned card stack (shadow-safe internal padding, clip=false)
                        val initialIdx = visibleLoose.indexOfFirst { it.id == browser.activeId }.coerceAtLeast(0)
                        val pagerState = rememberPagerState(initialPage = initialIdx) { visibleLoose.size }
                        HorizontalPager(
                            state = pagerState,
                            contentPadding = PaddingValues(
                                start = 36.dp,
                                end = 36.dp,
                                top = 4.dp,
                                bottom = (bottomDockClearance - 4.dp).coerceAtLeast(0.dp)
                            ),
                            pageSpacing = (-60).dp,
                            beyondViewportPageCount = 3,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val tab = visibleLoose[page]
                            val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                            val absOff = kotlin.math.abs(pageOffset).coerceIn(0f, 2f)
                            val scale = (1f - (absOff * 0.10f)).coerceAtLeast(0.80f)
                            val cardDimAlpha = (absOff * 0.18f).coerceIn(0f, 0.34f)
                            val headerAlpha = (1f - (absOff * 2.2f)).coerceIn(0f, 1f)
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(10f - absOff)
                                    .graphicsLayer {
                                        clip = false
                                        scaleX = scale
                                        scaleY = scale
                                        rotationZ = (-pageOffset * 4.5f).coerceIn(-9f, 9f)
                                        translationY = absOff * 22f
                                    }
                                    .padding(horizontal = 16.dp, vertical = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(22.dp)
                                        .padding(horizontal = 6.dp)
                                        .graphicsLayer { alpha = headerAlpha },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    TabMark(icon = tab.icon, letter = tab.letter, size = 16.dp)
                                    Text(
                                        text = tab.title.ifBlank { tab.short },
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                TabCard(
                                    tab = tab,
                                    live = tab.id == browser.activeId,
                                    groupLabel = spaceGroups.firstOrNull { it.id == tab.groupId }?.name,
                                    onSelect = { browser.select(tab) },
                                    onClose = { browser.close(tab) },
                                    onLongPress = { contextTab = tab },
                                    showCaption = false,
                                    cornerRadius = 24.dp,
                                    dimAlpha = cardDimAlpha,
                                    modifier = Modifier.weight(1f).fillMaxWidth()
                                )
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = bottomDockClearance),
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
        }
        }

        // Layer 2: Floating Liquid Glass Top Controls: [×] [Tabs | Private] [...]
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .shadow(10.dp, CircleShape, ambientColor = palette.ink.copy(alpha = 0.14f))
                    .searchGlass(palette, CircleShape)
                    .clickable { browser.showingTabs = false },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.ink, modifier = Modifier.size(18.dp))
            }

            Row(
                modifier = Modifier
                    .height(40.dp)
                    .shadow(10.dp, RoundedCornerShape(50), ambientColor = palette.ink.copy(alpha = 0.14f))
                    .searchGlass(palette, RoundedCornerShape(50))
                    .padding(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconSegmentChip(
                    icon = SearchIcons.Tabs,
                    description = "Tabs",
                    selected = mode == BrowseMode.TABS
                ) { browser.setBrowseModeSection(BrowseMode.TABS) }
                IconSegmentChip(
                    icon = SearchIcons.PrivateEye,
                    description = "Private",
                    selected = mode == BrowseMode.PRIVATE
                ) { browser.setBrowseModeSection(BrowseMode.PRIVATE) }
                IconSegmentChip(
                    icon = SearchIcons.Ghost,
                    description = "Ghost Mode",
                    selected = mode == BrowseMode.GHOST
                ) { browser.setBrowseModeSection(BrowseMode.GHOST) }
            }

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .shadow(10.dp, CircleShape, ambientColor = palette.ink.copy(alpha = 0.14f))
                    .searchGlass(palette, CircleShape)
                    .clickable { moreExpanded = !moreExpanded },
                contentAlignment = Alignment.Center
            ) {
                Icon(SearchIcons.MoreDots, contentDescription = "More", tint = palette.ink, modifier = Modifier.size(18.dp))
            }
        }

        // Progressive edge blur right behind the Tabs bottom dock (changes dynamically as cards scroll)
        BottomProgressiveBlur(
            modifier = Modifier.align(Alignment.BottomCenter),
            height = bottomDockClearance + 20.dp
        )

        // Layer 3: Floating Liquid Glass Bottom Dock (Pinned favorite tiles + [Bookmarks] [+ New tab] [Settings])
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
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
                                        .shadow(8.dp, RoundedCornerShape(14.dp), ambientColor = palette.ink.copy(alpha = 0.12f))
                                        .searchGlass(palette, RoundedCornerShape(14.dp))
                                        .then(
                                            if (live) Modifier.border(1.5.dp, palette.ink, RoundedCornerShape(14.dp))
                                            else Modifier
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

            // Bottom Liquid Glass Morph Bar (ios-tour-v3): [Bookmarks] [+ New tab] [Settings]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .shadow(10.dp, CircleShape, ambientColor = palette.ink.copy(alpha = 0.12f))
                        .searchGlass(palette, CircleShape)
                        .clickable { browser.bookmarksOpen = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(SearchIcons.Bookmark, contentDescription = "Bookmarks", tint = palette.ink, modifier = Modifier.size(19.dp))
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .shadow(12.dp, RoundedCornerShape(50), ambientColor = palette.ink.copy(alpha = 0.12f))
                        .searchGlass(palette, RoundedCornerShape(50))
                        .clickable {
                            browser.newTab(
                                isPrivate = mode == BrowseMode.PRIVATE,
                                isGhost = mode == BrowseMode.GHOST,
                                openField = true
                            )
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when (mode) {
                            BrowseMode.GHOST -> SearchIcons.Ghost
                            BrowseMode.PRIVATE -> SearchIcons.PrivateEye
                            BrowseMode.TABS -> Icons.Rounded.Add
                        },
                        contentDescription = null,
                        tint = palette.ink,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = when (mode) {
                            BrowseMode.GHOST -> "New ghost tab"
                            BrowseMode.PRIVATE -> "New private tab"
                            BrowseMode.TABS -> "New tab"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.ink
                    )
                }

                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .shadow(10.dp, CircleShape, ambientColor = palette.ink.copy(alpha = 0.12f))
                        .searchGlass(palette, CircleShape)
                        .clickable { browser.settingsOpen = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = palette.ink, modifier = Modifier.size(19.dp))
                }
            }
        }

        // Layer 4: Smooth Liquid Glass Options Popover (in-window inside LocalLiquidBackdrop for live 18dp vibrancy blur)
        AnimatedVisibility(
            visible = moreExpanded,
            enter = fadeIn(tween(140, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(110, easing = FastOutSlowInEasing)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.ground.copy(alpha = if (palette.isDark) 0.22f else 0.12f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { moreExpanded = false }
            )
        }
        AnimatedVisibility(
            visible = moreExpanded,
            enter = fadeIn(tween(150, easing = FastOutSlowInEasing)) +
                scaleIn(
                    animationSpec = spring(Spring.DampingRatioNoBouncy, 560f),
                    initialScale = 0.90f,
                    transformOrigin = TransformOrigin(0.90f, 0f)
                ),
            exit = fadeOut(tween(110, easing = FastOutSlowInEasing)) +
                scaleOut(
                    animationSpec = tween(110, easing = FastOutSlowInEasing),
                    targetScale = 0.94f,
                    transformOrigin = TransformOrigin(0.90f, 0f)
                ),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(start = 16.dp, top = 58.dp, end = 16.dp, bottom = 24.dp)
        ) {
            val curMode = browser.prefs.tabViewMode
            val menuShape = RoundedCornerShape(24.dp)
            Column(
                modifier = Modifier
                    .width(264.dp)
                    .heightIn(max = 540.dp)
                    .shadow(
                        elevation = 18.dp,
                        shape = menuShape,
                        ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.45f else 0.25f),
                        spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.65f else 0.40f)
                    )
                    .searchGlass(palette, menuShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 6.dp)
            ) {
                TabsMenuRow(
                    label = "Grid view",
                    icon = SearchIcons.Grid,
                    selected = curMode == TabViewMode.GRID
                ) {
                    browser.prefs.updateTabViewMode(TabViewMode.GRID)
                    moreExpanded = false
                }
                TabsMenuRow(
                    label = "Deck view",
                    icon = SearchIcons.Deck,
                    selected = curMode == TabViewMode.DECK
                ) {
                    browser.prefs.updateTabViewMode(TabViewMode.DECK)
                    moreExpanded = false
                }
                TabsMenuRow(
                    label = "Page view",
                    icon = SearchIcons.Tabs,
                    selected = curMode == TabViewMode.PAGE
                ) {
                    browser.prefs.updateTabViewMode(TabViewMode.PAGE)
                    moreExpanded = false
                }
                TabsMenuRow(
                    label = "List view",
                    icon = SearchIcons.ListLines,
                    selected = curMode == TabViewMode.LIST
                ) {
                    browser.prefs.updateTabViewMode(TabViewMode.LIST)
                    moreExpanded = false
                }

                TabsMenuDivider(palette)

                TabsMenuRow(
                    label = if (browser.prefs.faviconsAsLetters) "Show website favicons" else "Favicons as letters"
                ) {
                    browser.prefs.updateFaviconsAsLetters(!browser.prefs.faviconsAsLetters)
                    moreExpanded = false
                }
                TabsMenuRow(label = "Sleep other tabs") {
                    browser.sleepOtherTabs()
                    moreExpanded = false
                }

                if (!browser.privateView) {
                    TabsMenuDivider(palette)
                    TabsMenuRow(label = "New Space…", icon = Icons.Rounded.Add) {
                        creatingSpace = true
                        moreExpanded = false
                    }
                    TabsMenuRow(label = "New Folder / RSS…", icon = SearchIcons.Bookmark) {
                        creatingFolder = true
                        moreExpanded = false
                    }
                }

                TabsMenuDivider(palette)

                TabsMenuRow(label = "History", icon = SearchIcons.ListLines) {
                    browser.historyOpen = true
                    moreExpanded = false
                }
                TabsMenuRow(label = "Downloads", icon = SearchIcons.Download) {
                    browser.downloadsOpen = true
                    moreExpanded = false
                }

                if (loose.isNotEmpty()) {
                    TabsMenuDivider(palette)
                    TabsMenuRow(
                        label = "Close all tabs",
                        textColor = Color(0xFFD32F2F)
                    ) {
                        browser.askingCloseAll = true
                        moreExpanded = false
                    }
                }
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

@Composable
private fun TabsMenuDivider(palette: SearchPalette) {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        thickness = 0.5.dp,
        color = palette.hairline.copy(alpha = 0.7f)
    )
}

@Composable
private fun TabsMenuRow(
    label: String,
    icon: ImageVector? = null,
    selected: Boolean = false,
    textColor: Color? = null,
    onClick: () -> Unit
) {
    val palette = LocalSearchPalette.current
    val resolvedColor = textColor ?: palette.ink
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 43.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor ?: palette.muted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text = label,
            fontSize = 14.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = resolvedColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = palette.ink,
                modifier = Modifier.size(16.dp)
            )
        }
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
    showCaption: Boolean = true,
    cornerRadius: androidx.compose.ui.unit.Dp = 22.dp,
    dimAlpha: Float = 0f,
    modifier: Modifier = Modifier
) {
    val palette = LocalSearchPalette.current
    val asleep = tab.isAsleep && !live
    val cardShape = RoundedCornerShape(cornerRadius)
    val effectiveDim = (dimAlpha + if (asleep) 0.28f else 0f).coerceIn(0f, 0.48f)
    Column(
        modifier = modifier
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
                .then(if (showCaption) Modifier.aspectRatio(0.80f) else Modifier.weight(1f))
                .shadow(
                    elevation = if (live) 16.dp else 9.dp,
                    shape = cardShape,
                    ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.55f else 0.32f),
                    spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.75f else 0.48f)
                )
                .clip(cardShape)
                .background(palette.wash)
                .border(
                    width = if (live && showCaption) 2.dp else 0.75.dp,
                    color = if (live && showCaption) palette.ink else palette.hairline,
                    shape = cardShape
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
                // ios-tour-v3 clean centered icon / typographic monogram plinth for minimal cards
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.ground.copy(alpha = 0.85f))
                        .border(0.5.dp, palette.hairline, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    TabMark(icon = tab.icon, letter = tab.letter, size = 26.dp)
                }
            }

            // Soft depth/asleep veil rendered INSIDE the rounded clip (avoids offscreen SaveLayer shadow corner clipping)
            if (effectiveDim > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.ground.copy(alpha = effectiveDim))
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

        if (showCaption) {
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
}
