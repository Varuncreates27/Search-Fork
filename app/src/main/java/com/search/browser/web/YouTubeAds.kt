package com.search.browser.web

/**
 * Exact port of Search-iOS YouTubeAds.swift:
 * 1) Page-world script: strips adPlacements/adSlots/playerAds/adBreakHeartbeatParams from
 *    JSON.parse, Response.prototype.json, ytInitialPlayerResponse, ytInitialData;
 *    stands in for ad-status beacons with 200 OK; prevents bkaEnforcementMessageViewModel wall;
 *    restarts stalled 0:00 watch videos via loadVideoById.
 * 2) Fallback skipper script: mutes and plays at 16x while `.html5-video-player.ad-showing`.
 */
object YouTubeAds {
    val hosts = setOf(
        "youtube.com", "www.youtube.com", "m.youtube.com",
        "music.youtube.com", "youtube-nocookie.com", "www.youtube-nocookie.com"
    )

    fun isYouTubeHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        return host.lowercase() in hosts
    }

    private const val HOST_ARRAY_JS =
        """["youtube.com","www.youtube.com","m.youtube.com","music.youtube.com","youtube-nocookie.com","www.youtube-nocookie.com"]"""

    private const val STAND_IN_PATTERN =
        """/^https?:\/\/(?:googleads\.g\.doubleclick\.net\/pagead\/id|(?:[^\/]+\.)?youtube\.com(?:\/api\/stats\/ads|\/pagead\/|\/ptracking|\/api\/stats\/qoe\?.*adformat=))/"""

    val PAGE_SCRIPT: String = """
(function () {
  'use strict';
  if ($HOST_ARRAY_JS.indexOf(location.hostname) < 0) return;
  if (window.__searchYtPage) return;
  window.__searchYtPage = true;
  var apply = Reflect.apply, owns = Object.prototype.hasOwnProperty,
      define = Object.defineProperty, isArray = Array.isArray;
  var ads = ['adPlacements', 'adSlots', 'playerAds', 'adBreakHeartbeatParams'];
  var marks = ['responseContext', 'playabilityStatus', 'streamingData', 'videoDetails'];
  function plain(o) { return o !== null && typeof o === 'object' && !isArray(o); }
  function youtubes(o) {
    for (var i = 0; i < marks.length; i++) if (apply(owns, o, [marks[i]])) return true;
    return false;
  }
  function strip(o) {
    if (!plain(o) || !youtubes(o)) return false;
    var cut = false;
    for (var i = 0; i < ads.length; i++) if (apply(owns, o, [ads[i]])) { delete o[ads[i]]; cut = true; }
    return cut;
  }
  var wall = 'bkaEnforcementMessageViewModel';
  function walled(v) {
    return plain(v) && plain(v.errorScreen) && apply(owns, v.errorScreen, ['enforcementMessageViewModel']);
  }
  function hold(o) {
    var aux = o.auxiliaryUi, shown = plain(aux) && plain(aux.messageRenderers) && aux.messageRenderers;
    if (!shown || !apply(owns, shown, [wall]) || !apply(owns, o, ['playabilityStatus'])) return;
    var status = o.playabilityStatus, details = o.videoDetails, refused = false;
    define(o, 'playabilityStatus', {
      get: function () { return status; },
      set: function (v) { if (walled(v)) refused = true; else status = v; },
      enumerable: true, configurable: true
    });
    define(o, 'videoDetails', {
      get: function () { return details; },
      set: function (v) { if (v !== undefined || !refused) details = v; },
      enumerable: true, configurable: true
    });
  }
  function one(o) {
    if (!plain(o)) return;
    strip(o);
    if (youtubes(o)) hold(o);
    if (apply(owns, o, ['playerResponse']) && plain(o.playerResponse)) {
      strip(o.playerResponse);
      if (youtubes(o.playerResponse)) hold(o.playerResponse);
    }
  }
  function prune(value) {
    try {
      if (isArray(value)) {
        for (var i = 0; i < value.length && i < 8; i++) one(value[i]);
      } else {
        one(value);
      }
    } catch (e) {}
    return value;
  }
  try {
    var parse = JSON.parse;
    if (typeof parse === 'function') {
      define(JSON, 'parse', {
        value: ({ parse(text, reviver) { return prune(apply(parse, JSON, arguments)); } }).parse,
        writable: true, enumerable: false, configurable: true
      });
    }
  } catch (e) {}
  try {
    var json = typeof Response === 'function' && Response.prototype.json;
    var then = Promise.prototype.then;
    if (typeof json === 'function') {
      define(Response.prototype, 'json', {
        value: ({ json() { return apply(then, apply(json, this, []), [prune]); } }).json,
        writable: true, enumerable: true, configurable: true
      });
    }
  } catch (e) {}
  var tested = $STAND_IN_PATTERN;
  function answered(u) {
    try { return tested.test(String(new URL(u, location.href))); } catch (e) { return false; }
  }
  try {
    var fetch = window.fetch;
    if (typeof fetch === 'function') {
      window.fetch = ({ fetch(input, init) {
        var u = typeof input === 'string' || input instanceof URL ? input : input && input.url;
        if (u && answered(u)) return Promise.resolve(new Response('', { status: 200, statusText: 'OK' }));
        return apply(fetch, this, arguments);
      } }).fetch;
    }
  } catch (e) {}
  try {
    var X = XMLHttpRequest.prototype, open = X.open, send = X.send, asked = new WeakMap();
    X.open = ({ open(method, u) {
      if (answered(u)) asked.set(this, String(new URL(u, location.href))); else asked.delete(this);
      return apply(open, this, arguments);
    } }).open;
    X.send = ({ send() {
      var u = asked.get(this);
      if (!u) return apply(send, this, arguments);
      var request = this;
      define(request, 'readyState', { value: 4 });
      define(request, 'status', { value: 200 });
      define(request, 'statusText', { value: 'OK' });
      define(request, 'responseText', { value: '' });
      define(request, 'response', { value: '' });
      define(request, 'responseURL', { value: u });
      setTimeout(function () {
        request.dispatchEvent(new Event('readystatechange'));
        request.dispatchEvent(new ProgressEvent('load'));
        request.dispatchEvent(new ProgressEvent('loadend'));
      }, 0);
    } }).send;
  } catch (e) {}
  try {
    var beacon = navigator.sendBeacon;
    if (typeof beacon === 'function') {
      navigator.sendBeacon = ({ sendBeacon(u) {
        return answered(u) ? true : apply(beacon, this, arguments);
      } }).sendBeacon;
    }
  } catch (e) {}
  var cutFirst = false;
  ['ytInitialPlayerResponse', 'ytInitialData'].forEach(function (name) {
    try {
      if (apply(owns, window, [name])) {
        if (name === 'ytInitialPlayerResponse' && strip(window[name])) cutFirst = true;
        prune(window[name]);
        return;
      }
      var held;
      define(window, name, {
        get: function () { return held; },
        set: function (value) {
          if (name === 'ytInitialPlayerResponse') {
            try { if (strip(value)) cutFirst = true; } catch (e) {}
          }
          held = prune(value);
        },
        enumerable: true, configurable: true
      });
    } catch (e) {}
  });
  function seconds(t) {
    if (!t) return 0;
    if (/^\d+$/.test(t)) return +t;
    var m = /^(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?$/.exec(t);
    return m ? (+(m[1] || 0)) * 3600 + (+(m[2] || 0)) * 60 + (+(m[3] || 0)) : 0;
  }
  try {
    document.addEventListener('DOMContentLoaded', function () {
      try {
        if (!cutFirst || location.pathname !== '/watch' || location.hostname.indexOf('music.') === 0) return;
        var query = new URLSearchParams(location.search), id = query.get('v');
        if (!id || query.get('list')) return;
        var at = seconds(query.get('t') || query.get('start')), href = location.href;
        var until = Date.now() + 10000;
        (function look() {
          if (location.href !== href || Date.now() > until) return;
          var player = document.getElementById('movie_player');
          if (player && typeof player.loadVideoById === 'function') {
            var video = player.querySelector('video');
            if (video && !video.paused && video.currentTime > 0) return;
            try { player.loadVideoById(id, at); } catch (e) {}
            return;
          }
          setTimeout(look, 100);
        })();
      } catch (e) {}
    }, { once: true });
  } catch (e) {}
})();
    """.trimIndent()

    val SKIPPER_SCRIPT: String = """
(function () {
  'use strict';
  if ($HOST_ARRAY_JS.indexOf(location.hostname) < 0) return;
  if (window.__searchYtSkipper) return;
  window.__searchYtSkipper = true;
  var held = new WeakMap();
  function look(event) {
    var video = event.target;
    if (!(video instanceof HTMLVideoElement)) return;
    var player = video.closest('.html5-video-player');
    var ad = !!player && player.classList.contains('ad-showing');
    var was = held.get(video);
    try {
      if (ad) {
        if (!was) {
          was = { muted: video.muted, rate: video.playbackRate };
          held.set(video, was);
          video.muted = true;
        }
        if (video.playbackRate !== 16) video.playbackRate = 16;
        var skipBtn = document.querySelector('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button');
        if (skipBtn) skipBtn.click();
      } else if (was) {
        held.delete(video);
        video.playbackRate = was.rate;
        video.muted = was.muted;
      }
    } catch (e) {}
  }
  ['playing', 'timeupdate', 'durationchange', 'emptied'].forEach(function (type) {
    document.addEventListener(type, look, true);
  });
})();
    """.trimIndent()
}
