package com.search.browser.model

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Look(val id: String, val title: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(id: String?): Look = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class AutoClose(val id: String, val title: String, val intervalMs: Long?) {
    NEVER("never", "Never", null),
    DAY("day", "After a day", 86_400_000L),
    WEEK("week", "After a week", 7L * 86_400_000L),
    MONTH("month", "After a month", 30L * 86_400_000L);

    companion object {
        fun fromId(id: String?): AutoClose = entries.firstOrNull { it.id == id } ?: NEVER
    }
}

enum class TabSleep(val id: String, val title: String, val timeoutMs: Long?) {
    NEVER("never", "Never", null),
    MIN_15("15m", "After 15 minutes", 15L * 60_000L),
    MIN_30("30m", "After 30 minutes", 30L * 60_000L),
    HOUR_1("1h", "After 1 hour", 60L * 60_000L),
    IMMEDIATE("bg", "After 30 seconds", 30_000L);

    companion object {
        fun fromId(id: String?): TabSleep = entries.firstOrNull { it.id == id } ?: MIN_30
    }
}

enum class TabViewMode(val id: String, val title: String) {
    GRID("grid", "Grid"),
    DECK("deck", "Deck"),
    PAGE("page", "Page"),
    LIST("list", "List");

    companion object {
        fun fromId(id: String?): TabViewMode = entries.firstOrNull { it.id == id } ?: GRID
    }
}

/**
 * Port of Search-iOS Prefs.swift.
 */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("search_prefs", Context.MODE_PRIVATE)

    var look by mutableStateOf(Look.fromId(sp.getString("look", null)))
        private set
    var engine by mutableStateOf(Engine.fromId(sp.getString("search.engine", null)))
        private set
    var customEngine by mutableStateOf(sp.getString("search.custom", "") ?: "")
        private set
    var shield by mutableStateOf(sp.getBoolean("shield.enabled", true))
        private set
    var autoClose by mutableStateOf(AutoClose.fromId(sp.getString("tabs.autoclose", null)))
        private set
    var engineSuggestions by mutableStateOf(sp.getBoolean("search.suggest", true))
        private set
    var tabViewMode by mutableStateOf(
        sp.getString("tabs.view_mode", null)?.let { TabViewMode.fromId(it) }
            ?: when {
                !sp.getBoolean("tabs.cards", true) -> TabViewMode.LIST
                sp.getBoolean("tabs.deck", false) -> TabViewMode.DECK
                else -> TabViewMode.GRID
            }
    )
        private set
    var sidebar by mutableStateOf(sp.getBoolean("sidebar", true))
        private set
    var welcomed by mutableStateOf(sp.getBoolean("welcomed", false))
        private set
    var dusk by mutableStateOf(sp.getBoolean("dusk.enabled", false))
        private set
    var tryHttpsFirst by mutableStateOf(sp.getBoolean("https.first", true))
        private set
    var homeWall by mutableStateOf(HomeWall.fromId(sp.getString("home.wall", null)))
        private set
    var wallColorArgb by mutableStateOf(sp.getLong("home.wall.color", 0xFF1E293BL))
        private set
    var wallImagePath by mutableStateOf(sp.getString("home.wall.image", null))
        private set
    var siteStylesEnabled by mutableStateOf(sp.getBoolean("styles.enabled", true))
        private set
    var topTabs by mutableStateOf(sp.getBoolean("tabs.top", false))
        private set
    var bookmarksBar by mutableStateOf(sp.getBoolean("bookmarks.bar", false))
        private set
    var glass by mutableStateOf(sp.getBoolean("ui.glass", true))
        private set
    var preventTracking by mutableStateOf(sp.getBoolean("privacy.tracking", true))
        private set
    var littleLinks by mutableStateOf(sp.getBoolean("links.little", true))
        private set
    var swipeBackCloses by mutableStateOf(sp.getBoolean("tabs.swipeback.closes", true))
        private set
    var showOftenVisited by mutableStateOf(sp.getBoolean("home.often_visited", true))
        private set
    var showStatusBar by mutableStateOf(sp.getBoolean("ui.status_bar", true))
        private set
    var monochromeAmoled by mutableStateOf(sp.getBoolean("ui.monochrome_amoled", false))
        private set
    var faviconsAsLetters by mutableStateOf(sp.getBoolean("ui.favicons_letters", false))
        private set
    var spaceColourEnabled by mutableStateOf(sp.getBoolean("ui.space_colour", true))
        private set
    var sidebarIconsOnly by mutableStateOf(sp.getBoolean("ui.sidebar_icons_only", false))
        private set
    var tabSleep by mutableStateOf(TabSleep.fromId(sp.getString("tabs.sleep", null)))
        private set
    var backgroundAudio by mutableStateOf(sp.getBoolean("media.background_audio", true))
        private set
    var blockAnnoyances by mutableStateOf(sp.getBoolean("shield.annoyances", true))
        private set
    var privateLock by mutableStateOf(sp.getBoolean("privacy.private_lock", true))
        private set
    var autoCheckUpdates by mutableStateOf(sp.getBoolean("updates.auto_check", true))
        private set
    var lastUpdateCheckMs by mutableStateOf(sp.getLong("updates.last_check_ms", 0L))
        private set
    var skippedUpdateTag by mutableStateOf(sp.getString("updates.skipped_tag", null))
        private set

    val searchTemplate: String
        get() = engine.template(customEngine)

    fun updateLook(v: Look) {
        look = v; sp.edit().putString("look", v.id).apply()
    }

    fun updateEngine(v: Engine) {
        engine = v; sp.edit().putString("search.engine", v.id).apply()
    }

    fun updateCustomEngine(v: String) {
        customEngine = v; sp.edit().putString("search.custom", v).apply()
    }

    fun updateShield(v: Boolean) {
        shield = v; sp.edit().putBoolean("shield.enabled", v).apply()
    }

    fun updateAutoClose(v: AutoClose) {
        autoClose = v; sp.edit().putString("tabs.autoclose", v.id).apply()
    }

    fun updateEngineSuggestions(v: Boolean) {
        engineSuggestions = v; sp.edit().putBoolean("search.suggest", v).apply()
    }

    fun updateTabViewMode(v: TabViewMode) {
        tabViewMode = v
        sp.edit().putString("tabs.view_mode", v.id).apply()
    }

    fun updateSidebar(v: Boolean) {
        sidebar = v; sp.edit().putBoolean("sidebar", v).apply()
    }

    fun markWelcomed() {
        welcomed = true; sp.edit().putBoolean("welcomed", true).apply()
    }

    fun resetWelcome() {
        welcomed = false; sp.edit().putBoolean("welcomed", false).apply()
    }

    fun updateDusk(v: Boolean) {
        dusk = v; sp.edit().putBoolean("dusk.enabled", v).apply()
    }

    fun updateTryHttpsFirst(v: Boolean) {
        tryHttpsFirst = v; sp.edit().putBoolean("https.first", v).apply()
    }

    fun updateHomeWall(v: HomeWall) {
        homeWall = v; sp.edit().putString("home.wall", v.id).apply()
    }

    fun updateSiteStylesEnabled(v: Boolean) {
        siteStylesEnabled = v; sp.edit().putBoolean("styles.enabled", v).apply()
    }

    fun updateWallColorArgb(v: Long) {
        wallColorArgb = v; sp.edit().putLong("home.wall.color", v).apply()
    }

    fun updateWallImagePath(v: String?) {
        wallImagePath = v; sp.edit().putString("home.wall.image", v).apply()
    }

    fun updateTopTabs(v: Boolean) {
        topTabs = v; sp.edit().putBoolean("tabs.top", v).apply()
    }

    fun updateBookmarksBar(v: Boolean) {
        bookmarksBar = v; sp.edit().putBoolean("bookmarks.bar", v).apply()
    }

    fun updateGlass(v: Boolean) {
        glass = v; sp.edit().putBoolean("ui.glass", v).apply()
    }

    fun updatePreventTracking(v: Boolean) {
        preventTracking = v; sp.edit().putBoolean("privacy.tracking", v).apply()
    }

    fun updateLittleLinks(v: Boolean) {
        littleLinks = v; sp.edit().putBoolean("links.little", v).apply()
    }

    fun updateSwipeBackCloses(v: Boolean) {
        swipeBackCloses = v; sp.edit().putBoolean("tabs.swipeback.closes", v).apply()
    }

    fun updateShowOftenVisited(v: Boolean) {
        showOftenVisited = v; sp.edit().putBoolean("home.often_visited", v).apply()
    }

    fun updateShowStatusBar(v: Boolean) {
        showStatusBar = v; sp.edit().putBoolean("ui.status_bar", v).apply()
    }

    fun updateMonochromeAmoled(v: Boolean) {
        monochromeAmoled = v; sp.edit().putBoolean("ui.monochrome_amoled", v).apply()
    }

    fun updateFaviconsAsLetters(v: Boolean) {
        faviconsAsLetters = v; sp.edit().putBoolean("ui.favicons_letters", v).apply()
    }

    fun updateSpaceColourEnabled(v: Boolean) {
        spaceColourEnabled = v; sp.edit().putBoolean("ui.space_colour", v).apply()
    }

    fun updateSidebarIconsOnly(v: Boolean) {
        sidebarIconsOnly = v; sp.edit().putBoolean("ui.sidebar_icons_only", v).apply()
    }

    fun updateTabSleep(v: TabSleep) {
        tabSleep = v; sp.edit().putString("tabs.sleep", v.id).apply()
    }

    fun updateBackgroundAudio(v: Boolean) {
        backgroundAudio = v; sp.edit().putBoolean("media.background_audio", v).apply()
    }

    fun updateBlockAnnoyances(v: Boolean) {
        blockAnnoyances = v; sp.edit().putBoolean("shield.annoyances", v).apply()
    }

    fun updatePrivateLock(v: Boolean) {
        privateLock = v; sp.edit().putBoolean("privacy.private_lock", v).apply()
    }

    fun updateAutoCheckUpdates(v: Boolean) {
        autoCheckUpdates = v; sp.edit().putBoolean("updates.auto_check", v).apply()
    }

    fun updateLastUpdateCheckMs(v: Long) {
        lastUpdateCheckMs = v; sp.edit().putLong("updates.last_check_ms", v).apply()
    }

    fun updateSkippedUpdateTag(v: String?) {
        skippedUpdateTag = v; sp.edit().putString("updates.skipped_tag", v).apply()
    }
}
