package com.search.browser.ui

import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
 * Port of Search-iOS Peek.swift:
 * Long-press any link to open a live scrollable preview card over a dimmed backdrop,
 * with Open in New Tab, Open Behind, Copy Link, and Share.
 */
@Composable
fun PeekOverlay(
    browser: BrowserState,
    peek: PeekState
) {
    val palette = LocalSearchPalette.current
    val tab = peek.tab

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable { browser.dropPeek() }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .clickable(enabled = false, onClick = {}),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Title bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.ground.copy(alpha = 0.94f))
                    .clickable { browser.keepPeek(behind = false) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (tab.loading) {
                    CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 1.6.dp, color = palette.muted)
                } else {
                    TabMark(icon = tab.icon, letter = tab.letter, size = 16.dp)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = tab.title.ifBlank { Address.host(peek.url) },
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Tap to open",
                    fontSize = 11.5.sp,
                    color = palette.muted
                )
            }

            // Live scrollable preview WebView card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .shadow(20.dp, RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(palette.ground)
                    .border(0.5.dp, palette.hairline, RoundedCornerShape(24.dp))
            ) {
                val wv = browser.ensureWebView(tab)
                AndroidView(
                    factory = {
                        (wv.parent as? ViewGroup)?.removeView(wv)
                        wv
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Actions card
            Column(
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .shadow(14.dp, RoundedCornerShape(20.dp))
                    .searchGlass(palette, RoundedCornerShape(20.dp))
            ) {
                PeekActionRow("Open in New Tab", Icons.Rounded.Add) {
                    browser.keepPeek(behind = false)
                }
                HorizontalDivider(color = palette.hairline)
                PeekActionRow("Open Behind", SearchIcons.Tabs) {
                    browser.keepPeek(behind = true)
                }
                HorizontalDivider(color = palette.hairline)
                PeekActionRow("Copy Link", SearchIcons.Link) {
                    browser.copyUrl(peek.url)
                    browser.dropPeek()
                }
                HorizontalDivider(color = palette.hairline)
                PeekActionRow("Share…", Icons.Rounded.Share) {
                    val u = peek.url
                    browser.dropPeek()
                    browser.shareUrl(u)
                }
            }
        }
    }
}

@Composable
private fun PeekActionRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val palette = LocalSearchPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 15.sp, color = palette.ink, modifier = Modifier.weight(1f))
        Icon(icon, contentDescription = null, tint = palette.ink, modifier = Modifier.size(18.dp))
    }
}
