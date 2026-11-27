package com.search.browser

import android.content.ComponentCallbacks2
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.search.browser.model.BrowserState
import com.search.browser.model.HomeWall
import com.search.browser.model.Tab
import com.search.browser.ui.AddressFieldOverlay
import com.search.browser.ui.BookmarksSheet
import com.search.browser.ui.BottomProgressiveBlur
import com.search.browser.ui.DownloadsSheet
import com.search.browser.ui.DuskWarningPopup
import com.search.browser.ui.FindBar
import com.search.browser.ui.FloatingVideoOverlay
import com.search.browser.ui.HistorySheet
import com.search.browser.ui.HoldMenu
import com.search.browser.ui.LocalLiquidBackdrop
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
import com.search.browser.ui.buildIos26VibrancyEffect
import com.search.browser.ui.buildSubtleBackdropEffect
import com.search.browser.ui.liquidBackdropSource
import com.search.browser.ui.rememberLiquidBackdropState
import com.search.browser.ui.TabsSheet
import com.search.browser.ui.TopChromeStack
import com.search.browser.ui.UpdateDialog
import com.search.browser.ui.WelcomeScreen
import com.search.browser.ui.WhatsPlayingOverlay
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

        browser = BrowserState(applicationContext)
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
                    onExportJson = { exportJsonLauncher.launch("Search-Backup.json") },
                    onImportFile = { importFileLauncher.launch(arrayOf("text/html", "application/json", "*/*")) },
                    onPickWallImage = { pickWallImageLauncher.launch(arrayOf("image/*")) }
                )
            }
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
        browser.onAppBackgrounded(inPip = false)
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
    onPickWallImage: () -> Unit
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
                            blurRadius = 18.dp,
                            refreshKey = browser.backdropFrameTick,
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
                                TabPane(browser, activeTab)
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

                // In-app Floating Video PiP ("Leave the tab. The video stays right inside Search.")
                val floatTab = browser.floatingVideoTab
                if (floatTab != null && floatTab.id != activeTab?.id && floatTab.webView != null) {
                    FloatingVideoOverlay(
                        browser = browser,
                        tab = floatTab,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(end = 14.dp, bottom = 86.dp)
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
                    TabsSheet(browser = browser)
                }

                // What's Playing floating panel ("Sound in other tabs, in one place")
                WhatsPlayingOverlay(browser = browser)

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

                // Circular In-App Video PiP Pill Button — ONLY shown while a real video is actively playing (toggleable in Settings)
                val showVideoPipPill = browser.prefs.floatingVideo &&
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
                        .padding(end = 16.dp, bottom = if (browser.fullscreenView != null) 24.dp else 80.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .shadow(8.dp, CircleShape, ambientColor = palette.ink.copy(alpha = 0.14f))
                            .searchGlass(palette, CircleShape)
                            .clickable {
                                activeTab?.let { browser.floatVideoTab(it) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = SearchIcons.Pip,
                            contentDescription = "In-app Picture-in-Picture",
                            tint = palette.ink,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                // Liquid Glass Bottom Sheets (live 18dp vibrancy blur inside LocalLiquidBackdrop!)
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
