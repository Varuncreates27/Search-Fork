package com.search.browser.model

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight LRU memory + cacheDir favicon store (~64px icons)
 * for Start Page tiles (Often Visited & Bookmarks).
 */
class FaviconCache(context: Context) {
    private val dir = File(context.cacheDir, "favicons").apply { mkdirs() }
    private val mem = LruCache<String, Bitmap>(48)

    private fun safeName(host: String): String =
        host.lowercase().replace(Regex("[^a-z0-9.-]"), "_") + ".png"

    fun peek(host: String): Bitmap? {
        if (host.isBlank()) return null
        return mem.get(host)
    }

    fun put(host: String, bitmap: Bitmap) {
        if (host.isBlank() || bitmap.isRecycled) return
        val scaled = if (bitmap.width > 96 || bitmap.height > 96) {
            Bitmap.createScaledBitmap(bitmap, 64, 64, true)
        } else {
            bitmap
        }
        mem.put(host, scaled)
        val outFile = File(dir, safeName(host))
        Thread {
            try {
                FileOutputStream(outFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
                }
            } catch (_: Exception) {
            }
        }.start()
    }

    suspend fun loadOrFetch(host: String): Bitmap? = withContext(Dispatchers.IO) {
        if (host.isBlank()) return@withContext null
        mem.get(host)?.let { return@withContext it }

        val f = File(dir, safeName(host))
        if (f.exists()) {
            try {
                val bmp = BitmapFactory.decodeFile(f.absolutePath)
                if (bmp != null) {
                    mem.put(host, bmp)
                    return@withContext bmp
                }
            } catch (_: Exception) {
            }
        }

        // Lazy fetch crisp favicon for Start Page tiles
        try {
            val url = URL("https://www.google.com/s2/favicons?domain=$host&sz=128")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 3500
                readTimeout = 3500
                setRequestProperty("User-Agent", "SearchBrowser/3.1")
            }
            if (conn.responseCode == 200) {
                val raw = conn.inputStream.use { BitmapFactory.decodeStream(it) }
                conn.disconnect()
                if (raw != null && raw.width >= 16) {
                    val scaled = if (raw.width > 96 || raw.height > 96) {
                        Bitmap.createScaledBitmap(raw, 64, 64, true).also { raw.recycle() }
                    } else {
                        raw
                    }
                    mem.put(host, scaled)
                    try {
                        FileOutputStream(f).use { out ->
                            scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
                        }
                    } catch (_: Exception) {
                    }
                    return@withContext scaled
                }
            } else {
                conn.disconnect()
            }
        } catch (_: Exception) {
        }
        null
    }
}
