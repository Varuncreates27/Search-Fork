package com.search.browser.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.BuildConfig
import com.search.browser.model.AutoClose
import com.search.browser.model.BrowserState
import com.search.browser.model.Engine
import com.search.browser.model.HomeWall
import com.search.browser.model.Look
import com.search.browser.model.TabSleep
import com.search.browser.updater.UpdateState
import java.util.Calendar

private enum class SettingsSection(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    GENERAL("General", "Engine & default", SearchIcons.Magnifier),
    APPEARANCE("Appearance", "Theme, wall & Dusk", SearchIcons.Sun),
    TABS("Tabs & Layout", "Sleep, PiP & bar", SearchIcons.Tabs),
    PRIVACY("Privacy", "Shield & HTTPS", SearchIcons.Shield),
    DATA("Data & Backup", "Import, export, clear", SearchIcons.Download),
    ABOUT("About", "Tutorial & version", SearchIcons.Sliders)
}

/**
 * Compact 2-column expandable Settings sheet for Search v1.0.1:
 * Displays 6 compact category tiles (2 per row); tapping a tile smoothly expands its settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    browser: BrowserState,
    onExportJson: () -> Unit,
    onImportFile: () -> Unit,
    onPickWallImage: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSearchPalette.current
    val context = LocalContext.current
    val prefs = browser.prefs

    var expandedSection by remember { mutableStateOf<SettingsSection?>(null) }
    var pickingEngine by remember { mutableStateOf(false) }
    var pickingAutoClose by remember { mutableStateOf(false) }
    var pickingTabSleep by remember { mutableStateOf(false) }
    var pickingWall by remember { mutableStateOf(false) }
    var askingHistory by remember { mutableStateOf(false) }
    var askingSiteData by remember { mutableStateOf(false) }

    LiquidGlassSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Settings",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss) { Text("Done", color = palette.ink) }
            }

            // 2-column compact category grid (2 tiles per row, expands smoothly right below its row)
            val rows = SettingsSection.entries.chunked(2)
            rows.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { sec ->
                        val isOpen = expandedSection == sec
                        SettingsCategoryTile(
                            section = sec,
                            selected = isOpen,
                            onClick = {
                                expandedSection = if (isOpen) null else sec
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }

                // Expand the active section right beneath its row
                val openInThisRow = pair.firstOrNull { it == expandedSection }
                AnimatedVisibility(
                    visible = openInThisRow != null,
                    enter = expandVertically(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(190, easing = FastOutSlowInEasing)) + fadeOut(tween(140))
                ) {
                    when (openInThisRow) {
                        SettingsSection.GENERAL -> {
                            val engineFooter = if (prefs.engineSuggestions) {
                                "Suggestions come from ${prefs.engine.displayName(prefs.customEngine)} as you type (never in Private tabs)."
                            } else {
                                "Nothing you type is sent until you press Go."
                            }
                            SettingsGroup(footer = engineFooter) {
                                SettingsValueRow("Default browser app", "Change") {
                                    try {
                                        context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                                    } catch (_: Exception) {
                                        context.startActivity(Intent(Settings.ACTION_SETTINGS))
                                    }
                                }
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsValueRow("Search with", prefs.engine.title) { pickingEngine = true }
                                if (prefs.engine == Engine.CUSTOM) {
                                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                    val valid = prefs.customEngine.isEmpty() || Engine.accepts(prefs.customEngine)
                                    BasicTextField(
                                        value = prefs.customEngine,
                                        onValueChange = { prefs.updateCustomEngine(it) },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            color = if (valid) palette.ink else Color(0xFFD32F2F),
                                            fontSize = 14.5.sp
                                        ),
                                        cursorBrush = SolidColor(palette.ink),
                                        decorationBox = { inner ->
                                            Column(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
                                            ) {
                                                if (prefs.customEngine.isEmpty()) {
                                                    Text("https://example.com/search?q=%s", fontSize = 14.5.sp, color = palette.muted)
                                                }
                                                inner()
                                            }
                                        }
                                    )
                                }
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Search suggestions",
                                    checked = prefs.engineSuggestions,
                                    onCheckedChange = { prefs.updateEngineSuggestions(it) }
                                )
                            }
                        }

                        SettingsSection.APPEARANCE -> {
                            SettingsGroup(
                                footer = "Built-in paintings, solid colours, and Space colours theme the whole app UI unless Monochrome AMOLED is on. Hide status bar switches to seamless fullscreen."
                            ) {
                                Look.entries.forEachIndexed { idx, look ->
                                    if (idx > 0) HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { prefs.updateLook(look) }
                                            .padding(horizontal = 16.dp, vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(look.title, fontSize = 15.sp, color = palette.ink, modifier = Modifier.weight(1f))
                                        if (prefs.look == look) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.ink, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsValueRow("Wallpaper & theme", prefs.homeWall.title) { pickingWall = true }
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "A colour per space",
                                    checked = prefs.spaceColourEnabled,
                                    onCheckedChange = { prefs.updateSpaceColourEnabled(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Favicons as letters",
                                    checked = prefs.faviconsAsLetters,
                                    onCheckedChange = { prefs.updateFaviconsAsLetters(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Monochrome AMOLED",
                                    checked = prefs.monochromeAmoled,
                                    onCheckedChange = { prefs.updateMonochromeAmoled(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Darken light pages (Dusk)",
                                    checked = prefs.dusk,
                                    onCheckedChange = { browser.updateDuskGlobal(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Custom site styles (CSS)",
                                    checked = prefs.siteStylesEnabled,
                                    onCheckedChange = { browser.updateSiteStylesEnabled(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Glass translucency",
                                    checked = prefs.glass,
                                    onCheckedChange = { prefs.updateGlass(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Show status bar",
                                    checked = prefs.showStatusBar,
                                    onCheckedChange = { prefs.updateShowStatusBar(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Show Often visited on New Tab",
                                    checked = prefs.showOftenVisited,
                                    onCheckedChange = { prefs.updateShowOftenVisited(it) }
                                )
                            }
                        }

                        SettingsSection.TABS -> {
                            SettingsGroup(
                                footer = "Inactive tabs sleep to save RAM. Video PiP floats playing videos cleanly inside Search so you can keep browsing other tabs."
                            ) {
                                SettingsValueRow("Sleep inactive tabs", prefs.tabSleep.title) { pickingTabSleep = true }
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsValueRow("Close tabs", prefs.autoClose.title) { pickingAutoClose = true }
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Icons-only sidebar",
                                    checked = prefs.sidebarIconsOnly,
                                    onCheckedChange = { prefs.updateSidebarIconsOnly(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Bookmarks bar",
                                    checked = prefs.bookmarksBar,
                                    onCheckedChange = { prefs.updateBookmarksBar(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Background audio & YouTube play",
                                    checked = prefs.backgroundAudio,
                                    onCheckedChange = { browser.updateBackgroundAudio(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Links from other apps in small panel",
                                    checked = prefs.littleLinks,
                                    onCheckedChange = { prefs.updateLittleLinks(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Back closes link-opened tab",
                                    checked = prefs.swipeBackCloses,
                                    onCheckedChange = { prefs.updateSwipeBackCloses(it) }
                                )
                                if (browser.roomy) {
                                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                    SettingsToggleRow(
                                        title = "Tabs on top (wide screens)",
                                        checked = prefs.topTabs,
                                        onCheckedChange = { prefs.updateTopTabs(it) }
                                    )
                                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                    SettingsToggleRow(
                                        title = "Sidebar on wide screens",
                                        checked = prefs.sidebar,
                                        onCheckedChange = { prefs.updateSidebar(it) }
                                    )
                                }
                            }
                        }

                        SettingsSection.PRIVACY -> {
                            val listStatus = when {
                                browser.shield.syncingLists -> "Updating…"
                                browser.shield.liveListActive -> "${browser.shield.ruleCount} live rules"
                                else -> "${browser.shield.ruleCount} built-in rules"
                            }
                            SettingsGroup(
                                footer = "Built-in Peter Lowe + uBlock + AdGuard + HaGeZi core auto-syncs HaGeZi Multi-Light (~86,000+ rules) on-device with zero VPN overhead. For system-wide DNS blocking, set Android Private DNS to dns.adguard-dns.com."
                            ) {
                                SettingsToggleRow(
                                    title = "Block ads and trackers",
                                    checked = prefs.shield,
                                    onCheckedChange = { browser.updateShieldGlobal(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Block cookie & app popups",
                                    checked = prefs.blockAnnoyances,
                                    onCheckedChange = { browser.updateBlockAnnoyances(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Lock Private tabs (biometric)",
                                    checked = prefs.privateLock,
                                    onCheckedChange = { browser.updatePrivateLock(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Ads & trackers blocked", fontSize = 15.sp, color = palette.ink, modifier = Modifier.weight(1f))
                                    Text("${browser.shield.blockedCount}", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = palette.muted)
                                }
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsValueRow("Filter lists", listStatus) {
                                    browser.shield.syncLiveLists()
                                }
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Prevent cross-site tracking",
                                    checked = prefs.preventTracking,
                                    onCheckedChange = { browser.updatePreventTracking(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsToggleRow(
                                    title = "Try HTTPS first",
                                    checked = prefs.tryHttpsFirst,
                                    onCheckedChange = { prefs.updateTryHttpsFirst(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsValueRow("Private DNS (System)", "dns.adguard-dns.com") {
                                    try {
                                        context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                                    } catch (_: Exception) {
                                        try {
                                            context.startActivity(Intent(Settings.ACTION_SETTINGS))
                                        } catch (_: Exception) {}
                                    }
                                }
                            }
                        }

                        SettingsSection.DATA -> {
                            SettingsGroup(
                                footer = "History, bookmarks, and site data stay on your device. Import from Chrome, Arc, Brave, Edge, or Firefox, or export a local JSON backup anytime."
                            ) {
                                SettingsValueRow("Import (Chrome, Arc, Firefox, Brave…)", "File") { onImportFile() }
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsValueRow("Export Search backup…", "JSON") { onExportJson() }
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsActionRow("Clear History…") { askingHistory = true }
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsActionRow("Clear Cookies and Website Data", destructive = true) { askingSiteData = true }
                            }
                        }

                        SettingsSection.ABOUT -> {
                            SettingsGroup(
                                footer = "Search — an unofficial, vibecoded third-party Android port of the Search browser. MIT-licensed open source. Checks GitHub Releases (Varuncreates27/Search-Fork) for seamless in-app updates. No telemetry or analytics."
                            ) {
                                SettingsToggleRow(
                                    title = "Auto-check GitHub updates",
                                    checked = prefs.autoCheckUpdates,
                                    onCheckedChange = { prefs.updateAutoCheckUpdates(it) }
                                )
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                val updateLabel = when (val st = browser.updateState) {
                                    is UpdateState.Checking -> "Checking…"
                                    is UpdateState.Available -> "${st.update.tagName} ready"
                                    is UpdateState.Downloading -> "${(st.progress * 100).toInt()}%"
                                    is UpdateState.ReadyToInstall -> "Tap to install"
                                    is UpdateState.UpToDate -> "Up to date"
                                    else -> "Check"
                                }
                                SettingsValueRow("Check for updates", updateLabel) {
                                    when (val st = browser.updateState) {
                                        is UpdateState.Available -> browser.downloadAndInstallUpdate(st.update)
                                        is UpdateState.ReadyToInstall -> browser.installReadyUpdate()
                                        else -> browser.checkForUpdates(manual = true)
                                    }
                                }
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                SettingsActionRow("Replay tutorial") {
                                    onDismiss()
                                    prefs.resetWelcome()
                                }
                                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Version", fontSize = 15.sp, color = palette.ink, modifier = Modifier.weight(1f))
                                    Text(BuildConfig.VERSION_NAME, fontSize = 14.sp, color = palette.muted)
                                }
                            }
                        }

                        null -> Unit
                    }
                }
            }
        }
    }

    if (pickingEngine) {
        AlertDialog(
            onDismissRequest = { pickingEngine = false },
            title = { Text("Search with") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Engine.entries.forEach { eng ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    prefs.updateEngine(eng)
                                    pickingEngine = false
                                }
                                .padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(eng.title, fontSize = 15.sp, modifier = Modifier.weight(1f))
                            if (prefs.engine == eng) Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickingEngine = false }) { Text("Close") } }
        )
    }

    if (pickingWall) {
        val swatches = listOf(
            0xFF1E293BL, 0xFF1B2E28L, 0xFF2E2226L, 0xFF262338L,
            0xFFEBE4D8L, 0xFFDDE7E2L, 0xFFE3E8F0L, 0xFFF2E2D8L
        )
        AlertDialog(
            onDismissRequest = { pickingWall = false },
            title = { Text("Wallpaper & theme") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    HomeWall.entries.forEach { w ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (w == HomeWall.CUSTOM) {
                                        pickingWall = false
                                        onPickWallImage()
                                    } else {
                                        prefs.updateHomeWall(w)
                                        if (w != HomeWall.SOLID) pickingWall = false
                                    }
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(wallPreviewColor(w, palette.isDark, prefs.wallColorArgb))
                                    .border(0.75.dp, palette.hairline, CircleShape)
                            )
                            Text(w.title, fontSize = 15.sp, modifier = Modifier.weight(1f))
                            if (prefs.homeWall == w) Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (browser.prefs.homeWall == HomeWall.SOLID) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            swatches.forEach { argb ->
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(
                                            width = if (prefs.wallColorArgb == argb) 2.dp else 0.5.dp,
                                            color = palette.ink,
                                            shape = CircleShape
                                        )
                                        .clickable { prefs.updateWallColorArgb(argb) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickingWall = false }) { Text("Done") } }
        )
    }

    if (pickingTabSleep) {
        AlertDialog(
            onDismissRequest = { pickingTabSleep = false },
            title = { Text("Sleep inactive tabs") },
            text = {
                Column {
                    TabSleep.entries.forEach { ts ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    prefs.updateTabSleep(ts)
                                    pickingTabSleep = false
                                }
                                .padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(ts.title, fontSize = 15.sp, modifier = Modifier.weight(1f))
                            if (prefs.tabSleep == ts) Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickingTabSleep = false }) { Text("Close") } }
        )
    }

    if (pickingAutoClose) {
        AlertDialog(
            onDismissRequest = { pickingAutoClose = false },
            title = { Text("Close tabs") },
            text = {
                Column {
                    AutoClose.entries.forEach { ac ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    prefs.updateAutoClose(ac)
                                    pickingAutoClose = false
                                }
                                .padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(ac.title, fontSize = 15.sp, modifier = Modifier.weight(1f))
                            if (prefs.autoClose == ac) Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickingAutoClose = false }) { Text("Close") } }
        )
    }

    if (askingHistory) {
        AlertDialog(
            onDismissRequest = { askingHistory = false },
            title = { Text("Clear the history of…") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            browser.clearHistory(System.currentTimeMillis() - 3_600_000L)
                            askingHistory = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("The last hour", modifier = Modifier.weight(1f)) }
                    TextButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply {
                                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
                            }
                            browser.clearHistory(cal.timeInMillis)
                            askingHistory = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Today", modifier = Modifier.weight(1f)) }
                    TextButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply {
                                add(Calendar.DAY_OF_YEAR, -1)
                                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
                            }
                            browser.clearHistory(cal.timeInMillis)
                            askingHistory = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Today and yesterday", modifier = Modifier.weight(1f)) }
                    TextButton(
                        onClick = {
                            browser.clearHistory(null)
                            askingHistory = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("All time", color = Color(0xFFD32F2F), modifier = Modifier.weight(1f)) }
                }
            },
            confirmButton = { TextButton(onClick = { askingHistory = false }) { Text("Cancel") } }
        )
    }

    if (askingSiteData) {
        AlertDialog(
            onDismissRequest = { askingSiteData = false },
            title = { Text("Clear Cookies and Website Data?") },
            text = { Text("Every site you're signed in to will sign you out.") },
            confirmButton = {
                TextButton(onClick = {
                    browser.clearCookiesAndSiteData()
                    askingSiteData = false
                }) { Text("Clear", color = Color(0xFFD32F2F)) }
            },
            dismissButton = { TextButton(onClick = { askingSiteData = false }) { Text("Cancel") } }
        )
    }

    DuskWarningPopup(
        visible = browser.duskWarningVisible,
        onDismiss = { browser.dismissDuskWarning() }
    )
}

@Composable
private fun SettingsCategoryTile(
    section: SettingsSection,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSearchPalette.current
    val bg = if (selected) palette.ink else palette.ink.copy(alpha = if (palette.isDark) 0.08f else 0.055f)
    val fg = if (selected) palette.ground else palette.ink
    val sub = if (selected) palette.ground.copy(alpha = 0.72f) else palette.muted

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(
                width = 0.75.dp,
                color = if (selected) palette.ink else palette.hairline,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (selected) palette.ground.copy(alpha = 0.16f) else palette.ground.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = section.icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = section.title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = section.subtitle,
                fontSize = 11.sp,
                color = sub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsGroup(
    footer: String? = null,
    content: @Composable () -> Unit
) {
    val palette = LocalSearchPalette.current
    Column(
        modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.ink.copy(alpha = if (palette.isDark) 0.08f else 0.055f))
        ) {
            content()
        }
        if (footer != null) {
            Text(
                text = footer,
                fontSize = 12.sp,
                color = palette.muted,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }
    }
}

@Composable
private fun SettingsValueRow(title: String, value: String, onClick: () -> Unit) {
    val palette = LocalSearchPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 15.sp, color = palette.ink, modifier = Modifier.weight(1f))
        Text(value, fontSize = 14.sp, color = palette.muted)
        Spacer(Modifier.size(4.dp))
        Icon(SearchIcons.ChevronRight, null, tint = palette.faint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SettingsToggleRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val palette = LocalSearchPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 15.sp, color = palette.ink, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsActionRow(title: String, destructive: Boolean = false, onClick: () -> Unit) {
    val palette = LocalSearchPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 15.sp,
            color = if (destructive) Color(0xFFD32F2F) else palette.ink
        )
    }
}
