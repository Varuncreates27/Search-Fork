package com.search.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.model.Address
import com.search.browser.model.BrowserState
import com.search.browser.model.Tab

/**
 * Top Chrome bars ported from Search macOS:
 * - Top Tab Bar ("Tabs on the side or on top")
 * - Bookmarks Bar ("Bookmarks bar — Or in the sidebar")
 * (What's Playing lives exclusively in the Sidebar so all other tabs stay clean.)
 */
@Composable
fun TopChromeStack(browser: BrowserState) {
    val palette = LocalSearchPalette.current
    val curSpace = browser.activeSpaceId
    val isPriv = browser.active?.isPrivate == true
    val showTopTabStrip = browser.prefs.topTabs && browser.roomy
    val showBookmarksBar = browser.prefs.bookmarksBar && browser.bookmarks.items.isNotEmpty() && !isPriv
    val hasAnyTopChrome = showTopTabStrip || showBookmarksBar
    if (!hasAnyTopChrome) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.ground.copy(alpha = if (browser.prefs.glass) 0.90f else 1f))
            .then(if (!browser.prefs.showStatusBar) Modifier.statusBarsPadding() else Modifier)
            .displayCutoutPadding()
    ) {
        // 1) Optional Top Tab Strip on tablets/wide screens
        if (showTopTabStrip) {
            val visibleTabs = browser.tabs.filter {
                it.isPrivate == isPriv && (isPriv || it.spaceId == curSpace)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Foldable sidebar toggle button
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(palette.wash)
                        .clickable {
                            if (browser.roomy) browser.prefs.updateSidebar(!browser.prefs.sidebar)
                            else browser.phoneSidebarOpen = !browser.phoneSidebarOpen
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(SearchIcons.Sidebar, contentDescription = "Fold Column", tint = palette.ink, modifier = Modifier.size(16.dp))
                }

                visibleTabs.forEach { tab ->
                    val live = tab.id == browser.activeId
                    val asleep = tab.isAsleep && !live
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .alpha(if (asleep) 0.5f else 1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (live) palette.wash else Color.Transparent)
                            .border(
                                width = if (live) 0.75.dp else 0.dp,
                                color = if (live) palette.hairline else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { browser.select(tab) }
                            .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TabMark(icon = tab.icon, letter = tab.letter, size = 16.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = (if (asleep) "☾ " else "") + tab.title.ifBlank { tab.short },
                            fontSize = 12.5.sp,
                            fontWeight = if (live) FontWeight.SemiBold else FontWeight.Normal,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(96.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .clickable { browser.close(tab) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.muted, modifier = Modifier.size(11.dp))
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(palette.wash)
                        .clickable { browser.newTab(isPrivate = isPriv, openField = true) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "New tab", tint = palette.ink, modifier = Modifier.size(16.dp))
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(palette.hairline))
        }

        // 2) Optional Bookmarks Bar ("Bookmarks bar")
        if (browser.prefs.bookmarksBar && browser.bookmarks.items.isNotEmpty() && !isPriv) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                browser.bookmarks.items.take(20).forEach { bm ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.wash)
                            .clickable { browser.navigateCurrent(bm.url) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = bm.title.ifBlank { Address.host(bm.url) },
                            fontSize = 12.sp,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(palette.hairline))
        }
    }
}
