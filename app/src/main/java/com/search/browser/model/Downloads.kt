package com.search.browser.model

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.compose.runtime.mutableStateListOf
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.Locale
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
    val timestampMs: Long = System.currentTimeMillis(),
    val downloadManagerId: Long = -1L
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
                        timestampMs = o.optLong("timestampMs", System.currentTimeMillis()),
                        downloadManagerId = o.optLong("dmId", -1L)
                    )
                )
            }
        } catch (_: Exception) {
        }
    }

    fun record(filename: String, url: String, mimeType: String, downloadManagerId: Long = -1L) {
        items.add(
            0,
            DownloadRecord(
                filename = filename,
                url = url,
                host = Address.host(url),
                mimeType = mimeType,
                downloadManagerId = downloadManagerId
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
                    .put("dmId", r.downloadManagerId)
            )
        }
        AtomicDisk.writeAsync(file, arr.toString())
    }
}

/**
 * Reliable download filename & MIME resolver that avoids Android URLUtil.guessFileName /
 * MediaStore's notorious ".bin" renaming bugs on APKs, GitHub Releases, S3/R2 signed URLs,
 * RFC 5987 Content-Disposition headers, and redirected download links.
 */
object DownloadResolver {

    data class ResolvedDownload(
        val finalUrl: String,
        val filename: String,
        val recordMimeType: String,
        /**
         * Safe MIME type to pass to DownloadManager.Request.setMimeType(...), or null when
         * omitting setMimeType prevents Android 11+ MediaStore from appending ".bin".
         */
        val requestMimeType: String?,
        val needsRemoteProbe: Boolean
    )

    private val GENERIC_MIMES = setOf(
        "",
        "*/*",
        "application/octet-stream",
        "binary/octet-stream",
        "application/force-download",
        "application/download",
        "application/x-download",
        "application/unknown",
        "application/x-unknown"
    )

    private val GENERIC_BASENAMES = setOf(
        "", "download", "downloadfile", "dl", "file", "get", "getfile", "attachment", "index"
    )

    private val SCRIPT_EXTENSIONS = setOf("php", "asp", "aspx", "jsp", "cgi", "do", "action")

    private val EXT_TO_MIME = mapOf(
        "apk" to "application/vnd.android.package-archive",
        "zip" to "application/zip",
        "rar" to "application/vnd.rar",
        "7z" to "application/x-7z-compressed",
        "tar" to "application/x-tar",
        "gz" to "application/gzip",
        "tgz" to "application/gzip",
        "bz2" to "application/x-bzip2",
        "xz" to "application/x-xz",
        "pdf" to "application/pdf",
        "epub" to "application/epub+zip",
        "doc" to "application/msword",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xls" to "application/vnd.ms-excel",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "ppt" to "application/vnd.ms-powerpoint",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "mp3" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "aac" to "audio/aac",
        "flac" to "audio/flac",
        "ogg" to "audio/ogg",
        "opus" to "audio/ogg",
        "wav" to "audio/wav",
        "mp4" to "video/mp4",
        "m4v" to "video/mp4",
        "mkv" to "video/x-matroska",
        "webm" to "video/webm",
        "mov" to "video/quicktime",
        "avi" to "video/x-msvideo",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
        "gif" to "image/gif",
        "svg" to "image/svg+xml",
        "avif" to "image/avif",
        "heic" to "image/heic",
        "txt" to "text/plain",
        "csv" to "text/csv",
        "json" to "application/json",
        "xml" to "application/xml",
        "md" to "text/markdown",
        "html" to "text/html",
        "htm" to "text/html",
        "jar" to "application/java-archive",
        "iso" to "application/x-iso9660-image",
        "deb" to "application/vnd.debian.binary-package",
        "exe" to "application/vnd.microsoft.portable-executable",
        "msi" to "application/x-msi",
        "dmg" to "application/x-apple-diskimage"
    )

    private val MIME_TO_EXT = mapOf(
        "application/vnd.android.package-archive" to "apk",
        "application/apk" to "apk",
        "application/x-apk" to "apk",
        "application/zip" to "zip",
        "application/x-zip-compressed" to "zip",
        "application/vnd.rar" to "rar",
        "application/x-rar-compressed" to "rar",
        "application/x-7z-compressed" to "7z",
        "application/gzip" to "gz",
        "application/x-gzip" to "gz",
        "application/pdf" to "pdf",
        "application/epub+zip" to "epub",
        "application/msword" to "doc",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" to "docx",
        "application/vnd.ms-excel" to "xls",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" to "xlsx",
        "application/vnd.ms-powerpoint" to "ppt",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation" to "pptx",
        "audio/mpeg" to "mp3",
        "audio/mp4" to "m4a",
        "audio/aac" to "aac",
        "audio/flac" to "flac",
        "audio/ogg" to "ogg",
        "audio/wav" to "wav",
        "video/mp4" to "mp4",
        "video/x-matroska" to "mkv",
        "video/webm" to "webm",
        "video/quicktime" to "mov",
        "image/jpeg" to "jpg",
        "image/png" to "png",
        "image/webp" to "webp",
        "image/gif" to "gif",
        "image/svg+xml" to "svg",
        "image/avif" to "avif",
        "text/plain" to "txt",
        "text/csv" to "csv",
        "application/json" to "json",
        "application/xml" to "xml",
        "text/markdown" to "md"
    )

    private val RFC5987_FILENAME_RE =
        Regex("""(?i)filename\*\s*=\s*"?(?:[A-Za-z0-9_.\-]*'[^']*')?([^;"\r\n]+)"?""")
    private val QUOTED_FILENAME_RE =
        Regex("""(?i)(?:^|[;\s])filename\s*=\s*"([^"\r\n]+)"""")
    private val UNQUOTED_FILENAME_RE =
        Regex("""(?i)(?:^|[;\s])filename\s*=\s*([^;\r\n"']+)""")

    fun resolveLocal(
        url: String,
        contentDisposition: String?,
        mimeType: String?
    ): ResolvedDownload {
        val cleanMime = normalizeMime(mimeType)
        val mimeIsGeneric = cleanMime in GENERIC_MIMES

        var candidate = parseContentDisposition(contentDisposition)
            ?: parseQueryFilename(url)
            ?: parseUrlPathFilename(url)

        candidate = candidate?.let { sanitizeFilename(it) }?.takeIf { it.isNotBlank() }

        // If filename came from a PHP/ASP script endpoint (e.g. download.php), discard script ext
        if (candidate != null) {
            val ext = fileExtension(candidate)
            if (ext in SCRIPT_EXTENSIONS) {
                val base = candidate.substringBeforeLast('.')
                candidate = if (base.lowercase(Locale.US) in GENERIC_BASENAMES) null else base
            }
        }

        val mimeExt = if (!mimeIsGeneric) extensionForMime(cleanMime) else null

        // Strip bogus trailing ".bin" when the stem already carries a real extension (e.g. "App.apk.bin")
        if (candidate != null && candidate.lowercase(Locale.US).endsWith(".bin")) {
            val withoutBin = candidate.dropLast(4)
            val innerExt = fileExtension(withoutBin)
            if (innerExt != null && innerExt.length in 2..6 && innerExt !in SCRIPT_EXTENSIONS) {
                candidate = withoutBin
            }
        }

        val existingExt = candidate?.let { fileExtension(it) }
        val finalName: String = when {
            candidate != null && existingExt != null -> candidate
            candidate != null && mimeExt != null -> "$candidate.$mimeExt"
            candidate != null -> candidate
            mimeExt != null -> "download.$mimeExt"
            else -> "download"
        }

        val finalExt = fileExtension(finalName)
        val derivedMime = finalExt?.let { mimeForExtension(it) }
        val recordMime = when {
            derivedMime != null -> derivedMime
            !mimeIsGeneric -> cleanMime
            else -> "application/octet-stream"
        }

        // Only pass setMimeType to DownloadManager when Android's MimeTypeMap agrees with the
        // file extension — otherwise Android 11+ MediaStore silently appends ".bin"!
        val requestMime = chooseSafeRequestMime(finalExt, derivedMime, cleanMime, mimeIsGeneric)

        val needsProbe = finalExt == null ||
            finalExt == "bin" ||
            finalName.substringBeforeLast('.').lowercase(Locale.US) in GENERIC_BASENAMES

        return ResolvedDownload(
            finalUrl = url,
            filename = finalName,
            recordMimeType = recordMime,
            requestMimeType = requestMime,
            needsRemoteProbe = needsProbe
        )
    }

    /**
     * Follows redirects with HEAD (or Range GET 0-31 fallback) on IO thread to recover the true
     * Content-Disposition, Content-Type, final redirected URL, or file magic bytes when the
     * initial download URL had no filename/extension.
     */
    fun probeRemoteAndResolve(
        url: String,
        userAgent: String,
        cookies: String?,
        referer: String?,
        initialDisposition: String?,
        initialMime: String?
    ): ResolvedDownload {
        val local = resolveLocal(url, initialDisposition, initialMime)
        if (!local.needsRemoteProbe) return local
        if (!url.startsWith("http://") && !url.startsWith("https://")) return local

        var probedUrl = url
        var probedDisp = initialDisposition
        var probedMime = initialMime
        var magicBytes: ByteArray? = null

        try {
            val headResult = runProbeRequest(
                url = url,
                method = "HEAD",
                userAgent = userAgent,
                cookies = cookies,
                referer = referer
            )
            if (headResult != null) {
                probedUrl = headResult.finalUrl
                if (!headResult.disposition.isNullOrBlank()) probedDisp = headResult.disposition
                if (!headResult.contentType.isNullOrBlank()) probedMime = headResult.contentType
            }

            val afterHead = resolveLocal(probedUrl, probedDisp, probedMime)
            if (!afterHead.needsRemoteProbe) return afterHead

            // Fallback: lightweight 32-byte Range GET to obtain headers & magic bytes
            val rangeResult = runProbeRequest(
                url = probedUrl,
                method = "GET",
                userAgent = userAgent,
                cookies = cookies,
                referer = referer,
                rangeHeader = "bytes=0-31"
            )
            if (rangeResult != null) {
                probedUrl = rangeResult.finalUrl
                if (!rangeResult.disposition.isNullOrBlank()) probedDisp = rangeResult.disposition
                if (!rangeResult.contentType.isNullOrBlank()) probedMime = rangeResult.contentType
                magicBytes = rangeResult.prefixBytes
            }
        } catch (_: Exception) {
        }

        val resolved = resolveLocal(probedUrl, probedDisp, probedMime)
        val curExt = fileExtension(resolved.filename)
        if ((curExt == null || curExt == "bin") && magicBytes != null && magicBytes.size >= 4) {
            val detectedExt = detectExtensionFromMagic(magicBytes, probedUrl, referer)
            if (detectedExt != null) {
                val stem = if (curExt == "bin") resolved.filename.dropLast(4) else resolved.filename
                val fixedName = sanitizeFilename("$stem.$detectedExt")
                val fixedMime = mimeForExtension(detectedExt) ?: resolved.recordMimeType
                val safeReqMime = chooseSafeRequestMime(detectedExt, fixedMime, fixedMime, fixedMime in GENERIC_MIMES)
                return resolved.copy(
                    filename = fixedName,
                    recordMimeType = fixedMime,
                    requestMimeType = safeReqMime,
                    needsRemoteProbe = false
                )
            }
        }
        return resolved
    }

    private data class ProbeResult(
        val finalUrl: String,
        val disposition: String?,
        val contentType: String?,
        val prefixBytes: ByteArray?
    )

    private fun runProbeRequest(
        url: String,
        method: String,
        userAgent: String,
        cookies: String?,
        referer: String?,
        rangeHeader: String? = null
    ): ProbeResult? {
        var current = url
        repeat(6) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(current).openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    instanceFollowRedirects = false
                    connectTimeout = 3500
                    readTimeout = 3500
                    setRequestProperty("User-Agent", userAgent)
                    if (!cookies.isNullOrBlank()) setRequestProperty("Cookie", cookies)
                    if (!referer.isNullOrBlank()) setRequestProperty("Referer", referer)
                    if (rangeHeader != null) setRequestProperty("Range", rangeHeader)
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location")
                    if (!loc.isNullOrBlank()) {
                        current = URL(URL(current), loc).toString()
                        conn.disconnect()
                        return@repeat
                    }
                }
                if (code !in 200..299) return null
                val disp = conn.getHeaderField("Content-Disposition")
                val ct = conn.contentType
                val prefix = if (method == "GET") {
                    val buf = ByteArray(32)
                    val n = conn.inputStream?.use { it.read(buf) } ?: 0
                    if (n > 0) buf.copyOf(n) else null
                } else {
                    null
                }
                return ProbeResult(current, disp, ct, prefix)
            } catch (_: Exception) {
                return null
            } finally {
                conn?.disconnect()
            }
        }
        return null
    }

    private fun detectExtensionFromMagic(bytes: ByteArray, url: String, referer: String?): String? {
        fun match(vararg sig: Int): Boolean {
            if (bytes.size < sig.size) return false
            for (i in sig.indices) if ((bytes[i].toInt() and 0xFF) != sig[i]) return false
            return true
        }
        return when {
            match(0x50, 0x4B, 0x03, 0x04) -> {
                val hint = "${url.lowercase(Locale.US)} ${referer?.lowercase(Locale.US).orEmpty()}"
                if (hint.contains("apk") || hint.contains("android")) "apk" else "zip"
            }
            match(0x25, 0x50, 0x44, 0x46) -> "pdf"
            match(0x89, 0x50, 0x4E, 0x47) -> "png"
            match(0xFF, 0xD8, 0xFF) -> "jpg"
            match(0x47, 0x49, 0x46, 0x38) -> "gif"
            match(0x52, 0x61, 0x72, 0x21) -> "rar"
            match(0x37, 0x7A, 0xBC, 0xAF) -> "7z"
            match(0x1F, 0x8B) -> "gz"
            match(0x49, 0x44, 0x33) -> "mp3"
            match(0x4F, 0x67, 0x67, 0x53) -> "ogg"
            match(0x66, 0x4C, 0x61, 0x43) -> "flac"
            bytes.size >= 12 &&
                bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
                bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() -> "webp"
            bytes.size >= 8 &&
                bytes[4] == 'f'.code.toByte() && bytes[5] == 't'.code.toByte() &&
                bytes[6] == 'y'.code.toByte() && bytes[7] == 'p'.code.toByte() -> "mp4"
            else -> null
        }
    }

    fun parseContentDisposition(header: String?): String? {
        if (header.isNullOrBlank()) return null
        RFC5987_FILENAME_RE.find(header)?.groupValues?.getOrNull(1)?.let { raw ->
            val decoded = percentDecodePreservingPlus(raw.trim().trim('"', '\''))
            val leaf = stripPath(decoded)
            if (leaf.isNotBlank()) return leaf
        }
        QUOTED_FILENAME_RE.find(header)?.groupValues?.getOrNull(1)?.let { raw ->
            val unescaped = raw.replace("\\\"", "\"").trim()
            val decoded = if (unescaped.contains('%')) percentDecodePreservingPlus(unescaped) else unescaped
            val leaf = stripPath(decoded)
            if (leaf.isNotBlank()) return leaf
        }
        UNQUOTED_FILENAME_RE.find(header)?.groupValues?.getOrNull(1)?.let { raw ->
            val trimmed = raw.trim().trim('"', '\'')
            val decoded = if (trimmed.contains('%')) percentDecodePreservingPlus(trimmed) else trimmed
            val leaf = stripPath(decoded)
            if (leaf.isNotBlank()) return leaf
        }
        return null
    }

    private fun parseQueryFilename(url: String): String? {
        return try {
            val uri = Uri.parse(url)
            val rcd = uri.getQueryParameter("response-content-disposition")
                ?: uri.getQueryParameter("rscd")
            if (!rcd.isNullOrBlank()) {
                parseContentDisposition(rcd)?.let { return it }
            }
            for (key in listOf("filename", "file", "download", "name")) {
                val v = uri.getQueryParameter(key)?.trim()
                if (!v.isNullOrBlank()) {
                    val leaf = stripPath(v)
                    if (fileExtension(leaf) != null) return leaf
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun parseUrlPathFilename(url: String): String? {
        return try {
            val uri = Uri.parse(url)
            val seg = uri.lastPathSegment?.trim() ?: return null
            val decoded = percentDecodePreservingPlus(seg)
            val leaf = stripPath(decoded)
            if (leaf.isBlank()) return null
            val stem = leaf.substringBeforeLast('.').lowercase(Locale.US)
            if (stem in GENERIC_BASENAMES && fileExtension(leaf) == null) return null
            leaf
        } catch (_: Exception) {
            null
        }
    }

    private fun chooseSafeRequestMime(
        ext: String?,
        derivedMime: String?,
        serverMime: String,
        serverMimeGeneric: Boolean
    ): String? {
        if (ext == null) {
            return if (!serverMimeGeneric) serverMime else null
        }
        if (ext == "apk") return "application/vnd.android.package-archive"
        val candidate = derivedMime ?: if (!serverMimeGeneric) serverMime else return null
        if (candidate in GENERIC_MIMES) return null
        val mappedBack = MimeTypeMap.getSingleton().getExtensionFromMimeType(candidate)?.lowercase(Locale.US)
        // If Android's MimeTypeMap maps this MIME to a DIFFERENT extension (or doesn't know it),
        // omit setMimeType so MediaStore preserves the true filename extension instead of appending ".bin"
        return if (mappedBack == ext || (ext == "jpeg" && mappedBack == "jpg") || (ext == "jpg" && mappedBack == "jpeg")) {
            candidate
        } else {
            null
        }
    }

    fun mimeForExtension(ext: String): String? {
        val lower = ext.lowercase(Locale.US)
        return EXT_TO_MIME[lower] ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(lower)
    }

    fun extensionForMime(mime: String): String? {
        val lower = normalizeMime(mime)
        if (lower in GENERIC_MIMES) return null
        return MIME_TO_EXT[lower]
            ?: MimeTypeMap.getSingleton().getExtensionFromMimeType(lower)
                ?.lowercase(Locale.US)
                ?.takeUnless { it == "bin" }
    }

    private fun normalizeMime(mime: String?): String {
        if (mime.isNullOrBlank()) return ""
        return mime.substringBefore(';').trim().lowercase(Locale.US)
    }

    private fun fileExtension(name: String): String? {
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot >= name.lastIndex) return null
        val ext = name.substring(dot + 1).lowercase(Locale.US)
        return if (ext.length in 1..8 && ext.all { it.isLetterOrDigit() }) ext else null
    }

    private fun stripPath(s: String): String =
        s.substringAfterLast('/').substringAfterLast('\\').trim()

    private fun percentDecodePreservingPlus(s: String): String {
        return try {
            URLDecoder.decode(s.replace("+", "%2B"), "UTF-8")
        } catch (_: Exception) {
            s
        }
    }

    fun sanitizeFilename(raw: String): String {
        val cleaned = stripPath(raw)
            .replace(Regex("""[\x00-\x1F\\/:*?"<>|]"""), "_")
            .trim()
            .trimStart('.')
            .trimEnd(' ')
        if (cleaned.isEmpty()) return "download"
        if (cleaned.length <= 140) return cleaned
        val ext = fileExtension(cleaned)
        return if (ext != null) {
            val stem = cleaned.substringBeforeLast('.').take(140 - ext.length - 1)
            "$stem.$ext"
        } else {
            cleaned.take(140)
        }
    }
}
