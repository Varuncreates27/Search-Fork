package com.search.browser.web

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.search.browser.model.Address
import org.json.JSONObject
import java.io.File

/**
 * Port of Search macOS SiteStyles.swift ("Your own style for a site", like Arc Boosts):
 * CSS-only per domain, persisted in styles.json, injected into <style id="office-style">.
 */
class SiteStyles(context: Context) {
    private val file = File(context.filesDir, "styles.json")
    private val byHost = LinkedHashMap<String, String>()
    var version by mutableIntStateOf(0)
        private set

    init {
        load()
    }

    private fun hostKey(url: String?): String? {
        val h = Address.rawHost(url) ?: return null
        return if (h.startsWith("www.")) h.removePrefix("www.") else h
    }

    fun cssFor(url: String?): String {
        val k = hostKey(url) ?: return ""
        return byHost[k] ?: ""
    }

    fun setCss(url: String?, css: String) {
        val k = hostKey(url) ?: return
        val trimmed = css.trim()
        if (trimmed.isEmpty()) byHost.remove(k) else byHost[k] = css
        version++
        save()
    }

    fun injectScript(url: String?): String {
        val css = cssFor(url)
        val quoted = JSONObject.quote(css)
        return """
(function(css){
  var sheet = document.getElementById('office-style');
  if (!sheet) {
    if (!css) return;
    sheet = document.createElement('style');
    sheet.id = 'office-style';
  }
  sheet.textContent = css;
  if (document.documentElement && !sheet.parentNode) {
    document.documentElement.appendChild(sheet);
  }
})($quoted);
        """.trimIndent()
    }

    private fun load() {
        if (!file.exists()) return
        try {
            val obj = JSONObject(file.readText())
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k)
                if (v.isNotBlank()) byHost[k] = v
            }
        } catch (_: Exception) {
        }
    }

    private fun save() {
        val obj = JSONObject()
        for ((k, v) in byHost) obj.put(k, v)
        com.search.browser.model.AtomicDisk.writeAsync(file, obj.toString())
    }
}

/**
 * Port of Search macOS Dusk.swift ("Darken pages that stay light"):
 * Samples the page's real background luminance; if the site stayed bright while
 * Search is in dark mode, applies Search's exact Dusk filter and un-inverts
 * photos, videos, canvases, SVGs, and fullscreen elements.
 */
object Dusk {
    fun script(active: Boolean, forceOverride: Boolean? = null): String {
        val mode = when {
            !active -> "off"
            forceOverride == true -> "force_on"
            forceOverride == false -> "off"
            else -> "auto"
        }
        return """
(function(){
  var id = 'office-dusk';
  var mode = '$mode';
  function clear() {
    var s = document.getElementById(id);
    if (s) s.remove();
  }
  if (mode === 'off') { clear(); return; }

  function parseLum(colorStr) {
    if (!colorStr || colorStr === 'transparent' || colorStr === 'rgba(0, 0, 0, 0)') return null;
    var m = colorStr.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)(?:,\s*([\d.]+))?/);
    if (!m) return null;
    if (m[4] !== undefined && parseFloat(m[4]) < 0.2) return null;
    return 0.2126 * (+m[1]) + 0.7152 * (+m[2]) + 0.0722 * (+m[3]);
  }

  function isLightBackground() {
    if (mode === 'force_on') return true;
    try {
      var targets = [document.body, document.documentElement, document.querySelector('ytm-app, ytd-app, #app, main')];
      for (var i = 0; i < targets.length; i++) {
        if (!targets[i]) continue;
        var lum = parseLum(getComputedStyle(targets[i]).backgroundColor);
        if (lum !== null) return lum > 135;
      }
      var fgLum = document.body ? parseLum(getComputedStyle(document.body).color) : null;
      if (fgLum !== null && fgLum > 160) return false;
      return true;
    } catch (e) { return false; }
  }

  if (!isLightBackground()) { clear(); return; }
  var pictures = 'img, picture, video, canvas, iframe, svg, [style*="background-image"]';
  var css = 'html { filter: invert(1) hue-rotate(180deg) contrast(.88) !important; background: #fff !important; }' +
    ':is(' + pictures + '):not(:is(' + pictures + ') *) { filter: contrast(1.136) hue-rotate(180deg) invert(1) !important; }' +
    'html:has(:fullscreen), html:has(:fullscreen) :is(' + pictures + ') { filter: none !important; }';
  var s = document.getElementById(id);
  if (!s) {
    s = document.createElement('style');
    s.id = id;
    (document.head || document.documentElement).appendChild(s);
  }
  s.textContent = css;
})();
        """.trimIndent()
    }
}
