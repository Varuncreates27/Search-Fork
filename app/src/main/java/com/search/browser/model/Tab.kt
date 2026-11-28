package com.search.browser.model

import android.graphics.Bitmap
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.search.browser.web.SearchWebView
import java.util.UUID

data class ClosedTabEntry(
    val url: String,
    val title: String
)

data class HistoryNavItem(
    val title: String,
    val url: String,
    val stepOffset: Int
)

/**
 * Port of Search-iOS Tab.swift.
 */
class Tab(
    val id: String = UUID.randomUUID().toString(),
    val isPrivate: Boolean = false,
    val isGhost: Boolean = false,
    initialUrl: String? = null,
    initialTitle: String = "",
    initialPinned: Boolean = false,
    initialPinHome: String? = null,
    initialSpaceId: String = Space.FIRST_ID,
    initialGroupId: String? = null,
    var openerTabId: String? = null,
    var lastUsedMs: Long = System.currentTimeMillis()
) {
    var address by mutableStateOf(initialUrl)
    var title by mutableStateOf(initialTitle)
    var loading by mutableStateOf(false)
    var progress by mutableFloatStateOf(0f)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var reading by mutableStateOf(false)
    var isPinned by mutableStateOf(initialPinned)
    var pinHome by mutableStateOf(initialPinHome)
    var spaceId by mutableStateOf(initialSpaceId)
    var groupId by mutableStateOf(initialGroupId)
    var icon by mutableStateOf<Bitmap?>(null)
    var snapshot by mutableStateOf<Bitmap?>(null)
    var textZoom by mutableStateOf(1.0)
    var findActiveIndex by mutableIntStateOf(0)
    var findTotalMatches by mutableIntStateOf(0)
    var isPlayingMedia by mutableStateOf(false)
    var isPlayingVideo by mutableStateOf(false)
    var mediaPausedByPlayer by mutableStateOf(false)
    var videoSpeed by mutableFloatStateOf(1f)
    var videoMuted by mutableStateOf(false)
    var isAsleep by mutableStateOf(false)

    var webView: SearchWebView? = null
    var savedWebViewState: Bundle? = null
    private var lastSnapshotMs: Long = 0L

    val isBlank: Boolean
        get() = address.isNullOrBlank()

    val unread: String?
        get() = Unread.count(title)

    val short: String
        get() = address?.let { Address.host(it) } ?: when {
            isGhost -> "Ghost"
            isPrivate -> "Private"
            else -> "Search"
        }

    val letter: String
        get() {
            val source = address?.let { Address.host(it) } ?: title.ifBlank { "S" }
            return source.firstOrNull()?.uppercase() ?: "S"
        }

    fun load(url: String) {
        address = url
        reading = false
        isPlayingMedia = false
        isPlayingVideo = false
        mediaPausedByPlayer = false
        lastUsedMs = System.currentTimeMillis()
        webView?.loadUrl(url)
    }

    fun reload() {
        reading = false
        webView?.reload()
    }

    fun stop() {
        webView?.stopLoading()
    }

    fun back() {
        if (webView?.canGoBack() == true) {
            reading = false
            webView?.goBack()
        }
    }

    fun forward() {
        if (webView?.canGoForward() == true) {
            reading = false
            webView?.goForward()
        }
    }

    fun backHistoryItems(): List<HistoryNavItem> {
        val list = webView?.copyBackForwardList() ?: return emptyList()
        val cur = list.currentIndex
        if (cur <= 0) return emptyList()
        return buildList {
            for (i in cur - 1 downTo (cur - 20).coerceAtLeast(0)) {
                val item = list.getItemAtIndex(i)
                add(HistoryNavItem(item.title ?: Address.pretty(item.url), item.url, i - cur))
            }
        }
    }

    fun forwardHistoryItems(): List<HistoryNavItem> {
        val list = webView?.copyBackForwardList() ?: return emptyList()
        val cur = list.currentIndex
        if (cur < 0 || cur >= list.size - 1) return emptyList()
        return buildList {
            for (i in cur + 1..((cur + 20).coerceAtMost(list.size - 1))) {
                val item = list.getItemAtIndex(i)
                add(HistoryNavItem(item.title ?: Address.pretty(item.url), item.url, i - cur))
            }
        }
    }

    fun goBackOrForward(steps: Int) {
        reading = false
        webView?.goBackOrForward(steps)
    }

    fun captureSnapshot(force: Boolean = false) {
        if (isBlank) return
        val now = System.currentTimeMillis()
        if (!force && snapshot != null && (now - lastSnapshotMs) < 3500L) return
        val next = webView?.captureSnapshot() ?: return
        val old = snapshot
        snapshot = next
        lastSnapshotMs = now
        if (old != null && old !== next && !old.isRecycled) {
            old.recycle()
        }
    }

    fun releaseSnapshot() {
        val old = snapshot
        snapshot = null
        if (old != null && !old.isRecycled) {
            old.recycle()
        }
    }

    fun putToSleep() {
        val wv = webView ?: return
        if (isBlank) return
        try {
            captureSnapshot(force = false)
            val b = Bundle()
            wv.saveState(b)
            savedWebViewState = b
        } catch (_: Exception) {
        }
        destroyWebView()
        isAsleep = true
    }

    fun destroyWebView() {
        webView?.apply {
            stopLoading()
            onPause()
            (parent as? android.view.ViewGroup)?.removeView(this)
            removeAllViews()
            destroy()
        }
        webView = null
        isPlayingMedia = false
        isPlayingVideo = false
        mediaPausedByPlayer = false
    }
}
