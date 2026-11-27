package com.search.browser.web

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceResponse
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.io.ByteArrayInputStream

/**
 * Exact port of Search-iOS Shield.swift:
 * - 44 third-party ad/tracker domains blocked at the network layer (first-party untouched)
 * - YouTube ad paths & qoe adformat blocking (with ad_status.js exception on YouTube)
 * - Generic EasyList-derived ad slot CSS hiding
 * - Site-specific slot hiding & Reddit promoted post hiding
 * - Global switch + per-site pause list
 */
class Shield(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("search_prefs", Context.MODE_PRIVATE)
    private val paused = mutableSetOf<String>()
    var version by mutableIntStateOf(0)
        private set

    init {
        sp.getStringSet("shield.paused", emptySet())?.let { paused.addAll(it) }
    }

    var enabled: Boolean
        get() = sp.getBoolean("shield.enabled", true)
        set(value) {
            sp.edit().putBoolean("shield.enabled", value).apply()
            version++
        }

    fun isPaused(host: String?): Boolean {
        val h = normalizeHost(host) ?: return false
        return h in paused
    }

    fun isActiveFor(pageHost: String?): Boolean = enabled && !isPaused(pageHost)

    fun setPaused(host: String, off: Boolean) {
        val h = normalizeHost(host) ?: return
        if (off) paused.add(h) else paused.remove(h)
        sp.edit().putStringSet("shield.paused", paused.toSet()).apply()
        version++
    }

    /**
     * Network-level request check (called on WebView IO thread from shouldInterceptRequest).
     */
    fun shouldBlockRequest(requestUrl: String, pageHost: String?): Boolean {
        if (!isActiveFor(pageHost)) return false
        val uri = try { Uri.parse(requestUrl) } catch (_: Exception) { return false }
        val reqHost = uri.host?.lowercase() ?: return false
        val path = uri.path ?: ""
        val query = uri.query ?: ""
        val normalizedPage = normalizeHost(pageHost)

        val onYouTube = normalizedPage != null &&
            (normalizedPage == "youtube.com" || normalizedPage.endsWith(".youtube.com") ||
                normalizedPage == "youtube-nocookie.com" || normalizedPage.endsWith(".youtube-nocookie.com"))

        // YouTube's blocker test script: let through on YouTube pages only (YouTubeAds.swift).
        if (onYouTube && reqHost == "static.doubleclick.net" && path == "/instream/ad_status.js") {
            return false
        }

        // YouTube's own ad paths & ad QoE pings.
        if (reqHost == "youtube.com" || reqHost.endsWith(".youtube.com")) {
            for (ytPath in YOUTUBE_PATHS) {
                if (path.startsWith(ytPath)) return true
            }
            if (path == "/api/stats/qoe" && query.contains("adformat=")) return true
        }

        // Google ad paths & IMA SDK on YouTube pages.
        if (onYouTube) {
            if ((reqHost == "google.com" || reqHost.endsWith(".google.com")) && path.startsWith("/pagead/")) {
                return true
            }
            if (reqHost == "imasdk.googleapis.com") return true
        }

        // Third-party unwanted ad & tracker domains (first-party requests untouched).
        val isThirdParty = normalizedPage == null || !sameSite(reqHost, normalizedPage)
        if (isThirdParty && matchesUnwanted(reqHost)) {
            return true
        }

        return false
    }

    fun emptyBlockedResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    /**
     * Cosmetic CSS hiding rules for the given page host (generic slots + site-specific + Reddit).
     */
    fun cosmeticCss(pageHost: String?): String {
        if (!isActiveFor(pageHost)) return ""
        val h = normalizeHost(pageHost) ?: ""
        val selectors = mutableListOf<String>()
        selectors.addAll(SLOTS)
        for ((sites, sel) in SLOTS_BY_SITE) {
            if (sites.any { h == it || h.endsWith(".$it") }) {
                selectors.add(sel)
            }
        }
        if (h == "reddit.com" || h.endsWith(".reddit.com")) {
            selectors.addAll(REDDIT_SLOTS)
        }
        return selectors.joinToString(", ") + " { display: none !important; }"
    }

    private fun normalizeHost(host: String?): String? {
        if (host.isNullOrBlank()) return null
        val lower = host.lowercase()
        return if (lower.startsWith("www.")) lower.removePrefix("www.") else lower
    }

    private fun sameSite(a: String, b: String): Boolean {
        val na = a.removePrefix("www.")
        val nb = b.removePrefix("www.")
        if (na == nb) return true
        val tailA = na.split(".").takeLast(2).joinToString(".")
        val tailB = nb.split(".").takeLast(2).joinToString(".")
        return tailA == tailB
    }

    private fun matchesUnwanted(host: String): Boolean {
        for (domain in UNWANTED) {
            if (host == domain || host.endsWith(".$domain")) return true
        }
        return false
    }

    companion object {
        /** Exact 44 domains from Search-iOS Shield.swift. */
        val UNWANTED = listOf(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "googletagservices.com", "google-analytics.com", "googletagmanager.com",
            "adservice.google.com", "amazon-adsystem.com", "adnxs.com", "adsrvr.org",
            "criteo.com", "criteo.net", "taboola.com", "outbrain.com",
            "rubiconproject.com", "pubmatic.com", "openx.net", "casalemedia.com",
            "smartadserver.com", "sharethrough.com", "indexww.com", "bidswitch.net",
            "33across.com", "teads.tv", "moatads.com", "adroll.com",
            "scorecardresearch.com", "quantserve.com", "chartbeat.com",
            "hotjar.com", "mouseflow.com", "fullstory.com", "clarity.ms",
            "mixpanel.com", "amplitude.com", "segment.com", "segment.io",
            "branch.io", "appsflyer.com", "adjust.com", "analytics.tiktok.com",
            "connect.facebook.net", "ads-twitter.com", "analytics.twitter.com"
        )

        /** Exact cosmetic slots from Search-iOS Shield.swift. */
        val SLOTS = listOf(
            ".adsbygoogle", "ins.adsbygoogle", "[id^=\"google_ads_\"]",
            "[id^=\"div-gpt-ad\"]", "[id^=\"taboola-\"]", "#taboola-below-article",
            "iframe[src*=\"doubleclick.net\"]", "iframe[src*=\"googlesyndication\"]",
            "iframe[src*=\"amazon-adsystem\"]",
            ".ad-slot", ".ad-slot-container", ".top-banner-ad-container",
            ".ad-leaderboard", ".ad-billboard", ".ad-giga", ".ad-mpu", ".ad-mrec",
            ".ad-unit", ".adunit", ".adslot", ".dfp-ad", ".gpt-ad", ".w_ad"
        )

        val SLOTS_BY_SITE = listOf(
            listOf("as.com", "elpais.com") to ".ad",
            listOf("theguardian.com") to ".top-fronts-banner-ad-container",
            listOf("independent.co.uk", "the-independent.com") to "#billboard-wrapper",
            listOf("cnn.com") to ".ad-slot-header__wrapper"
        )

        val REDDIT_SLOTS = listOf(
            "shreddit-ad-post", "shreddit-comments-page-ad", "shreddit-sidebar-ad",
            "shreddit-dynamic-ad-link", "comment-tree-ad", ".promotedlink"
        )

        val YOUTUBE_PATHS = listOf(
            "/api/stats/ads", "/pagead/", "/ptracking", "/get_midroll_info",
            "/youtubei/v1/player/ad_break", "/pcs/activeview"
        )
    }
}
