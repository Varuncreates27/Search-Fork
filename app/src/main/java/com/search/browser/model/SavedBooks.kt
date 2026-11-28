package com.search.browser.model

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class SavedBook(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val host: String,
    val fileName: String,
    val savedAtMs: Long = System.currentTimeMillis()
)

/**
 * Offline Book Session archive: saves clean Book Session pages as standalone HTML
 * files in filesDir/saved_books/ so articles stay readable 100% offline.
 */
class SavedBooks(context: Context) {
    private val appContext = context.applicationContext
    private val dir = File(appContext.filesDir, "saved_books").apply { mkdirs() }
    private val indexFile = File(appContext.filesDir, "saved_books.json")

    val items = mutableStateListOf<SavedBook>()

    init {
        load()
    }

    fun save(title: String, url: String, html: String): SavedBook {
        val cleanTitle = title.trim().ifBlank { Address.host(url).ifBlank { "Book Session" } }
        val host = Address.host(url)
        val id = UUID.randomUUID().toString()
        val fileName = "$id.html"
        File(dir, fileName).writeText(html, Charsets.UTF_8)

        // Replace older copy of the same URL if present
        items.firstOrNull { it.url == url }?.let { old ->
            File(dir, old.fileName).delete()
            items.remove(old)
        }

        val entry = SavedBook(
            id = id,
            title = cleanTitle,
            url = url,
            host = host,
            fileName = fileName
        )
        items.add(0, entry)
        persist()
        return entry
    }

    fun readHtml(book: SavedBook): String? {
        val f = File(dir, book.fileName)
        return if (f.exists()) runCatching { f.readText(Charsets.UTF_8) }.getOrNull() else null
    }

    fun remove(book: SavedBook) {
        File(dir, book.fileName).delete()
        items.removeAll { it.id == book.id }
        persist()
    }

    private fun load() {
        if (!indexFile.exists()) return
        try {
            val arr = JSONArray(indexFile.readText())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val fn = o.optString("fileName")
                if (fn.isNotBlank() && File(dir, fn).exists()) {
                    items.add(
                        SavedBook(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            title = o.optString("title", "Book Session"),
                            url = o.optString("url", ""),
                            host = o.optString("host", ""),
                            fileName = fn,
                            savedAtMs = o.optLong("savedAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun persist() {
        val arr = JSONArray()
        items.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("id", b.id)
                    put("title", b.title)
                    put("url", b.url)
                    put("host", b.host)
                    put("fileName", b.fileName)
                    put("savedAtMs", b.savedAtMs)
                }
            )
        }
        AtomicDisk.writeAsync(indexFile, arr.toString())
    }
}
