<p align="center">
  <img src="docs/assets/hero-banner.webp" alt="Endfield Codex — offline companion for Arknights: Endfield" width="100%" />
</p>

# Endfield Codex

**Unofficial, offline-first companion app for Arknights: Endfield**, built with Kotlin and Jetpack Compose. It works in English and Persian (RTL) and keeps its core catalog, lessons and Codex available without an internet connection.

> Endfield Codex is not affiliated with, endorsed by, sponsored by, or approved by Gryphline / Hypergryph. Arknights: Endfield and related game names, logos, artwork, characters and data belong to their respective rights holders. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) and [LICENSE](LICENSE).

- **Repository:** <https://github.com/ForExample25/Endfield-Codex>
- **Latest release:** <https://github.com/ForExample25/Endfield-Codex/releases/tag/v0.1.0-beta>

## About the App

Endfield Codex is a fan-made guide and reference app for Arknights: Endfield. It brings together an offline operator/weapon/gear catalog, a structured Learning Academy, a searchable Codex for items, enemies, world entries and factory facilities, a materials calculator, and optional official news, video and gallery feeds in one bilingual interface.

The app is designed to stay useful offline: bundled text, progress and saved feeds work without a connection, while online features only contact endpoints you configure locally.

## Features

- **Offline catalog** — 36 operators, 87 weapons, 291 gear pieces, 30 gear sets, guide text and a materials calculator in English and Persian (RTL).
- **Learning Academy (Guides → Academy)** — 10 stages × 5 lessons = 50 lessons, 174 explained quiz questions and 386 minutes of material. Includes category chips, keyword search, stage/overall progress, Continue Learning, quiz retries, Mark as Completed and previous/next lesson navigation. Progress persists across restarts.
- **Codex (Guides → Codex)** — 50 items, 97 glossary terms, 26 enemies, 7 world entries and 37 factory facilities with search, filters, detail pages, cross-links and source/verification metadata.
- **News, Videos & Gallery** — optional online feeds organized as sub-tabs inside **News**, with search, filters, favorites, saved state for offline reading and an in-app reader/player/gallery viewer.
- **Optional media downloads** — 36 HD operator splash images and 25 showcase videos download on demand after size and SHA-256 verification.
- **Settings & updates** — dark/light theme, English/Persian language, content source and secure proxy controls, storage management, GitHub Releases update checking/download/install, and an offline Open Source Licenses page.
- **Bilingual interface** — complete English and Persian (RTL) UI across the app.

## Screenshots

Real screenshots of the current release build, stored in [`docs/assets/screenshots/`](docs/assets/screenshots/).

<table>
  <tr>
    <td width="33%" align="center" valign="top">
      <img src="docs/assets/screenshots/home-screen.webp" alt="Home Screen" width="100%" /><br />
      <sub><b>Home Screen</b></sub>
    </td>
    <td width="33%" align="center" valign="top">
      <img src="docs/assets/screenshots/guides-academy.webp" alt="Guides and Learning Academy" width="100%" /><br />
      <sub><b>Guides &amp; Learning Academy</b></sub>
    </td>
    <td width="33%" align="center" valign="top">
      <img src="docs/assets/screenshots/lesson-detail.webp" alt="Lesson Detail" width="100%" /><br />
      <sub><b>Lesson Detail</b></sub>
    </td>
  </tr>
  <tr>
    <td width="33%" align="center" valign="top">
      <img src="docs/assets/screenshots/codex-library.webp" alt="Codex Library" width="100%" /><br />
      <sub><b>Codex Library</b></sub>
    </td>
    <td width="33%" align="center" valign="top">
      <img src="docs/assets/screenshots/item-codex.webp" alt="Item Codex" width="100%" /><br />
      <sub><b>Item Codex</b></sub>
    </td>
    <td width="33%" align="center" valign="top">
      <img src="docs/assets/screenshots/enemy-codex.webp" alt="Enemy Codex" width="100%" /><br />
      <sub><b>Enemy Codex</b></sub>
    </td>
  </tr>
  <tr>
    <td width="33%" align="center" valign="top">
      <img src="docs/assets/screenshots/world-codex.webp" alt="World Codex" width="100%" /><br />
      <sub><b>World Codex</b></sub>
    </td>
    <td width="33%" align="center" valign="top">
      <img src="docs/assets/screenshots/operators-roster.webp" alt="Operators Roster" width="100%" /><br />
      <sub><b>Operators Roster</b></sub>
    </td>
    <td width="33%" align="center" valign="top">
      <img src="docs/assets/screenshots/operator-detail.webp" alt="Operator Details" width="100%" /><br />
      <sub><b>Operator Details</b></sub>
    </td>
  </tr>
  <tr>
    <td width="33%" align="center" valign="top">
      <img src="docs/assets/screenshots/materials-calculator.webp" alt="Materials Calculator" width="100%" /><br />
      <sub><b>Materials Calculator</b></sub>
    </td>
    <td width="33%" align="center" valign="top">
      <img src="docs/assets/screenshots/news-center.webp" alt="News Center" width="100%" /><br />
      <sub><b>News Center</b></sub>
    </td>
    <td width="33%" align="center" valign="top">
      <img src="docs/assets/screenshots/video-center.webp" alt="Video Center" width="100%" /><br />
      <sub><b>Video Center</b></sub>
    </td>
  </tr>
  <tr>
    <td width="33%" align="center" valign="top">
      <img src="docs/assets/screenshots/media-gallery.webp" alt="Media Gallery" width="100%" /><br />
      <sub><b>Media Gallery</b></sub>
    </td>
    <td width="33%" align="center" valign="top">
      <img src="docs/assets/screenshots/settings.webp" alt="Settings" width="100%" /><br />
      <sub><b>Settings</b></sub>
    </td>
    <td width="33%"></td>
  </tr>
</table>

## Download & Installation

The public GitHub repository contains **source code, text/data JSON, fonts, project vectors, documentation and UI screenshots only**. It does not redistribute standalone game media files (artwork, icons, textures, guide images, videos or animations) and does not track a prebuilt APK. A clean clone builds a source-only debug APK with neutral placeholders.

The complete, self-contained signed APK is published as a **GitHub Release asset**:

1. Open the [v0.1.0-beta release](https://github.com/ForExample25/Endfield-Codex/releases/tag/v0.1.0-beta).
2. Download `Endfield-Codex-Beta-0.1.0.apk` and its `.sha256` file.
3. Verify the checksum (optional):
   ```bash
   sha256sum -c Endfield-Codex-Beta-0.1.0.apk.sha256
   ```
4. Allow installation from unknown sources for your file manager/browser and install the APK.

**Requirements:** Android 8.0+ (`minSdk 26`). The full APK works standalone without Termux or any external asset folder; optional HD media downloads are fetched on demand.

<details>
<summary><b>Full APK contents and public-repository policy</b></summary>

- **Bundled in the full APK:** 36 operator portraits, 87 weapon icons, 82 weapon illustrations, 30 gear set icons, 291 gear piece icons, 120 Academy/Codex guide images, the legacy Swordmancer image, 88 original game UI icon resources, all text/data JSON, 13 OFL fonts, licenses and the YouTube player HTML.
- **Optional media:** 36 HD operator splash images and 25 showcase videos are described in `content/data/media_manifest.json` with verified URLs and SHA-256 hashes, and are downloaded on demand into private app storage.
- **Incomplete releases are blocked:** release Gradle tasks fail if the private external asset store is missing or incomplete; the release script validates every required asset before building and verifies the APK contents.
- **Public source builds:** without external assets only debug builds are allowed; missing images show neutral placeholders. Online endpoints are empty placeholders in the tracked source and are supplied locally through gitignored configuration.
- **Tracked media:** the repository tracks only the app launcher PNGs, OFL font TTFs, and documentation images under `docs/assets/`.

</details>

## Building from Source

**Requirements:** JDK 17, Android SDK Platform 35, Build-Tools 35, Gradle 8.9+ (wrapper references Gradle 8.11.1; Android Gradle Plugin 8.7.3, Kotlin 2.0.21, KSP 2.0.21-1.0.28).

Create a gitignored `local.properties` (or export `ANDROID_HOME` / `ANDROID_SDK_ROOT`):

```properties
sdk.dir=/path/to/Android/Sdk
```

```bash
# Unit tests + lint + source-only debug APK (no game images)
gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug

# Verify the tracked public tree is source/text-only and sanitized
python3 tools/check_public_repo.py
```

<details>
<summary><b>Complete full APK and release signing</b></summary>

The full build needs a private external asset store outside the repository (default `~/endfield-codex-assets`) containing `assets/`, `res/drawable/`, `res/drawable-nodpi/` and `content/data-overlay.json`. See [tools/asset-contract.json](tools/asset-contract.json) for the exact contract.

```bash
# Validate store -> build debug + signed release -> verify APKs -> stage dist/ + SHA-256
tools/build-full-release.sh --assets-dir "$ENDFIELD_ASSETS_DIR"

# Include unit tests and lint in the same run
tools/build-full-release.sh --assets-dir "$ENDFIELD_ASSETS_DIR" --with-checks
```

Release signing is never stored in Git. Configure one of:

1. Environment variables: `ENDFIELD_KEYSTORE_FILE`, `ENDFIELD_KEYSTORE_PASSWORD`, `ENDFIELD_KEY_ALIAS`, `ENDFIELD_KEY_PASSWORD`.
2. A gitignored `keystore.properties` at the project root:
   ```properties
   storeFile=/absolute/path/to/release.jks
   storePassword=...
   keyAlias=...
   keyPassword=...
   ```

If signing is not configured, release tasks refuse to build instead of producing an unsigned APK. Release builds enable R8 code and resource shrinking; debug builds stay unminified. See [docs/NEWS_VIDEOS_GALLERY.md](docs/NEWS_VIDEOS_GALLERY.md) and [docs/CONTENT_PROXY.md](docs/CONTENT_PROXY.md) for the optional online content subsystem.

</details>

## Version Information

| Item | Value |
| --- | --- |
| Current release | Public Beta 0.1.0 (`0.1.0-beta`) |
| Version code | 1001 |
| Package name | `com.fem.endfield_codex` |
| Minimum Android | 8.0 (API 26) |
| Target / compile SDK | 35 |
| Game data version | 1.7 |
| Content reviewed | 2026-12-28 |
| Core language support | English, Persian (RTL) |

## Tech Stack

| Area | Tools / Libraries |
| --- | --- |
| Language & build | Kotlin 2.0.21, Gradle 8.9+ (wrapper 8.11.1), Android Gradle Plugin 8.7.3, KSP 2.0.21-1.0.28 |
| UI | Jetpack Compose, Material 3, Navigation, responsive phone layouts with RTL support |
| Data & offline | Room, DataStore, bundled JSON assets, WorkManager background sync |
| Media & networking | Media3, OkHttp, Coil |
| Platform | Android SDK 35, JDK 17, R8/ProGuard release shrinking, FileProvider, Android 12+ splash screen API |
| Validation tooling | Python scripts in `tools/` for public-repo, asset-contract and APK verification |

## Licenses & Credits

| Material | Ownership / author | License |
| --- | --- | --- |
| Endfield Codex source code, logo, launcher icons, project vectors and documentation | Endfield Codex contributors | MIT — [LICENSE](LICENSE) |
| Generic/category vector icons derived from Lucide | Lucide Contributors; Feather portions © Cole Bemis | ISC + MIT — [ISC-Lucide.txt](licenses/texts/ISC-Lucide.txt) |
| Barlow, Chakra Petch, Mikhak and Vazirmatn fonts (unmodified TTFs) | Respective font authors | SIL OFL 1.1 — [licenses/texts/](licenses/texts/) and [docs/FONTS.md](docs/FONTS.md) |
| Guide, Learning Academy and Codex text adapted from Endfield Talos Wiki | © Endfield Talos Wiki contributors | CC BY-SA 4.0 — [CC-BY-SA-4.0.txt](licenses/texts/CC-BY-SA-4.0.txt) |
| Arknights: Endfield names, trademarks, game artwork/icons, referenced factual data and optional online media | © Gryphline / Hypergryph and respective rights holders | Proprietary — unofficial non-commercial fan use; game media is bundled only in the full APK built from the external store and is not present as standalone assets in the public Git repository |
| Runtime libraries (AndroidX/Compose, Room, Media3, OkHttp, Coil, Kotlin, etc.) | Respective authors | Apache License 2.0 — [Apache-2.0.txt](licenses/texts/Apache-2.0.txt); full registry in the app under Settings → Open Source Licenses |

Full details: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md), [NOTICE](NOTICE), [docs/FONTS.md](docs/FONTS.md) and [docs/licenses/](docs/licenses/). The MIT license covers only original source code and original assets created by the project authors; third-party material remains under its own terms.
