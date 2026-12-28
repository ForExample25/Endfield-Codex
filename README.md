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

## Public repository vs. full release APK

This public GitHub repository contains **source code, text/data JSON, fonts, project
vectors and documentation only**. To respect the rights of Gryphline / Hypergryph and
third-party media hosts, the repository does **not** track or redistribute official game
artwork, icons, textures, guide images, videos or animations, and it does **not** track a
prebuilt APK. A clean clone builds a source-only debug APK with neutral placeholders.

A **complete, self-contained signed full APK** is built locally from a private external
asset store outside the repository and published as a **GitHub Release asset** with its
SHA-256 checksum:

- Release page: <https://github.com/ForExample25/Endfield-Codex/releases/tag/v0.1.0-beta>
  (`Endfield-Codex-Beta-0.1.0.apk` + `Endfield-Codex-Beta-0.1.0.apk.sha256`)
- **Bundled in the full APK:** 36 operator portraits, 87 weapon icons, 82 weapon full
  illustrations, 30 gear set icons, 291 gear piece icons, 120 Academy/Codex guide images
  (50 item icons, 26 enemy sprites, 37 factory icons, 7 world images), the legacy
  Swordmancer image, 88 original game UI icon resources (63 XML + 25 PNG), all text/data
  JSON, 13 OFL fonts, the license registry and YouTube player HTML. Everything works
  offline and the APK runs standalone without Termux, the asset store or external files.
- **Optional on-demand media:** 36 HD operator splash images and 25 showcase videos stay
  optional downloads described by `content/data/media_manifest.json` with verified URLs and
  SHA-256 in the full APK; they are not baked into the APK.
- **Incomplete releases are blocked:** release Gradle tasks fail when no complete external
  asset store is configured, and the release script validates every required image, icon
  resource and URL before building and verifies the APK contents before staging. Missing
  assets can never be silently dropped into a "complete" release APK.
- **Source-only placeholders:** without external assets only debug builds are allowed;
  whenever an image path has no local file, the UI shows a neutral placeholder (category
  vector, initials tile or image-off icon) and labels the status accordingly. No other
  item's image is substituted. Text-only features work fully offline.
- **No GitHub Actions publishing:** there are no workflows that could publish an incomplete
  APK; publication is an explicit local step with authenticated `gh`.
- **Online and optional paths preserved:** News / Videos / Gallery feeds and optional HD
  splash/video downloads exist in code. In the tracked source JSON endpoints and media URLs
  are empty placeholders; real endpoints come from gitignored `local.properties`, and a
  full build merges `content/data-overlay.json` from the external asset store. A clean
  clone without local configuration reports *Needs config* and optional downloads fail
  cleanly with a "not configured" message.
- **Provenance records:** `content/data/academy_assets.json` and
  `content/data/media_manifest.json` keep attribution, source URLs (for text/wiki
  references), dimensions and SHA-256 hashes. In the public tree the 120 asset records are
  sanitized as `not_bundled` and all 61 optional media URLs are empty; at full-build time
  `generateContentAssets` switches asset statuses to `bundled_local` and restores full
  license/policy wording in the generated APK data without changing tracked files.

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
  and bundled-image / placeholder badges: the full APK shows the bundled artwork
  offline, while source-only builds show neutral placeholders.
- **Codex (Guides → Codex)** — offline text reference with **50 items**
  (search, category and rarity filters, detail pages with uses, sources and
  rarity), **97 glossary terms**, **26 enemies**, **7 world entries** and **37
  factory facilities**, all cross-linked with the relevant lessons. Metadata
  panels show each entry's asset path, source URL/page, verification date and asset
  status (bundled in the full APK; placeholder in source-only builds); missing
  images show neutral placeholders.
- **News, Videos & Gallery** — optional online feeds (official website news /
  video library, official YouTube channel Atom feeds, X and YouTube Data API via
  a user-configured secure proxy) cached in Room for offline reading. Live
  content is fetched at runtime from configured endpoints only; nothing is
  bundled.
- **Optional media downloads** — 36 HD operator splash art entries and 25
  optional showcase videos are described in `content/data/media_manifest.json`
  with sizes and SHA-256 hashes. In the public repo every URL is empty; the full
  release APK carries verified URLs from the external overlay, and files download
  on demand into the app's private cache after size and hash verification.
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

### Source-only public build (no game media)

```bash
# JVM unit tests + Android lint + source-only debug APK (no game images)
gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug

# Verify the tracked public tree is source/text-only and sanitized
python3 tools/check_public_repo.py
```

A clean clone builds and runs with **no local configuration at all** (other than the SDK
path): placeholder source configuration is used, unconfigured online feeds report
`NEEDS_CONFIG`, optional downloads fail cleanly, and `assembleDebug` produces a source-only
debug APK with neutral placeholders. Release tasks (`assembleRelease`, `bundleRelease`) are
intentionally blocked when the complete external asset store is absent: they fail with a
clear error instead of producing an incomplete release APK.

### Complete full APK (offline images + signed release)

The full build requires a private external asset store **outside** the repository:

```text
$ENDFIELD_ASSETS_DIR/            # default: ~/endfield-codex-assets
├── assets/                      # 647 required WebP images (operators/weapons/gear/guides)
├── res/drawable/                # 63 original game UI drawable XML icons
├── res/drawable-nodpi/          # 25 original game UI PNG icons (20 override placeholders)
└── content/data-overlay.json    # real source URLs + 61 optional media URLs + config wording
```

Set `ENDFIELD_ASSETS_DIR` (or pass `--assets-dir`, or Gradle `-Pendfield.assetsDir=...`),
configure release signing (below), then run:

```bash
# Validate store -> build debug + signed release -> verify both APKs -> stage dist/ + SHA-256
tools/build-full-release.sh --assets-dir "$ENDFIELD_ASSETS_DIR"

# Include JVM unit tests and lint in the same run
tools/build-full-release.sh --assets-dir "$ENDFIELD_ASSETS_DIR" --with-checks
```

For advanced/manual runs:

```bash
gradle :app:generateContentAssets :app:stageExternalAssets :app:assembleDebug :app:assembleRelease \
  -Pendfield.assetsDir="$ENDFIELD_ASSETS_DIR"
python3 tools/verify_apk.py --repo . --assets-dir "$ENDFIELD_ASSETS_DIR" \
  --apk app/build/outputs/apk/debug/app-debug.apk --mode debug
python3 tools/verify_apk.py --repo . --assets-dir "$ENDFIELD_ASSETS_DIR" \
  --apk app/build/outputs/apk/release/app-release.apk --mode release
```

Outputs:

- **Full signed release APK staged locally (gitignored):**
  `dist/Endfield-Codex-Beta-0.1.0.apk`
- **SHA-256 file:** `dist/Endfield-Codex-Beta-0.1.0.apk.sha256`
- Debug full output: `app/build/outputs/apk/debug/app-debug.apk` (verified to contain all
  647 images, 88 game icons and full-build data)
- Release output: `app/build/outputs/apk/release/app-release.apk`
- Published full APK: **GitHub Release asset** on
  <https://github.com/ForExample25/Endfield-Codex/releases/tag/v0.1.0-beta>
  (`Endfield-Codex-Beta-0.1.0.apk`, published together with its `.sha256`).
- The public repository keeps `app/src/main/assets`, `app/src/main/res/drawable` and
  `content/data/` source-only. `gradle :app:stageExternalAssets` copies external media and
  icon resources into `app/build/generated/endfieldExternal` at build time (generated build
  dir, never committed), and a generated `keep.xml` prevents R8/resource shrinking from
  stripping unreferenced game icons.
- `tools/verify_external_assets.py`, `tools/verify_apk.py`,
  `tools/check_public_repo.py`, `tools/build-full-release.sh` and
  `tools/asset-contract.json` are the tracked validation/build contract.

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

If signing is not configured, release tasks refuse to build
(`verifyReleaseSigning`) instead of producing an unsigned APK. `*.jks`,
`*.keystore`, `*.aab`, `*.apk`, `keystore.properties`, `local.properties`,
`local-config/`, `release/` and `dist/` are gitignored. The only tracked media are
the 15 launcher PNGs and 13 OFL TTF fonts.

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
    before assets are packaged for local source-only builds:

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

For a complete build, the overlay is read from
`$ENDFIELD_ASSETS_DIR/content/data-overlay.json` (validated to cover all 484 source URLs
and 61 optional media entries) and takes precedence over `local-config/`.
`generateContentAssets` marks the copied `academy.json` / `academy_codex.json` asset
statuses as `bundled_local`, restores full license/policy wording in
`academy_assets.json`, and `generateLicenses` switches the proprietary/wiki notices to
full-APK wording; none of this changes the tracked `content/data/` files.

Only configure URLs for sources and media you are legally permitted to use. The overlay
never adds media files to the repository.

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

To publish an update, build a complete full APK with `tools/build-full-release.sh`,
then create a GitHub Release on `ForExample25/Endfield-Codex` whose tag/name contains
the new numeric version (e.g. `v0.2.0-beta`) and attach `dist/`'s APK (e.g.
`Endfield-Codex-Beta-0.2.0.apk`) together with its `.sha256` file. The release asset
is never committed to Git. Draft releases and releases without an `.apk` asset are
ignored. The system installer enforces the usual Android rules: the new APK must be
signed with the same signing key as the installed build.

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
icons, wiki CC BY-SA 4.0 text, and the proprietary game-name/data notice). When
built with the external asset store, the generated proprietary and wiki notices
describe the bundled official game artwork/icons under unofficial non-commercial fan
use; in source-only builds they state that the repository bundles no game artwork.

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
| `app/src/main/res/` | Source-only project and Lucide-derived vector placeholder drawables; a complete build overlays 88 original game icon resources (63 XML + 25 PNG, staged in `build/generated/endfieldExternal/res`); 13 OFL font TTFs, project launcher icons, themes and network security config |
| `app/src/main/assets/` | Only `youtube_player.html` (and an empty `news/.gitkeep`); the complete build stages 647 game/guide images plus generated data/licenses from `build/` at build time; **no game media is tracked** |
| `content/data/` | Public text/data JSON: catalog, operators, weapons, gear, `academy.json` (10 stages, 50 lessons, 174 questions), `academy_codex.json` (50 items, 97 glossary terms, 26 enemies, 7 world entries, 37 facilities), `academy_assets.json` (120 provenance records, sanitized `not_bundled`), `media_manifest.json` (61 optional-media records, blank URLs). Merged into `assets/data/` at build time by `generateContentAssets` (full builds transform statuses/licenses/policy in the generated copy) |
| `licenses/texts/` | Canonical license texts (MIT app, Apache-2.0, CC BY-SA 4.0, ISC/MIT Lucide, four OFL fonts) bundled into the offline registry |
| `docs/FONTS.md` | Bundled font families and OFL attribution |
| `docs/CONTENT_PROXY.md` | Optional secure content proxy contract and reference Worker |
| `docs/NEWS_VIDEOS_GALLERY.md` | Online News / Video / Gallery subsystem documentation |
| `docs/licenses/` | OFL font license texts |

Local-only paths ignored by Git (not part of the public repository):
`local.properties`, `keystore.properties`, `local-config/`, `dist/`, `release/`,
`app/build/`, `.gradle/`, `.kotlin/`, `source_assets/`, `optimized_media/`,
`scripts/`, `ASSETS.md`, internal audit files under `docs/`. The external asset
store (`$ENDFIELD_ASSETS_DIR`, default `~/endfield-codex-assets`) lives outside the
repository. No APK/AAB or game image/icon is tracked in Git.

## Licenses & credits

| Material | Ownership / author | License |
| --- | --- | --- |
| Endfield Codex source code and original project assets (logo, launcher icons, project vectors, documentation) | Copyright (c) 2026 `@for_example_me` | MIT — [`LICENSE`](LICENSE), [`licenses/texts/MIT-Endfield-Codex.txt`](licenses/texts/MIT-Endfield-Codex.txt) |
| Generic/category vector icons derived from Lucide (including Feather-derived icons) | Lucide Contributors; Feather portions © Cole Bemis | ISC + MIT — [`licenses/texts/ISC-Lucide.txt`](licenses/texts/ISC-Lucide.txt) |
| Barlow, Chakra Petch, Mikhak, Vazirmatn fonts (unmodified TTFs) | Respective font authors | SIL OFL 1.1 — `licenses/texts/OFL-*.txt` |
| Operator/weapon/gear guides, Learning Academy and Codex text adapted from Endfield Talos Wiki | © Endfield Talos Wiki contributors | CC BY-SA 4.0 — [`licenses/texts/CC-BY-SA-4.0.txt`](licenses/texts/CC-BY-SA-4.0.txt) |
| Arknights: Endfield names, trademarks, game artwork/icons/guide images, referenced factual data and optional online media | © Gryphline / Hypergryph and respective rights holders | Proprietary — not open-licensed; game artwork/icons are bundled only in the complete full APK built from the external store for unofficial non-commercial fan use, and are not present in the public Git repository |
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
- [ ] Before distributing full APKs beyond the current fan beta, confirm
      permissions/rights for each external game image/icon source and honor
      rights-holder removal requests. Keep the external asset store private and
      outside Git.
