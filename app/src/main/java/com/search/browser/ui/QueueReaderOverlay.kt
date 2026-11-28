package com.search.browser.ui

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.search.browser.model.Address
import com.search.browser.model.BrowserState
import kotlin.math.absoluteValue

/**
 * Reading Queue overlay with 3D book page-turn swipe animation.
 * Links saved via "Queue Link" inside Peek appear here as swipeable pages
 * without cluttering your main Tabs or Spaces.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun QueueReaderOverlay(
    browser: BrowserState
) {
    val palette = LocalSearchPalette.current
    val items = browser.queuedLinks
    if (items.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { items.size })
    val current = items.getOrNull(pagerState.currentPage) ?: items.first()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.ground.copy(alpha = if (palette.isDark) 0.96f else 0.97f))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact page header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .searchGlass(palette, CircleShape)
                        .clickable { browser.queueReaderOpen = false },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Queue", tint = palette.ink, modifier = Modifier.size(17.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = current.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Page ${pagerState.currentPage + 1} of ${items.size} · ${current.host}",
                        fontSize = 11.5.sp,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(50))
                        .searchGlass(palette, RoundedCornerShape(50))
                        .clickable { browser.promoteQueuedToTab(current) }
                        .padding(horizontal = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.ink, modifier = Modifier.size(14.dp))
                        Text("Tab", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = palette.ink)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .searchGlass(palette, CircleShape)
                        .clickable { browser.removeQueuedLink(current.id) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Remove page", tint = palette.muted, modifier = Modifier.size(16.dp))
                }
            }

            // 3D Book Page-Turn HorizontalPager
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) { page ->
                val item = items[page]
                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                val absOff = pageOffset.absoluteValue.coerceIn(0f, 1f)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            cameraDistance = 14f * density
                            // Realistic book spine page-turn pivot
                            if (pageOffset < 0f) {
                                // Incoming right page unfolds from left spine
                                transformOrigin = TransformOrigin(0f, 0.5f)
                                rotationY = (-pageOffset * 52f).coerceIn(0f, 52f)
                            } else {
                                // Current page turns leftward around left spine
                                transformOrigin = TransformOrigin(0f, 0.5f)
                                rotationY = (-pageOffset * 68f).coerceIn(-68f, 0f)
                            }
                            alpha = (1f - absOff * 0.42f).coerceIn(0.45f, 1f)
                            scaleY = 1f - absOff * 0.04f
                        }
                        .shadow(18.dp, RoundedCornerShape(22.dp), ambientColor = palette.ink.copy(alpha = 0.18f))
                        .clip(RoundedCornerShape(22.dp))
                        .background(palette.ground)
                        .border(0.75.dp, palette.hairline, RoundedCornerShape(22.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldInterceptRequest(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): WebResourceResponse? {
                                        val reqUrl = request?.url?.toString() ?: return null
                                        if (request.isForMainFrame) return null
                                        val host = Address.rawHost(item.url)
                                        if (browser.shield.shouldBlockRequest(reqUrl, host)) {
                                            browser.shield.recordBlocked()
                                            return browser.shield.blockedResponse()
                                        }
                                        return null
                                    }
                                }
                                loadUrl(item.url)
                            }
                        },
                        onRelease = { wv ->
                            wv.stopLoading()
                            wv.loadUrl("about:blank")
                            wv.destroy()
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Subtle page-fold spine shadow that intensifies as you turn the page
                    if (absOff > 0.02f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = (absOff * 0.34f).coerceIn(0f, 0.34f)),
                                            Color.Transparent,
                                            Color.Black.copy(alpha = (absOff * 0.14f).coerceIn(0f, 0.14f))
                                        )
                                    )
                                )
                        )
                    }
                }
            }

            // Subtle page indicator dots at bottom
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.indices.forEach { idx ->
                    val sel = idx == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(width = if (sel) 18.dp else 6.dp, height = 6.dp)
                            .clip(CircleShape)
                            .background(if (sel) palette.ink else palette.muted.copy(alpha = 0.35f))
                    )
                }
            }
        }
    }
}
