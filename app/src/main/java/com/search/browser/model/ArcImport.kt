package com.search.browser.model

import org.json.JSONArray
import org.json.JSONObject

data class ImportedData(
    val spaces: List<Space>,
    val pins: List<Pair<String, PinFolderItem>>, // spaceId -> item
    val bookmarks: List<PinFolderItem>
)

/**
 * Port of Search macOS ImportArc.swift + SpacesExport.swift:
 * - Imports spaces & pinned tabs directly from Arc's StorableSidebar.json
 * - Exports & imports Search's own portable JSON backup (spaces, bookmarks, pins, folders)
 */
object DataTransfer {
    fun exportBackup(
        spaces: List<Space>,
        bookmarks: List<Bookmark>,
        folders: List<PinFolder>,
        pinnedTabs: List<Tab>
    ): String {
        val root = JSONObject()
        root.put("format", "search-browser-backup-v1")
        root.put("exportedAtMs", System.currentTimeMillis())

        val spacesArr = JSONArray()
        spaces.forEach { s ->
            spacesArr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("colourIndex", s.colourIndex)
            })
        }
        root.put("spaces", spacesArr)

        val pinsArr = JSONArray()
        pinnedTabs.forEach { t ->
            val u = t.pinHome ?: t.address ?: return@forEach
            pinsArr.put(JSONObject().apply {
                put("spaceId", t.spaceId)
                put("title", t.title.ifBlank { t.short })
                put("url", u)
            })
        }
        root.put("pins", pinsArr)

        val bmArr = JSONArray()
        bookmarks.forEach { b ->
            bmArr.put(JSONObject().apply {
                put("title", b.title)
                put("url", b.url)
            })
        }
        root.put("bookmarks", bmArr)

        val foldArr = JSONArray()
        folders.forEach { f ->
            foldArr.put(JSONObject().apply {
                put("id", f.id)
                put("spaceId", f.spaceId)
                put("name", f.name)
                f.feedUrl?.let { put("feedUrl", it) }
                val items = JSONArray()
                f.items.forEach { it2 ->
                    items.put(JSONObject().apply {
                        put("title", it2.title)
                        put("url", it2.url)
                    })
                }
                put("items", items)
            })
        }
        root.put("folders", foldArr)
        return root.toString(2)
    }

    /**
     * Parses:
     * 1. Search backup JSON
     * 2. Arc's StorableSidebar.json
     * 3. Chromium Bookmarks JSON (Chrome, Brave, Edge, Dia)
     * 4. Netscape HTML Bookmarks (.html exported by Chrome, Brave, Edge, Firefox, Zen, Safari, Dia)
     */
    fun parseImport(text: String): ImportedData? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("<") || trimmed.contains("<A HREF=", ignoreCase = true)) {
            return parseHtmlBookmarks(trimmed)
        }
        return try {
            val root = JSONObject(trimmed)
            when {
                root.optString("format") == "search-browser-backup-v1" -> parseSearchBackup(root)
                root.has("sidebar") -> parseArcSidebar(root)
                root.has("roots") -> parseChromiumBookmarks(root)
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseHtmlBookmarks(html: String): ImportedData {
        val bookmarks = mutableListOf<PinFolderItem>()
        val regex = Regex("""<A\s+[^>]*HREF=["'](https?://[^"']+)["'][^>]*>([^<]*)</A>""", RegexOption.IGNORE_CASE)
        regex.findAll(html).forEach { match ->
            val url = match.groupValues[1].trim()
            val title = match.groupValues[2].trim()
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .ifBlank { Address.host(url) }
            if (url.startsWith("http")) {
                bookmarks.add(PinFolderItem(title, url))
            }
        }
        return ImportedData(emptyList(), emptyList(), bookmarks)
    }

    private fun parseChromiumBookmarks(root: JSONObject): ImportedData {
        val bookmarks = mutableListOf<PinFolderItem>()
        fun walk(node: JSONObject?) {
            if (node == null) return
            val url = node.optString("url")
            if (url.startsWith("http")) {
                val name = node.optString("name").ifBlank { Address.host(url) }
                bookmarks.add(PinFolderItem(name, url))
            }
            val children = node.optJSONArray("children")
            if (children != null) {
                for (i in 0 until children.length()) {
                    walk(children.optJSONObject(i))
                }
            }
        }
        val roots = root.optJSONObject("roots")
        if (roots != null) {
            roots.keys().forEach { key -> walk(roots.optJSONObject(key)) }
        }
        return ImportedData(emptyList(), emptyList(), bookmarks)
    }

    private fun parseSearchBackup(root: JSONObject): ImportedData {
        val spaces = mutableListOf<Space>()
        val sArr = root.optJSONArray("spaces")
        if (sArr != null) {
            for (i in 0 until sArr.length()) {
                val o = sArr.getJSONObject(i)
                spaces.add(
                    Space(
                        id = o.optString("id"),
                        name = o.optString("name", "Space"),
                        colourIndex = o.optInt("colourIndex", 0)
                    )
                )
            }
        }
        val pins = mutableListOf<Pair<String, PinFolderItem>>()
        val pArr = root.optJSONArray("pins")
        if (pArr != null) {
            for (i in 0 until pArr.length()) {
                val o = pArr.getJSONObject(i)
                val url = o.optString("url")
                if (url.startsWith("http")) {
                    pins.add(
                        o.optString("spaceId", Space.FIRST_ID) to PinFolderItem(
                            title = o.optString("title", Address.host(url)),
                            url = url
                        )
                    )
                }
            }
        }
        val bookmarks = mutableListOf<PinFolderItem>()
        val bArr = root.optJSONArray("bookmarks")
        if (bArr != null) {
            for (i in 0 until bArr.length()) {
                val o = bArr.getJSONObject(i)
                val url = o.optString("url")
                if (url.startsWith("http")) {
                    bookmarks.add(PinFolderItem(o.optString("title", Address.host(url)), url))
                }
            }
        }
        return ImportedData(spaces, pins, bookmarks)
    }

    /**
     * Reads Arc's StorableSidebar.json: extracts spaces and saved/pinned tab URLs.
     */
    private fun parseArcSidebar(root: JSONObject): ImportedData {
        val spaces = mutableListOf<Space>()
        val pins = mutableListOf<Pair<String, PinFolderItem>>()
        val bookmarks = mutableListOf<PinFolderItem>()

        val containers = root.optJSONObject("sidebar")?.optJSONArray("containers") ?: return ImportedData(emptyList(), emptyList(), emptyList())
        for (c in 0 until containers.length()) {
            val container = containers.optJSONObject(c) ?: continue
            val spArr = container.optJSONArray("spaces")
            if (spArr != null) {
                var colorIdx = 1
                for (i in 0 until spArr.length()) {
                    val spObj = spArr.optJSONObject(i) ?: continue
                    val title = spObj.optString("title").takeIf { it.isNotBlank() } ?: continue
                    val id = spObj.optString("id").takeIf { it.isNotBlank() } ?: java.util.UUID.randomUUID().toString()
                    spaces.add(Space(id = id, name = title, colourIndex = (colorIdx++ % (Space.COLOURS.size - 1)) + 1))
                }
            }
            val itemsArr = container.optJSONArray("items")
            if (itemsArr != null) {
                for (i in 0 until itemsArr.length()) {
                    val item = itemsArr.optJSONObject(i) ?: continue
                    val tab = item.optJSONObject("data")?.optJSONObject("tab") ?: continue
                    val url = tab.optString("savedURL")
                    val title = tab.optString("savedTitle").ifBlank { Address.host(url) }
                    if (url.startsWith("http")) {
                        val targetSpace = spaces.firstOrNull()?.id ?: Space.FIRST_ID
                        pins.add(targetSpace to PinFolderItem(title, url))
                        bookmarks.add(PinFolderItem(title, url))
                    }
                }
            }
        }
        return ImportedData(spaces, pins, bookmarks)
    }
}
