package com.search.browser.web

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.ScriptHandler
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.search.browser.model.Address
import com.search.browser.model.Choice
import com.search.browser.model.Sites
import org.json.JSONObject

interface WebCallbacks {
    fun onUrlChanged(url: String)
    fun onTitleChanged(title: String)
    fun onFaviconReceived(icon: Bitmap)
    fun onProgressChanged(progress: Int)
    fun onLoadingChanged(loading: Boolean)
    fun onHistoryStateChanged(canBack: Boolean, canForward: Boolean)
    fun onScrollDelta(dy: Int, scrollY: Int)
    fun onPageFinished(url: String, title: String)
    fun onLinkPeek(url: String)
    fun onDownloadRequested(url: String, userAgent: String, contentDisposition: String, mimeType: String)
    fun onZapMessage(json: JSONObject)
    fun onFindMatches(activeOrdinal: Int, totalMatches: Int)
    fun onShowFileChooser(callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams): Boolean
    fun onEnterFullscreen(view: View, callback: WebChromeClient.CustomViewCallback)
    fun onExitFullscreen()
    fun onMediaPlayingChanged(playing: Boolean, hasVideo: Boolean = false) {}
}

/**
 * Custom WebView with scroll-delta reporting (for Search's scroll-folding Pill),
 * Ephemeral Private WebView isolation, Android Autofill/Passkeys, Shield network/cosmetic blocking,
 * YouTubeAds dual-script injection, Zap Hide Elements, Reader + Markdown mode,
 * What's Playing media observer, and snapshot capture.
 */
@SuppressLint("SetJavaScriptEnabled")
class SearchWebView(
    context: Context,
    val isPrivate: Boolean,
    private val shield: Shield,
    private val sites: Sites,
    private val siteStyles: SiteStyles,
    private val isDuskEnabled: () -> Boolean,
    private val isSiteStylesEnabled: () -> Boolean,
    private val isPreventTracking: () -> Boolean,
    private val isBackgroundAudioEnabled: () -> Boolean,
    private val isMediaPlaying: () -> Boolean,
    private val callbacks: WebCallbacks
) : WebView(context) {

    @Volatile
    var currentPageHost: String? = null
        private set

    /** True while hosted off-screen in WebViewStage so background audio keeps playing without stealing touches. */
    @Volatile
    var isBackgroundHosted: Boolean = false

    private val mainHandler = Handler(Looper.getMainLooper())
    private val defaultUserAgent: String
    private var ytPageScriptHandler: ScriptHandler? = null
    private var ytSkipperScriptHandler: ScriptHandler? = null
    private var shieldGuardScriptHandler: ScriptHandler? = null
    private var bgAudioDocStartHandler: ScriptHandler? = null

    init {
        defaultUserAgent = settings.userAgentString
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_YES
        applyWebViewProfileIfSupported()
        configureSettings()
        configureClients()
        installDocumentStartScriptsIfSupported()

        addJavascriptInterface(object {
            @JavascriptInterface
            fun isBlocked(requestUrl: String, pageUrl: String): Boolean {
                val host = Address.rawHost(pageUrl) ?: currentPageHost
                val blocked = shield.shouldBlockRequest(requestUrl, host)
                if (blocked) shield.recordBlocked()
                return blocked
            }

            @JavascriptInterface
            fun cosmeticCss(pageUrl: String): String {
                val host = Address.rawHost(pageUrl) ?: currentPageHost
                return shield.cosmeticCss(host)
            }
        }, "SearchShield")

        addJavascriptInterface(object {
            @JavascriptInterface
            fun postMessage(payload: String) {
                mainHandler.post {
                    try {
                        callbacks.onZapMessage(JSONObject(payload))
                    } catch (_: Exception) {
                    }
                }
            }
        }, "AndroidZap")

        addJavascriptInterface(object {
            @JavascriptInterface
            fun onMediaState(playing: Boolean, hasVideo: Boolean) {
                mainHandler.post { callbacks.onMediaPlayingChanged(playing, hasVideo) }
            }
        }, "SearchMedia")

        setOnLongClickListener {
            val hit = hitTestResult
            when (hit.type) {
                HitTestResult.SRC_ANCHOR_TYPE -> {
                    val targetUrl = hit.extra
                    if (!targetUrl.isNullOrBlank() &&
                        (targetUrl.startsWith("http://") || targetUrl.startsWith("https://"))
                    ) {
                        callbacks.onLinkPeek(targetUrl)
                        return@setOnLongClickListener true
                    }
                }
                HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                    // For image links, hit.extra is the image src — requestFocusNodeHref gets the actual <a href>
                    val hrefHandler = Handler(Looper.getMainLooper()) { m ->
                        val href = m.data?.getString("url")
                        if (!href.isNullOrBlank() &&
                            (href.startsWith("http://") || href.startsWith("https://"))
                        ) {
                            callbacks.onLinkPeek(href)
                        }
                        true
                    }
                    requestFocusNodeHref(android.os.Message.obtain(hrefHandler))
                    return@setOnLongClickListener true
                }
            }
            // Fallback for modern SPAs / nested link cards (Google Search, Reddit, Wikipedia, YouTube)
            evaluateJavascript(
                "(function(){var l=window.__searchLastHref;if(l&&Date.now()-l.t<2000)return l.u;return '';})()"
            ) { raw ->
                val url = raw?.trim()?.removeSurrounding("\"")?.replace("\\/", "/") ?: ""
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    mainHandler.post { callbacks.onLinkPeek(url) }
                }
            }
            false
        }

        setFindListener { activeMatchOrdinal, numberOfMatches, isDoneCounting ->
            if (isDoneCounting) {
                callbacks.onFindMatches(activeMatchOrdinal, numberOfMatches)
            }
        }

        setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            callbacks.onDownloadRequested(url, userAgent, contentDisposition, mimeType)
        })
    }

    private fun applyWebViewProfileIfSupported() {
        if (!isPrivate) return
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                WebViewCompat.setProfile(this, "search_private_ephemeral")
            }
        } catch (_: Exception) {
        }
    }

    private fun configureSettings() {
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = !isPrivate
            builtInZoomControls = true
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
            mediaPlaybackRequiresUserGesture = false
            setSupportMultipleWindows(false)
            allowFileAccess = false
            allowContentAccess = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            if (isPrivate) {
                cacheMode = WebSettings.LOAD_NO_CACHE
                @Suppress("DEPRECATION")
                saveFormData = false
                databaseEnabled = false
            }
        }
        applyTrackingPolicy()
    }

    override fun loadUrl(url: String) {
        if (isPreventTracking() && (url.startsWith("http://") || url.startsWith("https://"))) {
            super.loadUrl(url, mapOf("Sec-GPC" to "1", "DNT" to "1"))
        } else {
            super.loadUrl(url)
        }
    }

    fun applyTrackingPolicy() {
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cm.setAcceptThirdPartyCookies(this, !isPreventTracking())
    }

    fun applyDarkMode(@Suppress("UNUSED_PARAMETER") isDark: Boolean) {
        // Never enable Chromium's forced algorithmic darkening: it partially inverts sites like
        // m.youtube.com (white header + inverted pink logo + black body). Native sites receive
        // @media (prefers-color-scheme: dark) cleanly via DayNight mode; user-toggled Dusk handles
        // light-only pages on demand.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, false)
        }
    }

    fun applySitePrefs(url: String?) {
        if (isPrivate) {
            settings.textZoom = 100
            settings.userAgentString = defaultUserAgent
            return
        }
        val prefs = sites.prefs(url)
        val zoomPercent = ((prefs.zoom ?: 1.0) * 100.0).toInt().coerceIn(50, 300)
        settings.textZoom = zoomPercent
        val desktop = prefs.desktop == true
        settings.userAgentString = if (desktop) DESKTOP_UA else defaultUserAgent
    }

    fun refreshScriptsForShield() {
        ytPageScriptHandler?.remove()
        ytSkipperScriptHandler?.remove()
        shieldGuardScriptHandler?.remove()
        ytPageScriptHandler = null
        ytSkipperScriptHandler = null
        shieldGuardScriptHandler = null
        installDocumentStartScriptsIfSupported()
    }

    private fun installDocumentStartScriptsIfSupported() {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        // Always register Background Audio visibility guard BEFORE any site JS runs (even if Shield is off)
        if (bgAudioDocStartHandler == null) {
            try {
                bgAudioDocStartHandler = WebViewCompat.addDocumentStartJavaScript(
                    this, MediaTracker.BACKGROUND_PLAY_DOC_START_SCRIPT, setOf("*")
                )
            } catch (_: Exception) {
            }
        }
        if (!shield.enabled) return
        try {
            shieldGuardScriptHandler = WebViewCompat.addDocumentStartJavaScript(
                this, Shield.DOCUMENT_START_GUARD, setOf("*")
            )
        } catch (_: Exception) {
        }
        val ytOrigins = setOf(
            "https://youtube.com",
            "https://www.youtube.com",
            "https://m.youtube.com",
            "https://music.youtube.com",
            "https://youtube-nocookie.com",
            "https://www.youtube-nocookie.com"
        )
        try {
            ytPageScriptHandler = WebViewCompat.addDocumentStartJavaScript(
                this, YouTubeAds.PAGE_SCRIPT, ytOrigins
            )
            ytSkipperScriptHandler = WebViewCompat.addDocumentStartJavaScript(
                this, YouTubeAds.SKIPPER_SCRIPT, ytOrigins
            )
        } catch (_: Exception) {
        }
    }

    private fun configureClients() {
        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val reqUrl = request?.url?.toString() ?: return null
                // Never block the top-level document navigation itself, and sync host early.
                if (request.isForMainFrame) {
                    request.url?.host?.lowercase()?.let { currentPageHost = it }
                    return null
                }
                if (shield.shouldBlockRequest(reqUrl, currentPageHost)) {
                    shield.recordBlocked()
                    return shield.blockedResponse()
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false
                val scheme = uri.scheme?.lowercase() ?: return false
                if (scheme == "http" || scheme == "https" || scheme == "about" || scheme == "data") {
                    currentPageHost = uri.host?.lowercase()
                    applySitePrefs(uri.toString())
                    return false
                }
                // Non-web schemes (mailto:, tel:, intent:) handled safely without crashing.
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (!url.isNullOrBlank()) {
                    currentPageHost = Address.rawHost(url)
                    applySitePrefs(url)
                    callbacks.onUrlChanged(url)
                    injectEarlyScripts(url)
                }
                callbacks.onLoadingChanged(true)
                callbacks.onHistoryStateChanged(canGoBack(), canGoForward())
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                super.onPageCommitVisible(view, url)
                if (!url.isNullOrBlank()) {
                    injectCosmeticAndVeils(url)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                callbacks.onLoadingChanged(false)
                callbacks.onHistoryStateChanged(canGoBack(), canGoForward())
                if (!url.isNullOrBlank()) {
                    currentPageHost = Address.rawHost(url)
                    injectCosmeticAndVeils(url)
                    evaluateJavascript(LINK_TOUCH_TRACKER_SCRIPT, null)
                    callbacks.onPageFinished(url, title ?: "")
                }
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                callbacks.onProgressChanged(newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) callbacks.onTitleChanged(title)
            }

            override fun onReceivedIcon(view: WebView?, icon: Bitmap?) {
                if (icon != null) callbacks.onFaviconReceived(icon)
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                if (filePathCallback == null || fileChooserParams == null) return false
                return callbacks.onShowFileChooser(filePathCallback, fileChooserParams)
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) {
                    callbacks.onEnterFullscreen(view, callback)
                }
            }

            override fun onHideCustomView() {
                callbacks.onExitFullscreen()
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                val originUrl = request.origin?.toString()
                val sitePrefs = if (isPrivate) null else sites.prefs(originUrl)
                val granted = mutableListOf<String>()
                for (res in request.resources) {
                    when (res) {
                        PermissionRequest.RESOURCE_VIDEO_CAPTURE -> {
                            if (sitePrefs?.camera == Choice.ALLOW) granted.add(res)
                        }
                        PermissionRequest.RESOURCE_AUDIO_CAPTURE -> {
                            if (sitePrefs?.microphone == Choice.ALLOW) granted.add(res)
                        }
                        PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID -> granted.add(res)
                    }
                }
                if (granted.isNotEmpty()) {
                    request.grant(granted.toTypedArray())
                } else {
                    request.deny()
                }
            }
        }
    }

    private fun injectEarlyScripts(url: String) {
        val host = Address.rawHost(url)
        evaluateJavascript(MediaTracker.backgroundPlayScript(isBackgroundAudioEnabled()), null)
        if (shield.isActiveFor(host)) {
            evaluateJavascript(Shield.DOCUMENT_START_GUARD, null)
            if (YouTubeAds.isYouTubeHost(host)) {
                evaluateJavascript(YouTubeAds.PAGE_SCRIPT, null)
                evaluateJavascript(YouTubeAds.SKIPPER_SCRIPT, null)
            }
        }
        injectCosmeticAndVeils(url)
    }

    fun injectCosmeticAndVeils(url: String?, excludingVeilSelector: String? = null) {
        val host = Address.rawHost(url)
        val cosmetic = shield.cosmeticCss(host)
        evaluateJavascript(Zap.sheetScript("search-shield", cosmetic), null)
        if (shield.isActiveFor(host) && shield.blockAnnoyances) {
            evaluateJavascript(Shield.ANNOYANCE_UNLOCK_SCRIPT, null)
        }
        val hiddenCss = if (isPrivate) "" else sites.hiddenCss(url, excludingVeilSelector)
        evaluateJavascript(Zap.sheetScript("search-hidden", hiddenCss), null)

        // Per-site custom CSS ("Your own style for a site", SiteStyles.swift)
        if (!isPrivate && isSiteStylesEnabled()) {
            evaluateJavascript(siteStyles.injectScript(url), null)
        } else {
            evaluateJavascript(siteStyles.injectScript(null), null)
        }

        // Dusk ("Darken pages that stay light", Dusk.swift)
        val override = if (isPrivate) null else sites.prefs(url).duskOverride
        evaluateJavascript(Dusk.script(active = isDuskEnabled(), forceOverride = override), null)

        // Background audio guard + What's playing media observer
        evaluateJavascript(MediaTracker.backgroundPlayScript(isBackgroundAudioEnabled()), null)
        evaluateJavascript(MediaTracker.OBSERVER_SCRIPT, null)
    }

    override fun dispatchTouchEvent(ev: android.view.MotionEvent?): Boolean {
        if (isBackgroundHosted) return false
        return super.dispatchTouchEvent(ev)
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        // Keep Chromium WebView audio decoding alive when screen locks or app is backgrounded
        if (visibility != View.VISIBLE && isBackgroundAudioEnabled() && isMediaPlaying()) {
            super.onWindowVisibilityChanged(View.VISIBLE)
        } else {
            super.onWindowVisibilityChanged(visibility)
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        if (visibility != View.VISIBLE && isBackgroundAudioEnabled() && isMediaPlaying()) {
            super.onVisibilityChanged(changedView, View.VISIBLE)
        } else {
            super.onVisibilityChanged(changedView, visibility)
        }
    }

    fun captureFullBitmap(): Bitmap? {
        if (width <= 0 || height <= 0) return null
        return try {
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.translate(-scrollX.toFloat(), -scrollY.toFloat())
            draw(canvas)
            bmp
        } catch (_: Exception) {
            null
        }
    }

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        callbacks.onScrollDelta(t - oldt, t)
    }

    fun captureSnapshot(): Bitmap? {
        if (width <= 0 || height <= 0) return null
        return try {
            // RGB_565 + compact width saves ~65% RAM per tab thumbnail with zero visual loss
            val scale = (380f / width).coerceAtMost(0.45f)
            val bw = (width * scale).toInt().coerceAtLeast(1)
            val bh = (height * scale).toInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.RGB_565)
            val canvas = Canvas(bmp)
            val bg = (background as? android.graphics.drawable.ColorDrawable)?.color
                ?: android.graphics.Color.WHITE
            canvas.drawColor(bg)
            canvas.scale(scale, scale)
            canvas.translate(-scrollX.toFloat(), -scrollY.toFloat())
            draw(canvas)
            bmp
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        private const val LINK_TOUCH_TRACKER_SCRIPT =
            "(function(){if(window.__searchLinkHook)return;window.__searchLinkHook=true;" +
            "var rec=function(e){var el=e.target;if(el&&el.closest){var a=el.closest('a[href]');" +
            "if(a&&a.href&&/^https?:\\/\\//i.test(a.href)){window.__searchLastHref={u:a.href,t:Date.now()};return;}}" +
            "window.__searchLastHref=null;};" +
            "document.addEventListener('touchstart',rec,{passive:true,capture:true});" +
            "document.addEventListener('pointerdown',rec,{passive:true,capture:true});})();"
    }
}
