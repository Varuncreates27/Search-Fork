<div align="center">

<img src="docs/assets/icon.png" alt="Search for Android Icon" width="96" />

# Search for Android

**An ultra-lightweight, utility-first Android browser — engineered for speed, minimal storage, and desktop-class tools.**

Built-in universal ad & YouTube ad blocking (11,370 built-in upstream domains + live HaGeZi Multi-Light filter sync to ~86,000+ rules), Spaces, 4 tab layouts, automatic tab sleeping, live RSS folders, Element Zapper, per-site Custom CSS, Reader & Markdown mode, Link Peek, Split View, and Incognito Private Tabs — packed into a **1.39 MB** APK (`2.55 MB` on disk) that stays 100% local on your device.

[![Platform](https://img.shields.io/badge/Android-8.0%2B_(API_26%E2%80%9335)-111111?style=flat-square&logo=android&logoColor=white)](https://github.com/Varuncreates27/Search-Fork/releases)
[![Version](https://img.shields.io/badge/Version-1.0.2-111111?style=flat-square)](https://github.com/Varuncreates27/Search-Fork/releases)
[![APK Size](https://img.shields.io/badge/R8_APK-1.39_MB-5B4B9E?style=flat-square)](https://github.com/Varuncreates27/Search-Fork/releases)
[![Extracted](https://img.shields.io/badge/On_Disk-2.55_MB-333333?style=flat-square)](https://github.com/Varuncreates27/Search-Fork/releases)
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

**Full desktop-grade browsing utilities in a 1.39 MB footprint — reachable from a single bottom command pill.**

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
      <img src="docs/assets/03-sidebar.jpg" alt="03 — Compact Navigation: Vertical workflow, zero wasted space" width="100%" />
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
</table>

---

## Core engineering & utilities

| Capability | What it delivers |
| :--- | :--- |
| **Ultra-lightweight footprint** | Reuses Android's system WebView with zero bundled Chromium/Gecko binaries and zero AppCompat bloat — **1.39 MB** R8 release APK, **2.55 MB** total extracted on disk (`25` files, `extractNativeLibs="false"`), and **~85 MB** resting RAM. |
| **Universal ad & tracker Shield** | Powered by real open-source filter lists: **11,370** built-in upstream domains (`69 KB` compressed) plus automatic/1-tap live **HaGeZi Multi-Light** sync on-device (`~86,000+` rules, zero APK bloat), EasyList/EasyPrivacy path & cosmetic hiding, document-start JS network/popup guards, `Sec-GPC`/`DNT` headers, dual-script YouTube ad & Shorts skipper, Reddit promoted-post filtering, cross-site cookie blocking, HTTPS-first upgrades, and tracking-parameter stripping. Per-site toggle in one tap. |
| **Spaces, Tab Sleeping & 4 Layouts** | Organize workflows across color-coded Spaces, Pinned tabs, Pin Folders, Live RSS/Atom Folders, Collapsible Tab Groups, Split View, automatic/manual tab sleeping to reclaim RAM, and **4 tab layouts** (**Grid**, **Deck**, **Page**, **List**) plus a collapsible vertical Sidebar (full or icons-only). |
| **Built-in page power tools** | Native Reader mode + Markdown view, interactive **Element Zapper** with persistent per-site CSS veils, per-domain **Custom CSS** editor, Dusk dark-page shader, full-page capture, per-site zoom, translation, and in-page Find — zero extensions required. |
| **In-place Link Peek** | Long-press any text, image, or card link to read and interact with the destination page directly over your current tab — open behind, copy, or dismiss without creating tab clutter. |
| **Smart In-App Video PiP & What's Playing** | A compact PiP trigger appears only during active video playback to float a draggable 16:9 player with `-10s`, Play/Pause, and `+10s` controls across tab switches. **What's Playing** consolidates every playing or paused audio/video tab across all Spaces in one panel. |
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
| **APK size (R8 release)** | **1.39 MB** | ~260 MB | ~275 MB | ~105 MB | ~130 MB | ~95 MB | ~175 MB |
| **Extracted size (on disk)** | **2.55 MB** | ~520 MB | ~540 MB | ~260 MB | ~340 MB | ~230 MB | ~450 MB |
| **Memory at rest** | **~85 MB** | ~240 MB | ~260 MB | ~210 MB | ~200 MB | ~180 MB | ~290 MB |
| **Auto-sleep tabs & live RSS** | ✅ Auto-sleep + RSS | ❌ | ❌ | ❌ | ❌ | ❌ | 🟡 |
| **Spaces & tab organization** | ✅ Custom colors | ❌ | ❌ | ❌ | ❌ | ❌ | 🟡 |
| **Tab views** | ✅ Grid / Deck / Page / List | 🟡 | 🟡 | 🟡 | 🟡 | ❌ | 🟡 |
| **Collapsible vertical sidebar** | ✅ Full / icons-only | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ |
| **In-app split view & Link Peek** | ✅ In-place overlay | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ |
| **In-app PiP & What's Playing** | ✅ Multi-tab | ❌ | 🟡 | ❌ | 🟡 | ❌ | ❌ |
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

- **Latest Release APK (`1.39 MB` R8 release / `2.55 MB` extracted):** Download `Search-v1.0.2.apk` directly from the [**Releases**](https://github.com/Varuncreates27/Search-Fork/releases) page.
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
│   ├── History.kt                # Local visit history & "Often visited" ranking
│   ├── Downloads.kt              # In-app download tracker (`downloads.json`)
│   ├── FaviconCache.kt           # Async favicon fetcher & disk/memory cache
│   ├── ArcImport.kt              # Importer/exporter for Search JSON, Arc, Chrome, Brave, Edge & Firefox HTML
│   └── AtomicDisk.kt             # Crash-safe atomic file writer (temp-file + rename)
│
├── web/                          # Android WebView customization & injected scripts
│   ├── SearchWebView.kt          # Custom WebView: scroll delta reporting, ephemeral Private isolation,
│   │                             # snapshots, Shield interception, Autofill, fullscreen video, link peek
│   ├── Shield.kt                 # Third-party ad/tracker domain blocklist & cosmetic CSS rules
│   ├── YouTubeAds.kt             # Document-start YouTube ad/Shorts blocking & auto-skipper scripts
│   ├── Reader.kt                 # Article extraction & serif Reading Mode HTML renderer
│   ├── MediaAndMarkdown.kt       # Video/audio playback observer, PiP isolation, Markdown twin fetcher
│   ├── SiteStyles.kt             # Dusk dark-page shader & user per-site custom CSS engine
│   └── Zap.kt                    # Interactive Element Zapper picker & persistent CSS selector veils
│
└── ui/                           # Jetpack Compose UI layer
    ├── LiquidGlass.kt            # Hardware-accelerated translucent chrome, progressive bottom blur & modal sheets
    ├── Design.kt                 # Dynamic palette engine (Light/Dark, Wallpapers, Space tint, Monochrome AMOLED)
    ├── SearchIcons.kt            # Custom minimal vector icon set
    ├── PillBar.kt                # Floating bottom command pill bar (bidirectional smooth folding)
    ├── AddressField.kt           # Address/search overlay with live suggestions, open tabs & commands
    ├── StartPage.kt              # New Tab / Start page with Pins, Often Visited & wallpaper backdrop
    ├── HomeWallCanvas.kt         # Procedural Canvas paintings & custom wallpaper renderer
    ├── TabsSheet.kt              # Spaces switcher, Grid / Deck / Page / List views, options menu, Folders & Groups
    ├── Sidebar.kt                # Collapsible vertical sidebar (full & icons-only rail)
    ├── TopChrome.kt              # Tablet top tab strip, bookmarks bar & What's Playing trigger strip
    ├── WhatsPlayingCard.kt       # Floating "What's playing" multi-tab media panel with live equalizer bars
    ├── HoldMenu.kt               # Pill long-press utility menu & quick page tools
    ├── SettingsSheet.kt          # Compact 2-column expandable Settings
    ├── SiteSheet.kt              # Per-site controls (Shield, Dusk, zoom, veils, site CSS)
    ├── StyleEditorSheet.kt       # Per-domain custom CSS editor
    ├── BookmarksSheet.kt         # Local bookmarks manager
    ├── HistorySheet.kt           # Searchable local browsing history
    ├── DownloadsSheet.kt         # In-app downloads manager
    ├── FindBar.kt                # In-page text search bar
    ├── ZapBar.kt                 # Element Zapper active controls
    ├── PeekOverlay.kt            # In-place interactive Link Peek overlay
    ├── FloatingVideoOverlay.kt   # Draggable in-app 16:9 floating video player
    ├── UpdateDialog.kt           # In-app GitHub Release update dialog with changelog & live progress bar
    └── WelcomeScreen.kt          # 6-page interactive first-run walkthrough with Skip pill
```

---

## Technical Specifications

| Property | Value |
| :--- | :--- |
| **App Name** | Search |
| **Package ID** | `com.search.browser` |
| **Version** | `1.0.2` (`versionCode = 3`) |
| **Release APK Size** | `1.39 MB` (R8 full-mode + resource shrinking, 25 files) |
| **Extracted Size** | `2.55 MB` (`extractNativeLibs="false"`, zero duplicated `.so` libs) |
| **Minimum Android** | Android 8.0 Oreo (`minSdk = 26`) |
| **Target / Compile SDK** | Android 15 (`targetSdk = 35`) |
| **Supported ABIs** | Universal (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) |
| **Permissions** | `INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA`, `RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`, `REQUEST_INSTALL_PACKAGES` |
| **License** | MIT |

---

## Building from Source

### Prerequisites
- **JDK 17+** (JDK 21 recommended)
- **Android SDK** (Platform 35 & Build Tools 35.0.0)
- **Gradle 8.11.1+**

```bash
# R8-minified & resource-shrunk release APK (1.39 MB)
gradle assembleRelease

# Fast unminified release APK (for quick local testing)
gradle assembleFastRelease
```

### Automated R8 Builds via GitHub Actions

`.github/workflows/build-apk.yml` automatically compiles the **R8-minified, resource-shrunk `assembleRelease` APK** (`1.39 MB`) on every push to `main`, pull request, or manual **Run workflow** dispatch — cutting the APK size by ~79% compared to unminified builds.

---

## Disclaimer & Credits

- Inspired by and ported from the design and feature philosophy of the real [Search browser](https://searchbrowser.app) (macOS & iOS).
- This Android port is an **independent, third-party, vibecoded open-source project** built for the Android community.
- Licensed under the [MIT License](LICENSE).

<br />

<div align="center">
  <img src="docs/assets/06-banner-footer.png" alt="Search for Android App Icon" width="180" />
</div>
