package com.search.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private data class TutorialPage(
    val icon: ImageVector,
    val eyebrow: String,
    val title: String,
    val summary: String,
    val tips: List<Pair<String, String>>
)

private val TUTORIAL_PAGES = listOf(
    TutorialPage(
        icon = SearchIcons.PillIcon,
        eyebrow = "WELCOME TO SEARCH",
        title = "One floating pill",
        summary = "A calm, fast, private browser built around your thumb — with zero telemetry and nothing in your way.",
        tips = listOf(
            "Tap the pill" to "Search, enter a URL, use shortcuts (yt, gh, wiki, r), or type >commands.",
            "Hold the pill" to "Open the action menu: Copy, Paste & Go, Text Size, Reader, Zap, Translate, Capture & Split View.",
            "Scroll down" to "The pill folds into a compact domain capsule so the page gets the whole screen."
        )
    ),
    TutorialPage(
        icon = SearchIcons.SwipeArrows,
        eyebrow = "GESTURES & NAVIGATION",
        title = "Slide, peek & split",
        summary = "Every everyday move is one thumb gesture away without reaching for the top of your phone.",
        tips = listOf(
            "Swipe pill left / right" to "Walk seamlessly between tabs — and slide past the last tab for a new one.",
            "Swipe pill up" to "Jump straight into the Tabs view from anywhere.",
            "Long-press any link" to "Preview it in a floating Peek card, or open two tabs side-by-side in Split View."
        )
    ),
    TutorialPage(
        icon = SearchIcons.Tabs,
        eyebrow = "TABS, SPACES & SLEEP",
        title = "Every tab organized",
        summary = "Keep work, reading, and everyday browsing cleanly separated without slowing your phone down.",
        tips = listOf(
            "Spaces & Pins" to "Group tabs into color-tinted Spaces, Pin Folders, Live RSS feeds, and thumb-reachable Pinned tiles.",
            "Grid, Deck & List" to "Switch tab layouts anytime, or lock Private tabs behind your fingerprint or PIN.",
            "Sleeping tabs" to "Inactive tabs save their state and sleep automatically to free RAM, waking on a tap."
        )
    ),
    TutorialPage(
        icon = SearchIcons.Shield,
        eyebrow = "PRIVACY & READING",
        title = "Quiet by default",
        summary = "Browse cleanly with built-in ad blocking, clean reading, and full control over how sites look.",
        tips = listOf(
            "Ad & YouTube Shield" to "Blocks ad/tracker domains, YouTube ads, cross-site cookies, and strips tracking parameters from links.",
            "Book Session & Hide Elements" to "Read articles (including a site's Markdown) distraction-free, save offline or as PDF, or tap elements to Zap them away.",
            "Dusk & Site CSS" to "Darken bright websites in dark mode or write your own custom CSS per domain."
        )
    ),
    TutorialPage(
        icon = SearchIcons.Sliders,
        eyebrow = "VIDEO & APPEARANCE",
        title = "Made to fit you",
        summary = "Control every web video, listen with the screen off, and style the entire app around your favorite look.",
        tips = listOf(
            "Background Play & Video Assistant" to "Keep YouTube & web audio playing with the screen locked, and control speed (0.5×–2.5×), ±10s seek, and mute on any video.",
            "Wallpapers & Themes" to "Built-in paintings, Space colors, Monochrome AMOLED, Favicons as letters, and status-bar toggle.",
            "Foldable Sidebar" to "Open the full or Icons-only sidebar anytime from the Hold menu."
        )
    ),
    TutorialPage(
        icon = SearchIcons.Sliders,
        eyebrow = "IMPORT & BACKUP",
        title = "Yours and local",
        summary = "Everything lives on your device — no accounts, no tracking, and easy import or backup anytime.",
        tips = listOf(
            "Bring things over" to "Import bookmarks or spaces from Chrome, Arc, Brave, Edge, or Firefox (.html or .json).",
            "Local JSON Backup" to "Export your spaces, pins, and bookmarks to a single JSON file whenever you want.",
            "Incognito Private Tabs" to "Switch to Private tabs anytime for clean browsing that leaves zero history or cookies behind."
        )
    )
)

/**
 * First-run interactive feature tutorial for Search v1.0.0 with a Skip option at top-right.
 */
@Composable
fun WelcomeScreen(onDone: () -> Unit) {
    val palette = LocalSearchPalette.current
    val pagerState = rememberPagerState { TUTORIAL_PAGES.size }
    val scope = rememberCoroutineScope()
    val isFirst = pagerState.currentPage == 0
    val isLast = pagerState.currentPage == TUTORIAL_PAGES.lastIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.ground)
            .statusBarsPadding()
            .displayCutoutPadding()
            .navigationBarsPadding()
            .padding(bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top bar: Step counter + prominent Skip tutorial pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${pagerState.currentPage + 1} / ${TUTORIAL_PAGES.size}",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = palette.muted
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(palette.wash)
                    .border(0.75.dp, palette.hairline, RoundedCornerShape(50))
                    .clickable(onClick = onDone)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Skip tutorial",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.ink
                )
            }
        }

        // Swipeable tutorial pages
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { idx ->
            val page = TUTORIAL_PAGES[idx]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .shadow(8.dp, CircleShape, ambientColor = palette.ink.copy(alpha = 0.08f))
                        .searchGlass(palette, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = page.icon,
                        contentDescription = null,
                        tint = palette.ink,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    text = page.eyebrow,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    color = palette.muted
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = page.title,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = page.summary,
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    color = palette.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(Modifier.height(22.dp))

                // Feature cards for this step
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    page.tips.forEach { (heading, detail) ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.wash)
                                .border(0.6.dp, palette.hairline, RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = heading,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.ink
                            )
                            Text(
                                text = detail,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = palette.muted
                            )
                        }
                    }
                }
            }
        }

        // Page indicator dots
        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 14.dp)
        ) {
            repeat(TUTORIAL_PAGES.size) { i ->
                val active = pagerState.currentPage == i
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .width(if (active) 20.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (active) palette.ink else palette.faint)
                )
            }
        }

        // Bottom navigation: Back + Next / Start browsing
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isFirst) {
                Box(
                    modifier = Modifier
                        .height(50.dp)
                        .clip(RoundedCornerShape(50))
                        .background(palette.wash)
                        .border(0.75.dp, palette.hairline, RoundedCornerShape(50))
                        .clickable {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        }
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Back", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = palette.ink)
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .shadow(6.dp, RoundedCornerShape(50), ambientColor = palette.ink.copy(alpha = 0.12f))
                    .clip(RoundedCornerShape(50))
                    .background(if (isLast) palette.ink else palette.wash)
                    .border(
                        width = if (isLast) 0.dp else 0.75.dp,
                        color = palette.hairline,
                        shape = RoundedCornerShape(50)
                    )
                    .clickable {
                        if (!isLast) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        } else {
                            onDone()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isLast) "Start browsing" else "Next",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isLast) palette.ground else palette.ink
                )
            }
        }
    }
}
