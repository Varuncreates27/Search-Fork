package com.search.browser.model

import java.util.Locale

data class SearchSite(
    val name: String,
    val host: String,
    val template: String,
    val aliases: List<String> = emptyList()
) {
    fun urlFor(words: String): String? = Engine.urlFor(words, template)
}

data class AddressCommand(
    val id: String,
    val title: String,
    val keywords: List<String>
)

/**
 * Port of Search macOS SiteSearch.swift + Omnibox Commands:
 * - All 16 built-in site shortcuts (with regional Amazon & device-language Wikipedia)
 * - Type "yt cats", "gh compose", "wiki mars", "r android" right in the pill!
 * - Type commands like ">split", ">reader", ">dusk", ">capture", ">translate", ">zap"
 */
object SiteSearch {
    private val language: String
        get() {
            val code = Locale.getDefault().language
            return if (code.length in 2..3 && code.all { it.isLetter() }) code else "en"
        }

    private val amazonHost: String
        get() = when (Locale.getDefault().country.uppercase()) {
            "FR" -> "amazon.fr"
            "DE", "AT" -> "amazon.de"
            "GB", "IE" -> "amazon.co.uk"
            "IT" -> "amazon.it"
            "ES" -> "amazon.es"
            "NL" -> "amazon.nl"
            "BE" -> "amazon.com.be"
            "JP" -> "amazon.co.jp"
            "CA" -> "amazon.ca"
            "AU" -> "amazon.com.au"
            "IN" -> "amazon.in"
            "BR" -> "amazon.com.br"
            "MX" -> "amazon.com.mx"
            else -> "amazon.com"
        }

    val builtIn: List<SearchSite> by lazy {
        listOf(
            SearchSite("Google", "google.com", "https://www.google.com/search?q=%s", listOf("g")),
            SearchSite("Reddit", "reddit.com", "https://www.reddit.com/search/?q=%s", listOf("r")),
            SearchSite("YouTube", "youtube.com", "https://www.youtube.com/results?search_query=%s", listOf("yt")),
            SearchSite("X", "x.com", "https://x.com/search?q=%s", listOf("twitter")),
            SearchSite("ChatGPT", "chatgpt.com", "https://chatgpt.com/?q=%s", listOf("gpt", "openai")),
            SearchSite("Claude", "claude.ai", "https://claude.ai/new?q=%s"),
            SearchSite("Perplexity", "perplexity.ai", "https://www.perplexity.ai/search?q=%s", listOf("px")),
            SearchSite("Wikipedia", "wikipedia.org", "https://$language.wikipedia.org/w/index.php?search=%s", listOf("wiki", "w")),
            SearchSite("GitHub", "github.com", "https://github.com/search?q=%s", listOf("gh")),
            SearchSite("Stack Overflow", "stackoverflow.com", "https://stackoverflow.com/search?q=%s", listOf("so")),
            SearchSite("MDN", "developer.mozilla.org", "https://developer.mozilla.org/search?q=%s", listOf("mdn")),
            SearchSite("Amazon", amazonHost, "https://www.$amazonHost/s?k=%s", listOf("az", "amz")),
            SearchSite("Google Maps", "google.com/maps", "https://www.google.com/maps/search/%s", listOf("maps")),
            SearchSite("IMDb", "imdb.com", "https://www.imdb.com/find/?q=%s"),
            SearchSite("Spotify", "open.spotify.com", "https://open.spotify.com/search/%s"),
            SearchSite("Figma Community", "figma.com/community", "https://www.figma.com/community/search?resource_type=mixed&sort_by=relevancy&query=%s", listOf("figma"))
        )
    }

    /**
     * Matches "yt cats" or "gh jetpack compose" -> (SearchSite, "cats").
     */
    fun matchShortcut(typed: String): Pair<SearchSite, String>? {
        val trimmed = typed.trim()
        val space = trimmed.indexOf(' ')
        if (space <= 0) return null
        val trigger = trimmed.substring(0, space).lowercase()
        val query = trimmed.substring(space + 1).trim()
        if (query.isEmpty()) return null
        val site = builtIn.firstOrNull { s ->
            s.name.lowercase() == trigger ||
                s.host.substringBefore('.').lowercase() == trigger ||
                s.aliases.any { it.lowercase() == trigger }
        } ?: return null
        return site to query
    }

    val commands = listOf(
        AddressCommand("new_tab", "New Tab", listOf("new tab", "tab")),
        AddressCommand("new_private", "New Private Tab", listOf("private", "incognito")),
        AddressCommand("split", "Toggle Split View", listOf("split", "split view", "side by side")),
        AddressCommand("reader", "Toggle Book Session", listOf("book", "book session", "reader", "reading mode")),
        AddressCommand("zap", "Hide Elements", listOf("hide", "zap", "hide elements")),
        AddressCommand("style", "Edit Site Style (CSS)", listOf("css", "style", "boost", "site style")),
        AddressCommand("dusk", "Toggle Darken Pages (Dusk)", listOf("dusk", "dark mode", "darken")),
        AddressCommand("capture", "Capture Page Screenshot", listOf("capture", "screenshot", "snap")),
        AddressCommand("translate", "Translate Page", listOf("translate")),
        AddressCommand("find", "Find on Page", listOf("find")),
        AddressCommand("site", "This Site Settings", listOf("this site", "site settings")),
        AddressCommand("bookmarks", "Open Bookmarks", listOf("bookmarks")),
        AddressCommand("history", "Search History", listOf("history")),
        AddressCommand("downloads", "Open Downloads", listOf("downloads")),
        AddressCommand("sidebar", "Toggle Foldable Sidebar", listOf("sidebar", "column", "fold")),
        AddressCommand("top_tabs", "Toggle Tabs on Top", listOf("top tabs", "tab bar")),
        AddressCommand("bookmarks_bar", "Toggle Bookmarks Bar", listOf("bookmarks bar")),
        AddressCommand("settings", "Open Settings", listOf("settings", "preferences")),
        AddressCommand("reopen", "Reopen Closed Tab", listOf("reopen", "undo close")),
        AddressCommand("clear_history", "Clear History", listOf("clear history"))
    )

    fun matchCommands(typed: String): List<AddressCommand> {
        val raw = typed.trim().lowercase()
        if (raw.isEmpty()) return emptyList()
        val explicit = raw.startsWith(">") || raw.startsWith("/")
        val q = if (explicit) raw.drop(1).trim() else raw
        if (explicit && q.isEmpty()) return commands.take(5)
        if (!explicit && q.length < 3) return emptyList()
        return commands.filter { cmd ->
            cmd.title.lowercase().contains(q) || cmd.keywords.any { it.startsWith(q) || it.contains(q) }
        }.take(3)
    }
}
