# Endfield Codex

**Public Beta 0.1.0** (`versionName 0.1.0-beta`, `versionCode 1001`, package
`com.fem.endfield_codex`)

Endfield Codex is an unofficial, offline-first fan companion app for
**Arknights: Endfield** built with Kotlin and Jetpack Compose. It includes an
offline text catalog, the Learning Academy (10 stages × 5 lessons = 50 lessons),
the searchable Codex (items, glossary, enemies, world and factory), a materials
calculator, and optional online News / Video / Gallery feeds that can be
configured locally for permitted sources.

- Repository: <https://github.com/ForExample25/Endfield-Codex>
- Owner: `@for_example_me`
- Official Telegram channel: <https://t.me/StellarxLab>

> Endfield Codex is not affiliated with, endorsed by, sponsored by, or approved
> by Gryphline / Hypergryph. Arknights: Endfield and related game names, logos,
> artwork, characters and data belong to their respective rights holders. See
> [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) and [`LICENSE`](LICENSE).

## Media policy of this public repository

This repository is **source-and-text only**. To respect the rights of Gryphline
/ Hypergryph and third-party media hosts, the public repository does **not**
bundle official game images, icons, textures, videos, animations or
third-party-downloaded media:

- **Not bundled:** official operator portraits and splash art, weapon icons and
  illustrations, gear icons, game class/element/weapon/rarity icons,
  Academy/Codex guide images (120 target records), showcase videos, and
  Endfield emblems.
- **Bundled:** app source code, text/data JSON, original project icons, generic
  Lucide-derived vector icons, OFL fonts, license texts and the YouTube player
  HTML.
- **Placeholders instead of faked media:** whenever an image path has no local
  file, the UI renders a neutral placeholder (category vector, initials tile or
  image-off icon) and labels the asset status as *Not bundled in public build*.
  No other item's image is substituted. Text-only features continue to work
  fully offline.
- **Online and optional paths preserved:** News / Videos / Gallery feeds and
  optional HD splash/video downloads still exist in code. Their endpoints and
  media URLs are **empty placeholders** in the public repository and are only
  injected from local-only configuration for sources you are permitted to use.
  Without configuration, unconfigured feeds report *Needs config* and optional
  downloads fail cleanly with a "not configured" message.
- **Provenance records:** `content/data/academy_assets.json` and
  `content/data/media_manifest.json` keep attribution, source URLs (for
  text/wiki references), dimensions and SHA-256 hashes for traceability. Every
  Academy/Codex asset record is marked `not_bundled`; all 61 optional media URLs
  are empty.

## Features

- **Offline text catalog** — 36 operators, 87 weapons, 291 gear pieces, 30 gear
  sets, guide text and a materials calculator in English and Persian (RTL).
- **Learning Academy (Guides → Academy)** — a complete bilingual (English /
  Persian RTL) step-by-step course: **10 stages × 5 lessons = 50 lessons**, 174
  quiz questions with explained answers, 386 minutes of material, lesson
  outcomes, illustrated content blocks (tables, steps, tips, common mistakes),
  key terms, cross-links, summaries and sources reviewed for **game version
  1.7**. Includes category chips (All/Beginner/Items/Gacha/Operators/Combat/
  Weapons/Exploration/Factory/Advanced), keyword search, a learning path with
  per-stage and overall progress bars, Continue Learning, quiz pass threshold
  with retry, Mark as Completed and prev/next navigation. Progress persists in
  DataStore across restarts. Lesson image blocks keep their captions, credits
  and an amber *Placeholder — not bundled* indicator when no local image is
  present.
- **Codex (Guides → Codex)** — offline text reference with **50 items**
  (search, category and rarity filters, detail pages with uses, sources and
  rarity), **97 glossary terms**, **26 enemies**, **7 world entries** and **37
  factory facilities**, all cross-linked with the relevant lessons. Metadata
  panels show each entry's asset path, source URL/page, verification date and
  the *Not bundled in public build* status; missing images show neutral
  placeholders.
- **News, Videos & Gallery** — optional online feeds (official website news /
  video library, official YouTube channel Atom feeds, X and YouTube Data API via
  a user-configured secure proxy) cached in Room for offline reading. Live
  content is fetched at runtime from configured endpoints only; nothing is
  bundled.
- **Optional media downloads** — 36 HD operator splash art entries and 25
  optional showcase videos are described in `content/data/media_manifest.json`
  with sizes and SHA-256 hashes. In the public repo every URL is empty; when
  configured locally, files download on demand into the app's private cache
  after size and hash verification.
- **Settings** — light/dark theme, English/Persian, content source and secure
  proxy controls, storage management, **App updates** (GitHub Releases APK
  checker + downloader/installer), **About & Community** (owner + Telegram
  channel), and a standalone offline **Open Source Licenses** page.
- **In-app updates** — checks the latest GitHub release with an `.apk` asset at
  `ForExample25/Endfield-Codex`, compares its version with the installed build,
  shows release notes/size, downloads the APK with progress, validates its
  package name and opens the Android system installer (asking for the
  "Install unknown apps" permission when needed).
- **Logo & splash** — Android 12+ splash screen API (backported to older
  versions with `androidx.core:core-splashscreen`) plus an in-app splash using
  the project's own Endfield Codex logo.

## Requirements

- JDK 17
- Android SDK Platform 35 + Build-Tools 35
- Gradle 8.9+ (Android Gradle Plugin 8.7.3, Kotlin 2.0.21, KSP
  2.0.21-1.0.28; `gradle/wrapper/gradle-wrapper.properties` references Gradle
  8.11.1)
- `minSdk 26`, `targetSdk 35`, `compileSdk 35`

## Building

Create a local `local.properties` (gitignored) containing your SDK path, or
export `ANDROID_HOME` / `ANDROID_SDK_ROOT`. Copy
[`local.properties.example`](local.properties.example) as a starting point:

```properties
sdk.dir=/path/to/Android/Sdk
```

Then build/test from the project root:

```bash
# JVM unit tests + Android lint + debug APK
gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug

# Release build (R8 code + resource shrinking enabled, signed when configured)
gradle :app:assembleRelease
gradle :app:bundleRelease

# Build both release artifacts and copy them to release/ with stable names
gradle :app:stageRelease
```

Outputs:

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release outputs: `app/build/outputs/apk/release/app-release.apk`,
  `app/build/outputs/bundle/release/app-release.aab`
- Staged release copies (gitignored, generated by `stageRelease`):
  `release/Endfield-Codex-Beta-0.1.0.apk` and
  `release/Endfield-Codex-Beta-0.1.0.aab`

A clean clone builds and runs with **no local configuration at all** (other
than the SDK path): placeholder source configuration is used, unconfigured
online feeds report `NEEDS_CONFIG`, and optional media downloads fail cleanly.

### Release signing

Release signing credentials are **never** stored in the repository. Configure
one of:

1. Environment variables: `ENDFIELD_KEYSTORE_FILE`, `ENDFIELD_KEYSTORE_PASSWORD`,
   `ENDFIELD_KEY_ALIAS`, `ENDFIELD_KEY_PASSWORD`.
2. A gitignored `keystore.properties` at the project root (or pass
   `-Pendfield.keystoreProperties=/path/to/keystore.properties`):

```properties
storeFile=/absolute/path/to/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

If signing is not configured, `assembleRelease` produces an unsigned build and
`stageRelease` refuses to stage it. `*.jks`, `*.keystore`, `*.aab`, `*.apk`,
`keystore.properties` and `local.properties` are gitignored.

### R8 / ProGuard

R8 code shrinking, optimization and resource shrinking are enabled for **release
builds only** (`isMinifyEnabled = true`, `isShrinkResources = true`); debug
builds stay unminified. Rules live in `app/proguard-rules.pro` and are limited
to the app's own reflective entry points (Room database implementation,
WorkManager worker, WebView `@JavascriptInterface` bridge) plus crash metadata.
The mapping file is written to `app/build/outputs/mapping/release/mapping.txt`.

### Local-only content and source configuration

The public repository ships **placeholder** source configuration only:

- `content/data/*.json` contain text data, provenance records and empty media
  URLs.
- Real endpoints, channel ids, labels and media URLs are kept out of Git and
  injected at build time from:
  - `local.properties` (gitignored) — see
    [`local.properties.example`](local.properties.example) for keys:
    `endfield.cmsBase`, `endfield.cmsAppCode`, `endfield.siteBase`,
    `endfield.siteLang`, `endfield.ytChannelEn`,
    `endfield.ytChannelHypergryph`, `endfield.ytChannelJp`,
    `endfield.xHandle`, `endfield.label.ytEn`,
    `endfield.label.ytHypergryph`, `endfield.label.ytJp`,
    `endfield.contentProxyUrl`, `endfield.updateFeedUrl`.
  - `local-config/data-overlay.json` (gitignored) — optional overlay merged by
    `generateContentAssets` into `app/build/generated/endfieldAssets/data`
    before assets are packaged:

```json
{
  "sourceUrls": {
    "content.json": { "<item id>": "<real source url>" },
    "operators.json": { "<operator id>": "<real source url>" },
    "weapons.json": { "<weapon id>": "<real source url>" },
    "gear_items.json": { "<item id>": "<real source url>" },
    "gear_sets.json": { "<set id>": "<real source url>" },
    "operator_details.json": { "<operator id>": "<real source url>" }
  },
  "mediaAssets": {
    "<assetId>": { "url": "<verified media url>", "source": "<source label>" }
  },
  "mediaConfig": {
    "cdnBaseUrlNote": "…",
    "optionalDownloadable": ["…"],
    "bundled": ["…"]
  }
}
```

Only configure URLs for sources and media you are legally permitted to use.
`generateContentAssets` merges the overlay at build time; it never adds media
files to the repository.

See [`docs/CONTENT_PROXY.md`](docs/CONTENT_PROXY.md) for the optional secure
proxy contract used by API-key sources and
[`docs/NEWS_VIDEOS_GALLERY.md`](docs/NEWS_VIDEOS_GALLERY.md) for the online
content subsystem.

## In-app updates (GitHub Releases)

Settings → **App updates** calls
`https://api.github.com/repos/ForExample25/Endfield-Codex/releases?per_page=20`
only when the user taps **Check for updates**. It picks the first non-draft
release that has an `.apk` asset (prereleases are allowed and labelled), uses
the numeric parts of the release tag/title/APK name (for example
`v0.2.0-beta` → 0.2.0) to decide whether it is newer than the installed
`versionName` (`0.1.0-beta` → 0.1.0), then:

1. Downloads the APK into `cacheDir/updates/` with progress reporting.
2. Verifies the downloaded file is a valid APK whose package is
   `com.fem.endfield_codex` (`PackageManager.getPackageArchiveInfo`).
3. Opens the system package installer via `FileProvider`
   (`${applicationId}.fileprovider`, only `cache/updates/` is exposed) with
   `ACTION_VIEW` + `application/vnd.android.package-archive`. If the app does
   not yet have the **Install unknown apps** permission, it opens the system
   settings screen for that permission first and keeps the downloaded file so
   **Install now** can be tapped afterwards.

While a download runs, an ongoing notification on the silent `downloads`
channel shows the live progress bar/percentage (updated in place, throttled);
the download is owned by an application-scoped controller so leaving Settings
does not cancel it. When it finishes, the `app_updates` channel posts an
"Update ready to install" notification with an **Install** action (or **Allow
install** when the unknown-sources permission is still missing). A newer
release found by a check also posts an "Update available" notification. On
Android 13+ the panel shows an **Enable notifications** prompt that requests
`POST_NOTIFICATIONS`; without it notifications are skipped silently. Optional
HD media downloads (splash art / videos), when configured, post live progress
on the same silent `downloads` channel, plus complete/failed notifications.

To publish an update, create a GitHub Release on `ForExample25/Endfield-Codex`
whose tag/name contains the new numeric version (e.g. `v0.2.0-beta`) and attach
the release APK (e.g. `Endfield-Codex-Beta-0.2.0.apk`). Draft releases and
releases without an `.apk` asset are ignored. The system installer enforces the
usual Android rules: the new APK must be signed with the same signing key as the
installed build.

For local testing or forks, `endfield.updateFeedUrl` in `local.properties`
(or `ENDFIELD_UPDATE_FEED_URL`) overrides the feed URL at build time; leave it
blank to use the GitHub API endpoint.

## Offline Open Source Licenses

`gradle :app:generateLicenses` (also runs automatically before every build)
resolves the real **release runtime classpath** (direct + transitive
dependencies), reads each component's POM metadata (name, version, license,
homepage, source repository, organization/developers, inception year) and writes
`app/build/generated/endfieldAssets/licenses/licenses.json`. Canonical license
texts and third-party asset notices are read from `licenses/texts/` and
`app/build.gradle.kts`.

The registry is bundled into the APK and rendered fully offline by
`Settings → Open Source Licenses` with search, expandable full license texts,
clickable source links, copyright/attribution and asset notices (fonts, Lucide
icons, wiki CC BY-SA 4.0 text, and the proprietary game-name/data notice).

## Permissions & network security

- `INTERNET` — optional online feeds and optional media downloads.
- `ACCESS_NETWORK_STATE` — offline detection and Wi-Fi-only downloads.
- `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion="28"`) — saving gallery images on
  Android 8–9 only.
- `REQUEST_INSTALL_PACKAGES` — user-initiated installation of an APK update
  downloaded from GitHub Releases (the system still requires the user to allow
  "Install unknown apps" for the app and confirm each install).
- `POST_NOTIFICATIONS` (Android 13+, requested at runtime and optional) — live
  status-bar notifications for app update download progress/alerts and optional
  HD media downloads (silent `downloads` channel for progress, `app_updates`
  channel for "update available" / "update ready to install"). If denied, all
  downloads still work in-app with their on-screen progress.

HTTPS is required; cleartext traffic is permitted only for local development
proxies (`10.0.2.2`, `127.0.0.1`, `localhost`). App backup is disabled
(`android:allowBackup="false"`).

## Project layout

| Path | Purpose |
| --- | --- |
| `app/src/main/java/com/fem/endfield_codex/` | Kotlin sources (Compose UI, Academy/Codex, Room, online content providers, media downloads, updater, licenses UI) |
| `app/src/main/res/` | Original project and Lucide-derived vector drawables, 13 OFL font TTFs, project launcher icons, themes and network security config |
| `app/src/main/assets/` | Only `youtube_player.html` (and an empty `news/.gitkeep`); **no game media is bundled** |
| `content/data/` | Public text/data JSON: catalog, operators, weapons, gear, `academy.json` (10 stages, 50 lessons, 174 questions), `academy_codex.json` (50 items, 97 glossary terms, 26 enemies, 7 world entries, 37 facilities), `academy_assets.json` (120 provenance records, `not_bundled`), `media_manifest.json` (61 optional-media records, blank URLs). Merged into `assets/data/` at build time by `generateContentAssets` |
| `licenses/texts/` | Canonical license texts (MIT app, Apache-2.0, CC BY-SA 4.0, ISC/MIT Lucide, four OFL fonts) bundled into the offline registry |
| `docs/FONTS.md` | Bundled font families and OFL attribution |
| `docs/CONTENT_PROXY.md` | Optional secure content proxy contract and reference Worker |
| `docs/NEWS_VIDEOS_GALLERY.md` | Online News / Video / Gallery subsystem documentation |
| `docs/licenses/` | OFL font license texts |

Local-only paths ignored by Git (not part of the public repository):
`local.properties`, `keystore.properties`, `local-config/`, `release/`, `dist/`,
`app/build/`, `.gradle/`, `.kotlin/`, `source_assets/`, `optimized_media/`,
`scripts/`, `ASSETS.md` and internal audit files under `docs/`.

## Licenses & credits

| Material | Ownership / author | License |
| --- | --- | --- |
| Endfield Codex source code and original project assets (logo, launcher icons, project vectors, documentation) | Copyright (c) 2026 `@for_example_me` | MIT — [`LICENSE`](LICENSE), [`licenses/texts/MIT-Endfield-Codex.txt`](licenses/texts/MIT-Endfield-Codex.txt) |
| Generic/category vector icons derived from Lucide (including Feather-derived icons) | Lucide Contributors; Feather portions © Cole Bemis | ISC + MIT — [`licenses/texts/ISC-Lucide.txt`](licenses/texts/ISC-Lucide.txt) |
| Barlow, Chakra Petch, Mikhak, Vazirmatn fonts (unmodified TTFs) | Respective font authors | SIL OFL 1.1 — `licenses/texts/OFL-*.txt` |
| Operator/weapon/gear guides, Learning Academy and Codex text adapted from Endfield Talos Wiki | © Endfield Talos Wiki contributors | CC BY-SA 4.0 — [`licenses/texts/CC-BY-SA-4.0.txt`](licenses/texts/CC-BY-SA-4.0.txt) |
| Arknights: Endfield names, trademarks, referenced factual data and any artwork/media fetched online | © Gryphline / Hypergryph and respective rights holders | Proprietary — not open-licensed; no game artwork is bundled in this repository |
| Runtime libraries (106 resolved artifacts: AndroidX/Compose, Room, Media3, OkHttp, Coil, Kotlin, etc.) | Respective authors | Apache License 2.0 — generated per-library registry in app + [`licenses/texts/Apache-2.0.txt`](licenses/texts/Apache-2.0.txt) |

Full details: [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md),
[`NOTICE`](NOTICE), [`docs/FONTS.md`](docs/FONTS.md) and the in-app
**Settings → Open Source Licenses** page. The MIT license covers only original
source code and original assets created by `@for_example_me`; third-party
material remains under its own terms.

## Before a store release — TODO

- [ ] **Privacy Policy**: not yet written/published. The owner must provide the
      privacy policy text and URL before publishing on Google Play (the app
      stores settings/content locally, has no accounts/analytics/ads, and only
      contacts user-configured endpoints).
- [ ] Review distribution rights and attribution for the referenced wiki text
      and game names, and complete the Google Play Data safety form.
- [ ] Provide store listing assets (screenshots, feature graphic, descriptions).
- [ ] Configure real content sources locally (see above) for production builds
      using permitted endpoints only.
