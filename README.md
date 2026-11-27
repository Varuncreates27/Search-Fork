<div align="center">

# Search for Android

**The quiet browser from the Mac & iPhone — rebuilt for Android and your thumb.**

A page edge to edge, the address in one Liquid Glass pill at the bottom, built-in ad & tracker blocking, Spaces, Reader Mode, and Incognito Private Tabs — all local on your device.

[![Platform](https://img.shields.io/badge/Android-8.0%2B_(API_26%E2%80%9335)-111111?style=flat-square&logo=android&logoColor=white)](https://github.com/Varuncreates27/Search-Fork/releases)
[![Version](https://img.shields.io/badge/Version-1.0.0-111111?style=flat-square)](https://github.com/Varuncreates27/Search-Fork/releases)
[![Build](https://img.shields.io/github/actions/workflow/status/Varuncreates27/Search-Fork/build-apk.yml?branch=main&label=R8%20Release%20APK&style=flat-square)](https://github.com/Varuncreates27/Search-Fork/actions)
[![License](https://img.shields.io/badge/License-MIT-111111?style=flat-square)](LICENSE)
[![Vibecoded](https://img.shields.io/badge/Built-Vibecoded_Open_Source-555555?style=flat-square)](#disclaimer--credits)

<br />

<img src="docs/assets/00-hero.jpg" alt="Search for Android Hero Preview on Samsung Galaxy S26 Ultra" width="100%" />

</div>

> **Unofficial Third-Party Port & Vibecoded Project:**
> **Search for Android** is an independent, **vibecoded**, MIT-licensed third-party Android port inspired by the real [Search browser](https://searchbrowser.app) (macOS & iOS), bringing its Liquid Glass design and feature set to Android. It is not affiliated with, endorsed by, or maintained by the official Search browser team.

---

## How it works

**Everything starts from the pill at the bottom, where your thumb already is.**

<table>
  <tr>
    <td width="50%" align="center">
      <img src="docs/assets/01-pill.jpg" alt="01 — Tap the pill to type" width="100%" />
    </td>
    <td width="50%" align="center">
      <img src="docs/assets/02-tabs.jpg" alt="02 — Every tab, one tap away" width="100%" />
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="docs/assets/03-hold-menu.jpg" alt="03 — Hold for the rest" width="100%" />
    </td>
    <td width="50%" align="center">
      <img src="docs/assets/04-reader.jpg" alt="04 — Reader Mode" width="100%" />
    </td>
  </tr>
</table>

---

## And the things you don't see

| Feature | What it does |
| :--- | :--- |
| **Ads and trackers blocked** | Network-level third-party ad/tracker blocking, cosmetic ad hiding, dual-script YouTube ad & Shorts skipper, Reddit promoted-post hiding, cross-site cookie blocking, HTTPS-first upgrades, and automatic tracking-parameter stripping when copying or sharing links. Toggle off per site in one tap. |
| **Spaces, Pins & Layouts** | Organize tabs across color-themed Spaces, Pinned tabs, Pin Folders, Live RSS/Atom Folders, Collapsible Tab Groups, Split View, and 3 tab views (Card Grid, Swipeable Deck, Compact List), plus a foldable full or icons-only Sidebar. |
| **Smart In-App Video PiP** | A compact circular PiP pill appears **only** while a video is playing — tap it (or switch tabs) to open a clean, draggable in-app 16:9 floating player with `-10s`, Play/Pause, and `+10s` controls while keeping you inside the browser. |
| **What's Playing** | Sound in other tabs, in one place — compact media strip with live equalizer bars that expands into a floating card listing every playing & paused tab across all Spaces with thumbnails, play/pause, and tap-to-jump. |
| **Peek at a Link** | Long-press any link (text, image, or card link) to preview and interact with the destination page in a floating glass panel right over the current page without leaving your tab. |
| **Updates Itself** | Built-in GitHub Releases self-updater checks `Varuncreates27/Search-Fork` for newer versions, displays the changelog, streams the signed APK with progress, and installs seamlessly in place using a permanent signing key. |
| **Made to look like yours** | Built-in procedural paintings & solid colors that theme the entire app UI, custom gallery wallpapers, Space-per-color tinting, Monochrome AMOLED mode, Favicons as letters, Glass translucency, Dusk dark-page styling, and per-site Custom CSS styles. |
| **Bring things over** | Import bookmarks and spaces from **Chrome, Arc, Brave, Edge, or Firefox** (`.html` or `.json`), and export a full local JSON backup anytime. |
| **Nothing collected** | No account, no analytics, no telemetry, no crash reports. Everything stays on your phone. |
| **First-run tutorial** | Guided 6-page walkthrough of every feature with a top-right **Skip tutorial** button (replayable anytime from Settings). |

---

## Quiet from the very first tap

<div align="center">
  <img src="docs/assets/05-private.jpg" alt="Search for Android Minimal Dark Start Page" width="520" />
</div>

<p align="center">
  <em>Zero clutter on your New Tab, and isolated Incognito Private Tabs that leave zero history or cookies behind.</em>
</p>

---

## How Search compares on Android

<div align="center">
  <img src="docs/assets/07-comparison.jpg" alt="Android Browser Comparison Chart — Search vs Chrome, Brave, Firefox, Samsung Internet, Arc Search, and Edge" width="100%" />
</div>

<details>
<summary>View accessible Markdown comparison table</summary>

<br />

| Compare | **Search** | Chrome | Brave | Firefox | Samsung | Arc Search | Edge |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Engine** | **WebView** | Chromium | Chromium | Gecko | Chromium | Chromium | Chromium |
| **Engine already in Android** | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ |
| **APK size (R8 release)** | **1.65 MB** | ~260 MB | ~275 MB | ~105 MB | ~130 MB | ~95 MB | ~175 MB |
| **Memory at rest** | **~85 MB** | ~240 MB | ~260 MB | ~210 MB | ~200 MB | ~180 MB | ~290 MB |
| **Spaces** | ✅ Custom colors | ❌ | ❌ | ❌ | ❌ | ❌ | 🟡 |
| **Foldable sidebar** | ✅ Full / icons | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ |
| **In-app split view** | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ |
| **Imports Arc / Chrome / Firefox** | ✅ HTML & JSON | 🟡 | 🟡 | 🟡 | ❌ | ❌ | 🟡 |
| **Blocks ads by default** | ✅ | ❌ | ✅ | 🟡 | 🟡 | ✅ | 🟡 |
| **YouTube ad skipper** | ✅ | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ |
| **Element zapper & site CSS** | ✅ | ❌ | 🟡 | ❌ | ❌ | ❌ | ❌ |
| **Reader mode & Dusk dark** | ✅ + Markdown | 🟡 | 🟡 | ✅ | ✅ | ❌ | ✅ |
| **No account needed** | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| **Open source** | ✅ MIT | 🟡 | ✅ | ✅ | ❌ | ❌ | ❌ |
| **No AI bloat by default** | ✅ | ❌ | ❌ | 🟡 | ❌ | ❌ | ❌ |
| **No telemetry by default** | ✅ | ❌ | 🟡 | 🟡 | ❌ | ❌ | ❌ |

</details>

---

## Download

- **Latest Release APK (`1.65 MB`, R8-minified):** Download `Search-v1.0.0.apk` directly from the [**Releases**](https://github.com/Varuncreates27/Search-Fork/releases) page.
- **Automated Cloud Builds:** Every commit to `main` automatically builds a shrunk, R8-optimized `Search.apk` via [**GitHub Actions**](https://github.com/Varuncreates27/Search-Fork/actions).

---

## Source Code Architecture

Search for Android is written in **100% Kotlin** using **Jetpack Compose (Material 3)** and **AndroidX WebKit**. Every module under `app/src/main/java/com/search/browser/` is cleanly separated into **Model**, **Web**, and **UI**:

```text
app/src/main/java/com/search/browser/
├── MainActivity.kt               # Edge-to-edge Activity, status bar inset & theme sync,
│                                 # file pickers (wallpaper / import / export), and root Compose tree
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
│   │                             # Shield request interception, Autofill, fullscreen video, reliable link peek
│   ├── Shield.kt                 # Third-party ad/tracker domain blocklist & cosmetic CSS rules
│   ├── YouTubeAds.kt             # Document-start YouTube ad/Shorts blocking & auto-skipper scripts
│   ├── Reader.kt                 # Article extraction & serif Reading Mode HTML renderer
│   ├── MediaAndMarkdown.kt       # Video/audio playback observer, full-bleed PiP isolation, Markdown twin fetcher
│   ├── SiteStyles.kt             # Dusk dark-page shader & user per-site custom CSS engine
│   └── Zap.kt                    # Interactive Element Zapper picker & persistent CSS selector veils
│
└── ui/                           # Jetpack Compose UI layer (Liquid Glass design system & screens)
    ├── Design.kt                 # Dynamic palette engine (Light/Dark, Wallpapers, Space tint, Monochrome AMOLED)
    ├── SearchIcons.kt            # Custom minimal vector icon set
    ├── PillBar.kt                # Floating Liquid Glass bottom pill bar (bidirectional smooth folding)
    ├── AddressField.kt           # Address/search overlay with live suggestions, open tabs & commands
    ├── StartPage.kt              # New Tab / Start page with Pins, Often Visited & wallpaper backdrop
    ├── HomeWallCanvas.kt         # Procedural Canvas paintings & custom wallpaper renderer
    ├── TabsSheet.kt              # Spaces switcher, Card Grid / Deck / List views, Pin Folders & Groups
    ├── Sidebar.kt                # Foldable full & icons-only vertical sidebar
    ├── TopChrome.kt              # Tablet top tab strip, bookmarks bar & What's Playing trigger strip
    ├── WhatsPlayingCard.kt       # Floating "What's playing" multi-tab media panel with live equalizer bars
    ├── HoldMenu.kt               # Pill long-press action sheet & quick tools
    ├── SettingsSheet.kt          # Compact 2-column expandable Settings (General, Appearance, Tabs, Privacy, Data, About)
    ├── SiteSheet.kt              # Per-site controls (Shield, Dusk, zoom, veils, site CSS)
    ├── StyleEditorSheet.kt       # Per-domain custom CSS editor
    ├── BookmarksSheet.kt         # Bookmarks manager
    ├── HistorySheet.kt           # Searchable browsing history
    ├── DownloadsSheet.kt         # In-app downloads manager
    ├── FindBar.kt                # In-page text search bar
    ├── ZapBar.kt                 # Element Zapper active controls
    ├── PeekOverlay.kt            # Interactive Link Peek floating glass panel over the page
    ├── FloatingVideoOverlay.kt   # Draggable in-app 16:9 floating video player
    ├── UpdateDialog.kt           # In-app GitHub Release update dialog with changelog & live progress bar
    └── WelcomeScreen.kt          # 6-page interactive first-run tutorial with Skip pill
```

---

## Technical Specifications

| Property | Value |
| :--- | :--- |
| **App Name** | Search |
| **Package ID** | `com.search.browser` |
| **Version** | `1.0.0` (`versionCode = 1`) |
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
# R8-minified & resource-shrunk release APK (1.65 MB)
gradle assembleRelease

# Fast unminified release APK (for quick local testing)
gradle assembleFastRelease
```

### Automated R8 Builds via GitHub Actions

`.github/workflows/build-apk.yml` automatically compiles the **R8-minified, resource-shrunk `assembleRelease` APK** (`1.65 MB`) on every push to `main`, pull request, or manual **Run workflow** dispatch — cutting the APK size by ~76% compared to unminified builds.

---

## Disclaimer & Credits

- Inspired by and ported from the design and feature philosophy of the real [Search browser](https://searchbrowser.app) (macOS & iOS).
- This Android port is an **independent, third-party, vibecoded open-source project** built for the Android community.
- Licensed under the [MIT License](LICENSE).

<br />

<div align="center">
  <img src="docs/assets/06-banner-footer.jpg" alt="Search for Android Brand Banner" width="100%" />
</div>
