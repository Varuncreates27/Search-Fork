package com.search.browser.web

import android.net.Uri
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Port of Search macOS CleanLink.swift:
 * Removes tracking query parameters (utm_*, fbclid, gclid, si, igshid, etc.)
 * while leaving signed URLs (signature / sig / X-Amz-Signature) untouched.
 */
object CleanLink {
    private val tracking = setOf(
        "fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "yclid",
        "mc_cid", "mc_eid", "igshid", "igsh", "si", "ref_src", "ref_url",
        "s_kwcid", "vero_id", "oly_anon_id", "oly_enc_id", "_hsenc", "_hsmi",
        "mkt_tok", "trk", "trkcampaign", "sc_campaign", "sc_channel", "sc_content",
        "sc_medium", "sc_outcome", "sc_geo", "sc_country", "spm", "share_id"
    )
    private val signatures = setOf(
        "x-amz-signature", "x-goog-signature", "signature", "sig", "token", "auth"
    )

    fun clean(raw: String): String {
        val uri = try {
            Uri.parse(raw)
        } catch (_: Exception) {
            return raw
        }
        val scheme = uri.scheme?.lowercase() ?: return raw
        if (scheme != "http" && scheme != "https") return raw
        val query = uri.encodedQuery ?: return raw
        if (query.isEmpty()) return raw

        val pieces = query.split("&")
        val names = pieces.map { it.substringBefore("=").lowercase() }
        if (names.any { it in signatures }) return raw

        val kept = pieces.zip(names)
            .filter { (_, name) -> !name.startsWith("utm_") && name !in tracking }
            .map { it.first }
        if (kept.size == pieces.size) return raw

        val builder = uri.buildUpon().clearQuery()
        val base = builder.build().toString()
        return if (kept.isEmpty()) base else "$base?${kept.joinToString("&")}"
    }
}

/**
 * Port of Search macOS Player.swift ("What's playing"):
 * Watches <audio> and <video> elements so Search knows which background tabs are playing sound,
 * and exposes `still` (pause & remember) and `again` (resume remembered media).
 */
object MediaTracker {
    val OBSERVER_SCRIPT = """
        (function() {
          function isRealPlayingVideo(e) {
            if (!e || e.tagName !== 'VIDEO' || !e.isConnected) return false;
            if (e.paused || e.ended || e.readyState < 2 || !(e.currentTime > 0.1)) return false;
            if (!(e.videoWidth > 0 && e.videoHeight > 0)) return false;
            try {
              var cs = getComputedStyle(e);
              if (cs.display === 'none' || cs.visibility === 'hidden' || parseFloat(cs.opacity) < 0.05) return false;
              var r = e.getBoundingClientRect();
              if (r.width < 140 || r.height < 80) return false;
              if (r.bottom <= 0 || r.top >= window.innerHeight) return false;
            } catch (_) { return false; }
            return true;
          }
          function report() {
            var playing = false;
            var hasVideo = false;
            var els = document.querySelectorAll('audio, video');
            for (var i = 0; i < els.length; i++) {
              var e = els[i];
              if (!e.isConnected) continue;
              if (!e.paused && !e.ended && e.readyState >= 2) {
                if (!e.muted) playing = true;
                if (isRealPlayingVideo(e)) {
                  hasVideo = true;
                  playing = true;
                }
              }
            }
            var key = (playing ? '1' : '0') + (hasVideo ? '1' : '0');
            if (window.__searchLastMediaKey !== key) {
              window.__searchLastMediaKey = key;
              if (window.SearchMedia && window.SearchMedia.onMediaState) {
                window.SearchMedia.onMediaState(playing, hasVideo);
              }
            }
          }
          if (!window.__searchMediaHooked) {
            window.__searchMediaHooked = true;
            document.addEventListener('play', report, true);
            document.addEventListener('playing', report, true);
            document.addEventListener('pause', report, true);
            document.addEventListener('ended', report, true);
            document.addEventListener('volumechange', report, true);
            document.addEventListener('emptied', report, true);
            document.addEventListener('loadeddata', report, true);
            setInterval(function() {
              if (!document.hidden || window.__searchInPip) report();
            }, 1000);
          }
          report();
        })();
    """.trimIndent()

    /**
     * Expand the active video cleanly to fill the WebView while Android System PiP is active,
     * and prevent mobile web players (like m.youtube.com) from auto-pausing on focus/visibility loss.
     */
    val ENTER_PIP_VIEW_SCRIPT = """
        (function () {
          window.__searchInPip = true;
          window.__searchPipUserPaused = false;
          if (!window.__searchPipVisPatched) {
            window.__searchPipVisPatched = true;
            try {
              var origHidden = Object.getOwnPropertyDescriptor(Document.prototype, 'hidden');
              var origVis = Object.getOwnPropertyDescriptor(Document.prototype, 'visibilityState');
              Object.defineProperty(document, 'hidden', {
                configurable: true,
                get: function() { return window.__searchInPip ? false : (origHidden ? origHidden.get.call(this) : false); }
              });
              Object.defineProperty(document, 'visibilityState', {
                configurable: true,
                get: function() { return window.__searchInPip ? 'visible' : (origVis ? origVis.get.call(this) : 'visible'); }
              });
              document.addEventListener('visibilitychange', function(ev) {
                if (window.__searchInPip) { ev.stopImmediatePropagation(); }
              }, true);
              window.addEventListener('blur', function(ev) {
                if (window.__searchInPip) { ev.stopImmediatePropagation(); }
              }, true);
            } catch (_) {}
          }
          var vids = Array.from(document.querySelectorAll('video')).filter(function(e){ return e.isConnected; });
          var v = vids.find(function(e){ return !e.paused && !e.ended && e.readyState >= 2; })
            || vids.find(function(e){ return e.videoWidth > 0 && e.videoHeight > 0; });
          if (!v) return;
          v.setAttribute('data-search-pip-active', '1');
          var anc = v.parentElement;
          while (anc && anc !== document.documentElement) {
            anc.setAttribute('data-search-pip-anc', '1');
            anc = anc.parentElement;
          }
          document.documentElement.classList.add('__search-pip-on');
          var s = document.getElementById('__search-pip-style');
          if (!s) {
            s = document.createElement('style');
            s.id = '__search-pip-style';
            (document.head || document.documentElement).appendChild(s);
          }
          s.textContent =
            'html.__search-pip-on, html.__search-pip-on body { overflow: hidden !important; background: #000 !important; margin: 0 !important; padding: 0 !important; width: 100vw !important; height: 100vh !important; }' +
            'html.__search-pip-on body * { visibility: hidden !important; }' +
            'html.__search-pip-on [data-search-pip-anc="1"] { position: static !important; transform: none !important; filter: none !important; ' +
            'backdrop-filter: none !important; perspective: none !important; will-change: auto !important; isolation: auto !important; ' +
            'overflow: visible !important; contain: none !important; clip: auto !important; clip-path: none !important; opacity: 1 !important; }' +
            'html.__search-pip-on video[data-search-pip-active="1"] { visibility: visible !important; display: block !important; opacity: 1 !important; ' +
            'position: fixed !important; top: 0 !important; left: 0 !important; right: 0 !important; bottom: 0 !important; inset: 0 !important; ' +
            'width: 100vw !important; height: 100vh !important; min-width: 100vw !important; min-height: 100vh !important; ' +
            'max-width: 100vw !important; max-height: 100vh !important; ' +
            'object-fit: contain !important; background: #000 !important; z-index: 2147483647 !important; ' +
            'margin: 0 !important; padding: 0 !important; transform: none !important; }';
          try { window.scrollTo(0, 0); } catch (_) {}
          var keepPlaying = function() {
            if (!window.__searchInPip || window.__searchPipUserPaused || !v || !v.isConnected) return;
            if (v.paused && !v.ended) {
              var p = v.play();
              if (p && p.catch) p.catch(function(){});
            }
          };
          if (!v.__searchPipPauseGuard) {
            v.__searchPipPauseGuard = function() {
              if (window.__searchInPip && !window.__searchPipUserPaused && !v.ended) {
                setTimeout(keepPlaying, 50);
              }
            };
            v.addEventListener('pause', v.__searchPipPauseGuard, true);
          }
          keepPlaying();
          setTimeout(keepPlaying, 120);
          setTimeout(keepPlaying, 350);
          setTimeout(keepPlaying, 750);
          setTimeout(keepPlaying, 1300);
        })();
    """.trimIndent()

    val EXIT_PIP_VIEW_SCRIPT = """
        (function () {
          window.__searchInPip = false;
          window.__searchPipUserPaused = false;
          document.documentElement.classList.remove('__search-pip-on');
          var s = document.getElementById('__search-pip-style');
          if (s) s.remove();
          document.querySelectorAll('[data-search-pip-anc]').forEach(function(e){
            e.removeAttribute('data-search-pip-anc');
          });
          document.querySelectorAll('video[data-search-pip-active]').forEach(function(e){
            if (e.__searchPipPauseGuard) {
              e.removeEventListener('pause', e.__searchPipPauseGuard, true);
              delete e.__searchPipPauseGuard;
            }
            e.removeAttribute('data-search-pip-active');
          });
        })();
    """.trimIndent()

    fun seekScript(deltaSec: Int): String = """
        (function () {
          var v = Array.from(document.querySelectorAll('video, audio'))
            .find(function (e) { return e.readyState > 1 && (!e.paused || e.currentTime > 0); });
          if (!v) return;
          var next = Math.max(0, (v.currentTime || 0) + ($deltaSec));
          if (isFinite(v.duration) && v.duration > 0) next = Math.min(v.duration, next);
          v.currentTime = next;
        })();
    """.trimIndent()

    val TOGGLE_PLAY_SCRIPT = """
        (function () {
          var els = Array.from(document.querySelectorAll('video, audio')).filter(function(e){ return e.readyState > 0; });
          var active = els.find(function(e){ return !e.paused; }) || els[0];
          if (!active) return false;
          if (active.paused) {
            window.__searchPipUserPaused = false;
            var p = active.play();
            if (p && p.catch) p.catch(function(){});
            return true;
          } else {
            window.__searchPipUserPaused = true;
            active.pause();
            return false;
          }
        })();
    """.trimIndent()

    /** Exact Player.still from Player.swift */
    val STILL_SCRIPT = """
        (function () {
          var held = [];
          document.querySelectorAll('audio, video').forEach(function (el) {
            if (el.paused) return;
            held.push(el);
            el.pause();
          });
          window.__officeStilled = held;
          return held.length;
        })();
    """.trimIndent()

    /** Exact Player.again from Player.swift */
    val AGAIN_SCRIPT = """
        (function () {
          var held = window.__officeStilled || [];
          window.__officeStilled = null;
          held.forEach(function (el) {
            if (!el.paused || !el.isConnected) return;
            var played = el.play();
            if (played && played.catch) played.catch(function () {});
          });
          return held.length;
        })();
    """.trimIndent()
}

/**
 * Port of Search macOS Markdown.swift ("A site's own Markdown"):
 * Fetches a site's published Markdown twin (via Accept: text/markdown or .md alternate URL)
 * and renders safe HTML into Search's serif Reading Mode stylesheet.
 */
object MarkdownReader {
    data class MarkdownPage(val title: String?, val bodyHtml: String)

    /** Ask the current page if it declares <link rel="alternate" type="text/markdown" href="..."> */
    const val FIND_ALT_SCRIPT = """
        (function() {
          var l = document.querySelector('link[rel="alternate"][type*="markdown"]');
          return l && l.href ? l.href : '';
        })();
    """

    suspend fun fetchIfAvailable(pageUrl: String, alternateUrl: String?): MarkdownPage? =
        withContext(Dispatchers.IO) {
            val candidates = buildList {
                if (!alternateUrl.isNullOrBlank()) add(alternateUrl)
                add(pageUrl) // Negotiate Accept: text/markdown (Cloudflare Markdown for Agents / docs)
            }
            for (u in candidates) {
                try {
                    val conn = (URL(u).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 3500
                        readTimeout = 3500
                        setRequestProperty("Accept", "text/markdown, text/plain;q=0.5")
                        setRequestProperty("User-Agent", "SearchBrowser/1.0")
                    }
                    val ct = (conn.contentType ?: "").lowercase()
                    if (conn.responseCode == 200 && (ct.contains("markdown") || u.endsWith(".md"))) {
                        val md = conn.inputStream.bufferedReader().use { it.readText() }
                        conn.disconnect()
                        if (md.isNotBlank() && md.length < 400_000) {
                            return@withContext renderToHtml(md)
                        }
                    }
                    conn.disconnect()
                } catch (_: Exception) {
                }
            }
            null
        }

    fun renderToHtml(markdown: String): MarkdownPage {
        val rawLines = markdown.replace("\r\n", "\n").replace("\r", "\n").lines().toMutableList()
        var title: String? = null

        // Strip YAML front matter (--- ... ---) and grab title if present
        if (rawLines.firstOrNull()?.trim() == "---") {
            val end = rawLines.drop(1).indexOfFirst { it.trim() == "---" }
            if (end >= 0) {
                val fm = rawLines.subList(1, end + 1)
                fm.firstOrNull { it.trim().startsWith("title:") }?.let { line ->
                    title = line.substringAfter("title:").trim().trim('"', '\'')
                }
                repeat(end + 2) { rawLines.removeAt(0) }
            }
        }

        val sb = StringBuilder()
        var inCode = false
        var inList = false

        fun closeList() {
            if (inList) {
                sb.append("</ul>")
                inList = false
            }
        }

        for (line in rawLines) {
            val t = line.trim()
            if (t.startsWith("```")) {
                closeList()
                if (!inCode) {
                    sb.append("<pre><code>")
                    inCode = true
                } else {
                    sb.append("</code></pre>")
                    inCode = false
                }
                continue
            }
            if (inCode) {
                sb.append(escapeHtml(line)).append("\n")
                continue
            }
            if (t.isEmpty()) {
                closeList()
                continue
            }
            val headingMatch = Regex("^(#{1,6})\\s+(.+)$").matchEntire(t)
            if (headingMatch != null) {
                closeList()
                val level = headingMatch.groupValues[1].length
                val text = headingMatch.groupValues[2]
                if (level == 1 && title == null) {
                    title = text
                } else {
                    sb.append("<h$level>").append(inlineFormat(text)).append("</h$level>")
                }
                continue
            }
            if (t.startsWith("> ")) {
                closeList()
                sb.append("<blockquote>").append(inlineFormat(t.removePrefix("> "))).append("</blockquote>")
                continue
            }
            if (t.startsWith("- ") || t.startsWith("* ") || Regex("^\\d+\\.\\s+").containsMatchIn(t)) {
                if (!inList) {
                    sb.append("<ul>")
                    inList = true
                }
                val itemText = t.replaceFirst(Regex("^([-*]|\\d+\\.)\\s+"), "")
                sb.append("<li>").append(inlineFormat(itemText)).append("</li>")
                continue
            }
            if (t == "---" || t == "***") {
                closeList()
                sb.append("<hr/>")
                continue
            }
            closeList()
            sb.append("<p>").append(inlineFormat(t)).append("</p>")
        }
        closeList()
        if (inCode) sb.append("</code></pre>")

        return MarkdownPage(title = title, bodyHtml = sb.toString())
    }

    fun wrapDocument(title: String, bodyHtml: String, host: String): String {
        val safeTitle = escapeHtml(title)
        val safeHost = escapeHtml(host)
        return """
            <!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <style>
            :root{color-scheme:light dark}
            body{max-width:680px;margin:0 auto;padding:28px 22px 96px;font:19px/1.68 Georgia,serif;background:#fff;color:#171717}
            @media(prefers-color-scheme:dark){body{background:#1c1c1c;color:#ececec}a{color:#8ab4f8}pre,code{background:#2b2b2b}blockquote{border-left-color:#555}}
            h1{font-size:28px;line-height:1.25;margin:0 0 6px}
            .meta{font:13px -apple-system,system-ui,sans-serif;opacity:.6;margin-bottom:24px}
            pre{padding:14px;border-radius:10px;overflow-x:auto;font:13.5px/1.5 ui-monospace,monospace;background:#f4f4f5}
            code{font:14px ui-monospace,monospace;padding:2px 5px;border-radius:4px;background:#f4f4f5}
            blockquote{margin:16px 0;padding-left:14px;border-left:3px solid #ccc;opacity:.85}
            img{max-width:100%;height:auto;border-radius:8px}
            a{color:#1a5fb4}
            </style></head><body>
            <h1>$safeTitle</h1>
            <div class="meta">$safeHost · Site Markdown</div>
            $bodyHtml
            </body></html>
        """.trimIndent()
    }

    private fun escapeHtml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun inlineFormat(raw: String): String {
        var s = escapeHtml(raw)
        s = s.replace(Regex("`([^`]+)`"), "<code>$1</code>")
        s = s.replace(Regex("\\*\\*([^*]+)\\*\\*"), "<strong>$1</strong>")
        s = s.replace(Regex("\\*([^*]+)\\*"), "<em>$1</em>")
        s = s.replace(Regex("~~([^~]+)~~"), "<del>$1</del>")
        s = s.replace(Regex("\\[([^\\]]+)]\\((https?://[^)\\s]+)\\)"), "<a href=\"$2\">$1</a>")
        return s
    }
}
