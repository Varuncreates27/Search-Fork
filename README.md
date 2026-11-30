<div align="center">

<img src="docs/assets/icon.png" alt="Search for Android Icon" width="96" />

# Search for Android

**An ultra-lightweight, utility-first Android browser — engineered for speed, minimal storage, and desktop-class tools.**

Built-in universal ad & YouTube ad blocking (11,370 built-in upstream domains + live HaGeZi Multi-Light filter sync to ~86,000+ rules), Cookie & App-Nag Auto-Blocker, Background Audio / YouTube Play (across tabs & screen-locked with Auto Audio-Only mode & Sidebar What's Playing), Universal Video Assistant, Real-Book **Book Session** (Live Highlights, True AMOLED toggle, PDF & Offline Books), 3D Page-Turn Reading Queue, Spaces, 4 tab layouts, Biometric Private Tabs, Zero-Data **Ghost Mode**, 1-tap Paste & Go, and Potato-Phone Adaptive Optimization — packed into a **1.44 MB** APK (`2.63 MB` on disk) that stays 100% local on your device.

[![Platform](https://img.shields.io/badge/Android-8.0%2B_(API_26%E2%80%9335)-111111?style=flat-square&logo=android&logoColor=white)](https://github.com/Varuncreates27/Search-Fork/releases)
[![Version](https://img.shields.io/badge/Version-1.0.4-111111?style=flat-square)](https://github.com/Varuncreates27/Search-Fork/releases)
[![APK Size](https://img.shields.io/badge/R8_APK-1.44_MB-5B4B9E?style=flat-square)](https://github.com/Varuncreates27/Search-Fork/releases)
[![Extracted](https://img.shields.io/badge/On_Disk-2.63_MB-333333?style=flat-square)](https://github.com/Varuncreates27/Search-Fork/releases)
[![Build](https://img.shields.io/github/actions/workflow/status/Varuncreates27/Search-Fork/build-apk.yml?branch=main&label=R8%20Release%20APK&style=flat-square)](https://github.com/Varuncreates27/Search-Fork/actions)
[![License](https://img.shields.io/badge/License-MIT-111111?style=flat-square)](LICENSE)
[![Vibecoded](https://img.shields.io/badge/Built-Vibecoded_Open_Source-555555?style=flat-square)](#disclaimer--credits)

<br />

<img src="docs/assets/00-hero.jpg" alt="Search for Android v1.0.1 Preview on Samsung Galaxy S26 Ultra" width="100%" />

</div>

> **Unofficial Third-Party Port & Vibecoded Project:**
> **Search for Android** is an independent, **vibecoded**, MIT-licensed third-party Android port inspired by the real [Search browser](https://searchbrowser.app) (macOS & iOS), engineered for an ultra-lightweight Android footprint with a full suite of built-in browsing utilities. It is not affiliated with, endorsed by, or maintained by the official Search browser team.

---

## Built for efficiency and control

**Full desktop-grade browsing utilities in a 1.44 MB footprint — reachable from a single bottom command pill.**

<table>
  <tr>
    <td width="50%" align="center">
      <img src="docs/assets/01-tabs.jpg" alt="01 — Workspaces & Memory: Structured tabs, minimal footprint" width="100%" />
    </td>
    <td width="50%" align="center">
      <img src="docs/assets/02-hold-menu.jpg" alt="02 — Built-in Power Utilities: Desktop-class tools, one press away" width="100%" />
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="docs/assets/03-sidebar.jpg" alt="03 — Background Audio & Sidebar: What's Playing & compact navigation" width="100%" />
    </td>
    <td width="50%" align="center">
      <img src="docs/assets/04-peek.jpg" alt="04 — Context Preservation: Inspect any link without tab sprawl" width="100%" />
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="docs/assets/05-tabs-menu.jpg" alt="05 — Adaptive Tab Engine: Four layouts and live RSS folders" width="100%" />
    </td>
    <td width="50%" align="center">
      <img src="docs/assets/06-sheets.jpg" alt="06 — Local Utility Suite: Self-contained, zero telemetry" width="100%" />
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="docs/assets/07-book-session.jpg" alt="07 — Book Session & True AMOLED: Read the web like a real book" width="100%" />
    </td>
    <td width="50%" align="center">
      <img src="docs/assets/08-ghost-mode.jpg" alt="08 — Three-Tier Privacy: Tabs, Biometric Vault, and Ghost Mode" width="100%" />
    </td>
  </tr>
</table>

---

## Core engineering & utilities

| Capability | What it delivers |
| :--- | :--- |
| **Ultra-lightweight footprint** | Reuses Android's system WebView with zero bundled Chromium/Gecko binaries and zero AppCompat bloat — **1.44 MB** R8 release APK, **2.63 MB** total extracted on disk (`extractNativeLibs="false"`), and adaptive low-RAM ("potato phone") optimization for WebViews, `RGB_565` snapshots, GPU blur caching, and bounded WebP favicon caches. |
| **Universal ad & tracker Shield** | Powered by real open-source filter lists: **11,370** built-in upstream domains (`69 KB` compressed) plus automatic/1-tap live **HaGeZi Multi-Light** sync on-device (`~86,000+` rules, zero APK bloat), Cookie Consent & "Open in App" Nag Auto-Blocker (toggleable in Settings), EasyList/EasyPrivacy path & cosmetic hiding, document-start JS network/popup guards, `Sec-GPC`/`DNT` headers, dual-script YouTube ad & Shorts skipper, Reddit promoted-post filtering, cross-site cookie blocking, HTTPS-first upgrades, and tracking-parameter stripping. Per-site toggle in one tap. |
| **Spaces, Tab Groups & 3-Mode Privacy** | Organize workflows across color-coded Spaces, Pinned tabs, Pin Folders, Live RSS/Atom Folders, Collapsible Sidebar Tab Groups (`Default 1`), Split View, automatic/manual tab sleeping, **4 tab layouts** (**Grid**, **Deck**, **Page**, **List**), **Biometric-Locked Private Tabs** (`FLAG_SECURE`), and a 3rd **Ghost Mode** section that saves zero data whatsoever. |
| **Real-Book "Book Session" & Reading Queue** | Distraction-free real-book formatting (centered bold headline, left-aligned Mono Bold subheadings, right-aligned compact images, Serif/Sans/Mono + Paper/Sepia), interactive 4-tint **Live Highlights** with Markdown export, bottom-left **True AMOLED** night toggle (`#000000` + white text), **Save as PDF**, **Save Offline Book**, plus a **3D Page-Turn Reading Queue** for links queued from Link Peek. |
| **In-place Link Peek & 1-Tap Paste & Go** | Long-press any text, image, or card link to read and interact with the destination page directly over your current tab — **Open in Group**, **Open Behind**, **Queue Link**, copy, or dismiss without tab sprawl. Tapping the blank URL pill with a copied link offers a 1-tap **Paste & Go** Liquid Glass chip. |
| **Background Audio, Auto Audio-Only & Video Assistant** | Keep YouTube, podcasts, and web music playing across other tabs and with the **screen locked** (native Android `MediaSession` lock-screen & Bluetooth controls). Automatically switches background streams to lowest-bandwidth **Audio-Only** mode, lists all playing/paused songs in a compact **Sidebar What's Playing** card for seamless 1-tap switching, and provides a universal **Video Assistant** (speed `0.5×–3.0×`, `±10s`, play/pause, mute, fullscreen). |
| **Self-contained local utilities** | Local Bookmarks, searchable History with "Often visited" ranking, in-app Downloads manager, full JSON backup/export, and one-step import from **Chrome, Arc, Brave, Edge, or Firefox** (`.html` or `.json`). |
| **GitHub Releases self-updater** | Built-in updater checks `Varuncreates27/Search-Fork` releases, previews release notes, streams signed APKs with live progress, and installs cleanly in place using a permanent signing key. |
| **Refined, distraction-free UI** | Hardware-accelerated translucent chrome on Android 12+ (with clean fallback on Android 8–11), custom wallpapers, Space tinting, Monochrome AMOLED mode, and an optional 6-page first-run walkthrough. |
| **Zero telemetry or accounts** | No accounts, no cloud sync lock-in, no analytics, no crash reporters, and no AI bloat. All data remains strictly on your device. |

---

## Quiet start page & isolated Private Tabs

<div align="center">
  <img src="docs/assets/05-private.jpg" alt="Search for Android Minimal Dark Start Page" width="520" />
</div>

<p align="center">
  <em>Distraction-free New Tab with ephemeral Incognito Private Tabs that leave zero history, cache, or cookies behind.</em>
</p>

---

## How Search compares on Android

<div align="center">
  <img src="docs/assets/07-comparison.jpg" alt="Android Browser Comparison Chart — Search v1.0.1 vs Chrome, Brave, Firefox, Samsung Internet, Arc Search, and Edge" width="100%" />
</div>

<details>
<summary>View accessible Markdown comparison table</summary>

<br />

| Compare | **Search** | Chrome | Brave | Firefox | Samsung | Arc Search | Edge |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Engine** | **WebView** | Chromium | Chromium | Gecko | Chromium | Chromium | Chromium |
| **Engine already in Android** | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ |
| **APK size (R8 release)** | **1.44 MB** | ~260 MB | ~275 MB | ~105 MB | ~130 MB | ~95 MB | ~175 MB |
| **Extracted size (on disk)** | **2.63 MB** | ~520 MB | ~540 MB | ~260 MB | ~340 MB | ~230 MB | ~450 MB |
| **Memory at rest** | **~85 MB** | ~240 MB | ~260 MB | ~210 MB | ~200 MB | ~180 MB | ~290 MB |
| **Auto-sleep tabs & live RSS** | ✅ Auto-sleep + RSS | ❌ | ❌ | ❌ | ❌ | ❌ | 🟡 |
| **Spaces & tab organization** | ✅ Custom colors | ❌ | ❌ | ❌ | ❌ | ❌ | 🟡 |
| **Tab views** | ✅ Grid / Deck / Page / List | 🟡 | 🟡 | 🟡 | 🟡 | ❌ | 🟡 |
| **Collapsible vertical sidebar** | ✅ Full / icons-only | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ |
| **In-app split view & Link Peek** | ✅ In-place overlay | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ |
| **Background Play & What's Playing** | ✅ Cross-tab + Lock Screen | ❌ | 🟡 | ❌ | 🟡 | ❌ | ❌ |
| **Imports Arc / Chrome / Firefox** | ✅ HTML & JSON | 🟡 | 🟡 | 🟡 | ❌ | ❌ | 🟡 |
| **Blocks ads & YouTube ads** | ✅ Default on | ❌ | ✅ | 🟡 | 🟡 | ✅ | 🟡 |
| **Element zapper & site CSS** | ✅ Per-site | ❌ | 🟡 | ❌ | ❌ | ❌ | ❌ |
| **Reader mode & Dusk dark** | ✅ + Markdown | 🟡 | 🟡 | ✅ | ✅ | ❌ | ✅ |
| **No account needed** | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| **Open source** | ✅ MIT | 🟡 | ✅ | ✅ | ❌ | ❌ | ❌ |
| **No AI bloat or telemetry** | ✅ 100% local | ❌ | 🟡 | 🟡 | ❌ | ❌ | ❌ |

</details>

---

## Download

- **Latest Release APK (`1.44 MB` R8 release / `2.63 MB` extracted):** Download `Search-v1.0.4.apk` directly from the [**Releases**](https://github.com/Varuncreates27/Search-Fork/releases) page.
- **Automated Cloud Builds:** Every commit to `main` builds a shrunk, R8-optimized `Search.apk` via [**GitHub Actions**](https://github.com/Varuncreates27/Search-Fork/actions).

---

## Source Code Architecture

Search for Android is written in **100% Kotlin** using **Jetpack Compose (Material 3)** and **AndroidX WebKit** with zero AppCompat overhead. Every module under `app/src/main/java/com/search/browser/` is cleanly separated into **Model**, **Web**, and **UI**:

```text
app/src/main/java/com/search/browser/
├── MainActivity.kt               # Edge-to-edge ComponentActivity, inset & theme sync,
│                                 # file pickers, backdrop depth control, and root Compose tree
│
├── updater/                      # Built-in GitHub Releases self-updater
│   └── AppUpdater.kt             # Checks /releases/latest, semver check, streaming APK download, FileProvider installer
│
├── model/                        # Reactive state, persistence, and browser logic
│   ├── BrowserState.kt           # Central reactive state holder (tabs, spaces, navigation, in-app PiP, updater, sheets)
│   ├── Tab.kt                    # Tab model, WebView lifecycle, sleep/wake snapshots, media state
│   ├── Space.kt                  # Spaces, custom Space colors, Pin Folders, Live RSS Folders, Tab Groups
│   ├── Prefs.kt                  # SharedPreferences-backed reactive settings & defaults
│   ├── Address.kt                # URL normalization, host extraction, tracking-parameter stripping
│   ├── Engine.kt                 # Built-in search engines + custom %s search URL templates
│   ├── SiteSearch.kt             # Live search suggestions, bang/site-search shortcuts, `>` commands
│   ├── Site.kt                   # Per-site settings (Shield, Dusk, zoom, Element Zapper veils, keep-awake)
│   ├── Bookmarks.kt              # Local bookmark storage
│   ├── SavedBooks.kt             # Offline Book Session HTML storage (`filesDir/saved_books/`)
│   ├── History.kt                # Local visit history & "Often visited" ranking
│   ├── Downloads.kt              # In-app download tracker (`downloads.json`)
│   ├── FaviconCache.kt           # Bounded LRU WebP/PNG favicon cache with shared IO worker
│   ├── ArcImport.kt              # Importer/exporter for Search JSON, Arc, Chrome, Brave, Edge & Firefox HTML
│   └── AtomicDisk.kt             # Crash-safe atomic file writer (temp-file + rename)
│
├── web/                          # Android WebView customization & injected scripts
│   ├── SearchWebView.kt          # Custom WebView: scroll delta reporting, ephemeral Private/Ghost isolation,
│   │                             # RGB_565 snapshots, Shield interception, document-start BG audio, link peek
│   ├── BackgroundAudioService.kt # Foreground mediaPlayback service + native Android MediaSession controls
│   ├── Shield.kt                 # Universal upstream ad/tracker blocklist, cosmetic CSS & Cookie/Nag blocker
│   ├── YouTubeAds.kt             # Document-start YouTube ad/Shorts blocking & auto-skipper scripts
│   ├── Reader.kt                 # Real-book Book Session layout, Live Highlights, AMOLED & Markdown renderer
│   ├── MediaAndMarkdown.kt       # Multi-tab media tracker, Audio-Only bandwidth mode, Video Assistant & Markdown
│   ├── SiteStyles.kt             # Dusk dark-page shader & user per-site custom CSS engine
│   └── Zap.kt                    # Interactive Element Zapper picker & persistent CSS selector veils
│
└── ui/                           # Jetpack Compose UI layer
    ├── LiquidGlass.kt            # Cached hardware-accelerated Liquid Glass blur & progressive bottom blur
    ├── Design.kt                 # Dynamic palette engine (Light/Dark, Wallpapers, Space tint, Monochrome AMOLED)
    ├── SearchIcons.kt            # Custom minimal vector icon set
    ├── PillBar.kt                # Floating bottom command pill bar (bidirectional smooth folding)
    ├── AddressField.kt           # Blank search pill, current-URL card, 1-tap Paste & Go, suggestions & commands
    ├── StartPage.kt              # New Tab / Start page with Pins, Often Visited & wallpaper backdrop
    ├── HomeWallCanvas.kt         # Procedural Canvas paintings & custom wallpaper renderer
    ├── TabsSheet.kt              # 3-mode switcher (Tabs | Private | Ghost), Grid/Deck/Page/List, Folders & Groups
    ├── Sidebar.kt                # Collapsible vertical sidebar, compact What's Playing card & nested Tab Groups
    ├── TopChrome.kt              # Tablet top tab strip & bookmarks bar
    ├── WhatsPlayingCard.kt       # Minimal artwork thumbnail, live equalizer bars & outlined play triangle
    ├── HoldMenu.kt               # Pill long-press utility menu (Book Session, Video Assistant, Zap, Site Shield)
    ├── SettingsSheet.kt          # Compact 2-column expandable Settings
    ├── SiteSheet.kt              # Per-site controls (Shield, Dusk, zoom, veils, site CSS)
    ├── StyleEditorSheet.kt       # Per-domain custom CSS editor
    ├── BookmarksSheet.kt         # Local Bookmarks & Saved Offline Books manager
    ├── HistorySheet.kt           # Searchable local browsing history
    ├── DownloadsSheet.kt         # In-app downloads manager
    ├── FindBar.kt                # In-page text search bar
    ├── ZapBar.kt                 # Element Zapper active controls
    ├── PeekOverlay.kt            # Minimal in-place Link Peek (Open in Group, Open Behind, Queue Link)
    ├── QueueReaderOverlay.kt     # 3D page-turn Reading Queue reader for queued links
    ├── VideoAssistantOverlay.kt  # Universal Liquid Glass video controls (speed, ±10s, play/pause, mute, fullscreen)
    ├── UpdateDialog.kt           # In-app GitHub Release update dialog with changelog & live progress bar
    └── WelcomeScreen.kt          # 6-page interactive first-run walkthrough with Skip pill
```

---

## Technical Specifications

| Property | Value |
| :--- | :--- |
| **App Name** | Search |
| **Package ID** | `com.search.browser` |
| **Version** | `1.0.4` (`versionCode = 5`) |
| **Release APK Size** | `1.44 MB` (R8 full-mode + resource shrinking) |
| **Extracted Size** | `2.63 MB` (`extractNativeLibs="false"`, zero duplicated `.so` libs) |
| **Minimum Android** | Android 8.0 Oreo (`minSdk = 26`) |
| **Target / Compile SDK** | Android 15 (`targetSdk = 35`) |
| **Supported ABIs** | Universal (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) |
| **Permissions** | `INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`, `CAMERA`, `RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`, `REQUEST_INSTALL_PACKAGES` |
| **License** | MIT |

---

## Building from Source

### Prerequisites
- **JDK 17+** (JDK 21 recommended)
- **Android SDK** (Platform 35 & Build Tools 35.0.0)
- **Gradle 8.11.1+**

```bash
# R8-minified & resource-shrunk release APK (1.44 MB)
gradle assembleRelease
```

### Automated R8 Builds via GitHub Actions

`.github/workflows/build-apk.yml` automatically compiles the **R8-minified, resource-shrunk `assembleRelease` APK** (`1.44 MB`) on every push to `main`, pull request, or manual **Run workflow** dispatch — cutting the APK size by ~79% compared to unminified builds.

---

## Disclaimer & Credits

- Inspired by and ported from the design and feature philosophy of the real [Search browser](https://searchbrowser.app) (macOS & iOS).
- This Android port is an **independent, third-party, vibecoded open-source project** built for the Android community.
- Licensed under the [MIT License](LICENSE).

<br />

<div align="center">
  <img src="docs/assets/06-banner-footer.png" alt="Search for Android App Icon" width="180" />
</div>
