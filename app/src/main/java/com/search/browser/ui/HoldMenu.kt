package com.search.browser.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.model.BrowserState
import com.search.browser.model.HistoryNavItem
import com.search.browser.model.Tab
import kotlin.math.roundToInt

/**
 * Exact port of Search-iOS Pill hold menu (Pill.swift):
 * Back/Forward (long-press for history list), Copy Address / Paste & Go,
 * inline Text Size (A / 100 % / A), Reload/Stop, Share, Find on page,
 * Reader, Hide Elements, This site, Pin/Unpin, Bookmarks, Show Sidebar, Close Tab.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HoldMenu(
    browser: BrowserState,
    tab: Tab,
    onDismiss: () -> Unit
) {
    val palette = LocalSearchPalette.current
    var historyDialogItems by remember { mutableStateOf<List<HistoryNavItem>?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (palette.isDark) 0.28f else 0.12f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 68.dp, top = 16.dp)
                .widthIn(max = 356.dp)
                .heightIn(max = 540.dp)
                .shadow(22.dp, RoundedCornerShape(26.dp), ambientColor = palette.ink.copy(alpha = 0.14f))
                .searchGlass(palette, RoundedCornerShape(26.dp))
                .clickable(enabled = false, onClick = {})
                .verticalScroll(rememberScrollState())
        ) {
            // Back & Forward row (long-press opens back/forward list!)
            Row(modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .combinedClickable(
                            enabled = tab.canGoBack,
                            onClick = { tab.back(); onDismiss() },
                            onLongClick = {
                                val list = tab.backHistoryItems()
                                if (list.isNotEmpty()) historyDialogItems = list
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        SearchIcons.ChevronLeft,
                        contentDescription = "Back",
                        tint = if (tab.canGoBack) palette.ink else palette.faint
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .combinedClickable(
                            enabled = tab.canGoForward,
                            onClick = { tab.forward(); onDismiss() },
                            onLongClick = {
                                val list = tab.forwardHistoryItems()
                                if (list.isNotEmpty()) historyDialogItems = list
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        SearchIcons.ChevronRight,
                        contentDescription = "Forward",
                        tint = if (tab.canGoForward) palette.ink else palette.faint
                    )
                }
            }

            HorizontalDivider(color = palette.hairline)

            // Copy Address & Paste and Go
            Row(
                modifier = Modifier.fillMaxWidth().height(46.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(enabled = !tab.isBlank) {
                            browser.copyAddress(tab)
                            onDismiss()
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        SearchIcons.Copy,
                        contentDescription = null,
                        tint = if (!tab.isBlank) palette.ink else palette.faint,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "Copy address",
                        fontSize = 14.sp,
                        color = if (!tab.isBlank) palette.ink else palette.faint
                    )
                }
                Box(Modifier.width(1.dp).height(24.dp).background(palette.hairline))
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable {
                            browser.pasteAndGo()
                            onDismiss()
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        SearchIcons.Paste,
                        contentDescription = null,
                        tint = palette.ink,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text("Paste and go", fontSize = 14.sp, color = palette.ink)
                }
            }

            MenuDivider(palette)

            // Inline Text Size stepper (A / 100 % / A)
            if (!tab.isBlank) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable { browser.stepZoom(tab, -1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("A", fontSize = 13.sp, color = palette.ink)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable { browser.stepZoom(tab, 0) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${(tab.textZoom * 100).roundToInt()} %", fontSize = 14.sp, color = palette.muted)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable { browser.stepZoom(tab, +1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("A", fontSize = 19.sp, color = palette.ink)
                    }
                }
                MenuDivider(palette)
            }

            MenuRow(
                icon = if (tab.loading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                label = if (tab.loading) "Stop" else "Reload"
            ) {
                if (tab.loading) tab.stop() else tab.reload()
                onDismiss()
            }
            MenuDivider(palette)

            MenuRow(Icons.Rounded.Share, "Share", enabled = !tab.isBlank) {
                browser.share(tab)
                onDismiss()
            }
            MenuDivider(palette)

            MenuRow(Icons.Rounded.Search, "Find on page", enabled = !tab.isBlank) {
                browser.startFind()
            }
            MenuDivider(palette)

            MenuRow(
                icon = SearchIcons.Reader,
                label = if (tab.reading) "Leave Reader" else "Reader",
                enabled = !tab.isBlank
            ) {
                browser.toggleReader(tab)
                onDismiss()
            }

            if (!tab.isBlank) {
                if (tab.isPlayingVideo || tab.isPlayingMedia) {
                    MenuDivider(palette)
                    MenuRow(SearchIcons.Deck, "Float video (PiP)") {
                        onDismiss()
                        browser.floatVideoTab(tab)
                    }
                }
                MenuDivider(palette)
                MenuRow(SearchIcons.PrivateEye, "Hide an element") {
                    browser.startZap(tab)
                }
                MenuDivider(palette)
                MenuRow(SearchIcons.Sliders, "Edit Site Style (CSS)") {
                    onDismiss()
                    browser.styleEditorOpen = true
                }
                MenuDivider(palette)
                MenuRow(SearchIcons.Reader, "Translate Page") {
                    browser.translatePage(tab)
                    onDismiss()
                }
                MenuDivider(palette)
                MenuRow(SearchIcons.Grid, "Capture Page") {
                    browser.capturePage(tab)
                    onDismiss()
                }
                MenuDivider(palette)
                MenuRow(SearchIcons.Sliders, "This site") {
                    onDismiss()
                    browser.siteSheetOpen = true
                }
            }

            MenuDivider(palette)
            MenuRow(
                SearchIcons.Deck,
                if (browser.splitTab != null) "Close Split View" else "Split View"
            ) {
                browser.toggleSplitView()
                onDismiss()
            }

            if (!tab.isPrivate) {
                MenuDivider(palette)
                MenuRow(SearchIcons.Pin, if (tab.isPinned) "Unpin" else "Pin") {
                    browser.pin(tab)
                    onDismiss()
                }
            }

            val url = tab.address
            if (url != null && !tab.isPrivate) {
                MenuDivider(palette)
                val saved = browser.bookmarks.contains(url)
                MenuRow(
                    icon = SearchIcons.Bookmark,
                    label = if (saved) "In Bookmarks" else "Add to Bookmarks"
                ) {
                    if (saved) {
                        onDismiss()
                        browser.bookmarksOpen = true
                    } else {
                        browser.bookmarks.add(url, tab.title)
                        browser.say("Added to Bookmarks")
                        onDismiss()
                    }
                }
            }

            MenuDivider(palette)
            MenuRow(SearchIcons.ListLines, "History") {
                onDismiss()
                browser.historyOpen = true
            }
            MenuDivider(palette)
            MenuRow(SearchIcons.Download, "Downloads") {
                onDismiss()
                browser.downloadsOpen = true
            }
            MenuDivider(palette)
            MenuRow(
                SearchIcons.Sidebar,
                if ((browser.roomy && browser.prefs.sidebar) || (!browser.roomy && browser.phoneSidebarOpen)) "Fold Sidebar" else "Show Sidebar"
            ) {
                if (browser.roomy) browser.prefs.updateSidebar(!browser.prefs.sidebar)
                else browser.phoneSidebarOpen = !browser.phoneSidebarOpen
                onDismiss()
            }

            MenuDivider(palette)
            MenuRow(Icons.Rounded.Close, "Close Tab") {
                browser.close(tab)
                onDismiss()
            }
        }
    }

    historyDialogItems?.let { list ->
        AlertDialog(
            onDismissRequest = { historyDialogItems = null },
            title = { Text("History") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    list.forEach { item ->
                        Text(
                            text = item.title.ifBlank { item.url },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    tab.goBackOrForward(item.stepOffset)
                                    historyDialogItems = null
                                    onDismiss()
                                }
                                .padding(vertical = 10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { historyDialogItems = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun MenuDivider(palette: SearchPalette) {
    HorizontalDivider(
        modifier = Modifier.padding(start = 48.dp, end = 14.dp),
        thickness = 0.5.dp,
        color = palette.hairline.copy(alpha = 0.7f)
    )
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val palette = LocalSearchPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) palette.ink else palette.faint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.Normal,
            color = if (enabled) palette.ink else palette.faint
        )
    }
}
