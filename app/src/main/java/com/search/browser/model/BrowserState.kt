package com.search.browser.model

import android.app.ActivityManager
import android.app.DownloadManager
import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.MediaStore
import android.util.Base64
import android.view.View
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebStorage
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.search.browser.BuildConfig
import com.search.browser.updater.AppUpdater
import com.search.browser.updater.ReleaseUpdate
import com.search.browser.updater.UpdateState
import com.search.browser.web.BackgroundAudioService
import com.search.browser.web.CleanLink
import com.search.browser.web.MarkdownReader
import com.search.browser.web.MediaTracker
import com.search.browser.web.Reader
import com.search.browser.web.SearchWebView
import com.search.browser.web.Shield
import com.search.browser.web.SiteStyles
import com.search.browser.web.WebCallbacks
import com.search.browser.web.Zap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID

data class PeekState(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val tab: Tab
)

data class QueuedLink(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val title: String,
    val host: String
)

enum class BrowseMode { TABS, PRIVATE, GHOST }

/**
 * Full Search Browser state combining Search-iOS mobile architecture with
 * Search macOS features: Spaces, Split View, Tab Groups, Pin & Live Folders,
 * Site Styles (CSS), Dusk, Site Shortcuts, Address Bar Commands, Capture Page,
 * Translate Page, Keep Awake, Try HTTPS First, and Arc/JSON Import & Export.
 */
class BrowserState(
    val appContext: Context,
    freshLaunch: Boolean = true
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val sessionFile = File(appContext.filesDir, "session.json")
    private val spacesFile = File(appContext.filesDir, "spaces.json")

    /** Adaptive low-RAM ("potato phone") detection: trims WebView/bitmap/blur budgets without removing any feature. */
    val isLowRamDevice: Boolean = run {
        try {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            if (am == null) false
            else {
                val mi = ActivityManager.MemoryInfo()
                am.getMemoryInfo(mi)
                am.isLowRamDevice || mi.totalMem <= 3_800_000_000L
            }
        } catch (_: Exception) {
            false
        }
    }

    val prefs = Prefs(appContext)
    val downloads = DownloadsStore(appContext)
    val shield = Shield(appContext)
    val sites = Sites(appContext)
    val siteStyles = SiteStyles(appContext)
    val history = History(appContext)
    val bookmarks = Bookmarks(appContext)
    val savedBooks = SavedBooks(appContext)
    val favicons = FaviconCache(appContext, isLowRam = isLowRamDevice)

    val spaces = mutableStateListOf<Space>()
    val tabGroups = mutableStateListOf<TabGroup>()
    val pinFolders = mutableStateListOf<PinFolder>()
    val tabs = mutableStateListOf<Tab>()
    val closed = mutableStateListOf<ClosedTabEntry>()

    var activeSpaceId by mutableStateOf(Space.FIRST_ID)
        private set
    var activeId by mutableStateOf<String?>(null)
        private set

    // Split View (Search macOS Split.swift)
    var splitTabId by mutableStateOf<String?>(null)
        private set

    // UI states
    var editing by mutableStateOf(false)
    var typed by mutableStateOf("")
    var offers by mutableStateOf<List<Suggestion>>(emptyList())
        private set
    var searches by mutableStateOf<List<Suggestion>>(emptyList())
        private set
    var matchedCommands by mutableStateOf<List<AddressCommand>>(emptyList())
        private set
    var matchedShortcut by mutableStateOf<Pair<SearchSite, String>?>(null)
        private set

    val shouldKeepAwake: Boolean
        get() {
            @Suppress("UNUSED_VARIABLE")
            val v = sites.version
            return active?.let { !it.isPrivate && sites.prefs(it.address).keepAwake == true } == true ||
                splitTab?.let { !it.isPrivate && sites.prefs(it.address).keepAwake == true } == true
        }

    /** Authoritative, stable-order media list for Sidebar "What's Playing" (rows never jump mid-tap). */
    val mediaQueueIds = mutableStateListOf<String>()
    var activeAudioTabId by mutableStateOf<String?>(null)
        private set
    private var audioSwitchGuardUntilMs: Long = 0L

    /** What's playing ("Sound in other tabs, in one place"): all out-of-sight tabs in media queue. */
    val whatsPlayingTabs: List<Tab>
        get() {
            val visible = setOfNotNull(activeId, splitTabId)
            return mediaQueueIds.mapNotNull { id ->
                tabs.firstOrNull { it.id == id && it.id !in visible }
            }
        }

    /** Stable-order list for Sidebar "What's Playing" (zero row-jumping when tapping Play/Pause). */
    val sidebarPlayingTabs: List<Tab>
        get() = mediaQueueIds.mapNotNull { id -> tabs.firstOrNull { it.id == id } }

    /** Background tabs whose WebView must stay attached to the Window so Chromium never halts audio playback. */
    val backgroundAudioHostedTabs: List<Tab>
        get() {
            if (!prefs.backgroundAudio) return emptyList()
            val visible = setOfNotNull(activeId, splitTabId)
            val cap = if (isLowRamDevice) 3 else 5
            return mediaQueueIds
                .mapNotNull { id -> tabs.firstOrNull { it.id == id && it.id !in visible && it.webView != null } }
                .take(cap)
        }

    fun spaceNameFor(tab: Tab): String =
        if (tab.isPrivate) "Private"
        else spaces.firstOrNull { it.id == tab.spaceId }?.name ?: "Home"

    var whatsPlayingExpanded by mutableStateOf(false)
    var videoAssistantOpen by mutableStateOf(false)
    var bookDownloadOpen by mutableStateOf(false)

    // Book Session typography & True AMOLED night reading state
    var bookAmoled by mutableStateOf(false)
    var bookFont by mutableStateOf("serif") // serif | sans | mono
    var bookTint by mutableStateOf("paper") // paper | sepia

    // Reading Queue ("Queue Link" from Peek -> 3D Page-Turn Reader)
    val queuedLinks = mutableStateListOf<QueuedLink>()
    var queueReaderOpen by mutableStateOf(false)

    // 1-tap Clipboard "Paste & Go" URL detected when opening blank search pill
    var clipboardUrl by mutableStateOf<String?>(null)
        private set

    // 3-section mode: Tabs | Private | Ghost (zero-data mode)
    var browseMode by mutableStateOf(BrowseMode.TABS)

    // Biometric / Device Credential lock for Private Tabs
    var privateUnlocked by mutableStateOf(false)
        private set

    val deviceHasScreenLock: Boolean
        get() = try {
            (appContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isDeviceSecure == true
        } catch (_: Exception) {
            false
        }

    val isPrivateLocked: Boolean
        get() = prefs.privateLock && deviceHasScreenLock && !privateUnlocked

    fun unlockPrivateTabs() {
        privateUnlocked = true
    }

    fun lockPrivateTabs() {
        privateUnlocked = false
    }

    /** In-app GitHub Releases self-updater state. */
    var updateState by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set
    var updateDialogVisible by mutableStateOf(false)
        private set
    private var updateJob: Job? = null

    /** Count of currently sleeping tabs ("Sleeping tabs"). */
    val asleepTabCount: Int
        get() = tabs.count { it.isAsleep }

    var showingTabs by mutableStateOf(false)
    var privateView by mutableStateOf(false)
    var holding by mutableStateOf(false)
    var finding by mutableStateOf(false)
    var findQuery by mutableStateOf("")
    var settingsOpen by mutableStateOf(false)
    var bookmarksOpen by mutableStateOf(false)
    var historyOpen by mutableStateOf(false)
    var downloadsOpen by mutableStateOf(false)
    var phoneSidebarOpen by mutableStateOf(false)
    var siteSheetOpen by mutableStateOf(false)
    var styleEditorOpen by mutableStateOf(false)
    var zapping by mutableStateOf<ZappingState?>(null)
    var peekedVeil by mutableStateOf<String?>(null)
    var peek by mutableStateOf<PeekState?>(null)
    var askingCloseAll by mutableStateOf(false)
    var roomy by mutableStateOf(false)
    var toast by mutableStateOf<String?>(null)
        private set
    var duskWarningVisible by mutableStateOf(false)
        private set

    var pillFolded by mutableStateOf(false)
        private set
    var backdropFrameTick by mutableStateOf(0)
        private set
    private var scrollAccum = 0
    private var lastBackdropBumpMs = 0L

    fun bumpBackdrop() {
        val now = System.currentTimeMillis()
        val interval = if (isLowRamDevice) 33L else 16L
        if (now - lastBackdropBumpMs >= interval) {
            lastBackdropBumpMs = now
            backdropFrameTick++
        }
    }

    var fullscreenView by mutableStateOf<View?>(null)
        private set
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    var fileChooserLauncher: ((ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams) -> Boolean)? = null

    var isDarkTheme: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                tabs.forEach { t ->
                    t.webView?.applyDarkMode(value)
                    t.webView?.injectCosmeticAndVeils(t.address)
                }
            }
        }

    private var toastJob: Job? = null
    private var duskWarningJob: Job? = null
    private var suggestJob: Job? = null
    private var sessionSaveJob: Job? = null
    private var autoFoldPillJob: Job? = null

    val activeSpace: Space
        get() = spaces.firstOrNull { it.id == activeSpaceId } ?: spaces.firstOrNull() ?: Space.first()

    val active: Tab?
        get() = tabs.firstOrNull { it.id == activeId }

    val splitTab: Tab?
        get() = splitTabId?.let { id -> tabs.firstOrNull { it.id == id && it.id != activeId } }

    val visibleCount: Int
        get() {
            val isPriv = active?.isPrivate ?: privateView
            return if (isPriv) {
                tabs.count { it.isPrivate }
            } else {
                tabs.count { !it.isPrivate && it.spaceId == activeSpaceId }
            }
        }

    init {
        AtomicDisk.sweepTempFiles(appContext.filesDir)
        restoreSpacesAndFolders()
        if (spaces.isEmpty()) spaces.add(Space.first())
        restoreSession()
        applyAutoClose()
        if (tabs.isEmpty()) {
            newTab(isPrivate = false, openField = false)
        } else if (freshLaunch) {
            // After completely closing the app, open cleanly in a New Tab while keeping prior tabs saved
            val existingBlank = tabs.firstOrNull {
                !it.isPrivate && !it.isPinned && it.spaceId == activeSpaceId && it.isBlank
            }
            if (existingBlank != null) {
                privateView = false
                activeId = existingBlank.id
            } else {
                newTab(isPrivate = false, openField = false)
            }
        }
        refreshAllLiveFolders()
        bindBackgroundAudioControls()
    }

    fun ensureWebView(tab: Tab): SearchWebView {
        tab.webView?.let { return it }
        val wv = SearchWebView(
            context = appContext,
            isPrivate = tab.isPrivate,
            shield = shield,
            sites = sites,
            siteStyles = siteStyles,
            isDuskEnabled = { prefs.dusk && isDarkTheme },
            isSiteStylesEnabled = { prefs.siteStylesEnabled },
            isPreventTracking = { prefs.preventTracking },
            isBackgroundAudioEnabled = { prefs.backgroundAudio },
            isMediaPlaying = { tab.isPlayingMedia || tab.isPlayingVideo },
            callbacks = object : WebCallbacks {
                override fun onUrlChanged(url: String) {
                    if (tab.address != url) {
                        tab.isPlayingMedia = false
                        tab.isPlayingVideo = false
                        tab.mediaPausedByPlayer = false
                    }
                    tab.address = url
                    tab.reading = false
                    tab.textZoom = if (tab.isPrivate) 1.0 else (sites.prefs(url).zoom ?: 1.0)
                    scheduleSessionSave()
                }

                override fun onTitleChanged(title: String) {
                    tab.title = title
                    scheduleSessionSave()
                }

                override fun onFaviconReceived(icon: Bitmap) {
                    tab.icon = icon
                    val host = tab.address?.let { Address.host(it) }
                    if (!tab.isPrivate && !host.isNullOrBlank()) {
                        favicons.put(host, icon)
                    }
                }

                override fun onProgressChanged(progress: Int) {
                    tab.progress = progress / 100f
                    if (tab.id == activeId) bumpBackdrop()
                }

                override fun onLoadingChanged(loading: Boolean) {
                    tab.loading = loading
                    if (tab.id == activeId) bumpBackdrop()
                }

                override fun onHistoryStateChanged(canBack: Boolean, canForward: Boolean) {
                    tab.canGoBack = canBack
                    tab.canGoForward = canForward
                }

                override fun onScrollDelta(dy: Int, scrollY: Int) {
                    if (tab.id != activeId) return
                    bumpBackdrop()
                    if (editing || showingTabs || holding || zapping != null) return
                    // Re-open the pill & side buttons when scrolled back to the very top
                    if (dy < 0 && scrollY <= 12) {
                        scrollAccum = 0
                        if (pillFolded) unfoldPill()
                        return
                    }
                    // Hysteresis prevents per-pixel Compose recomposition during 120Hz scroll
                    if ((dy > 0 && scrollAccum < 0) || (dy < 0 && scrollAccum > 0)) {
                        scrollAccum = 0
                    }
                    scrollAccum += dy
                    if (!pillFolded && scrollAccum > 48) {
                        cancelAutoFoldPill()
                        pillFolded = true
                        scrollAccum = 0
                    }
                }

                override fun onPageFinished(url: String, title: String) {
                    if (!tab.isPrivate) {
                        history.record(url, title)
                        if (sites.prefs(url).alwaysTranslate == true && !url.contains("translate.google.com")) {
                            translatePage(tab)
                        }
                    }
                    if (tab.id == activeId && !tab.isBlank && !pillFolded && autoFoldPillJob?.isActive != true) {
                        scheduleAutoFoldPill(2500L)
                    }
                    tab.captureSnapshot(force = true)
                    trimSnapshots()
                    scheduleSessionSave()
                    // Re-capture after dynamic SPA paint settles (fixes blank Google/SPA previews)
                    scope.launch {
                        delay(450)
                        if (tab.id == activeId && !tab.isBlank) {
                            tab.captureSnapshot(force = true)
                        }
                    }
                }

                override fun onMediaPlayingChanged(playing: Boolean, hasVideo: Boolean) {
                    val now = System.currentTimeMillis()
                    val guarded = now < audioSwitchGuardUntilMs
                    if (playing) {
                        // During an explicit handoff/switch, reject stale play reports from non-owner tabs!
                        if (guarded && activeAudioTabId != null && tab.id != activeAudioTabId) {
                            tab.webView?.evaluateJavascript(MediaTracker.STILL_SCRIPT, null)
                            tab.isPlayingMedia = false
                            tab.isPlayingVideo = false
                            if (tab.id in mediaQueueIds) tab.mediaPausedByPlayer = true
                            return
                        }
                        // Authoritative handoff: new song takes ownership, previous song pauses & stays listed
                        activeAudioTabId = tab.id
                        audioSwitchGuardUntilMs = now + 2200L
                        if (tab.id !in mediaQueueIds) {
                            mediaQueueIds.add(0, tab.id)
                            val cap = if (isLowRamDevice) 4 else 6
                            while (mediaQueueIds.size > cap) {
                                val droppedId = mediaQueueIds.removeAt(mediaQueueIds.lastIndex)
                                tabs.firstOrNull { it.id == droppedId }?.mediaPausedByPlayer = false
                            }
                        }
                        var handedOff = false
                        tabs.forEach { other ->
                            if (other.id != tab.id && (other.isPlayingMedia || other.isPlayingVideo)) {
                                other.webView?.evaluateJavascript(MediaTracker.STILL_SCRIPT, null)
                                other.isPlayingMedia = false
                                other.isPlayingVideo = false
                                other.mediaPausedByPlayer = true
                                if (other.id !in mediaQueueIds) mediaQueueIds.add(other.id)
                                handedOff = true
                            }
                        }
                        if (handedOff) {
                            tab.webView?.evaluateJavascript(
                                "window.__searchUserPaused=false;window.__searchBgAutoResumeUntil=Date.now()+2800;",
                                null
                            )
                        }
                        tab.isPlayingMedia = true
                        tab.isPlayingVideo = hasVideo
                        tab.mediaPausedByPlayer = false
                        tab.lastUsedMs = now
                        if (tab.snapshot == null) tab.captureSnapshot(force = false)
                    } else {
                        // Ignore transient buffering dips while the owner tab is actively switching/starting
                        if (guarded && tab.id == activeAudioTabId) return
                        tab.isPlayingMedia = false
                        tab.isPlayingVideo = false
                        if (activeAudioTabId == tab.id) activeAudioTabId = null
                        if (tab.id in mediaQueueIds) {
                            tab.mediaPausedByPlayer = true
                        }
                    }
                    syncWebViewPauseStates()
                    syncBackgroundAudioService()
                }

                override fun onLinkPeek(url: String) {
                    if (zapping != null) return
                    startPeek(url)
                }

                override fun onDownloadRequested(
                    url: String,
                    userAgent: String,
                    contentDisposition: String,
                    mimeType: String
                ) {
                    enqueueDownload(url, userAgent, contentDisposition, mimeType)
                }

                override fun onZapMessage(json: JSONObject) {
                    handleZapMessage(tab, json)
                }

                override fun onFindMatches(activeOrdinal: Int, totalMatches: Int) {
                    tab.findActiveIndex = activeOrdinal
                    tab.findTotalMatches = totalMatches
                }

                override fun onShowFileChooser(
                    callback: ValueCallback<Array<Uri>>,
                    params: WebChromeClient.FileChooserParams
                ): Boolean {
                    return fileChooserLauncher?.invoke(callback, params) ?: false
                }

                override fun onEnterFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {
                    fullscreenView = view
                    fullscreenCallback = callback
                }

                override fun onExitFullscreen() {
                    fullscreenCallback?.onCustomViewHidden()
                    fullscreenCallback = null
                    fullscreenView = null
                }
            }
        )
        wv.applyDarkMode(isDarkTheme)
        tab.webView = wv
        tab.isAsleep = false
        tab.lastUsedMs = System.currentTimeMillis()
        val restored = tab.savedWebViewState?.let { saved ->
            tab.savedWebViewState = null
            try {
                wv.restoreState(saved) != null
            } catch (_: Exception) {
                false
            }
        } ?: false
        val initial = tab.address
        if (!initial.isNullOrBlank()) {
            wv.applySitePrefs(initial)
            if (!restored) {
                wv.loadUrl(upgradeHttpsIfEnabled(initial))
            }
        }
        trimBackgroundWebViews()
        return wv
    }

    /**
     * Memory budget & Sleeping Tabs manager:
     * - Pauses background WebViews immediately (except tabs playing audio/video or floating video)
     * - Sleeps tabs inactive longer than prefs.tabSleep (default 30 min) saving Bundle state (~88% lighter)
     * - Also sleeps idle background WebViews beyond LRU cap (default 4 live WebViews)
     * - Caps in-memory thumbnail bitmaps to 6 most-recently-used tabs
     */
    private fun syncWebViewPauseStates() {
        val visible = setOfNotNull(activeId, splitTabId, peek?.tab?.id)
        tabs.forEach { t ->
            val wv = t.webView ?: return@forEach
            val isVisible = t.id in visible
            val isOwnerPlaying = (activeAudioTabId == t.id) && (t.isPlayingMedia || t.isPlayingVideo)
            val bgPlaying = !isVisible && prefs.backgroundAudio && isOwnerPlaying
            if (isVisible) {
                wv.isBackgroundHosted = false
                wv.onResume()
                wv.resumeTimers()
                wv.evaluateJavascript(MediaTracker.audioOnlyModeScript(false), null)
            } else if (bgPlaying) {
                // Keep playing across other tabs at lowest video bandwidth + crisp audio!
                wv.isBackgroundHosted = true
                wv.onResume()
                wv.resumeTimers()
                wv.evaluateJavascript(MediaTracker.backgroundPlayScript(true, armAutoResume = true), null)
                wv.evaluateJavascript(MediaTracker.audioOnlyModeScript(true), null)
            } else if (!isVisible && prefs.backgroundAudio && (t.mediaPausedByPlayer || t.id in mediaQueueIds)) {
                // Keep paused What's Playing tab attached & warm so 1-tap switch is instant
                wv.isBackgroundHosted = true
                wv.onResume()
            } else {
                wv.isBackgroundHosted = false
                wv.onPause()
            }
        }
    }

    /**
     * Proactively runs Foreground MediaPlayback service while the app is foreground-eligible
     * (prevents Android 12+ ForegroundServiceStartNotAllowedException when locking screen / switching apps)
     * and keeps lock-screen controls synchronized with current media state.
     */
    private fun syncBackgroundAudioService() {
        val playing = tabs.firstOrNull { it.isPlayingMedia || it.isPlayingVideo }
        val pausedHolder = tabs.firstOrNull { it.mediaPausedByPlayer }
        if (prefs.backgroundAudio && playing != null) {
            BackgroundAudioService.startOrUpdate(
                appContext,
                title = playing.title.ifBlank { playing.short },
                subtitle = Address.host(playing.address ?: "").ifBlank { "Playing in Search" },
                paused = false
            )
        } else if (prefs.backgroundAudio && pausedHolder != null) {
            BackgroundAudioService.startOrUpdate(
                appContext,
                title = pausedHolder.title.ifBlank { pausedHolder.short },
                subtitle = "Paused · " + Address.host(pausedHolder.address ?: "").ifBlank { "Search" },
                paused = true
            )
        } else {
            BackgroundAudioService.stop(appContext)
        }
    }

    fun sleepInactiveTabs() {
        val timeout = prefs.tabSleep.timeoutMs ?: return
        val now = System.currentTimeMillis()
        val protectedIds = setOfNotNull(activeId, splitTabId, peek?.tab?.id)
        tabs.forEach { t ->
            if (t.webView != null &&
                !t.isBlank &&
                t.id !in protectedIds &&
                !t.isPlayingMedia &&
                !t.isPlayingVideo &&
                !t.mediaPausedByPlayer &&
                sites.prefs(t.address).keepAwake != true &&
                (now - t.lastUsedMs) >= timeout
            ) {
                t.putToSleep()
            }
        }
    }

    fun sleepTab(tab: Tab) {
        if (tab.id == activeId || tab.isBlank) return
        tab.putToSleep()
        say("Tab put to sleep")
    }

    fun sleepOtherTabs() {
        val protectedIds = setOfNotNull(activeId, splitTabId, peek?.tab?.id)
        var count = 0
        tabs.forEach { t ->
            if (t.webView != null &&
                !t.isBlank &&
                t.id !in protectedIds &&
                !t.isPlayingMedia &&
                !t.isPlayingVideo &&
                sites.prefs(t.address).keepAwake != true
            ) {
                t.putToSleep()
                count++
            }
        }
        say(if (count > 0) "$count tab${if (count == 1) "" else "s"} put to sleep" else "No active background tabs")
    }

    private fun trimBackgroundWebViews(maxLive: Int = if (isLowRamDevice) 2 else 4) {
        sleepInactiveTabs()
        val protectedIds = setOfNotNull(activeId, splitTabId, peek?.tab?.id)
        val liveBg = tabs
            .filter {
                it.webView != null &&
                    it.id !in protectedIds &&
                    it.id !in mediaQueueIds &&
                    !it.isPlayingMedia &&
                    !it.isPlayingVideo &&
                    !it.mediaPausedByPlayer &&
                    sites.prefs(it.address).keepAwake != true
            }
            .sortedByDescending { it.lastUsedMs }
        val allowedBg = (maxLive - protectedIds.size).coerceAtLeast(0)
        if (liveBg.size > allowedBg) {
            liveBg.drop(allowedBg).forEach { it.putToSleep() }
        }
        syncWebViewPauseStates()
    }

    private fun trimSnapshots(maxSnapshots: Int = if (isLowRamDevice) 3 else 6) {
        val protectedIds = setOfNotNull(activeId, splitTabId) + mediaQueueIds
        val withSnap = tabs
            .filter { it.snapshot != null && it.id !in protectedIds }
            .sortedByDescending { it.lastUsedMs }
        val allowed = (maxSnapshots - protectedIds.size).coerceAtLeast(0)
        if (withSnap.size > allowed) {
            withSnap.drop(allowed).forEach { it.releaseSnapshot() }
        }
    }

    fun trimMemory(aggressive: Boolean) {
        trimBackgroundWebViews(maxLive = if (aggressive || isLowRamDevice) 1 else 2)
        trimSnapshots(maxSnapshots = if (aggressive) 0 else if (isLowRamDevice) 2 else 3)
        if (aggressive) favicons.trimMemory()
    }

    fun onAppForegrounded() {
        active?.webView?.resumeTimers()
        sleepInactiveTabs()
        syncWebViewPauseStates()
        syncBackgroundAudioService()
    }

    // --- Background Audio / Screen-Locked Playback & Video Assistant ---

    private fun primaryPlayingTab(): Tab? =
        active?.takeIf { it.isPlayingMedia || it.isPlayingVideo }
            ?: tabs.firstOrNull { it.isPlayingMedia || it.isPlayingVideo }
            ?: tabs.firstOrNull { it.mediaPausedByPlayer }

    private fun bindBackgroundAudioControls() {
        BackgroundAudioService.controlListener = object : BackgroundAudioService.ControlListener {
            override fun onTogglePlay() {
                scope.launch {
                    val tab = primaryPlayingTab() ?: return@launch
                    toggleVideoPlay(tab)
                    delay(120)
                    val title = tab.title.ifBlank { tab.short }
                    val sub = Address.host(tab.address ?: "").ifBlank { "Search Audio" }
                    BackgroundAudioService.startOrUpdate(
                        appContext,
                        title = title,
                        subtitle = sub,
                        paused = !tab.isPlayingMedia && !tab.isPlayingVideo
                    )
                }
            }

            override fun onSeek(deltaSec: Int) {
                scope.launch {
                    primaryPlayingTab()?.let { seekVideo(it, deltaSec) }
                }
            }

            override fun onStopAll() {
                scope.launch {
                    activeAudioTabId = null
                    mediaQueueIds.clear()
                    tabs.forEach { t ->
                        if (t.isPlayingMedia || t.isPlayingVideo || t.mediaPausedByPlayer) {
                            t.webView?.evaluateJavascript(MediaTracker.STILL_SCRIPT, null)
                            t.isPlayingMedia = false
                            t.isPlayingVideo = false
                            t.mediaPausedByPlayer = false
                        }
                    }
                    BackgroundAudioService.stop(appContext)
                }
            }
        }
    }

    fun updateBackgroundAudio(enabled: Boolean) {
        prefs.updateBackgroundAudio(enabled)
        tabs.forEach { t ->
            t.webView?.evaluateJavascript(MediaTracker.backgroundPlayScript(enabled), null)
        }
        if (!enabled) BackgroundAudioService.stop(appContext)
    }

    fun updateBlockAnnoyances(enabled: Boolean) {
        prefs.updateBlockAnnoyances(enabled)
        shield.blockAnnoyances = enabled
        tabs.forEach { t -> t.webView?.injectCosmeticAndVeils(t.address) }
    }

    fun updatePrivateLock(enabled: Boolean) {
        prefs.updatePrivateLock(enabled)
        if (!enabled) privateUnlocked = true
    }

    fun setVideoSpeed(tab: Tab, speed: Float) {
        tab.videoSpeed = speed
        tab.webView?.evaluateJavascript(MediaTracker.setPlaybackRateScript(speed), null)
    }

    fun seekVideo(tab: Tab, deltaSec: Int) {
        tab.webView?.evaluateJavascript(MediaTracker.seekScript(deltaSec), null)
    }

    fun toggleVideoPlay(tab: Tab) {
        if (tab.isPlayingMedia || tab.isPlayingVideo) {
            toggleWhatsPlaying(tab)
        } else {
            toggleWhatsPlaying(tab)
        }
    }

    fun toggleVideoMute(tab: Tab) {
        tab.webView?.evaluateJavascript(MediaTracker.TOGGLE_MUTE_SCRIPT) { res ->
            tab.videoMuted = res?.trim() == "true"
        }
    }

    fun toggleVideoFullscreen(tab: Tab) {
        tab.webView?.evaluateJavascript(MediaTracker.FULLSCREEN_VIDEO_SCRIPT, null)
    }

    fun onDestroy() {
        BackgroundAudioService.controlListener = null
        BackgroundAudioService.stop(appContext)
        if (tabs.any { it.isGhost }) {
            try {
                CookieManager.getInstance().removeSessionCookies(null)
                WebStorage.getInstance().deleteAllData()
            } catch (_: Exception) {
            }
        }
        saveSessionNow()
        saveSpacesAndFolders()
        tabs.forEach {
            it.destroyWebView()
            it.releaseSnapshot()
        }
    }

    private fun upgradeHttpsIfEnabled(url: String): String {
        if (!prefs.tryHttpsFirst) return url
        if (!url.startsWith("http://")) return url
        val host = Address.rawHost(url) ?: return url
        if (host == "localhost" || host.startsWith("192.168.") || host.startsWith("10.") || host.startsWith("127.")) {
            return url
        }
        return "https://" + url.removePrefix("http://")
    }

    fun unfoldPill(autoFold: Boolean = true) {
        cancelAutoFoldPill()
        pillFolded = false
        scrollAccum = 0
        if (autoFold) scheduleAutoFoldPill(2500L)
    }

    fun cancelAutoFoldPill() {
        autoFoldPillJob?.cancel()
        autoFoldPillJob = null
    }

    private fun canAutoFoldPill(): Boolean {
        val tab = active ?: return false
        if (tab.isBlank) return false
        return !editing &&
            !showingTabs &&
            !holding &&
            zapping == null &&
            !finding &&
            !phoneSidebarOpen &&
            !settingsOpen &&
            !bookmarksOpen &&
            !historyOpen &&
            !downloadsOpen &&
            !siteSheetOpen &&
            !styleEditorOpen &&
            peek == null &&
            !bookDownloadOpen &&
            !videoAssistantOpen &&
            !queueReaderOpen &&
            fullscreenView == null
    }

    fun scheduleAutoFoldPill(delayMs: Long = 2500L) {
        autoFoldPillJob?.cancel()
        if (active?.isBlank != false) return
        autoFoldPillJob = scope.launch {
            delay(delayMs)
            if (!pillFolded && canAutoFoldPill()) {
                pillFolded = true
                scrollAccum = 0
            }
        }
    }

    // --- Spaces ---

    fun selectSpace(space: Space) {
        active?.captureSnapshot(force = false)
        activeSpaceId = space.id
        privateView = false
        browseMode = BrowseMode.TABS
        val inSpace = tabs.filter { !it.isPrivate && it.spaceId == space.id }
        if (inSpace.isNotEmpty()) {
            val pick = inSpace.maxByOrNull { it.lastUsedMs } ?: inSpace.first()
            activeId = pick.id
            if (!pick.isBlank) ensureWebView(pick)
        } else {
            // Stay in the current view (e.g. TabsSheet) when switching to or creating an empty Space
            val fresh = Tab(isPrivate = false, initialSpaceId = space.id)
            tabs.add(fresh)
            activeId = fresh.id
        }
        syncWebViewPauseStates()
        scheduleSessionSave()
    }

    fun updateSpaceColour(spaceId: String, colourIndex: Int) {
        val idx = spaces.indexOfFirst { it.id == spaceId }
        if (idx < 0) return
        spaces[idx] = spaces[idx].copy(colourIndex = colourIndex.coerceIn(0, Space.COLOURS.lastIndex))
        saveSpacesAndFolders()
    }

    fun createSpace(name: String, colourIndex: Int): Space {
        val clean = name.trim().ifBlank { "Space ${spaces.size + 1}" }
        val sp = Space(name = clean, colourIndex = colourIndex)
        spaces.add(sp)
        saveSpacesAndFolders()
        selectSpace(sp)
        return sp
    }

    fun deleteSpace(space: Space) {
        if (space.id == Space.FIRST_ID || spaces.size <= 1) return
        tabs.filter { it.spaceId == space.id }.forEach { it.spaceId = Space.FIRST_ID }
        tabGroups.removeAll { it.spaceId == space.id }
        pinFolders.removeAll { it.spaceId == space.id }
        spaces.removeAll { it.id == space.id }
        if (activeSpaceId == space.id) {
            activeSpaceId = Space.FIRST_ID
        }
        saveSpacesAndFolders()
        scheduleSessionSave()
    }

    fun moveTabToSpace(tab: Tab, spaceId: String) {
        if (tab.isPrivate) return
        tab.spaceId = spaceId
        tab.groupId = null
        scheduleSessionSave()
        val sp = spaces.firstOrNull { it.id == spaceId }
        if (sp != null) say("Moved to ${sp.name}")
    }

    // --- Tab Groups ---

    fun nextDefaultGroupName(): String {
        val used = tabGroups
            .filter { it.spaceId == activeSpaceId }
            .map { it.name.trim().lowercase() }
            .toSet()
        var n = 1
        while ("default $n" in used) n++
        return "Default $n"
    }

    fun createTabGroup(name: String = "", firstTab: Tab? = null): TabGroup {
        val clean = name.trim().ifBlank { nextDefaultGroupName() }
        val g = TabGroup(spaceId = activeSpaceId, name = clean)
        tabGroups.add(g)
        firstTab?.let { it.groupId = g.id }
        saveSpacesAndFolders()
        scheduleSessionSave()
        return g
    }

    fun renameTabGroup(groupId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        val idx = tabGroups.indexOfFirst { it.id == groupId }
        if (idx >= 0) {
            tabGroups[idx] = tabGroups[idx].copy(name = clean)
            saveSpacesAndFolders()
        }
    }

    fun toggleTabGroup(groupId: String) {
        val idx = tabGroups.indexOfFirst { it.id == groupId }
        if (idx >= 0) {
            tabGroups[idx] = tabGroups[idx].copy(collapsed = !tabGroups[idx].collapsed)
            saveSpacesAndFolders()
        }
    }

    fun assignTabToGroup(tab: Tab, groupId: String?) {
        tab.groupId = groupId
        pruneEmptyGroups()
        scheduleSessionSave()
    }

    private fun pruneEmptyGroups() {
        val before = tabGroups.size
        tabGroups.removeAll { g -> tabs.none { it.groupId == g.id } }
        if (tabGroups.size != before) saveSpacesAndFolders()
    }

    // --- Pin Folders & Live RSS/Atom Folders ---

    fun createPinFolder(name: String, feedUrl: String? = null) {
        val clean = name.trim().ifBlank { if (!feedUrl.isNullOrBlank()) "Live Feed" else "Folder" }
        val folder = PinFolder(
            spaceId = activeSpaceId,
            name = clean,
            feedUrl = feedUrl?.trim()?.takeIf { it.isNotBlank() }
        )
        pinFolders.add(folder)
        saveSpacesAndFolders()
        if (folder.isLive) {
            refreshLiveFolder(folder.id)
        }
    }

    fun addCurrentTabToFolder(folderId: String) {
        val tab = active ?: return
        val u = tab.address ?: return
        val idx = pinFolders.indexOfFirst { it.id == folderId }
        if (idx < 0) return
        val cur = pinFolders[idx]
        if (cur.items.any { it.url == u }) return
        pinFolders[idx] = cur.copy(items = cur.items + PinFolderItem(tab.title.ifBlank { tab.short }, u))
        saveSpacesAndFolders()
        say("Added to ${cur.name}")
    }

    fun deletePinFolder(folderId: String) {
        pinFolders.removeAll { it.id == folderId }
        saveSpacesAndFolders()
    }

    fun refreshLiveFolder(folderId: String) {
        val folder = pinFolders.firstOrNull { it.id == folderId } ?: return
        val feed = folder.feedUrl ?: return
        scope.launch {
            val items = FeedFetcher.fetch(feed)
            val idx = pinFolders.indexOfFirst { it.id == folderId }
            if (idx >= 0 && items.isNotEmpty()) {
                pinFolders[idx] = pinFolders[idx].copy(items = items)
                saveSpacesAndFolders()
            }
        }
    }

    private fun refreshAllLiveFolders() {
        pinFolders.filter { it.isLive }.forEach { refreshLiveFolder(it.id) }
    }

    // --- Split View ---

    fun toggleSplitView() {
        if (splitTabId != null) {
            closeSplitView()
            return
        }
        val cur = active ?: return
        val candidate = tabs.firstOrNull {
            it.id != cur.id && it.isPrivate == cur.isPrivate && (cur.isPrivate || it.spaceId == activeSpaceId)
        } ?: newTabInBackground(cur.isPrivate)
        splitTabId = candidate.id
        if (!candidate.isBlank) ensureWebView(candidate)
        syncWebViewPauseStates()
        say("Split View on")
    }

    fun swapSplitPanes() {
        val primary = activeId ?: return
        val secondary = splitTabId ?: return
        activeId = secondary
        splitTabId = primary
    }

    fun closeSplitView() {
        splitTabId = null
        trimBackgroundWebViews()
    }

    private fun newTabInBackground(isPrivate: Boolean): Tab {
        val t = Tab(isPrivate = isPrivate, initialSpaceId = activeSpaceId)
        tabs.add(t)
        return t
    }

    // --- Core Tabs ---

    fun setBrowseModeSection(mode: BrowseMode) {
        browseMode = mode
        privateView = (mode != BrowseMode.TABS)
    }

    fun vanishGhostTabs() {
        val ghosts = tabs.filter { it.isGhost }
        ghosts.forEach { t ->
            t.webView?.apply {
                stopLoading()
                clearHistory()
                clearCache(true)
                clearFormData()
            }
            t.destroyWebView()
            t.releaseSnapshot()
        }
        tabs.removeAll { it.isGhost }
        try {
            CookieManager.getInstance().removeSessionCookies(null)
            WebStorage.getInstance().deleteAllData()
        } catch (_: Exception) {
        }
        if (activeId != null && tabs.none { it.id == activeId }) {
            val fallback = tabs.lastOrNull()
            if (fallback != null) {
                activeId = fallback.id
                browseMode = if (fallback.isPrivate) BrowseMode.PRIVATE else BrowseMode.TABS
                privateView = fallback.isPrivate
            } else {
                browseMode = BrowseMode.TABS
                privateView = false
                newTab(isPrivate = false, openField = false)
            }
        }
        say("Ghost tabs vanished")
    }

    fun newTab(
        isPrivate: Boolean = false,
        isGhost: Boolean = false,
        openField: Boolean = true,
        url: String? = null,
        openerTabId: String? = null,
        groupId: String? = null
    ): Tab {
        val leaving = active
        leaving?.captureSnapshot()
        val effectivePrivate = isPrivate || isGhost
        val tab = Tab(
            isPrivate = effectivePrivate,
            isGhost = isGhost,
            initialUrl = url,
            initialSpaceId = activeSpaceId,
            initialGroupId = if (effectivePrivate) null else groupId,
            openerTabId = openerTabId
        )
        tabs.add(tab)
        activeId = tab.id
        privateView = effectivePrivate
        browseMode = when {
            isGhost -> BrowseMode.GHOST
            effectivePrivate -> BrowseMode.PRIVATE
            else -> BrowseMode.TABS
        }
        showingTabs = false
        unfoldPill()
        if (!url.isNullOrBlank()) {
            ensureWebView(tab)
            editing = false
            scheduleAutoFoldPill(2500L)
        } else if (openField) {
            typed = ""
            offers = emptyList()
            searches = emptyList()
            matchedCommands = emptyList()
            matchedShortcut = null
            editing = true
        }
        syncWebViewPauseStates()
        scheduleSessionSave()
        return tab
    }

    /**
     * Port of Little.swift ("Links in a small window"):
     * When enabled, links from other apps open in Search's floating Peek panel so you can
     * read and dismiss or tap Open in Search to promote into a tab.
     */
    fun openExternalUrl(url: String) {
        if (prefs.littleLinks && active != null && !active!!.isBlank) {
            editing = false
            showingTabs = false
            settingsOpen = false
            bookmarksOpen = false
            startPeek(upgradeHttpsIfEnabled(url))
            return
        }
        val current = active
        if (current != null && current.isBlank && !current.isPrivate) {
            current.load(upgradeHttpsIfEnabled(url))
            ensureWebView(current)
            editing = false
            showingTabs = false
            settingsOpen = false
            bookmarksOpen = false
            unfoldPill()
            scheduleAutoFoldPill(2500L)
        } else {
            newTab(isPrivate = false, openField = false, url = url)
        }
    }

    /**
     * Port of Closing.swift ("Swipe back closes a tab"):
     * If a tab was opened from a link and is at the start of its history, going back closes it
     * and returns directly to the parent tab.
     */
    fun navigateBackOrCloseChild(tab: Tab): Boolean {
        if (tab.reading) {
            tab.reload()
            return true
        }
        if (tab.canGoBack) {
            tab.back()
            return true
        }
        if (prefs.swipeBackCloses && tab.openerTabId != null && !tab.isPinned) {
            val parent = tabs.firstOrNull { it.id == tab.openerTabId }
            close(tab)
            if (parent != null) select(parent)
            say("Closed tab")
            return true
        }
        return false
    }

    fun select(tab: Tab) {
        if (tab.id != activeId) {
            active?.captureSnapshot()
        }
        if (tab.id == splitTabId) {
            swapSplitPanes()
            showingTabs = false
            return
        }
        activeId = tab.id
        if (!tab.isPrivate) {
            activeSpaceId = tab.spaceId
            lockPrivateTabs()
        }
        tab.lastUsedMs = System.currentTimeMillis()
        privateView = tab.isPrivate
        browseMode = when {
            tab.isGhost -> BrowseMode.GHOST
            tab.isPrivate -> BrowseMode.PRIVATE
            else -> BrowseMode.TABS
        }
        showingTabs = false
        editing = false
        holding = false
        videoAssistantOpen = false
        bookDownloadOpen = false
        unfoldPill()
        if (!tab.isBlank) {
            ensureWebView(tab)
            scheduleAutoFoldPill(2500L)
        }
        trimBackgroundWebViews()
        scheduleSessionSave()
    }

    fun neighbour(step: Int): Tab? {
        val cur = active ?: return null
        val sameSide = tabs.filter {
            it.isPrivate == cur.isPrivate && (cur.isPrivate || it.spaceId == activeSpaceId)
        }
        val idx = sameSide.indexOfFirst { it.id == cur.id }
        if (idx < 0) return null
        return sameSide.getOrNull(idx + step)
    }

    fun walkBy(step: Int) {
        val cur = active ?: return
        val sameSide = tabs.filter {
            it.isPrivate == cur.isPrivate && (cur.isPrivate || it.spaceId == activeSpaceId)
        }
        val idx = sameSide.indexOfFirst { it.id == cur.id }
        if (idx < 0) return
        val nextIdx = idx + step
        if (nextIdx in sameSide.indices) {
            select(sameSide[nextIdx])
        } else if (nextIdx >= sameSide.size && step > 0) {
            newTab(isPrivate = cur.isPrivate, openField = true)
        }
    }

    fun close(tab: Tab) {
        if (zapping?.tabId == tab.id) stopZap()
        if (splitTabId == tab.id) splitTabId = null
        if (!tab.isPrivate && !tab.isBlank) {
            closed.add(0, ClosedTabEntry(tab.address!!, tab.title.ifBlank { tab.short }))
            if (closed.size > 20) closed.removeAt(closed.lastIndex)
        }
        val idx = tabs.indexOfFirst { it.id == tab.id }
        val wasActive = tab.id == activeId
        val wasPrivate = tab.isPrivate
        val wasGhost = tab.isGhost
        val spaceOfTab = tab.spaceId
        if (wasGhost) {
            tab.webView?.apply {
                stopLoading()
                clearHistory()
                clearCache(true)
                clearFormData()
            }
            try {
                CookieManager.getInstance().removeSessionCookies(null)
            } catch (_: Exception) {
            }
        }
        tab.destroyWebView()
        tabs.removeAll { it.id == tab.id }
        mediaQueueIds.remove(tab.id)
        if (activeAudioTabId == tab.id) activeAudioTabId = null
        pruneEmptyGroups()
        syncBackgroundAudioService()

        if (wasActive) {
            val sameSide = tabs.filter {
                it.isPrivate == wasPrivate && (wasPrivate || it.spaceId == spaceOfTab)
            }
            if (sameSide.isNotEmpty()) {
                val pick = sameSide.getOrNull((idx - 1).coerceAtLeast(0)) ?: sameSide.last()
                activeId = pick.id
                if (!pick.isBlank) ensureWebView(pick)
            } else {
                val fallback = tabs.lastOrNull()
                if (fallback != null) {
                    activeId = fallback.id
                    privateView = fallback.isPrivate
                    if (!fallback.isPrivate) activeSpaceId = fallback.spaceId
                } else {
                    newTab(isPrivate = false, openField = false)
                }
            }
        }
        scheduleSessionSave()
    }

    fun closeAllCurrentSide() {
        val targetPrivate = privateView
        val toClose = tabs.filter {
            !it.isPinned && it.isPrivate == targetPrivate && (targetPrivate || it.spaceId == activeSpaceId)
        }
        toClose.forEach { tab ->
            if (splitTabId == tab.id) splitTabId = null
            if (!tab.isPrivate && !tab.isBlank) {
                closed.add(0, ClosedTabEntry(tab.address!!, tab.title.ifBlank { tab.short }))
            }
            tab.destroyWebView()
        }
        tabs.removeAll {
            !it.isPinned && it.isPrivate == targetPrivate && (targetPrivate || it.spaceId == activeSpaceId)
        }
        while (closed.size > 20) closed.removeAt(closed.lastIndex)

        if (tabs.none { it.id == activeId }) {
            val remaining = tabs.firstOrNull { !it.isPrivate && it.spaceId == activeSpaceId } ?: tabs.lastOrNull()
            if (remaining != null) {
                activeId = remaining.id
            } else {
                newTab(isPrivate = false, openField = false)
            }
        }
        askingCloseAll = false
        scheduleSessionSave()
    }

    fun reopenClosed(entry: ClosedTabEntry? = null) {
        val target = entry ?: closed.firstOrNull() ?: return
        closed.remove(target)
        newTab(isPrivate = false, openField = false, url = target.url)
    }

    fun pin(tab: Tab) {
        if (tab.isPrivate) return
        if (tab.isPinned) {
            tab.isPinned = false
            tab.pinHome = null
        } else {
            tab.isPinned = true
            tab.pinHome = tab.address
            tab.groupId = null
        }
        scheduleSessionSave()
    }

    // --- Address editing, Site Shortcuts & Commands ---

    fun startEditing() {
        // Open blank so user can search immediately; current page URL & clipboard link show right above pill
        typed = ""
        clipboardUrl = readClipboardUrl()
        unfoldPill(autoFold = false)
        editing = true
        updateSuggestions("")
    }

    private fun readClipboardUrl(): String? {
        return try {
            val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
            val raw = cm.primaryClip?.getItemAt(0)?.coerceToText(appContext)?.toString()?.trim()
            if (raw.isNullOrBlank() || raw.contains('\n') || raw.length > 500) return null
            val parsed = Address.urlFromTyped(raw) ?: return null
            val cur = active?.address
            if (parsed == cur) null else parsed
        } catch (_: Exception) {
            null
        }
    }

    fun dismissEditing() {
        editing = false
        offers = emptyList()
        searches = emptyList()
        matchedCommands = emptyList()
        matchedShortcut = null
        if (!pillFolded && active?.isBlank == false) {
            scheduleAutoFoldPill(2500L)
        }
    }

    fun onTypedChanged(next: String) {
        typed = next
        updateSuggestions(next)
    }

    private fun updateSuggestions(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            offers = emptyList()
            searches = emptyList()
            matchedCommands = emptyList()
            matchedShortcut = null
            suggestJob?.cancel()
            return
        }

        matchedShortcut = SiteSearch.matchShortcut(trimmed)
        matchedCommands = SiteSearch.matchCommands(trimmed)

        val isPriv = active?.isPrivate == true
        val local = mutableListOf<Suggestion>()

        if (!trimmed.startsWith(">") && !trimmed.startsWith("/")) {
            val needle = trimmed.lowercase()
            for (t in tabs) {
                val u = t.address ?: continue
                if (t.id == activeId || t.isPrivate != isPriv) continue
                val pretty = Address.pretty(u).lowercase()
                if (pretty.contains(needle) || t.title.lowercase().contains(needle)) {
                    local.add(Suggestion(key = pretty, title = t.title, url = u, tabId = t.id))
                    if (local.size >= 2) break
                }
            }
            val hist = history.suggestions(trimmed, limit = 4)
            for (h in hist) {
                if (local.none { it.key == h.key }) local.add(h)
            }
        }

        offers = local.take(4)

        suggestJob?.cancel()
        if (prefs.engineSuggestions && !isPriv &&
            !trimmed.startsWith(">") && !trimmed.startsWith("/") &&
            Address.urlFromTyped(trimmed) == null && trimmed.length >= 2
        ) {
            suggestJob = scope.launch {
                delay(180)
                val words = Engine.fetchSuggestions(prefs.engine, trimmed)
                searches = words.take(3).mapNotNull { w ->
                    val u = Engine.urlFor(w, prefs.searchTemplate) ?: return@mapNotNull null
                    Suggestion(key = w, title = "", url = u, isSearch = true)
                }
            }
        } else {
            searches = emptyList()
        }
    }

    fun submitTyped() {
        val trimmed = typed.trim()
        if (trimmed.isEmpty()) return

        // 1) Explicit command (>split, >reader, etc.)
        if ((trimmed.startsWith(">") || trimmed.startsWith("/")) && matchedCommands.isNotEmpty()) {
            runCommand(matchedCommands.first())
            return
        }

        // 2) Always respect what the user actually typed: URL goes to URL, words search the engine.
        //    Site shortcuts (e.g. "claude ...") and history matches remain clickable recommendations
        //    above the search pill instead of forcibly redirecting the user.
        val dest = Address.destination(trimmed, prefs.searchTemplate) ?: return
        navigateCurrent(dest)
    }

    fun runCommand(cmd: AddressCommand) {
        dismissEditing()
        val tab = active
        when (cmd.id) {
            "new_tab" -> newTab(isPrivate = false, openField = true)
            "new_private" -> newTab(isPrivate = true, openField = true)
            "split" -> toggleSplitView()
            "reader" -> tab?.let { toggleReader(it) }
            "zap" -> tab?.let { startZap(it) }
            "style" -> if (tab != null && !tab.isBlank) styleEditorOpen = true
            "dusk" -> updateDuskGlobal(!prefs.dusk)
            "capture" -> tab?.let { capturePage(it) }
            "translate" -> tab?.let { translatePage(it) }
            "find" -> startFind()
            "site" -> if (tab != null && !tab.isBlank) siteSheetOpen = true
            "bookmarks" -> bookmarksOpen = true
            "history" -> historyOpen = true
            "downloads" -> downloadsOpen = true
            "sidebar" -> {
                if (roomy) prefs.updateSidebar(!prefs.sidebar) else phoneSidebarOpen = !phoneSidebarOpen
            }
            "top_tabs" -> prefs.updateTopTabs(!prefs.topTabs)
            "bookmarks_bar" -> prefs.updateBookmarksBar(!prefs.bookmarksBar)
            "settings" -> settingsOpen = true
            "reopen" -> reopenClosed()
            "clear_history" -> clearHistory(null)
        }
    }

    fun takeSuggestion(suggestion: Suggestion) {
        if (suggestion.tabId != null) {
            val existing = tabs.firstOrNull { it.id == suggestion.tabId }
            if (existing != null) {
                select(existing)
                return
            }
        }
        navigateCurrent(suggestion.url)
    }

    fun navigateCurrent(url: String) {
        val tab = active ?: newTab(isPrivate = false, openField = false)
        ensureWebView(tab)
        tab.load(upgradeHttpsIfEnabled(url))
        editing = false
        showingTabs = false
        offers = emptyList()
        searches = emptyList()
        matchedCommands = emptyList()
        matchedShortcut = null
        unfoldPill()
        scheduleAutoFoldPill(2500L)
        scheduleSessionSave()
    }

    // --- Page actions (Hold Menu, Site Sheet, Capture, Translate, Dusk, Custom CSS) ---

    fun copyAddress(tab: Tab) {
        val url = tab.address ?: return
        val cleaned = CleanLink.clean(url)
        val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Address", cleaned))
        say(if (cleaned != url) "Clean address copied" else "Address copied")
    }

    fun pasteAndGo() {
        val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = cm.primaryClip?.getItemAt(0)?.coerceToText(appContext)?.toString()?.trim()
        if (text.isNullOrBlank()) return
        val dest = Address.destination(text, prefs.searchTemplate) ?: return
        navigateCurrent(dest)
    }

    fun share(tab: Tab) {
        val url = tab.address ?: return
        shareUrl(url, tab.title)
    }

    fun shareUrl(url: String, subject: String = "") {
        val cleaned = CleanLink.clean(url)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, cleaned)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(Intent.createChooser(intent, "Share link").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun copyUrl(url: String) {
        val cleaned = CleanLink.clean(url)
        val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Link", cleaned))
        say(if (cleaned != url) "Clean link copied" else "Link copied")
    }

    fun capturePage(tab: Tab) {
        val bmp = tab.webView?.captureFullBitmap()
        if (bmp == null) {
            say("Nothing to capture")
            return
        }
        val filename = "Search_${Address.host(tab.address ?: "page")}_${System.currentTimeMillis()}.png"
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Search")
                }
                val uri = appContext.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    say("Saved screenshot to Pictures/Search")
                    return
                }
            } else {
                val dir = File(appContext.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Search")
                dir.mkdirs()
                FileOutputStream(File(dir, filename)).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                say("Saved screenshot")
                return
            }
        } catch (_: Exception) {
        }
        say("Couldn't save screenshot")
    }

    fun translatePage(tab: Tab) {
        val url = tab.address ?: return
        if (!url.startsWith("http")) return
        val lang = Locale.getDefault().language.ifBlank { "en" }
        val encoded = URLEncoder.encode(url, "UTF-8")
        val translated = "https://translate.google.com/translate?sl=auto&tl=$lang&u=$encoded"
        tab.load(translated)
        say("Translating page…")
    }

    fun saveSiteStyle(tab: Tab, css: String) {
        if (tab.isPrivate) return
        siteStyles.setCss(tab.address, css)
        tab.webView?.injectCosmeticAndVeils(tab.address)
        say(if (css.isBlank()) "Site style cleared" else "Site style applied")
    }

    fun updateDuskGlobal(enabled: Boolean) {
        prefs.updateDusk(enabled)
        tabs.forEach { it.webView?.injectCosmeticAndVeils(it.address) }
        if (enabled) {
            showDuskWarning()
        } else {
            dismissDuskWarning()
            say("Darken light pages off")
        }
    }

    fun showDuskWarning() {
        duskWarningVisible = true
        duskWarningJob?.cancel()
        duskWarningJob = scope.launch {
            delay(4000L)
            duskWarningVisible = false
        }
    }

    fun dismissDuskWarning() {
        duskWarningJob?.cancel()
        duskWarningVisible = false
    }

    fun updateSiteStylesEnabled(enabled: Boolean) {
        prefs.updateSiteStylesEnabled(enabled)
        tabs.forEach { it.webView?.injectCosmeticAndVeils(it.address) }
    }

    fun openInSplit(tab: Tab) {
        if (tab.id == activeId) {
            toggleSplitView()
            return
        }
        splitTabId = tab.id
        if (!tab.isBlank) ensureWebView(tab)
        showingTabs = false
        say("Opened in Split View")
    }

    fun toggleDuskForSite(tab: Tab) {
        if (tab.isPrivate) return
        val url = tab.address ?: return
        val cur = sites.prefs(url).duskOverride
        val next = when (cur) {
            null -> !prefs.dusk
            true -> false
            false -> null
        }
        sites.change(url) { it.copy(duskOverride = next) }
        tab.webView?.injectCosmeticAndVeils(url)
        if (next == true) showDuskWarning()
    }

    fun toggleKeepAwake(tab: Tab) {
        if (tab.isPrivate) return
        val url = tab.address ?: return
        val cur = sites.prefs(url).keepAwake == true
        sites.change(url) { it.copy(keepAwake = if (!cur) true else null) }
    }

    fun toggleAlwaysTranslate(tab: Tab) {
        if (tab.isPrivate) return
        val url = tab.address ?: return
        val cur = sites.prefs(url).alwaysTranslate == true
        sites.change(url) { it.copy(alwaysTranslate = if (!cur) true else null) }
        if (!cur) translatePage(tab)
    }

    /**
     * Port of Reader.swift + Markdown.swift ("A site's own Markdown"):
     * First checks if the site publishes a Markdown twin (<link rel="alternate" type="text/markdown">
     * or Accept: text/markdown), rendering it in Reading Mode; otherwise extracts prose from DOM.
     */
    fun toggleReader(tab: Tab) {
        val wv = tab.webView ?: return
        if (tab.reading) {
            tab.reload()
            return
        }
        val pageUrl = tab.address
        if (!pageUrl.isNullOrBlank() && pageUrl.startsWith("http")) {
            wv.evaluateJavascript(MarkdownReader.FIND_ALT_SCRIPT) { altRaw ->
                val alt = altRaw?.trim('"')?.takeIf { it.startsWith("http") }
                scope.launch {
                    val md = MarkdownReader.fetchIfAvailable(pageUrl, alt)
                    if (md != null) {
                        val html = MarkdownReader.wrapDocument(
                            title = md.title ?: tab.title.ifBlank { tab.short },
                            bodyHtml = md.bodyHtml,
                            host = Address.host(pageUrl)
                        )
                        wv.loadDataWithBaseURL(pageUrl, html, "text/html", "UTF-8", pageUrl)
                        tab.reading = true
                        say("Book session · Markdown")
                    } else {
                        runDomReader(tab, wv)
                    }
                }
            }
        } else {
            runDomReader(tab, wv)
        }
    }

    private fun runDomReader(tab: Tab, wv: SearchWebView) {
        wv.evaluateJavascript(Reader.SCRIPT) { result ->
            val cleaned = result?.trim('"')
            if (cleaned == "read") {
                tab.reading = true
                applyBookStyle(tab)
            } else {
                say("Book session isn't available on this page")
            }
        }
    }

    fun applyBookStyle(tab: Tab? = active) {
        tab?.webView?.evaluateJavascript(
            Reader.bookStyleScript(bookFont, bookTint, bookAmoled),
            null
        )
    }

    fun toggleBookAmoled(tab: Tab? = active) {
        bookAmoled = !bookAmoled
        applyBookStyle(tab)
    }

    fun setBookFont(tab: Tab? = active, font: String) {
        bookFont = font
        applyBookStyle(tab)
    }

    fun setBookTint(tab: Tab? = active, tint: String) {
        bookTint = tint
        bookAmoled = false
        applyBookStyle(tab)
    }

    fun copyBookHighlights(tab: Tab) {
        val wv = tab.webView ?: return
        bookDownloadOpen = false
        wv.evaluateJavascript(Reader.EXPORT_HIGHLIGHTS_SCRIPT) { raw ->
            try {
                val jsonStr = if (raw.isNullOrBlank() || raw == "null") "[]" else org.json.JSONArray("[$raw]").optString(0, "[]")
                val arr = org.json.JSONArray(jsonStr)
                if (arr.length() == 0) {
                    say("Select text to highlight first")
                    return@evaluateJavascript
                }
                val sb = StringBuilder()
                sb.append("# ").append(tab.title.ifBlank { tab.short }).append("\n")
                tab.address?.let { sb.append(it).append("\n\n") }
                for (i in 0 until arr.length()) {
                    sb.append("- ").append(arr.optString(i)).append("\n")
                }
                val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Book Highlights", sb.toString().trim()))
                say("Copied ${arr.length()} highlight${if (arr.length() == 1) "" else "s"}")
            } catch (_: Exception) {
                say("No highlights found")
            }
        }
    }

    /** Save the active Book Session clean HTML locally so it can be read anytime offline. */
    fun saveBookSessionOffline(tab: Tab) {
        val wv = tab.webView ?: return
        bookDownloadOpen = false
        wv.evaluateJavascript(
            "(function(){return '<!DOCTYPE html>' + document.documentElement.outerHTML;})();"
        ) { raw ->
            val html = try {
                if (raw.isNullOrBlank() || raw == "null") null
                else org.json.JSONArray("[$raw]").optString(0)
            } catch (_: Exception) {
                null
            }
            if (html.isNullOrBlank()) {
                say("Couldn't save offline book")
                return@evaluateJavascript
            }
            val title = tab.title.ifBlank { tab.short }
            val url = tab.address ?: "about:blank"
            savedBooks.save(title, url, html)
            say("Saved offline book")
        }
    }

    /** Open an offline Saved Book cleanly in Book Session mode (no network required). */
    fun openSavedBook(book: SavedBook) {
        val html = savedBooks.readHtml(book)
        if (html.isNullOrBlank()) {
            say("Offline file missing")
            return
        }
        val tab = newTab(isPrivate = false, openField = false)
        tab.address = book.url
        tab.title = book.title
        tab.reading = true
        val wv = ensureWebView(tab)
        wv.loadDataWithBaseURL(book.url, html, "text/html", "UTF-8", book.url)
        bookmarksOpen = false
        say("Opened offline book")
    }

    /** Print / Save active Book Session as a formatted PDF via Android's built-in PrintManager. */
    fun printBookSessionAsPdf(activityContext: Context, tab: Tab) {
        val wv = tab.webView ?: return
        bookDownloadOpen = false
        try {
            val pm = activityContext.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val jobName = tab.title.ifBlank { "Book Session" }.take(60)
            val adapter = wv.createPrintDocumentAdapter(jobName)
            pm.print(jobName, adapter, PrintAttributes.Builder().build())
        } catch (_: Exception) {
            say("Couldn't open PDF printer")
        }
    }

    // --- What's Playing (Authoritative single-owner playback switcher) ---

    fun toggleWhatsPlaying(tab: Tab) {
        val wv = tab.webView ?: ensureWebView(tab)
        val now = System.currentTimeMillis()
        val isCurrentlyPlaying = (activeAudioTabId == tab.id) && (tab.isPlayingMedia || tab.isPlayingVideo)

        if (isCurrentlyPlaying) {
            activeAudioTabId = null
            audioSwitchGuardUntilMs = now + 1800L
            wv.evaluateJavascript(MediaTracker.STILL_SCRIPT, null)
            tab.isPlayingMedia = false
            tab.isPlayingVideo = false
            tab.mediaPausedByPlayer = true
        } else {
            // Claim single authoritative audio ownership BEFORE touching WebViews!
            activeAudioTabId = tab.id
            audioSwitchGuardUntilMs = now + 2800L
            if (tab.id !in mediaQueueIds) mediaQueueIds.add(0, tab.id)

            // Hard-pause EVERY other tab so nothing can fight for AudioFocus or hijack playback
            tabs.forEach { other ->
                if (other.id != tab.id) {
                    val wasMedia = other.isPlayingMedia || other.isPlayingVideo || other.id in mediaQueueIds
                    if (other.isPlayingMedia || other.isPlayingVideo) {
                        other.webView?.evaluateJavascript(MediaTracker.STILL_SCRIPT, null)
                    }
                    other.isPlayingMedia = false
                    other.isPlayingVideo = false
                    if (wasMedia) other.mediaPausedByPlayer = true
                }
            }

            // Resume ONLY the exact clicked tab via YouTube-native + primary-media PLAY_HARD_SCRIPT
            wv.onResume()
            wv.resumeTimers()
            wv.evaluateJavascript(MediaTracker.backgroundPlayScript(prefs.backgroundAudio, armAutoResume = true), null)
            wv.evaluateJavascript(MediaTracker.AGAIN_SCRIPT, null)
            tab.mediaPausedByPlayer = false
            tab.isPlayingMedia = true
            tab.lastUsedMs = now
        }
        syncWebViewPauseStates()
        syncBackgroundAudioService()
    }

    fun dismissWhatsPlaying(tab: Tab) {
        if (tab.isPlayingMedia || tab.isPlayingVideo || activeAudioTabId == tab.id) {
            tab.webView?.evaluateJavascript(MediaTracker.STILL_SCRIPT, null)
        }
        if (activeAudioTabId == tab.id) activeAudioTabId = null
        mediaQueueIds.remove(tab.id)
        tab.isPlayingMedia = false
        tab.isPlayingVideo = false
        tab.mediaPausedByPlayer = false
        if (whatsPlayingTabs.isEmpty()) whatsPlayingExpanded = false
        syncWebViewPauseStates()
        syncBackgroundAudioService()
    }

    // --- GitHub Releases Self-Updater ---

    fun checkForUpdates(manual: Boolean = false) {
        if (!manual) {
            if (!prefs.autoCheckUpdates) return
            val sixHours = 6L * 60L * 60L * 1000L
            if (System.currentTimeMillis() - prefs.lastUpdateCheckMs < sixHours) return
        }
        if (updateState is UpdateState.Checking || updateState is UpdateState.Downloading) return

        updateState = UpdateState.Checking
        updateJob?.cancel()
        updateJob = scope.launch {
            val result = AppUpdater.fetchLatestRelease()
            prefs.updateLastUpdateCheckMs(System.currentTimeMillis())
            result.fold(
                onSuccess = { release ->
                    if (release == null) {
                        updateState = UpdateState.UpToDate
                        if (manual) say("You're up to date (v${BuildConfig.VERSION_NAME})")
                    } else if (!manual && prefs.skippedUpdateTag == release.tagName) {
                        updateState = UpdateState.Available(release)
                    } else {
                        updateState = UpdateState.Available(release)
                        updateDialogVisible = true
                    }
                },
                onFailure = { err ->
                    updateState = UpdateState.Error(err.message ?: "Update check failed")
                    if (manual) say("Couldn't check GitHub for updates")
                }
            )
        }
    }

    fun downloadAndInstallUpdate(update: ReleaseUpdate) {
        if (updateState is UpdateState.Downloading) return
        updateState = UpdateState.Downloading(update, 0f, 0L, update.apkSizeBytes)
        updateDialogVisible = true
        updateJob?.cancel()
        updateJob = scope.launch {
            val res = AppUpdater.downloadApk(appContext, update) { progress, dl, total ->
                scope.launch {
                    updateState = UpdateState.Downloading(update, progress, dl, total)
                }
            }
            res.fold(
                onSuccess = { apkFile ->
                    updateState = UpdateState.ReadyToInstall(update, apkFile)
                    val launched = AppUpdater.launchInstaller(appContext, apkFile)
                    if (!launched) {
                        say("Allow Search to install updates, then tap Install")
                    }
                },
                onFailure = { err ->
                    updateState = UpdateState.Available(update)
                    say(err.message ?: "Download failed")
                }
            )
        }
    }

    fun installReadyUpdate() {
        val ready = updateState as? UpdateState.ReadyToInstall ?: return
        val launched = AppUpdater.launchInstaller(appContext, ready.apkFile)
        if (!launched) {
            say("Allow Search to install updates, then tap Install")
        }
    }

    fun dismissUpdateDialog() {
        updateDialogVisible = false
    }

    fun skipUpdate(tagName: String) {
        prefs.updateSkippedUpdateTag(tagName)
        updateDialogVisible = false
        say("Skipped $tagName")
    }

    // --- Privacy ---

    fun updatePreventTracking(enabled: Boolean) {
        prefs.updatePreventTracking(enabled)
        tabs.forEach { it.webView?.applyTrackingPolicy() }
        say(if (enabled) "Cross-site tracking blocked" else "Third-party cookies allowed")
    }

    fun stepZoom(tab: Tab, step: Int) {
        val next = if (step == 0) {
            1.0
        } else {
            val idx = Sites.ZOOMS.indexOfFirst { it >= tab.textZoom - 0.01 }.let { if (it < 0) 3 else it }
            Sites.ZOOMS[(idx + step).coerceIn(0, Sites.ZOOMS.lastIndex)]
        }
        tab.textZoom = next
        tab.webView?.settings?.textZoom = (next * 100).toInt()
        if (!tab.isPrivate) {
            sites.change(tab.address) { it.copy(zoom = if (next == 1.0) null else next) }
        }
    }

    fun toggleDesktop(tab: Tab) {
        val url = tab.address ?: return
        val cur = sites.prefs(url).desktop == true
        val next = !cur
        if (!tab.isPrivate) {
            sites.change(url) { it.copy(desktop = if (next) true else null) }
        }
        tab.webView?.applySitePrefs(url)
        tab.reload()
    }

    fun toggleShieldForSite(tab: Tab) {
        val host = Address.rawHost(tab.address) ?: return
        val currentlyPaused = shield.isPaused(host)
        shield.setPaused(host, !currentlyPaused)
        tab.webView?.refreshScriptsForShield()
        tab.reload()
    }

    fun updateShieldGlobal(enabled: Boolean) {
        prefs.updateShield(enabled)
        shield.enabled = enabled
        tabs.forEach { tab ->
            tab.webView?.refreshScriptsForShield()
            tab.webView?.injectCosmeticAndVeils(tab.address)
        }
    }

    // --- Export / Import (Search JSON & Arc StorableSidebar.json) ---

    fun exportBackupJson(): String =
        DataTransfer.exportBackup(
            spaces = spaces.toList(),
            bookmarks = bookmarks.items.toList(),
            folders = pinFolders.toList(),
            pinnedTabs = tabs.filter { it.isPinned && !it.isPrivate }
        )

    fun importFromJson(jsonText: String): Boolean {
        val data = DataTransfer.parseImport(jsonText) ?: return false
        var importedCount = 0
        for (sp in data.spaces) {
            if (spaces.none { it.id == sp.id || it.name.equals(sp.name, ignoreCase = true) }) {
                spaces.add(sp)
                importedCount++
            }
        }
        for ((spaceId, item) in data.pins) {
            val targetSpace = spaces.firstOrNull { it.id == spaceId }?.id ?: Space.FIRST_ID
            if (tabs.none { it.isPinned && it.address == item.url }) {
                tabs.add(
                    Tab(
                        isPrivate = false,
                        initialUrl = item.url,
                        initialTitle = item.title,
                        initialPinned = true,
                        initialPinHome = item.url,
                        initialSpaceId = targetSpace
                    )
                )
                importedCount++
            }
        }
        for (bm in data.bookmarks) {
            if (!bookmarks.contains(bm.url)) {
                bookmarks.add(bm.url, bm.title)
                importedCount++
            }
        }
        saveSpacesAndFolders()
        scheduleSessionSave()
        say("Imported $importedCount items")
        return true
    }

    // --- Find on page ---

    fun startFind() {
        findQuery = ""
        active?.findActiveIndex = 0
        active?.findTotalMatches = 0
        finding = true
        holding = false
    }

    fun updateFindQuery(query: String) {
        findQuery = query
        val wv = active?.webView ?: return
        if (query.isEmpty()) {
            wv.clearMatches()
            active?.findActiveIndex = 0
            active?.findTotalMatches = 0
        } else {
            wv.findAllAsync(query)
        }
    }

    fun findNext(forward: Boolean) {
        active?.webView?.findNext(forward)
    }

    fun closeFind() {
        active?.webView?.clearMatches()
        finding = false
        findQuery = ""
    }

    // --- Hide Elements (Zap) ---

    fun startZap(tab: Tab) {
        val wv = tab.webView ?: return
        siteSheetOpen = false
        holding = false
        zapping = ZappingState(tabId = tab.id)
        wv.evaluateJavascript(Zap.PICKER_SCRIPT + "\nwindow.__searchZap && window.__searchZap.on();", null)
    }

    fun zapWider() {
        active?.webView?.evaluateJavascript("window.__searchZap && window.__searchZap.wider();", null)
    }

    fun zapNarrower() {
        active?.webView?.evaluateJavascript("window.__searchZap && window.__searchZap.narrower();", null)
    }

    fun zapHide() {
        active?.webView?.evaluateJavascript("window.__searchZap && window.__searchZap.hide();", null)
    }

    fun zapUndo() {
        val cur = zapping ?: return
        val tab = active ?: return
        val last = cur.undoStack.lastOrNull() ?: return
        if (!tab.isPrivate) {
            sites.removeVeil(tab.address, last.selector)
        }
        zapping = cur.copy(undoStack = cur.undoStack.dropLast(1))
        tab.webView?.injectCosmeticAndVeils(tab.address)
    }

    fun stopZap() {
        active?.webView?.evaluateJavascript("window.__searchZap && window.__searchZap.off(true);", null)
        zapping = null
    }

    private fun handleZapMessage(tab: Tab, json: JSONObject) {
        if (json.optBoolean("off", false)) {
            zapping = null
            return
        }
        val picked = json.optJSONObject("picked")
        if (picked != null) {
            val cur = zapping ?: return
            zapping = cur.copy(
                label = picked.optString("label"),
                note = picked.optString("note").takeIf { it.isNotEmpty() },
                canWider = picked.optBoolean("wider", false),
                canNarrower = picked.optBoolean("narrower", false)
            )
            return
        }
        val selector = json.optString("selector")
        if (selector.isNotBlank()) {
            val veil = Veil(
                selector = selector,
                label = json.optString("label", "Hidden element"),
                note = json.optString("note").takeIf { it.isNotEmpty() }
            )
            if (!tab.isPrivate) {
                sites.addVeil(tab.address, veil)
            }
            tab.webView?.injectCosmeticAndVeils(tab.address)
            zapping = zapping?.copy(
                label = null,
                note = null,
                canWider = false,
                canNarrower = false,
                undoStack = (zapping?.undoStack ?: emptyList()) + veil
            )
        }
    }

    fun peekVeil(veil: Veil, tab: Tab) {
        peekedVeil = veil.selector
        val css = sites.hiddenCss(tab.address, excludingSelector = veil.selector)
        tab.webView?.evaluateJavascript(Zap.peekScript(css, veil.selector), null)
    }

    fun unpeekVeil(tab: Tab) {
        peekedVeil = null
        tab.webView?.evaluateJavascript(Zap.UNPEEK_SCRIPT, null)
        tab.webView?.injectCosmeticAndVeils(tab.address)
    }

    fun restoreVeil(veil: Veil, tab: Tab) {
        if (peekedVeil == veil.selector) unpeekVeil(tab)
        sites.removeVeil(tab.address, veil.selector)
        tab.webView?.injectCosmeticAndVeils(tab.address)
    }

    fun restoreAllVeils(tab: Tab) {
        unpeekVeil(tab)
        sites.clearVeils(tab.address)
        tab.webView?.injectCosmeticAndVeils(tab.address)
    }

    // --- Link Peek ---

    private fun startPeek(url: String) {
        val peekTab = Tab(
            isPrivate = active?.isPrivate == true,
            initialUrl = url,
            initialSpaceId = activeSpaceId
        )
        ensureWebView(peekTab)
        peek = PeekState(url = url, tab = peekTab)
    }

    fun keepPeek(behind: Boolean) {
        val p = peek ?: return
        peek = null
        p.tab.openerTabId = activeId
        tabs.add(p.tab)
        if (!behind) {
            select(p.tab)
        } else {
            say("Opened in background")
        }
        scheduleSessionSave()
    }

    fun keepPeekInGroup(groupId: String? = null, forceNew: Boolean = false) {
        val p = peek ?: return
        peek = null
        val cur = active
        val targetGroupId = when {
            groupId != null -> groupId
            !forceNew && cur?.groupId != null -> cur.groupId!!
            else -> {
                val g = createTabGroup(
                    name = nextDefaultGroupName(),
                    firstTab = cur?.takeIf { !it.isPrivate && !it.isPinned && it.groupId == null }
                )
                g.id
            }
        }
        p.tab.openerTabId = activeId
        p.tab.groupId = targetGroupId
        tabs.add(p.tab)
        select(p.tab)
        val groupName = tabGroups.firstOrNull { it.id == targetGroupId }?.name
        say(if (!groupName.isNullOrBlank()) "Opened in \"$groupName\"" else "Opened in group")
        scheduleSessionSave()
    }

    fun dropPeek() {
        val p = peek ?: return
        peek = null
        p.tab.destroyWebView()
    }

    fun queuePeekLink() {
        val p = peek ?: return
        peek = null
        val url = p.tab.address ?: p.url
        val title = p.tab.title.ifBlank { Address.host(url).ifBlank { "Queued Page" } }
        val host = Address.host(url)
        p.tab.destroyWebView()
        if (queuedLinks.none { it.url == url }) {
            queuedLinks.add(QueuedLink(url = url, title = title, host = host))
        }
        say("Queued (${queuedLinks.size} page${if (queuedLinks.size == 1) "" else "s"})")
    }

    fun removeQueuedLink(id: String) {
        queuedLinks.removeAll { it.id == id }
        if (queuedLinks.isEmpty()) queueReaderOpen = false
    }

    fun promoteQueuedToTab(link: QueuedLink) {
        queuedLinks.removeAll { it.id == link.id }
        queueReaderOpen = false
        newTab(isPrivate = false, openField = false, url = link.url)
    }

    // --- Downloads ---

    private fun enqueueDownload(
        url: String,
        userAgent: String,
        contentDisposition: String,
        mimeType: String
    ) {
        if (url.startsWith("data:", ignoreCase = true)) {
            saveDataUrlDownload(url, contentDisposition, mimeType)
            return
        }
        val referer = active?.address
        val initial = DownloadResolver.resolveLocal(url, contentDisposition, mimeType)
        if (!initial.needsRemoteProbe) {
            dispatchDownloadManager(initial, userAgent, referer)
            return
        }
        // Probe redirects / Content-Disposition / Content-Type / magic bytes off-main-thread
        // so redirected links and generic octet-stream endpoints keep their true filename & extension.
        val cookies = CookieManager.getInstance().getCookie(url)
        scope.launch {
            val resolved = withContext(Dispatchers.IO) {
                DownloadResolver.probeRemoteAndResolve(
                    url = url,
                    userAgent = userAgent,
                    cookies = cookies,
                    referer = referer,
                    initialDisposition = contentDisposition,
                    initialMime = mimeType
                )
            }
            dispatchDownloadManager(resolved, userAgent, referer)
        }
    }

    private fun dispatchDownloadManager(
        resolved: DownloadResolver.ResolvedDownload,
        userAgent: String,
        referer: String?
    ) {
        try {
            val filename = DownloadResolver.sanitizeFilename(resolved.filename)
            val request = DownloadManager.Request(Uri.parse(resolved.finalUrl)).apply {
                // Only set MIME when Android's MimeTypeMap agrees with the extension so
                // Scoped Storage / MediaStore never renames ".apk" or other files to ".bin"
                resolved.requestMimeType?.let { setMimeType(it) }
                if (userAgent.isNotBlank()) addRequestHeader("User-Agent", userAgent)
                if (!referer.isNullOrBlank()) addRequestHeader("Referer", referer)
                val cookies = CookieManager.getInstance().getCookie(resolved.finalUrl)
                    ?: CookieManager.getInstance().getCookie(referer)
                if (!cookies.isNullOrBlank()) addRequestHeader("Cookie", cookies)
                setTitle(filename)
                setDescription("Downloading with Search")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename)
            }
            val dm = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val dmId = dm.enqueue(request)
            downloads.record(filename, resolved.finalUrl, resolved.recordMimeType, dmId)
            say("Downloading $filename")
        } catch (_: Exception) {
            say("Couldn't start download")
        }
    }

    private fun saveDataUrlDownload(
        dataUrl: String,
        contentDisposition: String,
        mimeType: String
    ) {
        scope.launch {
            val savedName = withContext(Dispatchers.IO) {
                try {
                    val comma = dataUrl.indexOf(',')
                    if (comma <= 5) return@withContext null
                    val meta = dataUrl.substring(5, comma)
                    val payload = dataUrl.substring(comma + 1)
                    val isBase64 = meta.contains(";base64", ignoreCase = true)
                    val dataMime = meta.substringBefore(';').trim().ifBlank { mimeType }
                    val bytes = if (isBase64) {
                        Base64.decode(payload, Base64.DEFAULT)
                    } else {
                        Uri.decode(payload).toByteArray(Charsets.UTF_8)
                    }
                    val parsed = DownloadResolver.resolveLocal("https://local/download", contentDisposition, dataMime)
                    val filename = DownloadResolver.sanitizeFilename(parsed.filename)
                    val recordMime = parsed.recordMimeType
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val values = ContentValues().apply {
                            put(MediaStore.Downloads.DISPLAY_NAME, filename)
                            parsed.requestMimeType?.let { put(MediaStore.Downloads.MIME_TYPE, it) }
                            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                        }
                        val uri = appContext.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                            ?: return@withContext null
                        appContext.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    } else {
                        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                        dir.mkdirs()
                        FileOutputStream(File(dir, filename)).use { it.write(bytes) }
                    }
                    filename to recordMime
                } catch (_: Exception) {
                    null
                }
            }
            if (savedName != null) {
                downloads.record(savedName.first, "data://download", savedName.second)
                say("Saved ${savedName.first}")
            } else {
                say("Couldn't save file")
            }
        }
    }

    // --- Privacy & Data Clearing ---

    fun clearHistory(sinceMs: Long?) {
        if (sinceMs == null) history.forget() else history.forgetSince(sinceMs)
        closed.clear()
        say("History cleared")
    }

    fun clearCookiesAndSiteData() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        tabs.forEach { it.webView?.clearCache(true) }
        say("Website data cleared")
    }

    fun onAppBackgrounded() {
        active?.captureSnapshot(force = false)
        saveSessionNow()
        saveSpacesAndFolders()
        lockPrivateTabs()

        val playingTabs = tabs.filter { it.isPlayingMedia || it.isPlayingVideo }
        if (prefs.backgroundAudio && playingTabs.isNotEmpty()) {
            playingTabs.forEach { t ->
                t.webView?.apply {
                    onResume()
                    resumeTimers()
                    evaluateJavascript(MediaTracker.backgroundPlayScript(true, armAutoResume = true), null)
                    evaluateJavascript(MediaTracker.audioOnlyModeScript(true), null)
                }
            }
            val primary = primaryPlayingTab() ?: playingTabs.first()
            BackgroundAudioService.startOrUpdate(
                appContext,
                title = primary.title.ifBlank { primary.short },
                subtitle = Address.host(primary.address ?: "").ifBlank { "Playing in Search" },
                paused = false
            )
        } else {
            BackgroundAudioService.stop(appContext)
            tabs.forEach { it.webView?.onPause() }
            active?.webView?.pauseTimers()
        }
    }

    fun say(message: String) {
        toast = message
        toastJob?.cancel()
        toastJob = scope.launch {
            delay(2200)
            toast = null
        }
    }

    // --- Persistence ---

    private fun applyAutoClose() {
        val interval = prefs.autoClose.intervalMs ?: return
        val cutoff = System.currentTimeMillis() - interval
        tabs.removeAll { !it.isPinned && !it.isPrivate && it.lastUsedMs < cutoff }
        if (tabs.none { it.id == activeId }) {
            activeId = tabs.firstOrNull()?.id
        }
    }

    private fun scheduleSessionSave() {
        sessionSaveJob?.cancel()
        sessionSaveJob = scope.launch {
            delay(1000)
            saveSessionNow()
        }
    }

    private fun saveSessionNow() {
        val snapshot = tabs.filter { !it.isPrivate }.map {
            JSONObject().apply {
                put("id", it.id)
                put("url", it.address ?: "")
                put("title", it.title)
                put("pinned", it.isPinned)
                put("pinHome", it.pinHome ?: "")
                put("spaceId", it.spaceId)
                put("groupId", it.groupId ?: "")
                put("lastUsedMs", it.lastUsedMs)
            }
        }
        val root = JSONObject().apply {
            put("activeId", activeId ?: "")
            put("activeSpaceId", activeSpaceId)
            put("tabs", JSONArray(snapshot))
        }
        AtomicDisk.writeAsync(sessionFile, root.toString())
    }

    private fun restoreSession() {
        if (!sessionFile.exists()) return
        try {
            val root = JSONObject(sessionFile.readText())
            activeSpaceId = root.optString("activeSpaceId").takeIf { it.isNotBlank() } ?: Space.FIRST_ID
            val arr = root.optJSONArray("tabs") ?: return
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val u = o.optString("url").takeIf { it.isNotBlank() }
                tabs.add(
                    Tab(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        isPrivate = false,
                        initialUrl = u,
                        initialTitle = o.optString("title", ""),
                        initialPinned = o.optBoolean("pinned", false),
                        initialPinHome = o.optString("pinHome").takeIf { it.isNotBlank() },
                        initialSpaceId = o.optString("spaceId").takeIf { it.isNotBlank() } ?: Space.FIRST_ID,
                        initialGroupId = o.optString("groupId").takeIf { it.isNotBlank() },
                        lastUsedMs = o.optLong("lastUsedMs", System.currentTimeMillis())
                    )
                )
            }
            val savedActive = root.optString("activeId")
            activeId = tabs.firstOrNull { it.id == savedActive }?.id ?: tabs.firstOrNull()?.id
        } catch (_: Exception) {
        }
    }

    private fun saveSpacesAndFolders() {
        val root = JSONObject()
        root.put("spaces", JSONArray(spaces.map { s ->
            JSONObject().apply {
                put("id", s.id); put("name", s.name); put("colourIndex", s.colourIndex)
            }
        }))
        root.put("groups", JSONArray(tabGroups.map { g ->
            JSONObject().apply {
                put("id", g.id); put("spaceId", g.spaceId); put("name", g.name); put("collapsed", g.collapsed)
            }
        }))
        root.put("folders", JSONArray(pinFolders.map { f ->
            JSONObject().apply {
                put("id", f.id); put("spaceId", f.spaceId); put("name", f.name)
                f.feedUrl?.let { put("feedUrl", it) }
                put("collapsed", f.collapsed)
                put("items", JSONArray(f.items.map { it2 ->
                    JSONObject().apply { put("title", it2.title); put("url", it2.url) }
                }))
            }
        }))
        AtomicDisk.writeAsync(spacesFile, root.toString())
    }

    private fun restoreSpacesAndFolders() {
        if (!spacesFile.exists()) return
        try {
            val root = JSONObject(spacesFile.readText())
            root.optJSONArray("spaces")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    spaces.add(Space(o.getString("id"), o.getString("name"), o.optInt("colourIndex", 0)))
                }
            }
            root.optJSONArray("groups")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    tabGroups.add(TabGroup(o.getString("id"), o.getString("spaceId"), o.getString("name"), o.optBoolean("collapsed", false)))
                }
            }
            root.optJSONArray("folders")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val items = mutableListOf<PinFolderItem>()
                    o.optJSONArray("items")?.let { ia ->
                        for (j in 0 until ia.length()) {
                            val io = ia.getJSONObject(j)
                            items.add(PinFolderItem(io.getString("title"), io.getString("url")))
                        }
                    }
                    pinFolders.add(
                        PinFolder(
                            id = o.getString("id"),
                            spaceId = o.getString("spaceId"),
                            name = o.getString("name"),
                            feedUrl = o.optString("feedUrl").takeIf { it.isNotBlank() },
                            collapsed = o.optBoolean("collapsed", false),
                            items = items
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
    }
}
