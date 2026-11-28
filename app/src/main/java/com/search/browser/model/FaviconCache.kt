package com.search.browser.model

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.LruCache
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight, bounded LRU memory + disk favicon store (48px WebP/PNG icons).
 * Uses a single shared IO worker (zero per-icon thread spawning) and caps disk cache at 80 files.
 */
class FaviconCache(context: Context, isLowRam: Boolean = false) {
    private val dir = File(context.cacheDir, "favicons").apply { mkdirs() }
    private val mem = LruCache<String, Bitmap>(if (isLowRam) 24 else 48)
    private val diskWriter = Executors.newSingleThreadExecutor()
    private val iconExt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) ".webp" else ".png"

    private fun safeName(host: String): String =
        host.lowercase().replace(Regex("[^a-z0-9.-]"), "_") + iconExt

    fun peek(host: String): Bitmap? {
        if (host.isBlank()) return null
        return mem.get(host)?.takeUnless { it.isRecycled }
    }

    fun trimMemory() {
        mem.evictAll()
    }

    fun put(host: String, bitmap: Bitmap) {
        if (host.isBlank() || bitmap.isRecycled) return
        val scaled = if (bitmap.width > 56 || bitmap.height > 56) {
            Bitmap.createScaledBitmap(bitmap, 48, 48, true)
        } else {
            bitmap
        }
        mem.put(host, scaled)
        val outFile = File(dir, safeName(host))
        diskWriter.execute {
            writeToDisk(outFile, scaled)
        }
    }

    private fun writeToDisk(outFile: File, bmp: Bitmap) {
        try {
            if (bmp.isRecycled) return
            val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                Bitmap.CompressFormat.PNG
            }
            FileOutputStream(outFile).use { out ->
                bmp.compress(fmt, 80, out)
            }
            val files = dir.listFiles()
            if (files != null && files.size > 80) {
                files.sortBy { it.lastModified() }
                for (i in 0 until files.size - 72) {
                    files[i].delete()
                }
            }
        } catch (_: Exception) {
        }
    }

    suspend fun loadOrFetch(host: String): Bitmap? = withContext(Dispatchers.IO) {
        if (host.isBlank()) return@withContext null
        mem.get(host)?.takeUnless { it.isRecycled }?.let { return@withContext it }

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

        // Lazy fetch compact 64px favicon for Start Page tiles
        try {
            val url = URL("https://www.google.com/s2/favicons?domain=$host&sz=64")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 3500
                readTimeout = 3500
                setRequestProperty("User-Agent", "SearchBrowser/3.1")
            }
            if (conn.responseCode == 200) {
                val raw = conn.inputStream.use { BitmapFactory.decodeStream(it) }
                conn.disconnect()
                if (raw != null && raw.width >= 16) {
                    val scaled = if (raw.width > 56 || raw.height > 56) {
                        Bitmap.createScaledBitmap(raw, 48, 48, true).also { raw.recycle() }
                    } else {
                        raw
                    }
                    mem.put(host, scaled)
                    writeToDisk(f, scaled)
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
