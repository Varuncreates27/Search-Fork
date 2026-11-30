package com.search.browser

import android.Manifest
import android.app.KeyguardManager
import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.search.browser.model.Address
import com.search.browser.model.BrowseMode
import com.search.browser.model.BrowserState
import com.search.browser.model.HomeWall
import com.search.browser.model.Tab
import com.search.browser.ui.AddressFieldOverlay
import com.search.browser.ui.BookmarksSheet
import com.search.browser.ui.BottomProgressiveBlur
import com.search.browser.ui.DownloadsSheet
import com.search.browser.ui.DuskWarningPopup
import com.search.browser.ui.FindBar
import com.search.browser.ui.HistorySheet
import com.search.browser.ui.HoldMenu
import com.search.browser.ui.LocalLiquidBackdrop
import com.search.browser.ui.LocalSearchPalette
import com.search.browser.ui.PeekOverlay
import com.search.browser.ui.PillBar
import com.search.browser.ui.QueueReaderOverlay
import com.search.browser.ui.SearchIcons
import com.search.browser.ui.SearchTheme
import com.search.browser.ui.SettingsSheet
import com.search.browser.ui.Sidebar
import com.search.browser.ui.SiteSheet
import com.search.browser.ui.StartPage
import com.search.browser.ui.StyleEditorSheet
import com.search.browser.ui.VideoAssistantPanel
import com.search.browser.ui.buildIos26VibrancyEffect
import com.search.browser.ui.buildSubtleBackdropEffect
import com.search.browser.ui.formatSpeed
import com.search.browser.ui.liquidBackdropSource
import com.search.browser.ui.liquidGlass
import com.search.browser.ui.rememberLiquidBackdropState
import com.search.browser.ui.TabsSheet
import com.search.browser.ui.TopChromeStack
import com.search.browser.ui.UpdateDialog
import com.search.browser.ui.WelcomeScreen
import com.search.browser.ui.ZapBar
import com.search.browser.ui.searchGlass
import java.io.File
import java.io.FileOutputStream

class MainActivity : ComponentActivity() {

    private lateinit var browser: BrowserState
    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null

    private val filePickerLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            pendingFileCallback?.onReceiveValue(uris)
            pendingFileCallback = null
        }

    private var askedNotificationPerm = false

    private val notificationPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    private val privateAuthLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                browser.unlockPrivateTabs()
            }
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
            @Suppress("DEPRECATION")
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        @Suppress("DEPRECATION")
        run {
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
        }
        enableHighestRefreshRate()

        browser = BrowserState(applicationContext, freshLaunch = savedInstanceState == null)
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
                faviconsAsLetters = browser.prefs.faviconsAsLetters,
                glassEnabled = browser.prefs.glass
            ) { isDark ->
                val showStatusBar = browser.prefs.showStatusBar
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

                // Silent GitHub Releases self-update check on launch
                LaunchedEffect(Unit) {
                    delay(2_500L)
                    browser.checkForUpdates(manual = false)
                }

                // Request POST_NOTIFICATIONS once on Android 13+ when background media starts playing
                val hasPlayingMedia = browser.sidebarPlayingTabs.any { it.isPlayingMedia || it.isPlayingVideo }
                LaunchedEffect(hasPlayingMedia, browser.prefs.backgroundAudio) {
                    if (hasPlayingMedia && browser.prefs.backgroundAudio &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !askedNotificationPerm &&
                        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        askedNotificationPerm = true
                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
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

                // Block screenshots & blank Android Recents whenever Private Tabs are visible
                val inPrivateScreen = browser.privateView || browser.active?.isPrivate == true
                LaunchedEffect(inPrivateScreen) {
                    if (inPrivateScreen) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }

                // Allow smooth sensor rotation during fullscreen HTML5 video playback
                val isVideoFullscreen = browser.fullscreenView != null
                LaunchedEffect(isVideoFullscreen) {
                    requestedOrientation = if (isVideoFullscreen) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                }

                SearchRoot(
                    browser = browser,
                    onExportJson = { exportJsonLauncher.launch("Search-Backup.json") },
                    onImportFile = { importFileLauncher.launch(arrayOf("text/html", "application/json", "*/*")) },
                    onPickWallImage = { pickWallImageLauncher.launch(arrayOf("image/*")) },
                    onRequestPrivateUnlock = { authenticatePrivateTabs() },
                    onPrintBookPdf = { tab -> browser.printBookSessionAsPdf(this@MainActivity, tab) }
                )
            }
        }
    }

    private fun authenticatePrivateTabs() {
        val km = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        if (km == null || !km.isDeviceSecure) {
            browser.unlockPrivateTabs()
            return
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val prompt = BiometricPrompt.Builder(this)
                    .setTitle("Unlock Private Tabs")
                    .setSubtitle("Confirm your fingerprint, face, or PIN")
                    .setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                    .build()
                prompt.authenticate(
                    CancellationSignal(),
                    mainExecutor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                            browser.unlockPrivateTabs()
                        }
                    }
                )
                return
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                val prompt = BiometricPrompt.Builder(this)
                    .setTitle("Unlock Private Tabs")
                    .setSubtitle("Confirm your identity")
                    .setDeviceCredentialAllowed(true)
                    .build()
                prompt.authenticate(
                    CancellationSignal(),
                    mainExecutor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                            browser.unlockPrivateTabs()
                        }
                    }
                )
                return
            }
            @Suppress("DEPRECATION")
            val intent = km.createConfirmDeviceCredentialIntent(
                "Unlock Private Tabs",
                "Confirm your device lock to open Private Tabs"
            )
            if (intent != null) {
                privateAuthLauncher.launch(intent)
            } else {
                browser.unlockPrivateTabs()
            }
        } catch (_: Exception) {
            @Suppress("DEPRECATION")
            val fallback = km.createConfirmDeviceCredentialIntent("Unlock Private Tabs", "Confirm your device lock")
            if (fallback != null) privateAuthLauncher.launch(fallback)
            else browser.unlockPrivateTabs()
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
        browser.onAppBackgrounded()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::browser.isInitialized && level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE) {
            browser.trimMemory(aggressive = level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
        }
    }

    override fun onDestroy() {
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
    onExportJson: () -> Unit,
    onImportFile: () -> Unit,
    onPickWallImage: () -> Unit,
    onRequestPrivateUnlock: () -> Unit,
    onPrintBookPdf: (Tab) -> Unit
) {
    val palette = LocalSearchPalette.current
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val activeTab = browser.active
    val secondaryTab = browser.splitTab
    val reserveStatusBar = browser.prefs.showStatusBar && browser.fullscreenView == null

    BackHandler(enabled = true) {
        when {
            browser.fullscreenView != null -> { /* handled by WebChromeClient */ }
            browser.queueReaderOpen -> browser.queueReaderOpen = false
            browser.videoAssistantOpen -> browser.videoAssistantOpen = false
            browser.bookDownloadOpen -> browser.bookDownloadOpen = false
            browser.whatsPlayingExpanded -> browser.whatsPlayingExpanded = false
            browser.peek != null -> {
                val peekWv = browser.peek?.tab?.webView
                if (peekWv != null && peekWv.canGoBack()) peekWv.goBack()
                else browser.dropPeek()
            }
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
            .then(if (reserveStatusBar) Modifier.statusBarsPadding() else Modifier)
    ) {
        val isRoomy = maxWidth >= 700.dp && maxHeight >= 500.dp
        val isWideSplit = maxWidth >= 600.dp
        LaunchedEffect(isRoomy) { browser.roomy = isRoomy }

        Row(modifier = Modifier.fillMaxSize()) {
            // Wide-screen foldable sidebar
            androidx.compose.animation.AnimatedVisibility(
                visible = isRoomy && browser.prefs.sidebar,
                enter = slideInHorizontally { -it },
                exit = slideOutHorizontally { -it }
            ) {
                Sidebar(browser = browser)
            }

            val pageBackdrop = rememberLiquidBackdropState()
            // Two-tier contrast blur:
            // - Foreground glass chrome (URL pill, HoldMenu, AddressField, Sidebar) samples 18dp vibrancy blur.
            // - The background webpage behind active overlays gets a lighter subtle blur (6dp) + gentle fade
            //   (or 16dp airy vibrancy blur behind Link Peek) for crisp optical depth & contrast.
            val peekBlurActive = browser.prefs.glass && browser.peek != null
            val anyGlassSheetOpen = browser.siteSheetOpen ||
                browser.styleEditorOpen ||
                browser.historyOpen ||
                browser.downloadsOpen ||
                browser.bookmarksOpen ||
                browser.settingsOpen
            val anyOverlayBlockingPill = browser.editing ||
                browser.showingTabs ||
                browser.holding ||
                browser.zapping != null ||
                browser.finding ||
                browser.phoneSidebarOpen ||
                anyGlassSheetOpen ||
                browser.peek != null ||
                browser.bookDownloadOpen ||
                browser.videoAssistantOpen ||
                browser.queueReaderOpen ||
                browser.fullscreenView != null
            LaunchedEffect(anyOverlayBlockingPill, activeTab?.id, activeTab?.isBlank) {
                if (!anyOverlayBlockingPill && activeTab?.isBlank == false && !browser.pillFolded) {
                    browser.scheduleAutoFoldPill(2500L)
                }
            }
            val subtleOverlayActive = browser.prefs.glass && !peekBlurActive &&
                (browser.editing || browser.holding || (!isRoomy && browser.phoneSidebarOpen) || browser.whatsPlayingExpanded || anyGlassSheetOpen)
            val backdropTargetDp = when {
                peekBlurActive -> 16.dp
                subtleOverlayActive -> 6.dp
                else -> 0.dp
            }
            val backdropBlurDp by animateDpAsState(
                targetValue = backdropTargetDp,
                animationSpec = tween(190, easing = FastOutSlowInEasing),
                label = "pageBackdropContrastBlur"
            )
            val backdropBlurPx = with(density) { backdropBlurDp.toPx() }

            val tabsBackdrop = rememberLiquidBackdropState()
            val glassRefreshKey = remember(
                browser.backdropFrameTick,
                activeTab?.id,
                activeTab?.isBlank,
                activeTab?.loading,
                activeTab?.reading,
                browser.bookAmoled,
                browser.phoneSidebarOpen,
                browser.holding,
                browser.editing,
                browser.showingTabs,
                browser.settingsOpen,
                browser.bookmarksOpen,
                browser.historyOpen,
                browser.downloadsOpen,
                browser.siteSheetOpen,
                browser.prefs.look,
                browser.prefs.monochromeAmoled,
                browser.prefs.spaceColourEnabled,
                browser.activeSpace.colourIndex,
                palette.isDark,
                palette.ground
            ) {
                var h = browser.backdropFrameTick
                h = 31 * h + (activeTab?.id?.hashCode() ?: 0)
                h = 31 * h + (if (activeTab?.isBlank == true) 1 else 0)
                h = 31 * h + (if (activeTab?.loading == true) 2 else 0)
                h = 31 * h + (if (activeTab?.reading == true) 4 else 0)
                h = 31 * h + (if (browser.bookAmoled) 8 else 0)
                h = 31 * h + (if (browser.phoneSidebarOpen) 16 else 0)
                h = 31 * h + (if (browser.holding) 32 else 0)
                h = 31 * h + (if (browser.editing) 64 else 0)
                h = 31 * h + (if (browser.showingTabs) 128 else 0)
                h = 31 * h + (if (browser.settingsOpen) 256 else 0)
                h = 31 * h + (if (browser.bookmarksOpen) 512 else 0)
                h = 31 * h + (if (browser.historyOpen) 1024 else 0)
                h = 31 * h + (if (browser.downloadsOpen) 2048 else 0)
                h = 31 * h + (if (browser.siteSheetOpen) 4096 else 0)
                h = 31 * h + browser.prefs.look.ordinal
                h = 31 * h + (if (browser.prefs.monochromeAmoled) 8192 else 0)
                h = 31 * h + browser.activeSpace.colourIndex
                h = 31 * h + palette.ground.hashCode()
                h and 0x7FFFFFFF
            }

            CompositionLocalProvider(LocalLiquidBackdrop provides pageBackdrop) {
            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (!browser.editing && !browser.showingTabs) Modifier.imePadding() else Modifier)
                        .graphicsLayer {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && backdropBlurPx > 1f) {
                                renderEffect = if (peekBlurActive) {
                                    buildIos26VibrancyEffect(backdropBlurPx, palette.isDark).asComposeRenderEffect()
                                } else {
                                    buildSubtleBackdropEffect(backdropBlurPx).asComposeRenderEffect()
                                }
                            }
                        }
                        .liquidBackdropSource(
                            state = pageBackdrop,
                            isDark = palette.isDark,
                            blurRadius = if (browser.isLowRamDevice) 14.dp else 18.dp,
                            refreshKey = glassRefreshKey,
                            backdropColor = palette.ground
                        )
                ) {
                    // Optional Top Tabs (tablets) + Bookmarks Bar + What's Playing Bar
                    TopChromeStack(browser = browser)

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
                                PersistentTabStage(browser = browser, activeTab = activeTab)
                            }
                        }
                    }
                }

                // Live scrolling progressive blur along the bottom edge (behind & below the URL pill trio)
                if (activeTab != null && !browser.editing && !browser.showingTabs && !imeVisible && browser.fullscreenView == null) {
                    BottomProgressiveBlur(
                        modifier = Modifier.align(Alignment.BottomCenter),
                        height = if (browser.pillFolded) 78.dp else 106.dp
                    )
                }

                // Bottom Floating Chrome: ZapBar, FindBar, or Signature PillBar
                // Hidden while soft keyboard is open inside a webpage (prevents clipped bar under keyboard)
                if (activeTab != null) {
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

                // Foldable Phone Sidebar ("A column that folds" on phones too!)
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isRoomy && browser.phoneSidebarOpen,
                    enter = fadeIn(tween(150, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(130, easing = FastOutSlowInEasing))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.ground.copy(alpha = if (palette.isDark) 0.28f else 0.16f))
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
                    TabsSheet(browser = browser, tabsBackdrop = tabsBackdrop)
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

                // Floating Liquid Glass Video Assistant Panel (for all HTML5 videos)
                androidx.compose.animation.AnimatedVisibility(
                    visible = browser.videoAssistantOpen && activeTab != null && !activeTab.isBlank,
                    enter = fadeIn(tween(140, easing = FastOutSlowInEasing)) +
                        slideInVertically(spring(Spring.DampingRatioNoBouncy, 500f)) { it / 4 },
                    exit = fadeOut(tween(110, easing = FastOutSlowInEasing))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { browser.videoAssistantOpen = false },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        activeTab?.let { tab ->
                            VideoAssistantPanel(
                                browser = browser,
                                tab = tab,
                                onDismiss = { browser.videoAssistantOpen = false },
                                modifier = Modifier.padding(bottom = if (browser.fullscreenView != null) 16.dp else 72.dp)
                            )
                        }
                    }
                }

                // Book Download & Book Typography popover above the Book Download button
                androidx.compose.animation.AnimatedVisibility(
                    visible = browser.bookDownloadOpen && activeTab != null && activeTab.reading,
                    enter = fadeIn(tween(130, easing = FastOutSlowInEasing)) +
                        scaleIn(spring(Spring.DampingRatioNoBouncy, 540f), initialScale = 0.92f),
                    exit = fadeOut(tween(100, easing = FastOutSlowInEasing))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { browser.bookDownloadOpen = false },
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        val chipBg = palette.ink.copy(alpha = if (palette.isDark) 0.12f else 0.08f)
                        Column(
                            modifier = Modifier
                                .navigationBarsPadding()
                                .padding(end = 16.dp, bottom = 134.dp)
                                .widthIn(min = 216.dp, max = 252.dp)
                                .shadow(18.dp, RoundedCornerShape(18.dp), ambientColor = palette.ink.copy(alpha = 0.16f))
                                .liquidGlass(palette, RoundedCornerShape(18.dp), strongTint = true)
                                .clickable(enabled = false, onClick = {})
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(41.dp)
                                    .clickable { activeTab?.let { onPrintBookPdf(it) } }
                                    .padding(horizontal = 15.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Save as PDF", fontSize = 14.sp, color = palette.ink, modifier = Modifier.weight(1f))
                                Icon(SearchIcons.Download, contentDescription = null, tint = palette.ink, modifier = Modifier.size(16.dp))
                            }
                            HorizontalDivider(color = palette.hairline.copy(alpha = 0.65f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(41.dp)
                                    .clickable { activeTab?.let { browser.saveBookSessionOffline(it) } }
                                    .padding(horizontal = 15.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Save Offline Book", fontSize = 14.sp, color = palette.ink, modifier = Modifier.weight(1f))
                                Icon(SearchIcons.Reader, contentDescription = null, tint = palette.ink, modifier = Modifier.size(16.dp))
                            }
                            HorizontalDivider(color = palette.hairline.copy(alpha = 0.65f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(41.dp)
                                    .clickable { activeTab?.let { browser.copyBookHighlights(it) } }
                                    .padding(horizontal = 15.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Copy Highlights", fontSize = 14.sp, color = palette.ink, modifier = Modifier.weight(1f))
                                Icon(SearchIcons.Copy, contentDescription = null, tint = palette.ink, modifier = Modifier.size(16.dp))
                            }
                            HorizontalDivider(color = palette.hairline.copy(alpha = 0.65f))
                            // Typography (Serif / Sans / Mono) + Paper / Sepia
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                listOf("serif" to "Serif", "sans" to "Sans", "mono" to "Mono").forEach { (id, lbl) ->
                                    val sel = browser.bookFont == id
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(28.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(if (sel) palette.ink else chipBg)
                                            .clickable { browser.setBookFont(activeTab, id) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(lbl, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = if (sel) palette.ground else palette.ink)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("paper" to "Paper", "sepia" to "Sepia").forEach { (id, lbl) ->
                                    val sel = !browser.bookAmoled && browser.bookTint == id
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(28.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(if (sel) palette.ink else chipBg)
                                            .clickable { browser.setBookTint(activeTab, id) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(lbl, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = if (sel) palette.ground else palette.ink)
                                    }
                                }
                            }
                        }
                    }
                }

                // Former PiP circular floating button slot (bottom-right) + Book AMOLED toggle (bottom-left)
                val baseSlotAllowed = !browser.editing &&
                    !browser.showingTabs &&
                    !browser.holding &&
                    !imeVisible &&
                    browser.zapping == null &&
                    !browser.finding &&
                    activeTab != null &&
                    !activeTab.isBlank
                val showBookDownloadBtn = baseSlotAllowed && activeTab!!.reading
                val showVideoAssistantBtn = baseSlotAllowed && !activeTab!!.reading && activeTab.isPlayingVideo

                // Bottom-Left: True AMOLED Black night reading toggle when in Book Session
                androidx.compose.animation.AnimatedVisibility(
                    visible = showBookDownloadBtn,
                    enter = fadeIn(tween(150, easing = FastOutSlowInEasing)) +
                        scaleIn(spring(Spring.DampingRatioNoBouncy, 520f), initialScale = 0.85f),
                    exit = fadeOut(tween(110, easing = FastOutSlowInEasing)) +
                        scaleOut(tween(110), targetScale = 0.88f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, bottom = 80.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .shadow(8.dp, CircleShape, ambientColor = palette.ink.copy(alpha = 0.14f))
                            .then(
                                if (browser.bookAmoled) {
                                    Modifier.clip(CircleShape).background(Color.Black)
                                } else {
                                    Modifier.searchGlass(palette, CircleShape)
                                }
                            )
                            .clickable { browser.toggleBookAmoled(activeTab) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (browser.bookAmoled) SearchIcons.Sun else SearchIcons.Moon,
                            contentDescription = "Toggle True AMOLED Night Reading",
                            tint = if (browser.bookAmoled) Color.White else palette.ink,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Bottom-Right: Book Download (in Book Session) OR Video Assistant (when video playing)
                androidx.compose.animation.AnimatedVisibility(
                    visible = showBookDownloadBtn || showVideoAssistantBtn,
                    enter = fadeIn(tween(150, easing = FastOutSlowInEasing)) +
                        scaleIn(spring(Spring.DampingRatioNoBouncy, 520f), initialScale = 0.85f),
                    exit = fadeOut(tween(110, easing = FastOutSlowInEasing)) +
                        scaleOut(tween(110), targetScale = 0.88f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 16.dp, bottom = if (browser.fullscreenView != null) 24.dp else 80.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .shadow(8.dp, CircleShape, ambientColor = palette.ink.copy(alpha = 0.14f))
                            .searchGlass(palette, CircleShape)
                            .clickable {
                                if (showBookDownloadBtn) {
                                    browser.bookDownloadOpen = !browser.bookDownloadOpen
                                } else {
                                    browser.videoAssistantOpen = !browser.videoAssistantOpen
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (showBookDownloadBtn) {
                            Icon(
                                imageVector = SearchIcons.Download,
                                contentDescription = "Book download",
                                tint = palette.ink,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            val spd = activeTab?.videoSpeed ?: 1f
                            Text(
                                text = formatSpeed(spd),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.ink,
                                maxLines = 1
                            )
                        }
                    }
                }

                // 3D Page-Turn Reading Queue Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = browser.queueReaderOpen && browser.queuedLinks.isNotEmpty(),
                    enter = fadeIn(tween(150, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(120, easing = FastOutSlowInEasing))
                ) {
                    QueueReaderOverlay(browser = browser)
                }

                // Biometric / Device Lock cover whenever viewing Private Tabs while locked (Ghost Mode stays instant zero-data)
                val privateLockedCover = (browser.browseMode == BrowseMode.PRIVATE || (activeTab?.isPrivate == true && !activeTab.isGhost)) && browser.isPrivateLocked
                LaunchedEffect(privateLockedCover) {
                    if (privateLockedCover) {
                        onRequestPrivateUnlock()
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = privateLockedCover,
                    enter = fadeIn(tween(140)),
                    exit = fadeOut(tween(120))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.ground.copy(alpha = 0.96f))
                            .clickable(enabled = false, onClick = {}),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 32.dp)
                                .widthIn(max = 320.dp)
                                .shadow(20.dp, RoundedCornerShape(26.dp), ambientColor = palette.ink.copy(alpha = 0.16f))
                                .liquidGlass(palette, RoundedCornerShape(26.dp), strongTint = true)
                                .padding(horizontal = 24.dp, vertical = 26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = SearchIcons.PrivateEye,
                                contentDescription = null,
                                tint = palette.ink,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "Private Tabs Locked",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.ink
                            )
                            Text(
                                text = "Screenshots are disabled. Unlock with your fingerprint, face, or PIN.",
                                fontSize = 13.sp,
                                color = palette.muted
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(palette.ink)
                                    .clickable { onRequestPrivateUnlock() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Unlock",
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.ground
                                )
                            }
                            Text(
                                text = "Back to regular tabs",
                                fontSize = 13.sp,
                                color = palette.muted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        browser.setBrowseModeSection(BrowseMode.TABS)
                                        val regular = browser.tabs.firstOrNull { !it.isPrivate }
                                        if (regular != null) browser.select(regular)
                                        else browser.newTab(isPrivate = false, openField = false)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Liquid Glass Bottom Sheets (real-time blur of TabsSheet when opened from Tabs, else live page!)
                val sheetBackdrop = if (browser.showingTabs) tabsBackdrop else pageBackdrop
                CompositionLocalProvider(LocalLiquidBackdrop provides sheetBackdrop) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = browser.siteSheetOpen && activeTab != null,
                    enter = fadeIn(tween(150, easing = FastOutSlowInEasing)) + slideInVertically(spring(Spring.DampingRatioNoBouncy, 500f)) { it / 3 },
                    exit = fadeOut(tween(120, easing = FastOutSlowInEasing)) + slideOutVertically(tween(140, easing = FastOutSlowInEasing)) { it / 3 }
                ) {
                    if (activeTab != null) {
                        SiteSheet(browser = browser, tab = activeTab, onDismiss = { browser.siteSheetOpen = false })
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = browser.styleEditorOpen && activeTab != null,
                    enter = fadeIn(tween(150, easing = FastOutSlowInEasing)) + slideInVertically(spring(Spring.DampingRatioNoBouncy, 500f)) { it / 3 },
                    exit = fadeOut(tween(120, easing = FastOutSlowInEasing)) + slideOutVertically(tween(140, easing = FastOutSlowInEasing)) { it / 3 }
                ) {
                    if (activeTab != null) {
                        StyleEditorSheet(browser = browser, tab = activeTab, onDismiss = { browser.styleEditorOpen = false })
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = browser.historyOpen,
                    enter = fadeIn(tween(150, easing = FastOutSlowInEasing)) + slideInVertically(spring(Spring.DampingRatioNoBouncy, 500f)) { it / 3 },
                    exit = fadeOut(tween(120, easing = FastOutSlowInEasing)) + slideOutVertically(tween(140, easing = FastOutSlowInEasing)) { it / 3 }
                ) {
                    HistorySheet(browser = browser, onDismiss = { browser.historyOpen = false })
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = browser.downloadsOpen,
                    enter = fadeIn(tween(150, easing = FastOutSlowInEasing)) + slideInVertically(spring(Spring.DampingRatioNoBouncy, 500f)) { it / 3 },
                    exit = fadeOut(tween(120, easing = FastOutSlowInEasing)) + slideOutVertically(tween(140, easing = FastOutSlowInEasing)) { it / 3 }
                ) {
                    DownloadsSheet(browser = browser, onDismiss = { browser.downloadsOpen = false })
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = browser.bookmarksOpen,
                    enter = fadeIn(tween(150, easing = FastOutSlowInEasing)) + slideInVertically(spring(Spring.DampingRatioNoBouncy, 500f)) { it / 3 },
                    exit = fadeOut(tween(120, easing = FastOutSlowInEasing)) + slideOutVertically(tween(140, easing = FastOutSlowInEasing)) { it / 3 }
                ) {
                    BookmarksSheet(browser = browser, onDismiss = { browser.bookmarksOpen = false })
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = browser.settingsOpen,
                    enter = fadeIn(tween(150, easing = FastOutSlowInEasing)) + slideInVertically(spring(Spring.DampingRatioNoBouncy, 500f)) { it / 3 },
                    exit = fadeOut(tween(120, easing = FastOutSlowInEasing)) + slideOutVertically(tween(140, easing = FastOutSlowInEasing)) { it / 3 }
                ) {
                    SettingsSheet(
                        browser = browser,
                        onExportJson = onExportJson,
                        onImportFile = onImportFile,
                        onPickWallImage = onPickWallImage,
                        onDismiss = { browser.settingsOpen = false }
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
                        .then(if (!reserveStatusBar) Modifier.statusBarsPadding() else Modifier)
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
    }

    if (!browser.settingsOpen && !browser.siteSheetOpen) {
        DuskWarningPopup(
            visible = browser.duskWarningVisible,
            onDismiss = { browser.dismissDuskWarning() }
        )
    }

    UpdateDialog(browser = browser)
}

/**
 * Persistent single-FrameLayout WebView stage:
 * Keeps the active tab AND all background-playing / paused "What's Playing" WebViews
 * continuously attached to the Android Window with View.VISIBLE so switching tabs or
 * opening a New Tab NEVER detaches a playing WebView (which would otherwise make Chromium
 * fire WebContents::WasHidden and kill YouTube/music audio).
 */
@Composable
private fun PersistentTabStage(browser: BrowserState, activeTab: Tab) {
    val bgHosted = browser.backgroundAudioHostedTabs
    // Observe active tab blank state & background list so update block re-runs immediately
    val isBlank = activeTab.isBlank
    val activeId = activeTab.id
    val bgIds = bgHosted.map { it.id }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx -> FrameLayout(ctx) },
            update = { stage ->
                val desired = buildList {
                    bgHosted.forEach { add(it) }
                    if (!isBlank && none { it.id == activeId }) add(activeTab)
                }
                val desiredViews = desired.mapNotNull { tab ->
                    if (tab.id == activeId && !isBlank) browser.ensureWebView(tab) else tab.webView
                }
                val desiredSet = desiredViews.toSet()

                // Remove stale WebViews that are neither active nor background-playing
                for (i in stage.childCount - 1 downTo 0) {
                    val child = stage.getChildAt(i)
                    if (child !in desiredSet) {
                        stage.removeViewAt(i)
                    }
                }

                // Attach & layer background-playing WebViews underneath, active WebView on top
                var activeView: View? = null
                desired.forEach { tab ->
                    val wv = if (tab.id == activeId && !isBlank) browser.ensureWebView(tab) else tab.webView ?: return@forEach
                    if (wv.parent !== stage) {
                        (wv.parent as? ViewGroup)?.removeView(wv)
                        stage.addView(
                            wv,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                    val isFront = (tab.id == activeId && !isBlank)
                    wv.isBackgroundHosted = !isFront
                    wv.visibility = View.VISIBLE
                    wv.alpha = if (isFront) 1f else 0f
                    wv.translationZ = if (isFront) 0f else -1f
                    wv.importantForAccessibility = if (isFront) {
                        View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                    } else {
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    }
                    if (isFront) activeView = wv
                }
                activeView?.bringToFront()
                // Reference bgIds so Compose tracks background list updates cleanly
                bgIds.size
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isBlank) {
            StartPage(browser = browser, isPrivate = activeTab.isPrivate)
        }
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
    }
}
