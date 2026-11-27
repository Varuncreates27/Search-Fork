package com.search.browser.ui

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.model.Address
import com.search.browser.model.BrowserState
import com.search.browser.model.Suggestion

/**
 * Quiet, edge-to-edge New Tab Start Page:
 * - Wallpaper fills 100% of the screen behind both status bar and navigation bar (zero top bar)
 * - Compact Bookmarks & Often Visited icon tiles with real website favicons
 * - Often Visited can be hidden completely from Settings (or individual sites long-pressed to remove)
 */
@Composable
fun StartPage(
    browser: BrowserState,
    isPrivate: Boolean
) {
    val palette = LocalSearchPalette.current
    @Suppress("UNUSED_VARIABLE")
    val histVer = browser.history.version
    val showOften = browser.prefs.showOftenVisited

    val favourites = remember(browser.bookmarks.items.toList()) {
        browser.bookmarks.items.take(8).map {
            Suggestion(key = Address.host(it.url), title = it.title, url = it.url)
        }
    }
    val often = remember(histVer, favourites, showOften) {
        if (!showOften) emptyList()
        else {
            val known = favourites.map { Address.host(it.url) }.toSet()
            browser.history.top(12)
                .filter { Address.host(it.url) !in known }
                .take(8)
        }
    }

    var removingSite by remember { mutableStateOf<Suggestion?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.ground)
    ) {
        if (!isPrivate) {
            HomeWallCanvas(
                wall = browser.prefs.homeWall,
                isDark = palette.isDark,
                solidColorArgb = browser.prefs.wallColorArgb,
                customImagePath = browser.prefs.wallImagePath
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 24.dp, bottom = 96.dp)
        ) {
            if (isPrivate) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Private tab",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.ink
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "History, search suggestions and site preferences aren't saved here.",
                        fontSize = 14.sp,
                        color = palette.muted
                    )
                }
            } else if (favourites.isEmpty() && often.isEmpty()) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Search",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.ink.copy(alpha = 0.28f)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Tap the pill below to go anywhere",
                        fontSize = 14.sp,
                        color = palette.muted
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    if (favourites.isNotEmpty()) {
                        TileGroup(
                            browser = browser,
                            title = "Bookmarks",
                            sites = favourites,
                            onOpen = { browser.takeSuggestion(it) },
                            onLongPress = null
                        )
                    }
                    if (often.isNotEmpty()) {
                        TileGroup(
                            browser = browser,
                            title = "Often visited",
                            sites = often,
                            onOpen = { browser.takeSuggestion(it) },
                            onLongPress = { removingSite = it }
                        )
                    }
                }
            }
        }
    }

    removingSite?.let { site ->
        AlertDialog(
            onDismissRequest = { removingSite = null },
            title = { Text("Remove ${site.key}?") },
            text = { Text("This removes ${site.key} from Often Visited and history.") },
            confirmButton = {
                TextButton(onClick = {
                    browser.history.removeSite(site.key)
                    removingSite = null
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { removingSite = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TileGroup(
    browser: BrowserState,
    title: String,
    sites: List<Suggestion>,
    onOpen: (Suggestion) -> Unit,
    onLongPress: ((Suggestion) -> Unit)?
) {
    val palette = LocalSearchPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = palette.muted,
            modifier = Modifier.padding(start = 4.dp)
        )
        sites.chunked(4).forEach { rowSites ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowSites.forEach { site ->
                    val host = Address.host(site.url)
                    val letter = host.firstOrNull()?.uppercase() ?: "S"
                    var iconBmp by remember(host) { mutableStateOf<Bitmap?>(browser.favicons.peek(host)) }

                    LaunchedEffect(host) {
                        if (iconBmp == null) {
                            iconBmp = browser.favicons.loadOrFetch(host)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .combinedClickable(
                                onClick = { onOpen(site) },
                                onLongClick = { onLongPress?.invoke(site) }
                            )
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.wash.copy(alpha = 0.9f)),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = iconBmp
                            val lettersOnly = LocalFaviconsAsLetters.current
                            if (!lettersOnly && bmp != null && !bmp.isRecycled) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = host,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                )
                            } else {
                                Text(
                                    text = letter,
                                    style = TextStyle(
                                        fontSize = 18.sp,
                                        lineHeight = 18.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.ink,
                                        textAlign = TextAlign.Center,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    )
                                )
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = host.substringBeforeLast('.').ifBlank { host },
                            fontSize = 11.sp,
                            color = palette.ink.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                repeat(4 - rowSites.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
