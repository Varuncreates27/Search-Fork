package com.search.browser.web

/**
 * Book Session extractor & renderer:
 * - Centered bold editorial Headline at top
 * - Left-aligned Mono Bold subheadings (h2/h3)
 * - Right-floated compact illustrations like a printed book
 * - Configurable typography (Serif / Sans / Mono) + Paper / Sepia / True AMOLED Black night mode
 * - Interactive 4-tint Live Highlights (persisted in DOM for offline saving + Markdown export)
 */
object Reader {

    fun bookStyleScript(font: String, tint: String, amoled: Boolean): String = """
        (function(){
          var root = document.getElementById('office-reader');
          if (!root) return;
          document.documentElement.setAttribute('data-book-font', '$font');
          document.documentElement.setAttribute('data-book-tint', '${if (amoled) "amoled" else tint}');
        })();
    """.trimIndent()

    const val EXPORT_HIGHLIGHTS_SCRIPT: String = """
        (function(){
          var marks = document.querySelectorAll('#office-reader mark.sb-hl');
          var out = [];
          for (var i = 0; i < marks.length; i++) {
            var t = (marks[i].textContent || '').trim();
            if (t) out.push(t);
          }
          return JSON.stringify(out);
        })();
    """

    val SCRIPT: String = """
(function () {
  function letters(el) {
    var total = 0, paragraphs = el.querySelectorAll('p, pre, blockquote');
    for (var i = 0; i < paragraphs.length; i++) {
      var n = (paragraphs[i].textContent || '').trim().length;
      if (n >= 40) total += n;
    }
    return total;
  }

  function best() {
    var all = letters(document.body);
    if (all < 400) return null;
    var here = document.body;
    for (;;) {
      var next = null;
      for (var c = 0; c < here.children.length; c++) {
        var child = here.children[c];
        if (letters(child) >= all * 0.75) { next = child; break; }
      }
      if (!next) return here;
      here = next;
    }
  }

  var article = best();
  if (!article) return 'none';

  var late = ['data-src', 'data-original', 'data-lazy-src', 'data-lazy',
              'data-full-src', 'data-hi-res-src', 'data-image', 'data-echo'];
  var pictures = article.querySelectorAll('img');
  for (var i = 0; i < pictures.length; i++) {
    var picture = pictures[i];
    picture.setAttribute('loading', 'eager');
    var drawn = picture.getBoundingClientRect().width;
    if ((drawn > 0 && drawn <= 64) || (picture.naturalWidth > 2 && picture.naturalWidth <= 64)) {
      picture.setAttribute('data-office-small', '1');
    }
    var real = picture.currentSrc || picture.getAttribute('src') || '';
    if (!real || real.indexOf('data:image') === 0 || picture.naturalWidth <= 2) {
      for (var k = 0; k < late.length; k++) {
        var kept = picture.getAttribute(late[k]);
        if (kept) { real = kept; break; }
      }
    }
    if (real) picture.setAttribute('src', real);
    var lateSet = picture.getAttribute('data-srcset');
    if (lateSet && !picture.getAttribute('srcset')) {
      picture.setAttribute('srcset', lateSet);
    }
  }

  var heading = document.querySelector('h1');
  var title = (heading && heading.innerText.trim()) || document.title;

  var sheet = document.createElement('style');
  sheet.id = 'search-book-sheet';
  sheet.textContent = [
    ':root{--bk-bg:#fbf9f4;--bk-fg:#1a1916;--bk-muted:#7a7469;--bk-rule:#e4ded2;--bk-code:#f1ece2;--bk-font:ui-serif,Georgia,"Times New Roman",serif}',
    ':root[data-book-font="sans"]{--bk-font:system-ui,-apple-system,"Segoe UI",Roboto,sans-serif}',
    ':root[data-book-font="mono"]{--bk-font:ui-monospace,"SF Mono",Menlo,Consolas,monospace}',
    ':root[data-book-tint="paper"]{--bk-bg:#fbf9f4;--bk-fg:#1a1916;--bk-muted:#7a7469;--bk-rule:#e4ded2;--bk-code:#f1ece2}',
    ':root[data-book-tint="sepia"]{--bk-bg:#f4ebd9;--bk-fg:#332617;--bk-muted:#7c674c;--bk-rule:#decfa9;--bk-code:#eadcc2}',
    ':root[data-book-tint="amoled"]{--bk-bg:#000000;--bk-fg:#f5f5f5;--bk-muted:#9a9a9a;--bk-rule:#222222;--bk-code:#141414}',
    '@media (prefers-color-scheme: dark){:root:not([data-book-tint]){--bk-bg:#161616;--bk-fg:#eceae4;--bk-muted:#949088;--bk-rule:#2d2c29;--bk-code:#232220}}',
    'html,body{background:var(--bk-bg) !important;color:var(--bk-fg) !important;margin:0 !important;padding:0 !important;transition:background .2s ease,color .2s ease}',
    '#office-reader{max-width:39em;margin:0 auto;padding:54px 22px 150px;',
    'font-family:var(--bk-font);font-size:18.5px;line-height:1.72;color:var(--bk-fg);',
    '-webkit-text-size-adjust:100%;text-align:left}',
    // Centered bold editorial book headline at top
    '#office-reader h1{font-family:ui-serif,Georgia,"Times New Roman",serif;font-weight:700;font-size:30px;line-height:1.22;',
    'text-align:center;margin:0 auto 10px;letter-spacing:-0.015em;color:var(--bk-fg);clear:both}',
    '#office-reader .office-from{font:600 11px/1.2 ui-monospace,"SF Mono",Menlo,monospace;color:var(--bk-muted);',
    'text-align:center;margin:0 auto 30px;padding-bottom:18px;border-bottom:1px solid var(--bk-rule);',
    'text-transform:uppercase;letter-spacing:.12em;max-width:18em}',
    // Left-aligned Mono Bold subheadings like a technical / editorial book
    '#office-reader h2,#office-reader h3,#office-reader h4{font-family:ui-monospace,"SF Mono",Menlo,Consolas,monospace;',
    'font-weight:700;text-align:left;color:var(--bk-fg);clear:both;letter-spacing:-0.01em}',
    '#office-reader h2{font-size:18px;line-height:1.35;margin:2.1em 0 .65em}',
    '#office-reader h3,#office-reader h4{font-size:15.5px;line-height:1.35;margin:1.7em 0 .5em}',
    '#office-reader p{margin:0 0 1.25em;text-indent:0}',
    '#office-reader p+p{text-indent:1.2em}',
    '#office-reader section,#office-reader [hidden]{display:block !important}',
    // Right-aligned compact book illustrations
    '#office-reader figure{float:right;width:40%;max-width:210px;margin:0.3em 0 1em 1.25em;padding:0;clear:right}',
    '#office-reader img{float:right;width:40%;max-width:210px;height:auto;border-radius:8px;',
    'margin:0.3em 0 1em 1.25em;display:block;box-shadow:0 4px 14px rgba(0,0,0,.10)}',
    '#office-reader figure img{float:none;width:100%;max-width:100%;margin:0}',
    '#office-reader figcaption{font:400 11.5px/1.4 system-ui,sans-serif;color:var(--bk-muted);margin-top:.45em;text-align:right}',
    '#office-reader video,#office-reader iframe{max-width:100%;height:auto;border-radius:8px;margin:1.5em 0;display:block;clear:both}',
    '#office-reader iframe{width:100%;aspect-ratio:16/9;height:auto;border:0}',
    '#office-reader a{color:var(--bk-fg);text-underline-offset:3px;text-decoration-color:var(--bk-muted)}',
    '#office-reader pre,#office-reader code{font-family:ui-monospace,"SF Mono",Menlo,monospace;font-size:13.5px}',
    '#office-reader pre{background:var(--bk-code);padding:14px;border-radius:10px;overflow:auto;clear:both}',
    '#office-reader blockquote{margin:1.5em 0;padding-left:1.15em;border-left:2.5px solid var(--bk-rule);color:var(--bk-muted);font-style:italic;clear:both}',
    '#office-reader mark.sb-hl{border-radius:3px;padding:0 2px;color:inherit}',
    '#office-reader mark.sb-hl[data-c="amber"]{background:rgba(245,184,65,.34)}',
    '#office-reader mark.sb-hl[data-c="sage"]{background:rgba(82,183,136,.30)}',
    '#office-reader mark.sb-hl[data-c="lavender"]{background:rgba(155,135,245,.30)}',
    '#office-reader mark.sb-hl[data-c="rose"]{background:rgba(235,105,135,.28)}',
    '#sb-hl-bar{position:fixed;z-index:2147483647;display:none;align-items:center;gap:8px;',
    'padding:7px 11px;border-radius:999px;background:rgba(24,24,27,.92);color:#fff;',
    'box-shadow:0 10px 28px rgba(0,0,0,.28);backdrop-filter:blur(12px)}',
    '#sb-hl-bar button{width:22px;height:22px;border-radius:50%;border:1.5px solid rgba(255,255,255,.55);cursor:pointer;padding:0}',
    '#office-reader table,#office-reader thead,#office-reader tbody,#office-reader tr,',
    '#office-reader th,#office-reader td,#office-reader div,#office-reader span,',
    '#office-reader section,#office-reader aside,#office-reader caption,#office-reader li',
    '{background-color:transparent !important;color:inherit !important;border-color:var(--bk-rule) !important}'
  ].join('');

  var wrap = document.createElement('div');
  wrap.id = 'office-reader';
  wrap.innerHTML = article.innerHTML;

  var clutter = wrap.querySelectorAll(
    'script,style,noscript,form,nav,aside,footer,button,input,select,textarea,' +
    '[role="complementary"],[role="navigation"],[role="banner"],[aria-hidden="true"]'
  );
  for (var c = 0; c < clutter.length; c++) clutter[c].remove();

  var players = /youtube|youtu\.be|vimeo|dailymotion|loom\.com|streamable|wistia|ted\.com/i;
  var frames = wrap.querySelectorAll('iframe');
  for (var f = 0; f < frames.length; f++) {
    var where = frames[f].getAttribute('src') || frames[f].getAttribute('data-src') || '';
    if (players.test(where)) {
      frames[f].setAttribute('src', where);
      frames[f].removeAttribute('height');
      frames[f].removeAttribute('width');
    } else {
      frames[f].remove();
    }
  }

  var aside = /share|social|follow|newsletter|subscribe|signup|promo|related|recirc|advert|sponsor|outbrain|taboola|comment|toolbar|breadcrumb|sticky|header-bar|site-header|masthead|tags?-list|author-bio|google-news|preferred-source/i;
  var named = wrap.querySelectorAll('[class],[id],[data-testid]');
  for (var n = named.length - 1; n >= 0; n--) {
    var el = named[n];
    if (!el.isConnected) continue;
    var name = (el.getAttribute('class') || '') + ' ' + (el.id || '') + ' ' + (el.getAttribute('data-testid') || '');
    if (aside.test(name) && letters(el) < 200) el.remove();
  }

  var tucked = wrap.querySelectorAll('[style]');
  for (var u = tucked.length - 1; u >= 0; u--) {
    var how = (tucked[u].getAttribute('style') || '').replace(/\s/g, '');
    if (/display:none|visibility:hidden/i.test(how) && letters(tucked[u]) < 200) tucked[u].remove();
  }

  var links = wrap.querySelectorAll('a');
  for (var q = 0; q < links.length; q++) {
    var said = (links[q].textContent || '').trim();
    var to = links[q].getAttribute('href') || '';
    if (/^skip to/i.test(said) || /google\.com\/(preferences|search\?.*source)|news\.google|share|intent\/tweet|facebook\.com\/sharer/i.test(to)) {
      links[q].remove();
    }
  }

  var small = wrap.querySelectorAll('img[data-office-small]');
  for (var z = 0; z < small.length; z++) small[z].remove();

  var dressed = wrap.querySelectorAll('[role="button"],svg');
  for (var b = 0; b < dressed.length; b++) dressed[b].remove();

  var own = wrap.querySelectorAll('h1');
  for (var h = 0; h < own.length; h++) {
    if ((own[h].textContent || '').trim() === title.trim()) own[h].remove();
  }

  var looks = wrap.querySelectorAll('[class],[style],[id]');
  for (var l = 0; l < looks.length; l++) {
    looks[l].removeAttribute('class');
    looks[l].removeAttribute('style');
    looks[l].removeAttribute('id');
  }

  var kept = wrap.querySelectorAll('img');
  for (var g = 0; g < kept.length; g++) {
    var src = kept[g].getAttribute('src') || '';
    if (!src || src.indexOf('data:image') === 0) kept[g].remove();
  }

  var top = document.createElement('h1');
  top.textContent = title;
  var from = document.createElement('p');
  from.className = 'office-from';
  from.textContent = location.host.replace(/^www\./, '');

  document.body.innerHTML = '';
  var theirs = document.querySelectorAll('link[rel~="stylesheet"],style');
  for (var t = 0; t < theirs.length; t++) theirs[t].remove();
  document.body.removeAttribute('class');
  document.body.removeAttribute('style');
  document.documentElement.removeAttribute('class');
  document.documentElement.removeAttribute('style');
  document.head.appendChild(sheet);
  wrap.insertBefore(from, wrap.firstChild);
  wrap.insertBefore(top, wrap.firstChild);
  document.body.appendChild(wrap);

  // Interactive 4-tint Live Highlights toolbar inside Book Session
  var bar = document.createElement('div');
  bar.id = 'sb-hl-bar';
  var colors = [
    ['amber', '#f5b841'],
    ['sage', '#52b788'],
    ['lavender', '#9b87f5'],
    ['rose', '#eb6987']
  ];
  colors.forEach(function(pair) {
    var btn = document.createElement('button');
    btn.style.background = pair[1];
    btn.setAttribute('aria-label', 'Highlight ' + pair[0]);
    btn.addEventListener('pointerdown', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      var sel = window.getSelection();
      if (!sel || sel.isCollapsed || sel.rangeCount === 0) return;
      try {
        var r = sel.getRangeAt(0);
        var mark = document.createElement('mark');
        mark.className = 'sb-hl';
        mark.setAttribute('data-c', pair[0]);
        mark.appendChild(r.extractContents());
        r.insertNode(mark);
        sel.removeAllRanges();
        bar.style.display = 'none';
      } catch(_) {}
    });
    bar.appendChild(btn);
  });
  document.body.appendChild(bar);

  document.addEventListener('selectionchange', function() {
    var sel = window.getSelection();
    if (!sel || sel.isCollapsed || (sel.toString() || '').trim().length < 2) {
      bar.style.display = 'none';
      return;
    }
    try {
      var r = sel.getRangeAt(0).getBoundingClientRect();
      if (r.width < 2 && r.height < 2) { bar.style.display = 'none'; return; }
      bar.style.display = 'flex';
      var topY = Math.max(12, r.top - 48);
      var leftX = Math.max(14, Math.min(window.innerWidth - 150, r.left + r.width / 2 - 64));
      bar.style.top = topY + 'px';
      bar.style.left = leftX + 'px';
    } catch(_) { bar.style.display = 'none'; }
  });

  // Tap an existing highlight to un-highlight it cleanly
  wrap.addEventListener('click', function(ev) {
    var m = ev.target && ev.target.closest ? ev.target.closest('mark.sb-hl') : null;
    if (m && (!window.getSelection() || window.getSelection().isCollapsed)) {
      var parent = m.parentNode;
      while (m.firstChild) parent.insertBefore(m.firstChild, m);
      parent.removeChild(m);
    }
  });

  window.scrollTo(0, 0);
  return 'read';
})();
    """.trimIndent()
}
