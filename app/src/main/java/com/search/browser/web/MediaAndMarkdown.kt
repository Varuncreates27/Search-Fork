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
    /** Universal helper inside page JS to collect all <video>/<audio> elements (including open Shadow DOM). */
    private const val FIND_MEDIA_JS = """
        function __findMedia() {
          var out = [];
          function walk(root) {
            if (!root || !root.querySelectorAll) return;
            var list = root.querySelectorAll('video, audio');
            for (var i = 0; i < list.length; i++) {
              if (list[i].isConnected) out.push(list[i]);
            }
            var all = root.querySelectorAll('*');
            for (var j = 0; j < all.length; j++) {
              if (all[j].shadowRoot) walk(all[j].shadowRoot);
            }
          }
          walk(document);
          return out;
        }
        function __findPrimaryMedia() {
          var ytVid = document.querySelector('#movie_player video');
          if (ytVid && ytVid.isConnected) return ytVid;
          var els = __findMedia();
          if (!els.length) return null;
          var active = els.find(function(e){ return !e.paused && !e.ended && (e.readyState >= 1 || e.currentTime > 0); });
          if (active) return active;
          var progressed = els.filter(function(e){ return e.currentTime > 0 && !e.ended; });
          if (progressed.length) {
            progressed.sort(function(a, b){ return (b.duration || 0) - (a.duration || 0); });
            return progressed[0];
          }
          var ready = els.filter(function(e){ return e.readyState > 0; });
          if (ready.length) {
            ready.sort(function(a, b){ return (b.duration || 0) - (a.duration || 0); });
            return ready[0];
          }
          return els[0];
        }
    """

    /**
     * Document-start Background Audio & Visibility Guard.
     * Installed via WebViewCompat.addDocumentStartJavaScript BEFORE any site scripts run
     * so YouTube / YouTube Music / Spotify / SoundCloud never register visibility-hide pauses
     * and cannot force-pause playback during tab switch or screen lock.
     */
    const val BACKGROUND_PLAY_DOC_START_SCRIPT = """
        (function () {
          if (window.__searchBgDocStart) return;
          window.__searchBgDocStart = true;
          if (typeof window.__searchBgAudioOn === 'undefined') window.__searchBgAudioOn = true;

          try {
            var origHidden = Object.getOwnPropertyDescriptor(Document.prototype, 'hidden');
            var origVis = Object.getOwnPropertyDescriptor(Document.prototype, 'visibilityState');
            var origWebkitHidden = Object.getOwnPropertyDescriptor(Document.prototype, 'webkitHidden');
            var origWebkitVis = Object.getOwnPropertyDescriptor(Document.prototype, 'webkitVisibilityState');

            Object.defineProperty(Document.prototype, 'hidden', {
              configurable: true,
              get: function () {
                if (window.__searchBgAudioOn) return false;
                return origHidden && origHidden.get ? origHidden.get.call(this) : false;
              }
            });
            Object.defineProperty(Document.prototype, 'visibilityState', {
              configurable: true,
              get: function () {
                if (window.__searchBgAudioOn) return 'visible';
                return origVis && origVis.get ? origVis.get.call(this) : 'visible';
              }
            });
            if (origWebkitHidden) {
              Object.defineProperty(Document.prototype, 'webkitHidden', {
                configurable: true,
                get: function () {
                  if (window.__searchBgAudioOn) return false;
                  return origWebkitHidden.get ? origWebkitHidden.get.call(this) : false;
                }
              });
            }
            if (origWebkitVis) {
              Object.defineProperty(Document.prototype, 'webkitVisibilityState', {
                configurable: true,
                get: function () {
                  if (window.__searchBgAudioOn) return 'visible';
                  return origWebkitVis.get ? origWebkitVis.get.call(this) : 'visible';
                }
              });
            }
          } catch (_) {}

          // Block sites from registering visibility/pagehide/freeze pause listeners while BG audio is on
          var blockedEvents = { visibilitychange: 1, webkitvisibilitychange: 1, pagehide: 1, freeze: 1 };
          function wrapAddEventListener(proto) {
            if (!proto || !proto.addEventListener) return;
            var origAdd = proto.addEventListener;
            proto.addEventListener = function (type, listener, options) {
              if (blockedEvents[type] && typeof listener === 'function') {
                var wrapped = function (ev) {
                  if (window.__searchBgAudioOn) return;
                  return listener.apply(this, arguments);
                };
                return origAdd.call(this, type, wrapped, options);
              }
              return origAdd.call(this, type, listener, options);
            };
          }
          try { wrapAddEventListener(Document.prototype); } catch (_) {}
          try { wrapAddEventListener(Window.prototype); } catch (_) {}

          // Smart Auto-Resume Watchdog: defeats site-forced pauses during tab-switch / screen-lock
          document.addEventListener('pause', function (ev) {
            var el = ev.target;
            if (!el || (el.tagName !== 'VIDEO' && el.tagName !== 'AUDIO')) return;
            if (!window.__searchBgAudioOn || window.__searchUserPaused) return;
            if (window.__searchBgAutoResumeUntil && Date.now() < window.__searchBgAutoResumeUntil && !el.ended) {
              setTimeout(function () {
                if (window.__searchBgAudioOn && !window.__searchUserPaused && el.paused && !el.ended && el.isConnected) {
                  try {
                    var p = el.play();
                    if (p && p.catch) p.catch(function () {});
                  } catch (_) {}
                }
              }, 120);
            }
          }, true);
        })();
    """

    val OBSERVER_SCRIPT = """
        (function() {
          $FIND_MEDIA_JS
          function isRealPlayingVideo(e) {
            if (!e || e.tagName !== 'VIDEO' || !e.isConnected) return false;
            if (e.paused || e.ended || (e.readyState < 1 && !(e.currentTime > 0))) return false;
            if (window.__searchAudioOnly) return e.videoWidth > 0 || e.readyState >= 1;
            if (!(e.videoWidth > 0 && e.videoHeight > 0)) return false;
            try {
              var cs = getComputedStyle(e);
              if (cs.display === 'none' || cs.visibility === 'hidden' || parseFloat(cs.opacity) < 0.05) return false;
              var r = e.getBoundingClientRect();
              if (r.width < 120 || r.height < 70) return false;
            } catch (_) { return false; }
            return true;
          }
          function emit(playing, hasVideo) {
            var key = (playing ? '1' : '0') + (hasVideo ? '1' : '0');
            if (window.__searchLastMediaKey !== key) {
              window.__searchLastMediaKey = key;
              if (window.SearchMedia && window.SearchMedia.onMediaState) {
                window.SearchMedia.onMediaState(playing, hasVideo);
              }
            }
          }
          function ensurePoll(active) {
            if (active && !window.__searchMediaPoll) {
              window.__searchMediaPoll = setInterval(report, 1500);
            } else if (!active && window.__searchMediaPoll) {
              clearInterval(window.__searchMediaPoll);
              window.__searchMediaPoll = null;
            }
          }
          function report() {
            var playing = false;
            var hasVideo = false;
            var els = __findMedia();
            for (var i = 0; i < els.length; i++) {
              var e = els[i];
              if (!e.paused && !e.ended && (e.readyState >= 1 || e.currentTime > 0)) {
                if (!e.muted) playing = true;
                if (isRealPlayingVideo(e)) {
                  hasVideo = true;
                  playing = true;
                }
              }
            }
            ensurePoll(playing);
            if (playing) {
              window.__searchUserPaused = false;
              if (window.__searchPauseDebounce) {
                clearTimeout(window.__searchPauseDebounce);
                window.__searchPauseDebounce = null;
              }
              emit(true, hasVideo);
            } else if (window.__searchUserPaused) {
              if (window.__searchPauseDebounce) {
                clearTimeout(window.__searchPauseDebounce);
                window.__searchPauseDebounce = null;
              }
              emit(false, false);
            } else if (window.__searchLastMediaKey && window.__searchLastMediaKey.charAt(0) === '1') {
              // Debounce transient buffering / quality-switch pauses (2000ms) so What's Playing stays rock-solid
              if (!window.__searchPauseDebounce) {
                window.__searchPauseDebounce = setTimeout(function() {
                  window.__searchPauseDebounce = null;
                  var still = false;
                  var stillVid = false;
                  var cur = __findMedia();
                  for (var j = 0; j < cur.length; j++) {
                    var m = cur[j];
                    if (!m.paused && !m.ended && (m.readyState >= 1 || m.currentTime > 0)) {
                      if (!m.muted) still = true;
                      if (isRealPlayingVideo(m)) { stillVid = true; still = true; }
                    }
                  }
                  ensurePoll(still);
                  emit(still, stillVid);
                }, 2000);
              }
            } else {
              emit(false, false);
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
          }
          report();
        })();
    """.trimIndent()

    /**
     * Enables/disables background play guard at runtime and arms the auto-resume watchdog
     * whenever moving a playing tab into the background or locking the screen.
     */
    fun backgroundPlayScript(enabled: Boolean, armAutoResume: Boolean = false): String = """
        $BACKGROUND_PLAY_DOC_START_SCRIPT
        (function () {
          window.__searchBgAudioOn = ${if (enabled) "true" else "false"};
          ${if (armAutoResume && enabled) "window.__searchBgAutoResumeUntil = Date.now() + 4500;" else ""}
        })();
    """.trimIndent()

    /**
     * Audio-Only Low-Bandwidth Mode for background tabs under "What's Playing":
     * Drops YouTube video tier to lowest bitrate ('tiny' / 144p) while keeping crisp Opus/AAC audio,
     * disables optional videoTracks if exposed, and pauses background CSS animations without collapsing
     * the <video> layout (which would otherwise trigger player pauses or drop media detection).
     */
    fun audioOnlyModeScript(active: Boolean): String = if (active) {
        """
        (function () {
          window.__searchAudioOnly = true;
          window.__searchBgAutoResumeUntil = Date.now() + 4500;
          var s = document.getElementById('__search-audio-only');
          if (!s) {
            s = document.createElement('style');
            s.id = '__search-audio-only';
            (document.head || document.documentElement).appendChild(s);
          }
          s.textContent = '*,*::before,*::after{animation-play-state:paused !important;transition:none !important;}';
          try {
            var yt = document.getElementById('movie_player');
            if (yt) {
              if (!window.__searchPrevYtQ && typeof yt.getPlaybackQuality === 'function') {
                window.__searchPrevYtQ = yt.getPlaybackQuality();
              }
              if (typeof yt.setPlaybackQualityRange === 'function') {
                yt.setPlaybackQualityRange('tiny', 'tiny');
              } else if (typeof yt.setPlaybackQuality === 'function') {
                yt.setPlaybackQuality('tiny');
              }
            }
          } catch (_) {}
          try {
            $FIND_MEDIA_JS
            __findMedia().forEach(function(e) {
              if (e.tagName === 'VIDEO' && e.videoTracks && e.videoTracks.length > 0) {
                for (var i = 0; i < e.videoTracks.length; i++) e.videoTracks[i].selected = false;
              }
              if (!window.__searchUserPaused && e.paused && !e.ended && e.currentTime > 0) {
                var p = e.play();
                if (p && p.catch) p.catch(function(){});
              }
            });
          } catch (_) {}
        })();
        """.trimIndent()
    } else {
        """
        (function () {
          if (!window.__searchAudioOnly) return;
          window.__searchAudioOnly = false;
          var s = document.getElementById('__search-audio-only');
          if (s) s.remove();
          try {
            var yt = document.getElementById('movie_player');
            if (yt) {
              var prev = window.__searchPrevYtQ || 'auto';
              window.__searchPrevYtQ = null;
              if (typeof yt.setPlaybackQualityRange === 'function') {
                yt.setPlaybackQualityRange('default');
              } else if (typeof yt.setPlaybackQuality === 'function') {
                yt.setPlaybackQuality(prev);
              }
            }
          } catch (_) {}
          try {
            $FIND_MEDIA_JS
            __findMedia().forEach(function(e) {
              if (e.tagName === 'VIDEO' && e.videoTracks && e.videoTracks.length > 0) {
                e.videoTracks[0].selected = true;
              }
            });
          } catch (_) {}
        })();
        """.trimIndent()
    }

    fun seekScript(deltaSec: Int): String = """
        (function () {
          $FIND_MEDIA_JS
          var els = __findMedia();
          var v = els.find(function (e) { return e.readyState > 1 && !e.paused; })
            || els.find(function (e) { return e.readyState > 0 && e.currentTime > 0; })
            || els[0];
          if (!v) return;
          var next = Math.max(0, (v.currentTime || 0) + ($deltaSec));
          if (isFinite(v.duration) && v.duration > 0) next = Math.min(v.duration, next);
          v.currentTime = next;
        })();
    """.trimIndent()

    fun setPlaybackRateScript(rate: Float): String = """
        (function () {
          $FIND_MEDIA_JS
          var r = $rate;
          window.__searchVideoRate = r;
          __findMedia().forEach(function(e) {
            try { e.playbackRate = r; } catch(_) {}
          });
          if (!window.__searchRateHooked) {
            window.__searchRateHooked = true;
            document.addEventListener('playing', function(ev) {
              var t = ev.target;
              if (t && (t.tagName === 'VIDEO' || t.tagName === 'AUDIO') && window.__searchVideoRate) {
                try { t.playbackRate = window.__searchVideoRate; } catch(_) {}
              }
            }, true);
          }
        })();
    """.trimIndent()

    val TOGGLE_MUTE_SCRIPT = """
        (function () {
          $FIND_MEDIA_JS
          var els = __findMedia().filter(function(e){ return e.readyState > 0; });
          var active = els.find(function(e){ return !e.paused; }) || els[0];
          if (!active) return false;
          var next = !active.muted;
          els.forEach(function(e){ try { e.muted = next; } catch(_) {} });
          return next;
        })();
    """.trimIndent()

    val FULLSCREEN_VIDEO_SCRIPT = """
        (function () {
          $FIND_MEDIA_JS
          var vids = __findMedia().filter(function(e){ return e.tagName === 'VIDEO'; });
          var v = vids.find(function(e){ return !e.paused && e.readyState >= 2; })
            || vids.find(function(e){ return e.videoWidth > 0; }) || vids[0];
          if (!v) return;
          try {
            if (document.fullscreenElement) {
              document.exitFullscreen();
            } else if (v.requestFullscreen) {
              v.requestFullscreen();
            } else if (v.webkitEnterFullscreen) {
              v.webkitEnterFullscreen();
            }
          } catch (_) {}
        })();
    """.trimIndent()

    val TOGGLE_PLAY_SCRIPT = """
        (function () {
          $FIND_MEDIA_JS
          var active = __findPrimaryMedia();
          if (!active) return false;
          var yt = document.getElementById('movie_player');
          if (active.paused) {
            window.__searchUserPaused = false;
            window.__searchBgAutoResumeUntil = Date.now() + 4500;
            try { if (yt && typeof yt.playVideo === 'function') yt.playVideo(); } catch(_) {}
            var p = active.play();
            if (p && p.catch) p.catch(function(){});
            return true;
          } else {
            window.__searchUserPaused = true;
            window.__searchBgAutoResumeUntil = 0;
            try { if (yt && typeof yt.pauseVideo === 'function') yt.pauseVideo(); } catch(_) {}
            __findMedia().forEach(function(e){ try { e.pause(); } catch(_) {} });
            return false;
          }
        })();
    """.trimIndent()

    /** Hard pause: stops YouTube player API + all Light/Shadow DOM media and disarms auto-resume. */
    val STILL_SCRIPT = """
        (function () {
          $FIND_MEDIA_JS
          window.__searchUserPaused = true;
          window.__searchBgAutoResumeUntil = 0;
          if (window.__searchPauseDebounce) {
            clearTimeout(window.__searchPauseDebounce);
            window.__searchPauseDebounce = null;
          }
          try {
            var yt = document.getElementById('movie_player');
            if (yt && typeof yt.pauseVideo === 'function') yt.pauseVideo();
          } catch (_) {}
          var held = [];
          __findMedia().forEach(function (el) {
            if (!el.paused) held.push(el);
            try { el.pause(); } catch (_) {}
          });
          window.__officeStilled = held;
          window.__searchLastMediaKey = '00';
          return held.length;
        })();
    """.trimIndent()

    /** Hard play: resumes YouTube player API + primary media element cleanly (never picks preview clips). */
    val AGAIN_SCRIPT = """
        (function () {
          $FIND_MEDIA_JS
          window.__searchUserPaused = false;
          window.__searchBgAutoResumeUntil = Date.now() + 4500;
          if (window.__searchPauseDebounce) {
            clearTimeout(window.__searchPauseDebounce);
            window.__searchPauseDebounce = null;
          }
          var started = false;
          try {
            var yt = document.getElementById('movie_player');
            if (yt && typeof yt.playVideo === 'function') {
              yt.playVideo();
              started = true;
            }
          } catch (_) {}
          var primary = __findPrimaryMedia();
          if (primary) {
            try {
              var played = primary.play();
              if (played && played.catch) played.catch(function () {});
              started = true;
            } catch (_) {}
          }
          window.__officeStilled = null;
          return started ? 1 : 0;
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
