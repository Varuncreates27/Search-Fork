package com.search.browser.model

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Bookmark(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val createdMs: Long = System.currentTimeMillis()
)

/**
 * Local bookmarks stored in bookmarks.json.
 */
class Bookmarks(context: Context) {
    private val file = File(context.filesDir, "bookmarks.json")
    val items = mutableStateListOf<Bookmark>()

    init {
        load()
    }

    fun contains(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return items.any { it.url == url }
    }

    fun add(url: String, title: String) {
        if (contains(url)) return
        val cleanTitle = title.ifBlank { Address.host(url) }
        items.add(0, Bookmark(title = cleanTitle, url = url))
        save()
    }

    fun remove(id: String) {
        items.removeAll { it.id == id }
        save()
    }

    private fun load() {
        if (!file.exists()) return
        try {
            val arr = JSONArray(file.readText())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                items.add(
                    Bookmark(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        title = o.optString("title", ""),
                        url = o.getString("url"),
                        createdMs = o.optLong("createdMs", System.currentTimeMillis())
                    )
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun save() {
        val arr = JSONArray()
        for (b in items) {
            arr.put(JSONObject().apply {
                put("id", b.id)
                put("title", b.title)
                put("url", b.url)
                put("createdMs", b.createdMs)
            })
        }
        AtomicDisk.writeAsync(file, arr.toString())
    }
}
