package com.search.browser.model

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.exp
import kotlin.math.max

data class Suggestion(
    val key: String,
    val title: String,
    val url: String,
    val tabId: String? = null,
    val isSearch: Boolean = false
) {
    val id: String
        get() = (if (tabId != null) "tab:" else if (isSearch) "search:" else "") + key
}

data class Visit(
    val url: String,
    val key: String,
    var title: String,
    var count: Int,
    var lastMs: Long
)

/**
 * Port of Search-iOS History.swift:
 * Ranked by frecency (count * exp(-days / 30)), root-host boosting (+1.5),
 * prefix/subdomain/contains scoring (6/3/2), stored locally in history.json.
 */
class History(context: Context) {
    private val file = File(context.filesDir, "history.json")
    private val visits = LinkedHashMap<String, Visit>()
    var version by mutableIntStateOf(0)
        private set

    init {
        load()
    }

    fun record(url: String, title: String) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return
        val key = Address.pretty(url).lowercase()
        if (key.isEmpty()) return
        val now = System.currentTimeMillis()

        // Reading a deep page is also a visit to the site root.
        val host = Address.rawHost(url)
        if (host != null && key.contains("/")) {
            val root = if (host.startsWith("www.")) host.removePrefix("www.") else host
            val home = visits[root] ?: Visit("https://$root/", root, "", 0, now)
            home.count += 1
            home.lastMs = now
            visits[root] = home
        }

        val seen = visits[key]
        if (seen != null) {
            seen.count += 1
            seen.lastMs = now
            if (title.isNotBlank()) seen.title = title
        } else {
            visits[key] = Visit(url, key, title, 1, now)
        }
        version++
        saveAsync()
    }

    fun suggestions(typed: String, limit: Int = 3): List<Suggestion> {
        val needle = strip(typed)
        if (needle.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        return visits.values.mapNotNull { visit ->
            val r = rank(visit.key, needle) ?: return@mapNotNull null
            val front = if (visit.key.contains("/")) 0.0 else 1.5
            Suggestion(visit.key, visit.title, visit.url) to (r + frecency(visit, now) + front)
        }
            .sortedWith(compareByDescending<Pair<Suggestion, Double>> { it.second }.thenBy { it.first.key.length })
            .take(limit)
            .map { it.first }
    }

    fun completion(typed: String, options: List<Suggestion>): String? {
        val lower = typed.lowercase()
        if (lower.length < 2) return null
        val hit = options.firstOrNull { it.key.startsWith(lower) } ?: return null
        val rest = hit.key.drop(lower.length)
        return rest.ifEmpty { null }
    }

    fun top(limit: Int): List<Suggestion> {
        val now = System.currentTimeMillis()
        val seenHosts = HashSet<String>()
        return visits.values
            .sortedByDescending { frecency(it, now) }
            .mapNotNull { v ->
                val host = Address.host(v.url)
                if (host.isBlank() || !seenHosts.add(host)) return@mapNotNull null
                val cleanUrl = if (v.url.startsWith("http")) "https://$host" else v.url
                Suggestion(host, host, cleanUrl)
            }
            .take(limit)
    }

    fun removeSite(key: String) {
        val toRemove = visits.keys.filter { it == key || it.startsWith("$key/") }
        toRemove.forEach { visits.remove(it) }
        version++
        saveAsync()
    }

    fun forget() {
        visits.clear()
        version++
        saveAsync()
    }

    fun forgetSince(sinceMs: Long) {
        val it = visits.entries.iterator()
        while (it.hasNext()) {
            if (it.next().value.lastMs >= sinceMs) it.remove()
        }
        version++
        saveAsync()
    }

    fun recent(query: String = ""): List<Visit> {
        val q = query.trim().lowercase()
        val all = visits.values.sortedByDescending { it.lastMs }
        if (q.isEmpty()) return all
        return all.filter {
            it.title.lowercase().contains(q) || it.url.lowercase().contains(q)
        }
    }

    fun remove(key: String) {
        if (visits.remove(key) != null) {
            version++
            saveAsync()
        }
    }

    private fun rank(key: String, needle: String): Double? {
        if (key.startsWith(needle)) return 6.0
        val host = key.substringBefore("/")
        val dot = host.indexOf('.')
        if (dot >= 0 && host.substring(dot + 1).startsWith(needle)) return 3.0
        if (needle.length >= 2 && host.contains(needle)) return 2.0
        return null
    }

    private fun frecency(visit: Visit, nowMs: Long): Double {
        val days = max(0.0, (nowMs - visit.lastMs) / 86_400_000.0)
        return visit.count.toDouble() * exp(-days / 30.0)
    }

    private fun strip(typed: String): String {
        var t = typed.trim().lowercase()
        if (t.startsWith("https://")) t = t.removePrefix("https://")
        else if (t.startsWith("http://")) t = t.removePrefix("http://")
        if (t.startsWith("www.")) t = t.removePrefix("www.")
        return t
    }

    private fun load() {
        if (!file.exists()) return
        try {
            val arr = JSONArray(file.readText())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val v = Visit(
                    url = o.getString("url"),
                    key = o.getString("key"),
                    title = o.optString("title", ""),
                    count = o.optInt("count", 1),
                    lastMs = o.optLong("lastMs", System.currentTimeMillis())
                )
                visits[v.key] = v
            }
        } catch (_: Exception) {
        }
    }

    private fun saveAsync() {
        val now = System.currentTimeMillis()
        val snapshot = visits.values
            .sortedByDescending { frecency(it, now) }
            .take(800)
            .map { it.copy() }
        val arr = JSONArray()
        for (v in snapshot) {
            arr.put(JSONObject().apply {
                put("url", v.url)
                put("key", v.key)
                put("title", v.title)
                put("count", v.count)
                put("lastMs", v.lastMs)
            })
        }
        AtomicDisk.writeAsync(file, arr.toString())
    }
}
