package com.search.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.model.Address
import com.search.browser.model.BrowserState

/**
 * Address & Search overlay:
 * - Opens blank so you can search immediately
 * - Shows the current page URL card right above the pill to copy, edit, or re-search
 * - Shows clickable recommendations (site shortcuts, open tabs, history, live search suggestions)
 *   above the pill without ever forcibly hijacking Enter/Go
 */
@Composable
fun AddressFieldOverlay(
    browser: BrowserState
) {
    val palette = LocalSearchPalette.current
    val focusRequester = remember { FocusRequester() }
    val allOffers = browser.offers + browser.searches
    val shortcut = browser.matchedShortcut
    val commands = browser.matchedCommands
    val activeTab = browser.active
    val isPrivate = activeTab?.isPrivate == true
    val currentUrl = activeTab?.address?.takeIf { it.isNotBlank() }
    val hasPanel = shortcut != null || commands.isNotEmpty() || allOffers.isNotEmpty()

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.ground.copy(alpha = if (palette.isDark) 0.34f else 0.36f))
            .clickable { browser.dismissEditing() }
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var totalDy = 0f
                    detectVerticalDragGestures(
                        onDragStart = { totalDy = 0f },
                        onVerticalDrag = { _, dy -> totalDy += dy },
                        onDragEnd = { if (totalDy > 90f) browser.dismissEditing() }
                    )
                },
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1-tap Clipboard "Paste & Go" chip when another app copied a link (zero QR!)
            val clipUrl = browser.clipboardUrl
            if (browser.typed.isEmpty() && clipUrl != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(14.dp, RoundedCornerShape(18.dp), ambientColor = palette.ink.copy(alpha = 0.12f))
                        .searchGlass(palette, RoundedCornerShape(18.dp))
                        .clickable { browser.navigateCurrent(clipUrl) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = SearchIcons.Paste,
                        contentDescription = null,
                        tint = palette.ink,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Paste & Go",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.ink
                        )
                        Text(
                            text = Address.pretty(clipUrl),
                            fontSize = 12.sp,
                            color = palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text("Go →", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = palette.ink)
                }
            }

            // Current page URL card above the blank search pill (tap to edit/re-search, icon to copy)
            if (browser.typed.isEmpty() && currentUrl != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(14.dp, RoundedCornerShape(20.dp), ambientColor = palette.ink.copy(alpha = 0.12f))
                        .searchGlass(palette, RoundedCornerShape(20.dp))
                        .clickable { browser.onTypedChanged(currentUrl) }
                        .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TabMark(
                        icon = activeTab?.icon,
                        letter = activeTab?.letter ?: "S",
                        size = 18.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val pageTitle = activeTab?.title?.takeIf { it.isNotBlank() } ?: Address.host(currentUrl)
                        Text(
                            text = pageTitle,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = Address.pretty(currentUrl),
                            fontSize = 12.sp,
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
                            .background(palette.wash)
                            .clickable { browser.copyUrl(currentUrl) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SearchIcons.Link,
                            contentDescription = "Copy URL",
                            tint = palette.ink,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Recommendations card above the search pill (site shortcuts, commands, tabs/history, search suggestions)
            if (hasPanel) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(14.dp, RoundedCornerShape(22.dp))
                        .searchGlass(palette, RoundedCornerShape(22.dp))
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Optional site shortcut recommendation ("Search Claude for ...") — tap to use, never forced on Go
                    if (shortcut != null) {
                        val (site, query) = shortcut
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    site.urlFor(query)?.let { browser.navigateCurrent(it) }
                                }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.ink)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(site.name, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.ground)
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = query,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text("Site", fontSize = 11.5.sp, color = palette.muted)
                        }
                    }

                    // Address bar commands (>split, >reader, >dusk, >capture, >translate...)
                    commands.forEach { cmd ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (browser.typed.startsWith(">") || browser.typed.startsWith("/")) palette.wash else Color.Transparent)
                                .clickable { browser.runCommand(cmd) }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(">", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.muted)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = cmd.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.ink,
                                modifier = Modifier.weight(1f)
                            )
                            Text("Command", fontSize = 11.5.sp, color = palette.muted)
                        }
                    }

                    allOffers.forEach { offer ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { browser.takeSuggestion(offer) }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (offer.isSearch) {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = palette.muted,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(
                                text = offer.key,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Normal,
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (offer.title.isNotBlank()) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = offer.title,
                                    fontSize = 13.5.sp,
                                    color = palette.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            if (offer.tabId != null) {
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    SearchIcons.Tabs,
                                    contentDescription = null,
                                    tint = palette.muted,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Switch",
                                    fontSize = 12.sp,
                                    color = palette.muted
                                )
                            } else {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "↖",
                                    fontSize = 14.sp,
                                    color = palette.muted.copy(alpha = 0.75f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { browser.onTypedChanged(offer.key) }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Lifted Liquid Glass address input capsule (opens blank for instant search)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .shadow(16.dp, RoundedCornerShape(50), ambientColor = palette.ink.copy(alpha = 0.14f))
                    .searchGlass(palette, RoundedCornerShape(50))
                    .clickable(enabled = false, onClick = {})
                    .padding(start = 18.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (browser.typed.isEmpty()) {
                        Text(
                            text = if (isPrivate) "Private: search or enter an address" else "Search or enter an address",
                            fontSize = 16.sp,
                            color = palette.ink.copy(alpha = 0.36f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = browser.typed,
                        onValueChange = { browser.onTypedChanged(it) },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = palette.ink,
                            fontSize = 16.sp
                        ),
                        cursorBrush = SolidColor(palette.ink),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go,
                            autoCorrectEnabled = false
                        ),
                        keyboardActions = KeyboardActions(
                            onGo = { browser.submitTyped() },
                            onDone = { browser.submitTyped() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }

                if (browser.typed.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(palette.wash)
                            .clickable { browser.onTypedChanged("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = palette.muted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
