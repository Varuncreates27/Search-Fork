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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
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
 * "Peek at a link — Open a link in a panel over the page."
 * Long-press any link (or open an external link with Peek enabled) to preview and interact with
 * the destination page in a floating glass panel right over the current tab, without leaving it.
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.44f))
            .clickable { browser.dropPeek() }
            .then(if (!browser.prefs.showStatusBar) Modifier.statusBarsPadding() else Modifier)
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .shadow(24.dp, RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(palette.ground)
                .border(0.75.dp, palette.hairline, RoundedCornerShape(24.dp))
                .clickable(enabled = false, onClick = {})
        ) {
            // Compact drag/peek header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.ground)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (tab.canGoBack) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(palette.wash)
                            .clickable { wv.goBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            SearchIcons.ChevronLeft,
                            contentDescription = "Back",
                            tint = palette.ink,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }

                if (tab.loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        strokeWidth = 1.8.dp,
                        color = palette.muted
                    )
                } else {
                    TabMark(icon = tab.icon, letter = tab.letter, size = 18.dp)
                }

                Spacer(Modifier.width(9.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { browser.keepPeek(behind = false) }
                ) {
                    Text(
                        text = tab.title.ifBlank { host.ifBlank { "Peek" } },
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (host.isNotBlank()) {
                        Text(
                            text = host,
                            fontSize = 11.sp,
                            color = palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(6.dp))

                // Expand to full tab
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.ink)
                        .clickable { browser.keepPeek(behind = false) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Open",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.ground
                    )
                }

                Spacer(Modifier.width(6.dp))

                // Dismiss panel
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(palette.wash)
                        .clickable { browser.dropPeek() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close Peek",
                        tint = palette.ink,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Thin loading indicator
            if (tab.loading) {
                LinearProgressIndicator(
                    progress = { tab.progress.coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = palette.ink,
                    trackColor = palette.wash
                )
            } else {
                Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(palette.hairline))
            }

            // Full interactive scrollable WebView
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(palette.ground)
            ) {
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

            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(palette.hairline))

            // Compact bottom quick-action strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.ground)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PeekPillAction(
                    label = "New Tab",
                    icon = Icons.Rounded.Add,
                    modifier = Modifier.weight(1f)
                ) {
                    browser.keepPeek(behind = false)
                }
                PeekPillAction(
                    label = "Behind",
                    icon = SearchIcons.Tabs,
                    modifier = Modifier.weight(1f)
                ) {
                    browser.keepPeek(behind = true)
                }
                PeekPillAction(
                    label = "Copy",
                    icon = SearchIcons.Link,
                    modifier = Modifier.weight(1f)
                ) {
                    browser.copyUrl(tab.address ?: peek.url)
                    browser.dropPeek()
                }
                PeekPillAction(
                    label = "Share",
                    icon = Icons.Rounded.Share,
                    modifier = Modifier.weight(1f)
                ) {
                    val u = tab.address ?: peek.url
                    browser.dropPeek()
                    browser.shareUrl(u)
                }
            }
        }
    }
}

@Composable
private fun PeekPillAction(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalSearchPalette.current
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.wash)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = palette.ink, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = palette.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
