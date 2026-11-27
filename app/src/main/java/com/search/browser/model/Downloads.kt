package com.search.browser.model

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import java.io.File
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * Tracks downloads made inside Search so they are always one tap away in-app.
 */
data class DownloadRecord(
    val id: String = UUID.randomUUID().toString(),
    val filename: String,
    val url: String,
    val host: String,
    val mimeType: String,
    val timestampMs: Long = System.currentTimeMillis()
)

class DownloadsStore(private val context: Context) {
    private val file: File get() = File(context.filesDir, "downloads.json")
    val items = mutableStateListOf<DownloadRecord>()

    init {
        load()
    }

    private fun load() {
        items.clear()
        if (!file.exists()) return
        try {
            val arr = JSONArray(file.readText())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                items.add(
                    DownloadRecord(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        filename = o.optString("filename", "download"),
                        url = o.optString("url", ""),
                        host = o.optString("host", ""),
                        mimeType = o.optString("mimeType", "*/*"),
                        timestampMs = o.optLong("timestampMs", System.currentTimeMillis())
                    )
                )
            }
        } catch (_: Exception) {
        }
    }

    fun record(filename: String, url: String, mimeType: String) {
        items.add(
            0,
            DownloadRecord(
                filename = filename,
                url = url,
                host = Address.host(url),
                mimeType = mimeType
            )
        )
        if (items.size > 100) items.removeAt(items.lastIndex)
        save()
    }

    fun remove(id: String) {
        items.removeAll { it.id == id }
        save()
    }

    fun clearAll() {
        items.clear()
        save()
    }

    private fun save() {
        val arr = JSONArray()
        items.forEach { r ->
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("filename", r.filename)
                    .put("url", r.url)
                    .put("host", r.host)
                    .put("mimeType", r.mimeType)
                    .put("timestampMs", r.timestampMs)
            )
        }
        AtomicDisk.writeAsync(file, arr.toString())
    }
}
