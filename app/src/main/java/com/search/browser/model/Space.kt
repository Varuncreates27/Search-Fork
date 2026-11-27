package com.search.browser.model

import androidx.compose.ui.graphics.Color
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/**
 * Port of Search macOS Spaces.swift:
 * Separate colored workspaces of tabs & pins in one window.
 */
data class Space(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val colourIndex: Int = 0
) {
    val tint: Color?
        get() = if (colourIndex > 0 && colourIndex in COLOURS.indices) COLOURS[colourIndex] else null

    companion object {
        const val FIRST_ID = "00000000-0000-0000-0000-000000000001"
        fun first() = Space(id = FIRST_ID, name = "Personal", colourIndex = 0)

        /** Exact 6 space tints from Search macOS Spaces.swift. */
        val COLOURS = listOf(
            Color(0.45f, 0.47f, 0.52f), // 0 = none
            Color(0.26f, 0.52f, 0.96f), // 1 = blue
            Color(0.20f, 0.66f, 0.45f), // 2 = green
            Color(0.96f, 0.62f, 0.20f), // 3 = orange
            Color(0.90f, 0.33f, 0.40f), // 4 = red
            Color(0.62f, 0.40f, 0.90f)  // 5 = violet
        )
    }
}

/**
 * Port of Search macOS TabGroup.swift: named foldable group of tabs inside a Space.
 */
data class TabGroup(
    val id: String = UUID.randomUUID().toString(),
    val spaceId: String,
    val name: String,
    val collapsed: Boolean = false
)

/**
 * Port of Search macOS PinFolders.swift & LiveFolders.swift:
 * Static pin folders or RSS/Atom feed-backed Live Folders.
 */
data class PinFolderItem(
    val title: String,
    val url: String
)

data class PinFolder(
    val id: String = UUID.randomUUID().toString(),
    val spaceId: String,
    val name: String,
    val feedUrl: String? = null,
    val collapsed: Boolean = false,
    val items: List<PinFolderItem> = emptyList()
) {
    val isLive: Boolean get() = !feedUrl.isNullOrBlank()
}

/**
 * Port of Search macOS UnreadBadge.swift:
 * Parses leading "(3) WhatsApp" / "(12+) Gmail" / "99+" counts from a page title.
 */
object Unread {
    fun count(title: String): String? {
        val t = title.trim()
        if (!t.startsWith("(")) return null
        val close = t.indexOf(')')
        if (close <= 1) return null
        var inside = t.substring(1, close).trim()
        val more = inside.endsWith("+")
        if (more) inside = inside.dropLast(1)
        if (inside.length !in 1..5 || !inside.all { it in '0'..'9' }) return null
        val n = inside.toIntOrNull() ?: return null
        if (n <= 0) return null
        if (n > 99) return "99+"
        return if (more) "$n+" else "$n"
    }
}

/**
 * Port of Search macOS HomeTheme / HomeWalls.swift:
 * Layered vector scenic walls for the New Tab Start screen.
 */
enum class HomeWall(val id: String, val title: String) {
    PLAIN("plain", "Plain"),
    OPEN_ROAD("openRoad", "Open Road"),
    DESERT_HIGHWAY("desertHighway", "Desert Highway"),
    COASTAL_CLIFFS("coastalCliffs", "Coastal Cliffs"),
    MOUNTAIN_LAKE("mountainLake", "Mountain Lake"),
    NORTHERN_LIGHTS("northernLights", "Northern Lights"),
    SATURN_RISE("saturnRise", "Saturn Rise"),
    MONSOON_FOREST("monsoonForest", "Monsoon Forest"),
    SOLID("solid", "Solid Colour"),
    CUSTOM("custom", "Your Own Picture");

    companion object {
        fun fromId(id: String?): HomeWall = entries.firstOrNull { it.id == id } ?: PLAIN
    }
}

/**
 * Lightweight RSS & Atom parser for Search's Live Folders.
 */
object FeedFetcher {
    suspend fun fetch(feedUrl: String): List<PinFolderItem> = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(feedUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "SearchBrowser/2.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@withContext emptyList()
                val xml = conn.inputStream.bufferedReader().use { it.readText() }
                parse(xml)
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parse(xml: String): List<PinFolderItem> {
        val results = mutableListOf<PinFolderItem>()
        try {
            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(xml.reader())
            var event = parser.eventType
            var inItem = false
            var title = ""
            var link = ""
            var tag = ""

            while (event != XmlPullParser.END_DOCUMENT && results.size < 15) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        tag = parser.name.lowercase()
                        if (tag == "item" || tag == "entry") {
                            inItem = true
                            title = ""
                            link = ""
                        } else if (inItem && tag == "link") {
                            val href = parser.getAttributeValue(null, "href")
                            if (!href.isNullOrBlank() && link.isBlank()) link = href
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inItem) {
                            val text = parser.text?.trim() ?: ""
                            if (tag == "title" && text.isNotEmpty() && title.isEmpty()) title = text
                            else if (tag == "link" && text.startsWith("http") && link.isEmpty()) link = text
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val endTag = parser.name.lowercase()
                        if (endTag == "item" || endTag == "entry") {
                            if (title.isNotBlank() && link.startsWith("http")) {
                                results.add(PinFolderItem(title, link))
                            }
                            inItem = false
                        }
                        tag = ""
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
        }
        return results
    }
}
