package com.search.browser.model

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class Choice(val id: String, val title: String) {
    ASK("ask", "Ask"),
    ALLOW("allow", "Allow"),
    DENY("deny", "Deny");

    companion object {
        fun fromId(id: String?): Choice = entries.firstOrNull { it.id == id } ?: ASK
    }
}

/**
 * Port of Search-iOS Veil (Site.swift):
 * One hidden element on a site: selector + human-readable label + dimensions/position note.
 */
data class Veil(
    val selector: String,
    val label: String,
    val note: String? = null,
    val dateMs: Long = System.currentTimeMillis()
)

data class SitePrefs(
    val zoom: Double? = null,
    val desktop: Boolean? = null,
    val camera: Choice? = null,
    val microphone: Choice? = null,
    val keepAwake: Boolean? = null,
    val duskOverride: Boolean? = null,
    val alwaysTranslate: Boolean? = null,
    val veils: List<Veil> = emptyList()
) {
    val isEmpty: Boolean
        get() = zoom == null && desktop == null && camera == null && microphone == null &&
            keepAwake == null && duskOverride == null && alwaysTranslate == null && veils.isEmpty()
}

data class ZappingState(
    val tabId: String,
    val label: String? = null,
    val note: String? = null,
    val canWider: Boolean = false,
    val canNarrower: Boolean = false,
    val undoStack: List<Veil> = emptyList()
)

/**
 * Port of Search-iOS Sites (Site.swift):
 * Per-site text zoom, desktop mode, camera/microphone permissions, and hidden elements (Veils),
 * stored locally in sites.json. Never stored for private tabs.
 */
class Sites(context: Context) {
    private val file = File(context.filesDir, "sites.json")
    private val all = LinkedHashMap<String, SitePrefs>()
    var version by mutableIntStateOf(0)
        private set

    init {
        load()
    }

    private fun key(url: String?): String? {
        val h = Address.rawHost(url) ?: return null
        return if (h.startsWith("www.")) h.removePrefix("www.") else h
    }

    fun prefs(url: String?): SitePrefs {
        val k = key(url) ?: return SitePrefs()
        return all[k] ?: SitePrefs()
    }

    fun change(url: String?, transform: (SitePrefs) -> SitePrefs) {
        val k = key(url) ?: return
        val next = transform(all[k] ?: SitePrefs())
        if (next.isEmpty) all.remove(k) else all[k] = next
        version++
        save()
    }

    fun addVeil(url: String?, veil: Veil) {
        change(url) { cur ->
            val filtered = cur.veils.filterNot { it.selector == veil.selector }
            cur.copy(veils = filtered + veil)
        }
    }

    fun removeVeil(url: String?, selector: String) {
        change(url) { cur ->
            cur.copy(veils = cur.veils.filterNot { it.selector == selector })
        }
    }

    fun clearVeils(url: String?) {
        change(url) { cur -> cur.copy(veils = emptyList()) }
    }

    fun hiddenCss(url: String?, excludingSelector: String? = null): String {
        val veils = prefs(url).veils
        if (veils.isEmpty()) return ""
        return veils
            .filter { it.selector != excludingSelector }
            .joinToString("\n") { v ->
                ":is(${v.selector}):not(#search-veiled):not(#search-veiled):not(#search-veiled) { display: none !important; }"
            }
    }

    private fun load() {
        if (!file.exists()) return
        try {
            val root = JSONObject(file.readText())
            val keys = root.keys()
            while (keys.hasNext()) {
                val host = keys.next()
                val o = root.getJSONObject(host)
                val veils = mutableListOf<Veil>()
                val arr = o.optJSONArray("veils")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val vo = arr.getJSONObject(i)
                        veils.add(
                            Veil(
                                selector = vo.getString("selector"),
                                label = vo.optString("label", "Hidden element"),
                                note = vo.optString("note").takeIf { it.isNotEmpty() },
                                dateMs = vo.optLong("dateMs", 0L)
                            )
                        )
                    }
                }
                all[host] = SitePrefs(
                    zoom = if (o.has("zoom")) o.getDouble("zoom") else null,
                    desktop = if (o.has("desktop")) o.getBoolean("desktop") else null,
                    camera = if (o.has("camera")) Choice.fromId(o.getString("camera")) else null,
                    microphone = if (o.has("microphone")) Choice.fromId(o.getString("microphone")) else null,
                    keepAwake = if (o.has("keepAwake")) o.getBoolean("keepAwake") else null,
                    duskOverride = if (o.has("duskOverride")) o.getBoolean("duskOverride") else null,
                    alwaysTranslate = if (o.has("alwaysTranslate")) o.getBoolean("alwaysTranslate") else null,
                    veils = veils
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun save() {
        val snapshot = all.toMap()
        val root = JSONObject()
        for ((host, p) in snapshot) {
            val o = JSONObject()
            p.zoom?.let { o.put("zoom", it) }
            p.desktop?.let { o.put("desktop", it) }
            p.camera?.let { o.put("camera", it.id) }
            p.microphone?.let { o.put("microphone", it.id) }
            p.keepAwake?.let { o.put("keepAwake", it) }
            p.duskOverride?.let { o.put("duskOverride", it) }
            p.alwaysTranslate?.let { o.put("alwaysTranslate", it) }
            if (p.veils.isNotEmpty()) {
                val arr = JSONArray()
                for (v in p.veils) {
                    arr.put(JSONObject().apply {
                        put("selector", v.selector)
                        put("label", v.label)
                        v.note?.let { put("note", it) }
                        put("dateMs", v.dateMs)
                    })
                }
                o.put("veils", arr)
            }
            root.put(host, o)
        }
        AtomicDisk.writeAsync(file, root.toString())
    }

    companion object {
        /** Exact zoom steps from Search-iOS Site.swift. */
        val ZOOMS = listOf(0.5, 0.75, 0.85, 1.0, 1.15, 1.25, 1.5, 1.75, 2.0, 3.0)
    }
}
