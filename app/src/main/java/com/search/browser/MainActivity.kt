package com.search.browser

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon as AndroidIcon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.search.browser.model.Address
import com.search.browser.model.BrowserState
import com.search.browser.model.HomeWall
import com.search.browser.model.Look
import com.search.browser.model.Tab
import com.search.browser.ui.AddressFieldOverlay
import com.search.browser.ui.BookmarksSheet
import com.search.browser.ui.DownloadsSheet
import com.search.browser.ui.DuskWarningPopup
import com.search.browser.ui.FindBar
import com.search.browser.ui.FloatingVideoOverlay
import com.search.browser.ui.HistorySheet
import com.search.browser.ui.HoldMenu
import com.search.browser.ui.LocalSearchPalette
import com.search.browser.ui.PeekOverlay
import com.search.browser.ui.PillBar
import com.search.browser.ui.SearchIcons
import com.search.browser.ui.SearchTheme
import com.search.browser.ui.SettingsSheet
import com.search.browser.ui.Sidebar
import com.search.browser.ui.SiteSheet
import com.search.browser.ui.StartPage
import com.search.browser.ui.StyleEditorSheet
import com.search.browser.ui.TabsSheet
import com.search.browser.ui.TopChromeStack
import com.search.browser.ui.WelcomeScreen
import com.search.browser.ui.ZapBar
import com.search.browser.ui.searchGlass
import com.search.browser.web.MediaTracker
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var browser: BrowserState
    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null
    private var inSystemPipMode by mutableStateOf(false)
    private var pipPlaying by mutableStateOf(true)

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (!::browser.isInitialized) return
            val wv = browser.active?.webView ?: browser.floatingVideoTab?.webView ?: return
            when (intent?.action) {
                ACTION_PIP_REWIND -> {
                    wv.evaluateJavascript(MediaTracker.seekScript(-10), null)
                }
                ACTION_PIP_FORWARD -> {
                    wv.evaluateJavascript(MediaTracker.seekScript(10), null)
                }
                ACTION_PIP_TOGGLE -> {
                    wv.evaluateJavascript(MediaTracker.TOGGLE_PLAY_SCRIPT) { res ->
                        val nowPlaying = res?.trim() == "true"
                        pipPlaying = nowPlaying
                        browser.active?.isPlayingMedia = nowPlaying
                        browser.active?.isPlayingVideo = nowPlaying
                        updateSystemPipParams(autoEnter = nowPlaying && browser.prefs.floatingVideo)
                    }
                }
            }
        }
    }

    companion object {
        private const val ACTION_PIP_REWIND = "com.search.browser.PIP_REWIND"
        private const val ACTION_PIP_TOGGLE = "com.search.browser.PIP_TOGGLE"
        private const val ACTION_PIP_FORWARD = "com.search.browser.PIP_FORWARD"
    }

    private val filePickerLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            pendingFileCallback?.onReceiveValue(uris)
            pendingFileCallback = null
        }

    private val exportJsonLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) {
                try {
                    val json = browser.exportBackupJson()
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    browser.say("Exported Search backup")
                } catch (_: Exception) {
                    browser.say("Could not export backup")
                }
            }
        }

    private val importFileLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                try {
                    val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    if (!text.isNullOrBlank()) {
                        val ok = browser.importFromJson(text)
                        if (!ok) browser.say("Unsupported browser file")
                    }
                } catch (_: Exception) {
                    browser.say("Could not read file")
                }
            }
        }

    private val pickWallImageLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                try {
                    val dest = File(filesDir, "home_wall.jpg")
                    // Downsample to max 1080px so wall uses ~2 MB RAM instead of 50+ MB
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    var sample = 1
                    val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                    while (maxDim / sample > 1080) sample *= 2
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                    if (bmp != null) {
                        FileOutputStream(dest).use { out ->
                            bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
                        }
                        bmp.recycle()
                        browser.prefs.updateWallImagePath(dest.absolutePath)
                        browser.prefs.updateHomeWall(HomeWall.CUSTOM)
                        browser.say("New tab picture updated")
                    } else {
                        browser.say("Couldn't decode picture")
                    }
                } catch (_: Exception) {
                    browser.say("Couldn't load picture")
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        @Suppress("DEPRECATION")
        run {
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
        }
        enableHighestRefreshRate()

        browser = BrowserState(applicationContext)
        ContextCompat.registerReceiver(
            this,
            pipActionReceiver,
            IntentFilter().apply {
                addAction(ACTION_PIP_REWIND)
                addAction(ACTION_PIP_TOGGLE)
                addAction(ACTION_PIP_FORWARD)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        browser.fileChooserLauncher = { callback, params ->
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = callback
            try {
                filePickerLauncher.launch(params.createIntent())
                true
            } catch (_: Exception) {
                pendingFileCallback = null
                false
            }
        }

        handleIntent(intent)

        setContent {
            val activeSpaceColour = if (browser.active?.isPrivate == true) 0 else browser.activeSpace.colourIndex
            SearchTheme(
                look = browser.prefs.look,
                homeWall = browser.prefs.homeWall,
                wallColorArgb = browser.prefs.wallColorArgb,
                monochromeAmoled = browser.prefs.monochromeAmoled,
                activeSpaceColourIndex = activeSpaceColour,
                spaceColourEnabled = browser.prefs.spaceColourEnabled,
                faviconsAsLetters = browser.prefs.faviconsAsLetters
            ) { isDark ->
                val showStatusBar = browser.prefs.showStatusBar
                val lookPref = browser.prefs.look
                LaunchedEffect(lookPref) {
                    val nightMode = when (lookPref) {
                        Look.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                        Look.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                        Look.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                    }
                    if (AppCompatDelegate.getDefaultNightMode() != nightMode) {
                        AppCompatDelegate.setDefaultNightMode(nightMode)
                    }
                }
                LaunchedEffect(isDark, showStatusBar) {
                    browser.isDarkTheme = isDark
                    applySystemBars(isDark = isDark, showStatusBar = showStatusBar)
                }

                // Periodic Sleeping Tabs check every 60s
                LaunchedEffect(browser.prefs.tabSleep) {
                    while (true) {
                        delay(60_000L)
                        browser.sleepInactiveTabs()
                    }
                }

                // Keep Android 12+ auto-PiP params & PiP RemoteAction controls synced with live video playback
                val hasActiveVideo = browser.prefs.floatingVideo && (
                    (browser.active?.isBlank == false && browser.active?.isPlayingVideo == true) ||
                        browser.floatingVideoTab?.isPlayingVideo == true
                    )
                LaunchedEffect(hasActiveVideo, browser.active?.isPlayingMedia) {
                    pipPlaying = browser.active?.isPlayingMedia == true || hasActiveVideo
                    updateSystemPipParams(autoEnter = hasActiveVideo)
                }

                // Keep a site awake (Sleep.swift)
                val keepAwake = browser.shouldKeepAwake
                LaunchedEffect(keepAwake) {
                    if (keepAwake) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                SearchRoot(
                    browser = browser,
                    inSystemPip = inSystemPipMode,
                    onRequestSystemPip = { enterVideoPipIfPossible() },
                    onExportJson = { exportJsonLauncher.launch("Search-Backup.json") },
                    onImportFile = { importFileLauncher.launch(arrayOf("text/html", "application/json", "*/*")) },
                    onPickWallImage = { pickWallImageLauncher.launch(arrayOf("image/*")) }
                )
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (::browser.isInitialized && browser.prefs.floatingVideo) {
            val hasVideo = (browser.active?.isBlank == false && browser.active?.isPlayingVideo == true) ||
                browser.floatingVideoTab?.isPlayingVideo == true
            if (hasVideo) {
                enterVideoPipIfPossible()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Keep the video WebView alive and running when entering / inside System PiP
        if (::browser.isInitialized && (inSystemPipMode || isInPictureInPictureMode)) {
            browser.active?.webView?.apply {
                onResume()
                resumeTimers()
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inSystemPipMode = isInPictureInPictureMode
        if (::browser.isInitialized) {
            if (isInPictureInPictureMode) {
                pipPlaying = true
                browser.active?.webView?.apply {
                    onResume()
                    resumeTimers()
                    evaluateJavascript(MediaTracker.ENTER_PIP_VIEW_SCRIPT, null)
                }
                updateSystemPipParams(autoEnter = browser.prefs.floatingVideo)
            } else {
                browser.tabs.forEach { t ->
                    t.webView?.evaluateJavascript(MediaTracker.EXIT_PIP_VIEW_SCRIPT, null)
                }
            }
        }
    }

    private fun buildPipRemoteActions(): List<RemoteAction> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return emptyList()
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val rewIntent = PendingIntent.getBroadcast(
            this, 101, Intent(ACTION_PIP_REWIND).setPackage(packageName), flags
        )
        val toggleIntent = PendingIntent.getBroadcast(
            this, 102, Intent(ACTION_PIP_TOGGLE).setPackage(packageName), flags
        )
        val ffIntent = PendingIntent.getBroadcast(
            this, 103, Intent(ACTION_PIP_FORWARD).setPackage(packageName), flags
        )
        return listOf(
            RemoteAction(
                AndroidIcon.createWithResource(this, android.R.drawable.ic_media_rew),
                "Back 10s",
                "Rewind 10 seconds",
                rewIntent
            ),
            RemoteAction(
                AndroidIcon.createWithResource(
                    this,
                    if (pipPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
                ),
                if (pipPlaying) "Pause" else "Play",
                if (pipPlaying) "Pause video" else "Play video",
                toggleIntent
            ),
            RemoteAction(
                AndroidIcon.createWithResource(this, android.R.drawable.ic_media_ff),
                "Forward 10s",
                "Forward 10 seconds",
                ffIntent
            )
        )
    }

    private fun buildPipParams(autoEnter: Boolean): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .setActions(buildPipRemoteActions())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun updateSystemPipParams(autoEnter: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                setPictureInPictureParams(buildPipParams(autoEnter))
            } catch (_: Exception) {
            }
        }
    }

    private fun enterVideoPipIfPossible() {
        val target = browser.floatingVideoTab ?: browser.active
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            if (target != null) browser.floatVideoTab(target)
            return
        }
        try {
            // If video is currently in the in-app floating card, bring that tab to front for system PiP
            browser.floatingVideoTab?.let { ft ->
                browser.floatingVideoTabId = null
                browser.select(ft)
            }
            pipPlaying = true
            target?.webView?.apply {
                onResume()
                resumeTimers()
                evaluateJavascript(MediaTracker.ENTER_PIP_VIEW_SCRIPT, null)
            }
            val entered = enterPictureInPictureMode(buildPipParams(autoEnter = true))
            if (!entered && target != null) {
                target.webView?.evaluateJavascript(MediaTracker.EXIT_PIP_VIEW_SCRIPT, null)
                browser.floatVideoTab(target)
            }
        } catch (_: Exception) {
            if (target != null) browser.floatVideoTab(target)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && ::browser.isInitialized) {
            applySystemBars(isDark = browser.isDarkTheme, showStatusBar = browser.prefs.showStatusBar)
        }
    }

    private fun applySystemBars(isDark: Boolean, showStatusBar: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !isDark
        controller.isAppearanceLightNavigationBars = !isDark
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (showStatusBar) {
            controller.show(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        enableHighestRefreshRate()
        browser.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        browser.onAppBackgrounded(inPip = inSystemPipMode || isInPictureInPictureMode)
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::browser.isInitialized && level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE) {
            browser.trimMemory(aggressive = level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
        }
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(pipActionReceiver)
        } catch (_: Exception) {
        }
        if (::browser.isInitialized) {
            browser.onDestroy()
        }
        super.onDestroy()
    }

    /**
     * Request the display's highest native refresh rate (90Hz / 120Hz / 144Hz)
     * at the current native resolution so Compose animations and scrolling match the panel.
     */
    private fun enableHighestRefreshRate() {
        try {
            val disp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return
            val cur = disp.mode
            val best = disp.supportedModes
                .filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }
                .maxByOrNull { it.refreshRate } ?: return
            val lp = window.attributes
            if (lp.preferredDisplayModeId != best.modeId) {
                lp.preferredDisplayModeId = best.modeId
                lp.preferredRefreshRate = best.refreshRate
                window.attributes = lp
            }
        } catch (_: Exception) {
        }
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val url = intent.dataString
                if (!url.isNullOrBlank() && (url.startsWith("http://") || url.startsWith("https://"))) {
                    browser.openExternalUrl(url)
                }
            }
            Intent.ACTION_WEB_SEARCH -> {
                val query = intent.getStringExtra("query")
                if (!query.isNullOrBlank()) {
                    val dest = Address.destination(query, browser.prefs.searchTemplate)
                    if (dest != null) browser.openExternalUrl(dest)
                }
            }
        }
    }
}

@Composable
private fun SearchRoot(
    browser: BrowserState,
    inSystemPip: Boolean,
    onRequestSystemPip: () -> Unit,
    onExportJson: () -> Unit,
    onImportFile: () -> Unit,
    onPickWallImage: () -> Unit
) {
    val palette = LocalSearchPalette.current
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val activeTab = browser.active
    val secondaryTab = browser.splitTab

    BackHandler(enabled = true) {
        when {
            browser.fullscreenView != null -> { /* handled by WebChromeClient */ }
            browser.peek != null -> browser.dropPeek()
            browser.zapping != null -> browser.stopZap()
            browser.finding -> browser.closeFind()
            browser.holding -> browser.holding = false
            browser.editing -> browser.dismissEditing()
            browser.phoneSidebarOpen -> browser.phoneSidebarOpen = false
            browser.styleEditorOpen -> browser.styleEditorOpen = false
            browser.siteSheetOpen -> browser.siteSheetOpen = false
            browser.historyOpen -> browser.historyOpen = false
            browser.downloadsOpen -> browser.downloadsOpen = false
            browser.bookmarksOpen -> browser.bookmarksOpen = false
            browser.settingsOpen -> browser.settingsOpen = false
            browser.showingTabs -> browser.showingTabs = false
            activeTab != null -> browser.navigateBackOrCloseChild(activeTab)
        }
    }

    if (!browser.prefs.welcomed) {
        WelcomeScreen(onDone = { browser.prefs.markWelcomed() })
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.ground)
    ) {
        val isRoomy = maxWidth >= 700.dp && maxHeight >= 500.dp
        val isWideSplit = maxWidth >= 600.dp
        LaunchedEffect(isRoomy) { browser.roomy = isRoomy }

        Row(modifier = Modifier.fillMaxSize()) {
            // Wide-screen foldable sidebar (hidden during system PiP)
            androidx.compose.animation.AnimatedVisibility(
                visible = !inSystemPip && isRoomy && browser.prefs.sidebar,
                enter = slideInHorizontally { -it },
                exit = slideOutHorizontally { -it }
            ) {
                Sidebar(browser = browser)
            }

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (!browser.editing && !browser.showingTabs) Modifier.imePadding() else Modifier)
                ) {
                    // Optional Top Tabs (tablets) + Bookmarks Bar + What's Playing + Coding Agent Banner
                    if (!inSystemPip) {
                        TopChromeStack(browser = browser)
                    }

                    // Main page container (Single or Split View) — full edge-to-edge
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (activeTab != null) {
                            if (secondaryTab != null && secondaryTab.id != activeTab.id) {
                                if (isWideSplit) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                            TabPane(browser, activeTab)
                                        }
                                        Column(
                                            modifier = Modifier
                                                .width(30.dp)
                                                .fillMaxHeight()
                                                .background(palette.wash),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .clickable { browser.swapSplitPanes() },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("⇄", fontSize = 13.sp, color = palette.ink)
                                            }
                                            Spacer(Modifier.height(14.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .clickable { browser.closeSplitView() },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Close Split", tint = palette.muted, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                            TabPane(browser, secondaryTab)
                                        }
                                    }
                                } else {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                            TabPane(browser, activeTab)
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(34.dp)
                                                .background(palette.wash)
                                                .padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Split · ${secondaryTab.short}",
                                                fontSize = 12.sp,
                                                color = palette.muted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "Swap",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = palette.ink,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable { browser.swapSplitPanes() }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .clickable { browser.closeSplitView() },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Close Split", tint = palette.muted, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                            TabPane(browser, secondaryTab)
                                        }
                                    }
                                }
                            } else {
                                TabPane(browser, activeTab)
                            }
                        }
                    }
                }

                // Bottom Floating Chrome: ZapBar, FindBar, or Signature PillBar
                // Hidden during System PiP and while soft keyboard is open inside a webpage (prevents clipped bar under keyboard)
                if (!inSystemPip && activeTab != null) {
                    val zap = browser.zapping
                    when {
                        zap != null -> {
                            ZapBar(
                                browser = browser,
                                zap = zap,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                        browser.finding -> {
                            FindBar(
                                browser = browser,
                                tab = activeTab,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                        !browser.editing && !browser.showingTabs && !imeVisible -> {
                            PillBar(
                                browser = browser,
                                tab = activeTab,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }

                // In-app Floating Video Mini-Player ("Leave the tab. The video follows.")
                val floatTab = browser.floatingVideoTab
                if (!inSystemPip && floatTab != null && floatTab.id != activeTab?.id && floatTab.webView != null) {
                    FloatingVideoOverlay(
                        browser = browser,
                        tab = floatTab,
                        onRequestSystemPip = onRequestSystemPip,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 88.dp)
                    )
                }

                // Foldable Phone Sidebar ("A column that folds" on phones too!)
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isRoomy && browser.phoneSidebarOpen,
                    enter = fadeIn(tween(150, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(130, easing = FastOutSlowInEasing))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.36f))
                            .clickable { browser.phoneSidebarOpen = false }
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isRoomy && browser.phoneSidebarOpen,
                    enter = slideInHorizontally(spring(Spring.DampingRatioNoBouncy, 480f)) { -it },
                    exit = slideOutHorizontally(spring(Spring.DampingRatioNoBouncy, 520f)) { -it }
                ) {
                    Sidebar(browser = browser)
                }

                // Lifted Address Field Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = browser.editing,
                    enter = fadeIn(tween(140, easing = FastOutSlowInEasing)) + slideInVertically(tween(170, easing = FastOutSlowInEasing)) { it / 10 },
                    exit = fadeOut(tween(120, easing = FastOutSlowInEasing))
                ) {
                    AddressFieldOverlay(browser = browser)
                }

                // Hold Pill Page Action Menu
                androidx.compose.animation.AnimatedVisibility(
                    visible = browser.holding && activeTab != null,
                    enter = fadeIn(tween(130, easing = FastOutSlowInEasing)) + scaleIn(spring(Spring.DampingRatioNoBouncy, 560f), initialScale = 0.94f),
                    exit = fadeOut(tween(110, easing = FastOutSlowInEasing)) + scaleOut(tween(110), targetScale = 0.96f)
                ) {
                    if (activeTab != null) {
                        HoldMenu(
                            browser = browser,
                            tab = activeTab,
                            onDismiss = { browser.holding = false }
                        )
                    }
                }

                // Tabs Sheet
                androidx.compose.animation.AnimatedVisibility(
                    visible = browser.showingTabs,
                    enter = fadeIn(tween(150, easing = FastOutSlowInEasing)) + scaleIn(spring(Spring.DampingRatioNoBouncy, 480f), initialScale = 0.96f),
                    exit = fadeOut(tween(120, easing = FastOutSlowInEasing)) + scaleOut(tween(120), targetScale = 0.97f)
                ) {
                    TabsSheet(browser = browser)
                }

                // Link Peek / Little Window Live Preview Card
                browser.peek?.let { peekState ->
                    PeekOverlay(browser = browser, peek = peekState)
                }

                // Fullscreen HTML5 Video overlay
                browser.fullscreenView?.let { fsView ->
                    AndroidView(
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                setBackgroundColor(android.graphics.Color.BLACK)
                                (fsView.parent as? ViewGroup)?.removeView(fsView)
                                addView(
                                    fsView,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize().background(Color.Black)
                    )
                }

                // Circular Video PiP Pill Button — ONLY shown while a real video is actively playing (toggleable in Settings)
                val showVideoPipPill = browser.prefs.floatingVideo &&
                    !inSystemPip &&
                    !browser.editing &&
                    !browser.showingTabs &&
                    !browser.holding &&
                    !imeVisible &&
                    browser.zapping == null &&
                    !browser.finding &&
                    activeTab != null &&
                    !activeTab.isBlank &&
                    activeTab.isPlayingVideo
                androidx.compose.animation.AnimatedVisibility(
                    visible = showVideoPipPill,
                    enter = fadeIn(tween(150, easing = FastOutSlowInEasing)) +
                        scaleIn(spring(Spring.DampingRatioNoBouncy, 520f), initialScale = 0.85f),
                    exit = fadeOut(tween(110, easing = FastOutSlowInEasing)) +
                        scaleOut(tween(110), targetScale = 0.88f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 16.dp, bottom = if (browser.fullscreenView != null) 24.dp else 74.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .shadow(8.dp, CircleShape, ambientColor = palette.ink.copy(alpha = 0.14f))
                            .searchGlass(palette, CircleShape)
                            .clickable { onRequestSystemPip() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SearchIcons.Pip,
                            contentDescription = "Picture-in-Picture",
                            tint = palette.ink,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                // Toast pill at top
                androidx.compose.animation.AnimatedVisibility(
                    visible = browser.toast != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 12.dp)
                ) {
                    browser.toast?.let { msg ->
                        Box(
                            modifier = Modifier
                                .shadow(10.dp, RoundedCornerShape(50))
                                .clip(RoundedCornerShape(50))
                                .background(palette.ink)
                                .padding(horizontal = 18.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = msg,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.ground
                            )
                        }
                    }
                }
            }
        }
    }

    // Bottom Sheets: This Site, Site Style Editor, History, Downloads, Bookmarks, Settings
    if (browser.siteSheetOpen && activeTab != null) {
        SiteSheet(browser = browser, tab = activeTab, onDismiss = { browser.siteSheetOpen = false })
    }
    if (browser.styleEditorOpen && activeTab != null) {
        StyleEditorSheet(browser = browser, tab = activeTab, onDismiss = { browser.styleEditorOpen = false })
    }
    if (browser.historyOpen) {
        HistorySheet(browser = browser, onDismiss = { browser.historyOpen = false })
    }
    if (browser.downloadsOpen) {
        DownloadsSheet(browser = browser, onDismiss = { browser.downloadsOpen = false })
    }
    if (browser.bookmarksOpen) {
        BookmarksSheet(browser = browser, onDismiss = { browser.bookmarksOpen = false })
    }
    if (browser.settingsOpen) {
        SettingsSheet(
            browser = browser,
            onExportJson = onExportJson,
            onImportFile = onImportFile,
            onPickWallImage = onPickWallImage,
            onDismiss = { browser.settingsOpen = false }
        )
    }
    if (!browser.settingsOpen && !browser.siteSheetOpen) {
        DuskWarningPopup(
            visible = browser.duskWarningVisible,
            onDismiss = { browser.dismissDuskWarning() }
        )
    }
}

@Composable
private fun TabPane(browser: BrowserState, tab: Tab) {
    if (tab.isBlank) {
        StartPage(browser = browser, isPrivate = tab.isPrivate)
    } else {
        key(tab.id) {
            val wv = browser.ensureWebView(tab)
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
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
