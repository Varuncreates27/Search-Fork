package com.search.browser.model

import android.net.Uri
import java.net.URI

/**
 * Port of Search-iOS Address.swift:
 * What you type has to be a place, or it is a search.
 */
object Address {
    private val ours = setOf("http", "https", "file", "about", "data")

    fun urlFromTyped(typed: String): String? {
        val text = typed.trim()
        if (text.isEmpty() || text.contains(" ")) return null

        val splitIdx = text.indexOf("://")
        if (splitIdx >= 0) {
            val scheme = text.substring(0, splitIdx).lowercase()
            if (scheme !in ours) return null
            return try {
                URI(text)
                text
            } catch (_: Exception) {
                null
            }
        }

        val head = text.takeWhile { it != '/' && it != '?' && it != '#' }
        if (head.contains("@")) return null
        val host = head.substringBefore(":")
        if (!looksLikeHost(host)) return null

        val local = host == "localhost" || host.startsWith("192.168.") || host.startsWith("10.")
        return (if (local) "http://" else "https://") + text
    }

    private fun looksLikeHost(host: String): Boolean {
        if (host == "localhost") return true
        val parts = host.split(".")
        if (parts.size == 4 && parts.all { it.toIntOrNull()?.let { n -> n in 0..255 } == true }) {
            return true
        }
        if (parts.size < 2) return false
        val validLabels = parts.all { label ->
            label.isNotEmpty() && !label.startsWith("-") && !label.endsWith("-") &&
                label.all { it.isLetterOrDigit() || it == '-' }
        }
        if (!validLabels) return false
        val tld = parts.last()
        return tld.length >= 2 && tld.all { it.isLetter() }
    }

    fun pretty(url: String): String {
        val uri = Uri.parse(url)
        val host = uri.host ?: return url
        val bare = if (host.startsWith("www.")) host.removePrefix("www.") else host
        val path = uri.path ?: ""
        return if (path.isEmpty() || path == "/") bare else bare + path
    }

    /** Just the site: what the pill shows. */
    fun host(url: String): String {
        val uri = Uri.parse(url)
        val host = uri.host ?: return url
        return if (host.startsWith("www.")) host.removePrefix("www.") else host
    }

    fun rawHost(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return Uri.parse(url).host?.lowercase()
    }

    fun isHttp(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return Uri.parse(url).scheme?.lowercase() == "http"
    }

    fun destination(typed: String, searchTemplate: String): String? {
        val trimmed = typed.trim()
        if (trimmed.isEmpty()) return null
        urlFromTyped(trimmed)?.let { return it }
        return Engine.urlFor(trimmed, searchTemplate)
    }
}
