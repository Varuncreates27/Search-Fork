package com.search.browser.web

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.WebResourceResponse
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.search.browser.R
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Universal, lightweight, zero-breakage Ad & Tracker Shield:
 * 1) Built-in real upstream core (~11,370 deduplicated domains from Peter Lowe, HaGeZi Native
 *    Telemetry, AdGuard Mobile/Cookies, uBlock Privacy/Filters/Badware in ~69 KB res/raw/shield_hosts.gz)
 * 2) Automatic background live sync of HaGeZi Multi-Light (~82,000+ daily-maintained zero-breakage
 *    domains cached in filesDir/shield_live.gz -> ~86,000+ total rules with 0 KB APK bloat)
 * 3) Universal third-party ad/tracker/telemetry subdomain heuristic + EasyList/EasyPrivacy path rules
 * 4) Real EasyList generic cosmetic CSS + Document-Start fetch/XHR/sendBeacon/popup/GPC guard
 * 5) True Chromium net::ERR_FAILED rejection + runtime safe-site/CDN allowlist + YouTube protection
 */
class Shield(context: Context) {
    private val appContext = context.applicationContext
    private val sp = appContext.getSharedPreferences("search_prefs", Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val paused = mutableSetOf<String>()
    private val blockedAtomic = AtomicInteger(sp.getInt("shield.blocked_total", 0))
    private val syncingAtomic = AtomicBoolean(false)
    private val liveFile = File(appContext.filesDir, "shield_live.gz")

    @Volatile
    private var loadedDomains: Set<String>? = null
    private val loadLock = Any()

    @Volatile
    var blockAnnoyances: Boolean = sp.getBoolean("shield.annoyances", true)

    var version by mutableIntStateOf(0)
        private set

    var blockedCount by mutableIntStateOf(blockedAtomic.get())
        private set

    var ruleCount by mutableIntStateOf(11370)
        private set

    var syncingLists by mutableStateOf(false)
        private set

    var liveListActive by mutableStateOf(liveFile.exists() && liveFile.length() > 10_000L)
        private set

    init {
        sp.getStringSet("shield.paused", emptySet())?.let { paused.addAll(it) }
        Thread {
            ensureDomainsLoaded()
            // Auto-sync live HaGeZi Multi-Light filter list if never synced or > 7 days old
            val lastSync = sp.getLong("shield.live_sync_ms", 0L)
            val stale = System.currentTimeMillis() - lastSync > 7L * 24L * 60L * 60L * 1000L
            if (enabled && (!liveFile.exists() || stale)) {
                syncLiveListsInternal()
            }
        }.apply {
            isDaemon = true
            name = "search-shield-init"
            start()
        }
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

    fun recordBlocked() {
        val next = blockedAtomic.incrementAndGet()
        if (next % 5 == 0 || next < 50) {
            sp.edit().putInt("shield.blocked_total", next).apply()
        }
        mainHandler.post { blockedCount = next }
    }

    /** Manually or automatically syncs the upstream HaGeZi Multi-Light filter list (~82K rules). */
    fun syncLiveLists() {
        Thread { syncLiveListsInternal() }.apply {
            isDaemon = true
            name = "search-shield-sync"
            start()
        }
    }

    private fun syncLiveListsInternal() {
        if (!syncingAtomic.compareAndSet(false, true)) return
        mainHandler.post { syncingLists = true }
        try {
            val tmp = File(appContext.filesDir, "shield_live.gz.tmp")
            var count = 0
            val conn = (URL(LIVE_LIST_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 25_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Search-Android-Shield/1.0")
            }
            try {
                if (conn.responseCode in 200..299) {
                    BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { br ->
                        GZIPOutputStream(FileOutputStream(tmp)).use { gz ->
                            val sb = StringBuilder(8192)
                            while (true) {
                                val raw = br.readLine() ?: break
                                val line = raw.trim().lowercase()
                                if (line.isEmpty() || line[0] == '#' || line[0] == '!') continue
                                if (line.indexOf('.') <= 0 || line.indexOf(' ') >= 0) continue
                                if (line in RUNTIME_SAFE_ALLOW) continue
                                sb.append(line).append('\n')
                                count++
                                if (sb.length >= 8192) {
                                    gz.write(sb.toString().toByteArray(Charsets.UTF_8))
                                    sb.setLength(0)
                                }
                            }
                            if (sb.isNotEmpty()) {
                                gz.write(sb.toString().toByteArray(Charsets.UTF_8))
                            }
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
            if (count >= 10_000 && tmp.length() > 50_000L) {
                if (liveFile.exists()) liveFile.delete()
                tmp.renameTo(liveFile)
                sp.edit().putLong("shield.live_sync_ms", System.currentTimeMillis()).apply()
                reloadDomains()
                mainHandler.post {
                    liveListActive = true
                    version++
                }
            } else {
                tmp.delete()
            }
        } catch (_: Exception) {
            // Silent fallback to built-in 11,370-domain core when offline
        } finally {
            syncingAtomic.set(false)
            mainHandler.post { syncingLists = false }
        }
    }

    private fun reloadDomains(): Set<String> {
        synchronized(loadLock) {
            loadedDomains = null
            return ensureDomainsLoaded()
        }
    }

    private fun ensureDomainsLoaded(): Set<String> {
        loadedDomains?.let { return it }
        synchronized(loadLock) {
            loadedDomains?.let { return it }
            val hasLive = liveFile.exists() && liveFile.length() > 10_000L
            val set = HashSet<String>(if (hasLive) 96_000 else 16_000)
            // 1. Built-in upstream core (~11,370 domains, ~69 KB gz)
            try {
                appContext.resources.openRawResource(R.raw.shield_hosts).use { raw ->
                    readGzipDomainsInto(raw, set)
                }
            } catch (_: Exception) {
                set.addAll(CORE_FALLBACK)
            }
            // 2. Live-synced upstream HaGeZi Multi-Light list (~82,000 domains) if cached
            if (hasLive) {
                try {
                    FileInputStream(liveFile).use { fis ->
                        readGzipDomainsInto(fis, set)
                    }
                } catch (_: Exception) {
                }
            }
            set.removeAll(RUNTIME_SAFE_ALLOW)
            loadedDomains = set
            val total = set.size
            mainHandler.post {
                ruleCount = total
                liveListActive = hasLive
            }
            return set
        }
    }

    private fun readGzipDomainsInto(stream: java.io.InputStream, out: MutableSet<String>) {
        GZIPInputStream(stream).use { gz ->
            BufferedReader(InputStreamReader(gz, Charsets.UTF_8)).use { br ->
                while (true) {
                    val line = br.readLine() ?: break
                    val trimmed = line.trim()
                    if (trimmed.isNotEmpty() && trimmed[0] != '#') {
                        out.add(trimmed)
                    }
                }
            }
        }
    }

    /**
     * Network-level request check (called on WebView IO thread from shouldInterceptRequest
     * and from the Document-Start JS guard).
     */
    fun shouldBlockRequest(requestUrl: String, pageHost: String?): Boolean {
        if (!isActiveFor(pageHost)) return false
        val uri = try { Uri.parse(requestUrl) } catch (_: Exception) { return false }
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "http" && scheme != "https") return false
        val reqHost = uri.host?.lowercase() ?: return false
        val path = (uri.path ?: "").lowercase()
        val query = (uri.query ?: "").lowercase()
        val normalizedPage = normalizeHost(pageHost)

        // Never block runtime-protected critical CDNs, logins, payments, or DNS endpoints
        if (isProtectedSafeHost(reqHost)) return false

        val onYouTube = normalizedPage != null &&
            (normalizedPage == "youtube.com" || normalizedPage.endsWith(".youtube.com") ||
                normalizedPage == "youtube-nocookie.com" || normalizedPage.endsWith(".youtube-nocookie.com"))

        // YouTube's blocker decoy script & video CDN: keep YouTube playback 100% unbroken.
        if (onYouTube) {
            if (reqHost == "static.doubleclick.net" && path == "/instream/ad_status.js") return false
            if (reqHost == "googlevideo.com" || reqHost.endsWith(".googlevideo.com")) return false
            if (reqHost == "s.youtube.com") return false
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

        val isThirdParty = normalizedPage == null || !sameSite(reqHost, normalizedPage)

        // High-signal EasyList / EasyPrivacy URL path rules
        if (matchesAdPath(reqHost, path, isThirdParty)) return true

        // Third-party domain blocklist (built-in 11K + live-synced 82K) + universal subdomain heuristic
        if (isThirdParty) {
            if ((reqHost == "vk.com" || reqHost == "www.vk.com") && path.startsWith("/rtrg")) return true
            if (matchesBlockedDomain(reqHost) || matchesHeuristicSubdomain(reqHost)) return true
        }

        return false
    }

    /**
     * Returns a WebResourceResponse with a null InputStream so Chromium immediately fails
     * the subresource with net::ERR_FAILED (matching uBlock Origin / DNS NXDOMAIN behavior
     * for fetch(no-cors), XHR, <script>, <img>, and <object>/<embed>).
     */
    fun blockedResponse(): WebResourceResponse =
        WebResourceResponse(null, null, null)

    /**
     * Cosmetic CSS hiding rules for the given page host (generic EasyList slots + site-specific + Reddit).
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
        if (blockAnnoyances) {
            selectors.addAll(ANNOYANCE_SLOTS)
        }
        return selectors.joinToString(", ") +
            " { display: none !important; visibility: hidden !important; height: 0 !important; min-height: 0 !important; }"
    }

    private fun isProtectedSafeHost(host: String): Boolean {
        if (host in RUNTIME_SAFE_ALLOW) return true
        for (safeSuffix in RUNTIME_SAFE_SUFFIXES) {
            if (host == safeSuffix || host.endsWith(".$safeSuffix")) return true
        }
        return false
    }

    private fun matchesAdPath(reqHost: String, path: String, isThirdParty: Boolean): Boolean {
        if (path.isEmpty() || path == "/") return false
        // Universal ad script & banner filenames/paths (safe even on first-party)
        if (path.endsWith("/pagead.js") || path.endsWith("/adsbygoogle.js") ||
            path.endsWith("/advertisement.js") || path.endsWith("/ads.js") ||
            path.endsWith("/ad.js") || path.endsWith("/adframe.js") || path.endsWith("/popunder.js")
        ) return true
        if (path.contains("/widget/ads.") || path.contains("/ads/ads.js") ||
            path.contains("_ads_banner.") || path.contains("/advertising_ads_") ||
            path.contains("/banner_ads") || path.contains("/ad_banner") ||
            path.startsWith("/gampad/ads") || path.startsWith("/doubleclick/ad") ||
            path.startsWith("/adserver/") || path.startsWith("/pagead/") ||
            path.startsWith("/tracking/pixel") || path.startsWith("/analytics/collect")
        ) return true
        if ((reqHost == "google.com" || reqHost.endsWith(".google.com")) && path.startsWith("/pagead/")) {
            return true
        }
        // Third-party tracker/analytics/ad script signatures (EasyPrivacy)
        if (isThirdParty) {
            if (path.endsWith("/fbevents.js") || path.endsWith("/gtag/js") || path.endsWith("/gtm.js") ||
                path.endsWith("/analytics.js") || path.endsWith("/ga.js") || path.endsWith("/bat.js") ||
                path.endsWith("/uwt.js") || path.endsWith("/clarity.js") || path.endsWith("/matomo.js") ||
                path.endsWith("/piwik.js") || path.endsWith("/prebid.js") || path.endsWith("/gpt.js") ||
                path.endsWith("/metrika/tag.js") || path.endsWith("/system/context.js") ||
                path.endsWith("/bugsnag.min.js") || path.contains("/hotjar-") ||
                path.startsWith("/g/collect") || path.startsWith("/j/collect") ||
                path.startsWith("/r/collect") || path.contains("/coinhive") || path.contains("/coinimp")
            ) return true
        }
        return false
    }

    private fun matchesBlockedDomain(host: String): Boolean {
        val domains = ensureDomainsLoaded()
        if (host in domains) return true
        var dot = host.indexOf('.')
        while (dot > 0 && dot < host.length - 1) {
            val parent = host.substring(dot + 1)
            if (parent in domains) return true
            dot = host.indexOf('.', dot + 1)
        }
        return false
    }

    /**
     * Universal zero-bloat heuristic for third-party ad/tracker/telemetry subdomains.
     * Catches unknown or newly created ad/tracker hosts across the web without needing list updates.
     */
    private fun matchesHeuristicSubdomain(host: String): Boolean {
        val parts = host.split('.')
        if (parts.size < 3) return false
        val first = parts[0]
        if (first in HEURISTIC_SUBDOMAINS) return true
        for (prefix in HEURISTIC_PREFIXES) {
            if (first.startsWith(prefix)) return true
        }
        if (parts.size >= 4) {
            val second = parts[1]
            if (second in HEURISTIC_SECOND_LABELS && first in HEURISTIC_TELEMETRY_PREFIXES) {
                return true
            }
        }
        return false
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
        return registrableDomain(na) == registrableDomain(nb)
    }

    private fun registrableDomain(host: String): String {
        val parts = host.split('.')
        if (parts.size <= 2) return host
        val lastTwo = "${parts[parts.size - 2]}.${parts[parts.size - 1]}"
        return if (lastTwo in TWO_PART_TLDS && parts.size >= 3) {
            "${parts[parts.size - 3]}.$lastTwo"
        } else {
            lastTwo
        }
    }

    companion object {
        private const val LIVE_LIST_URL =
            "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/wildcard/light-onlydomains.txt"

        private val TWO_PART_TLDS = setOf(
            "co.uk", "org.uk", "ac.uk", "com.au", "net.au", "co.jp", "ne.jp",
            "co.in", "com.br", "com.cn", "co.kr", "com.tw", "com.mx", "co.nz", "co.za"
        )

        /** Runtime allowlist guaranteeing zero breakage on critical CDNs, logins, payments & DNS. */
        private val RUNTIME_SAFE_ALLOW = setOf(
            "google.com", "www.google.com", "accounts.google.com", "mail.google.com",
            "apis.google.com", "fonts.googleapis.com", "fonts.gstatic.com", "ajax.googleapis.com",
            "gstatic.com", "www.gstatic.com", "recaptcha.net", "www.recaptcha.net",
            "youtube.com", "www.youtube.com", "m.youtube.com", "googlevideo.com",
            "github.com", "api.github.com", "raw.githubusercontent.com",
            "avatars.githubusercontent.com", "objects.githubusercontent.com",
            "wikipedia.org", "en.wikipedia.org", "upload.wikimedia.org",
            "reddit.com", "www.reddit.com", "i.redd.it", "v.redd.it",
            "amazon.com", "www.amazon.com", "m.media-amazon.com",
            "images-na.ssl-images-amazon.com", "images-eu.ssl-images-amazon.com",
            "cloudflare.com", "challenges.cloudflare.com", "cdnjs.cloudflare.com",
            "cdn.jsdelivr.net", "unpkg.com", "code.jquery.com",
            "stripe.com", "js.stripe.com", "checkout.stripe.com", "api.stripe.com",
            "paypal.com", "www.paypalobjects.com", "checkout.razorpay.com", "api.razorpay.com",
            "dns.google", "cloudflare-dns.com", "login.microsoftonline.com", "auth0.com",
            "is1-ssl.mzstatic.com", "static.xx.fbcdn.net", "pbs.twimg.com", "abs.twimg.com",
            "cdn.discordapp.com", "assets.nflxext.com", "i.scdn.co", "static-cdn.jtvnw.net",
            "player.vimeo.com", "cdn.sstatic.net"
        )

        private val RUNTIME_SAFE_SUFFIXES = listOf(
            "media-amazon.com", "ssl-images-amazon.com", "ytimg.com", "ggpht.com",
            "githubusercontent.com", "wikimedia.org", "stripe.com", "paypalobjects.com",
            "razorpay.com", "recaptcha.net", "challenges.cloudflare.com"
        )

        private val HEURISTIC_SUBDOMAINS = setOf(
            "ad", "ads", "adserver", "adservice", "adservices", "adclick", "adtech", "adfox",
            "adlog", "ads-api", "ads-sg", "adx", "afs", "pagead", "pagead2", "pubads",
            "securepubads", "googleads", "googleads4", "partnerads", "bingads", "unityads",
            "iadsdk", "analytics", "analytics-api", "analytics-sg", "analyticsengine",
            "appmetrica", "metrika", "telemetry", "metrics", "metrics2", "smetrics", "nmetrics",
            "logservice", "logservice1", "logbak", "iot-logser", "iot-eu-logser",
            "tracker", "tracking", "trk", "pixel", "pixels", "beacon", "beacons", "qevents",
            "advertising", "adtago", "advice-ads", "click", "popads", "popunder"
        )

        private val HEURISTIC_PREFIXES = listOf(
            "ads-", "ad-", "analytics-", "metrics-", "telemetry-", "tracking-", "pixel-",
            "logser", "bdapi-ads", "bdapi-in-ads", "sdkconfig"
        )

        private val HEURISTIC_SECOND_LABELS = setOf("ads", "ad", "analytics", "telemetry", "metrics", "data")
        private val HEURISTIC_TELEMETRY_PREFIXES = setOf(
            "adx", "ck", "data", "api", "globalapi", "sdkconfig", "settings-win",
            "vortex", "vortex-win", "watson", "browser", "events"
        )

        /**
         * Document-Start JS guard installed on all origins:
         * 1) Injects universal EasyList cosmetic hiding CSS before <body> parses
         * 2) Sets Global Privacy Control (navigator.globalPrivacyControl = true) & DNT
         * 3) Blocks popups/popunders navigating to ad/tracker hosts
         * 4) Rejects blocked fetch() / XHR / sendBeacon() calls synchronously with standard network errors
         * Skips fetch/XHR interception on YouTube so YouTubeAds.PAGE_SCRIPT's anti-adblock bypass stays intact.
         */
        val DOCUMENT_START_GUARD: String = """
(function(){
  'use strict';
  if (window.__searchShieldGuard) return;
  window.__searchShieldGuard = true;
  try {
    if (!('globalPrivacyControl' in navigator)) {
      Object.defineProperty(navigator, 'globalPrivacyControl', { get: function(){ return true; }, configurable: true });
    }
    if (!navigator.doNotTrack || navigator.doNotTrack === 'unspecified') {
      Object.defineProperty(navigator, 'doNotTrack', { get: function(){ return '1'; }, configurable: true });
    }
  } catch(e) {}
  var bridge = window.SearchShield;
  if (!bridge) return;
  function injectCss() {
    try {
      var root = document.head || document.documentElement;
      if (!root) return false;
      var st = document.getElementById('search-shield');
      if (!st) {
        st = document.createElement('style');
        st.id = 'search-shield';
        root.appendChild(st);
      }
      var css = bridge.cosmeticCss(location.href || '');
      if (css && st.textContent !== css) st.textContent = css;
      return true;
    } catch(e) { return false; }
  }
  if (!injectCss()) {
    document.addEventListener('DOMContentLoaded', injectCss, { once: true });
    try {
      var mo = new MutationObserver(function() { if (injectCss()) mo.disconnect(); });
      mo.observe(document, { childList: true, subtree: true });
    } catch(e) {}
  }
  var h = (location.hostname || '').toLowerCase();
  if (h === 'youtube.com' || h.endsWith('.youtube.com') || h === 'youtube-nocookie.com' || h.endsWith('.youtube-nocookie.com')) {
    return;
  }
  function resolveUrl(u) {
    try { return new URL(String(u), location.href).href; } catch(e) { return String(u || ''); }
  }
  function blocked(u) {
    try {
      var abs = resolveUrl(u);
      return abs && (abs.indexOf('http://') === 0 || abs.indexOf('https://') === 0) &&
        bridge.isBlocked(abs, location.href || '');
    } catch(e) { return false; }
  }
  try {
    var origOpen = window.open;
    if (typeof origOpen === 'function') {
      window.open = function(url) {
        if (url && blocked(url)) return null;
        return origOpen.apply(this, arguments);
      };
    }
  } catch(e) {}
  try {
    var origFetch = window.fetch;
    if (typeof origFetch === 'function') {
      window.fetch = function(input, init) {
        var u = (typeof input === 'string' || input instanceof URL) ? input : (input && input.url);
        if (u && blocked(u)) return Promise.reject(new TypeError('Failed to fetch'));
        return origFetch.apply(this, arguments);
      };
    }
  } catch(e) {}
  try {
    var X = XMLHttpRequest.prototype, oOpen = X.open, oSend = X.send, flags = new WeakMap();
    X.open = function(method, url) {
      flags.set(this, !!blocked(url));
      return oOpen.apply(this, arguments);
    };
    X.send = function() {
      if (flags.get(this)) {
        var xhr = this;
        setTimeout(function() {
          try {
            xhr.dispatchEvent(new ProgressEvent('error'));
            xhr.dispatchEvent(new ProgressEvent('loadend'));
          } catch(e) {}
        }, 0);
        return;
      }
      return oSend.apply(this, arguments);
    };
  } catch(e) {}
  try {
    var oBeacon = navigator.sendBeacon;
    if (typeof oBeacon === 'function') {
      navigator.sendBeacon = function(url, data) {
        if (blocked(url)) return false;
        return oBeacon.apply(this, arguments);
      };
    }
  } catch(e) {}
})();
        """.trimIndent()

        private val CORE_FALLBACK = listOf(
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

        /** Universal EasyList-derived generic cosmetic ad slot selectors (safe across real sites). */
        val SLOTS = listOf(
            ".adsbygoogle", "ins.adsbygoogle", "[id^=\"google_ads_\"]",
            "[id^=\"div-gpt-ad\"]", "[id^=\"taboola-\"]", "#taboola-below-article",
            "[id^=\"outbrain_widget_\"]", "[id^=\"yandex_rtb_\"]", "[id^=\"ad-container\"]",
            "[id^=\"ad_banner\"]", "[id^=\"ad-banner\"]", "[id^=\"ads-banner\"]",
            "iframe[src*=\"doubleclick.net\"]", "iframe[src*=\"googlesyndication\"]",
            "iframe[src*=\"amazon-adsystem\"]", "iframe[src*=\"adnxs.com\"]",
            "iframe[src*=\"taboola.com\"]", "iframe[src*=\"outbrain.com\"]",
            "iframe[src*=\"criteo.\"]", "iframe[src*=\"rubiconproject\"]",
            "object[data*=\"_ads_banner\"]", "embed[src*=\"_ads_banner\"]", "img[src*=\"_ads_banner\"]",
            ".adbox", ".adsbox", ".banner_ads", ".banner-ads", ".textads", ".text-ads",
            "[data-ads]", "[data-ad-slot]", "[data-ad-client]", "[data-ad-unit]",
            "[aria-label=\"Advertisement\"]", "[aria-label=\"Sponsored\"]",
            ".ad-banner", ".ad-box", ".ad-wrapper", ".ad-container", ".ad-placeholder",
            ".ad-slot", ".ad-slot-container", ".top-banner-ad-container",
            ".ad-leaderboard", ".ad-billboard", ".ad-giga", ".ad-mpu", ".ad-mrec",
            ".ad-unit", ".adunit", ".adslot", ".dfp-ad", ".gpt-ad", ".w_ad",
            ".sponsored-ad", ".sponsored-banner", ".sticky-ad", ".interstitial-ad",
            ".popup-ad", ".overlay-ad", ".video-ads", ".native-ad"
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

        /** Cookie consent banners, GDPR popups, and "Open in App" nag bars (toggleable in Settings). */
        val ANNOYANCE_SLOTS = listOf(
            "#onetrust-consent-sdk", "#onetrust-banner-sdk", ".onetrust-pc-dark-filter",
            "#CybotCookiebotDialog", "#CybotCookiebotDialogBodyUnderlay",
            "#didomi-host", ".didomi-popup-container", "#didomi-notice",
            ".qc-cmp2-container", "#qc-cmp2-ui", ".qc-cmp-cleanslate",
            "#truste-consent-track", "#consent_blackbar", ".truste_box_overlay",
            "#cookie-law-info-bar", ".cky-consent-container", ".cky-overlay",
            ".osano-cm-window", ".klaro", "#cmplz-cookiebanner-container",
            ".cc-window", ".cc-banner", "#cookie-notice", "#cookie-banner",
            "#cookieBanner", "#cookie-consent", "#cookieConsent", ".cookie-banner",
            ".cookie-consent", ".cookie-notice", ".cookie-popup", ".cookie-modal",
            ".gdpr-banner", "#gdpr-cookie-message", "[id^=\"sp_message_container_\"]",
            "div[class*=\"sp_veil\"]", "[aria-label*=\"cookie\" i][role=\"dialog\"]",
            "[aria-label*=\"consent\" i][role=\"dialog\"]",
            // Reddit / X / Pinterest / Quora "Open in App" nags
            "xpromo-app-selector", "xpromo-bottom-sheet", "shreddit-async-loader[bundlename=\"xpromo_app_selector\"]",
            ".XPromoPopup", ".XPromoPill", "[data-testid=\"xpromo-banner\"]",
            "div[data-test-id=\"open-in-app-banner\"]", ".app-install-banner",
            ".smartbanner", "#smartbanner"
        )

        /** Unlocks body/html scroll if a hidden cookie banner left overflow:hidden behind. */
        val ANNOYANCE_UNLOCK_SCRIPT = """
            (function(){
              try {
                var els = [document.documentElement, document.body];
                els.forEach(function(el){
                  if (!el) return;
                  var cs = getComputedStyle(el);
                  if (cs.overflow === 'hidden' || cs.overflowY === 'hidden') {
                    var cls = (el.className || '').toString().toLowerCase();
                    if (/cookie|consent|gdpr|cmp|onetrust|didomi|sp-message|no-scroll|modal-open/.test(cls)) {
                      el.style.setProperty('overflow', 'auto', 'important');
                      el.style.setProperty('overflow-y', 'auto', 'important');
                    }
                  }
                });
              } catch(_) {}
            })();
        """.trimIndent()

        val YOUTUBE_PATHS = listOf(
            "/api/stats/ads", "/pagead/", "/ptracking", "/get_midroll_info",
            "/youtubei/v1/player/ad_break", "/pcs/activeview"
        )
    }
}
