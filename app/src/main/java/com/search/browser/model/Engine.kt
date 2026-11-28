package com.search.browser.model

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Port of Search-iOS Engine.swift:
 * 9 built-in search engines + custom %s URL + OpenSearch / Qwant live suggestions.
 */
enum class Engine(val id: String, val title: String) {
    GOOGLE("google", "Google"),
    GOOGLE_WEB("google_web", "Google Web (No AI)"),
    DUCKDUCKGO("duckduckgo", "DuckDuckGo"),
    BRAVE("brave", "Brave Search"),
    STARTPAGE("startpage", "Startpage"),
    QWANT("qwant", "Qwant"),
    KAGI("kagi", "Kagi"),
    ECOSIA("ecosia", "Ecosia"),
    BING("bing", "Bing"),
    CUSTOM("custom", "Custom");

    fun template(custom: String): String = when (this) {
        GOOGLE -> "https://www.google.com/search?q=%s"
        GOOGLE_WEB -> "https://www.google.com/search?udm=14&q=%s"
        DUCKDUCKGO -> "https://duckduckgo.com/?q=%s"
        BING -> "https://www.bing.com/search?q=%s"
        ECOSIA -> "https://www.ecosia.org/search?q=%s"
        STARTPAGE -> "https://www.startpage.com/sp/search?query=%s"
        KAGI -> "https://kagi.com/search?q=%s"
        BRAVE -> "https://search.brave.com/search?q=%s"
        QWANT -> "https://www.qwant.com/?q=%s"
        CUSTOM -> {
            val trimmed = custom.trim()
            if (accepts(trimmed)) trimmed else GOOGLE.template("")
        }
    }

    fun displayName(custom: String): String {
        if (this != CUSTOM) return title
        return bareHostOf(custom) ?: GOOGLE.title
    }

    fun suggestionsUrl(words: String): String? {
        if (this == CUSTOM) return null
        val q = URLEncoder.encode(words, "UTF-8")
        val base = when (this) {
            GOOGLE, GOOGLE_WEB -> "https://suggestqueries.google.com/complete/search?client=firefox&q="
            DUCKDUCKGO -> "https://duckduckgo.com/ac/?type=list&q="
            BING -> "https://api.bing.com/osjson.aspx?query="
            ECOSIA -> "https://ac.ecosia.org/autocomplete?type=list&q="
            STARTPAGE -> "https://www.startpage.com/osuggestions?q="
            KAGI -> "https://kagi.com/api/autosuggest?q="
            BRAVE -> "https://search.brave.com/api/suggest?q="
            QWANT -> "https://api.qwant.com/v3/suggest?q="
            CUSTOM -> return null
        }
        return base + q
    }

    companion object {
        val standard = GOOGLE

        fun fromId(id: String?): Engine = entries.firstOrNull { it.id == id } ?: standard

        fun accepts(template: String): Boolean {
            if (!template.contains("%s")) return false
            val test = template.replace("%s", "test")
            val uri = Uri.parse(test)
            val scheme = uri.scheme?.lowercase()
            return (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        }

        fun bareHostOf(template: String): String? {
            if (!accepts(template)) return null
            val host = Uri.parse(template.replace("%s", "test")).host ?: return null
            return if (host.startsWith("www.")) host.removePrefix("www.") else host
        }

        fun urlFor(words: String, template: String): String? {
            val trimmed = words.trim()
            if (trimmed.isEmpty()) return null
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            return template.replace("%s", encoded)
        }

        suspend fun fetchSuggestions(engine: Engine, words: String): List<String> =
            withContext(Dispatchers.IO) {
                val urlStr = engine.suggestionsUrl(words) ?: return@withContext emptyList()
                try {
                    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 2500
                        readTimeout = 2500
                        setRequestProperty("User-Agent", "Mozilla/5.0")
                    }
                    try {
                        if (conn.responseCode != 200) return@withContext emptyList()
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        parseSuggestions(body)
                    } finally {
                        conn.disconnect()
                    }
                } catch (_: Exception) {
                    emptyList()
                }
            }

        fun parseSuggestions(body: String): List<String> {
            val trimmed = body.trim()
            return try {
                if (trimmed.startsWith("[")) {
                    val arr = JSONArray(trimmed)
                    if (arr.length() > 1) {
                        val list = arr.optJSONArray(1) ?: return emptyList()
                        buildList {
                            for (i in 0 until list.length()) {
                                val s = list.optString(i)
                                if (s.isNotBlank()) add(s)
                            }
                        }
                    } else emptyList()
                } else if (trimmed.startsWith("{")) {
                    val obj = JSONObject(trimmed)
                    val items = obj.optJSONObject("data")?.optJSONArray("items") ?: return emptyList()
                    buildList {
                        for (i in 0 until items.length()) {
                            val v = items.optJSONObject(i)?.optString("value")
                            if (!v.isNullOrBlank()) add(v)
                        }
                    }
                } else emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
