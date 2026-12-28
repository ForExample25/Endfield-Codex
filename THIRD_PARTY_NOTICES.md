# Third-Party Notices

Endfield Codex is an unofficial, non-commercial fan companion app for
Arknights: Endfield. The MIT license in [`LICENSE`](LICENSE) covers only the
original source code and original assets created by `@for_example_me`. The
materials listed below remain under their own licenses and copyrights.

This public repository contains **source code, text data, fonts and project
vectors** and tracks no prebuilt APK and no official game artwork, icons,
textures, videos, animations or third-party-downloaded media. A complete signed
full APK is built locally from a private external asset store outside Git and
published as a **GitHub Release asset** together with its SHA-256 checksum. See
[`README.md`](README.md#public-repository-vs-full-release-apk).

A complete, offline machine-generated list of every runtime dependency (name,
version, license, copyright/attribution, source link and full license text) and
every third-party asset notice is bundled inside the app under
**Settings → Open Source Licenses** (`assets/licenses/licenses.json`, generated
at build time by `gradle :app:generateLicenses` from the resolved
`releaseRuntimeClasspath` and `licenses/texts/`).

## Runtime libraries (106 resolved artifacts)

All runtime libraries resolved for the release build (AndroidX / Jetpack
Compose, Material 3, Activity, Navigation, Lifecycle, Room, WorkManager,
Media3 / ExoPlayer, DataStore, Core, core-splashscreen, Coil, OkHttp / Okio,
Kotlin stdlib, kotlinx.coroutines, Guava, etc.) are licensed under the
**Apache License, Version 2.0**.

- Full license text:
  [`licenses/texts/Apache-2.0.txt`](licenses/texts/Apache-2.0.txt)
- Per-library copyright, version and source links: generated at build time and
  shown in the app under Settings → Open Source Licenses → Libraries.
- Test-only dependencies (JUnit) are not shipped in the release APK/AAB.

## Fonts

The app bundles unmodified TrueType fonts under the **SIL Open Font License,
Version 1.1**:

| Font family | Copyright | License text |
| --- | --- | --- |
| Barlow | Copyright 2017 The Barlow Project Authors | [`licenses/texts/OFL-Barlow.txt`](licenses/texts/OFL-Barlow.txt) |
| Chakra Petch | Copyright The Chakra Petch Project Authors | [`licenses/texts/OFL-ChakraPetch.txt`](licenses/texts/OFL-ChakraPetch.txt) |
| Mikhak | Copyright 2022 The Mikhak Project Authors | [`licenses/texts/OFL-Mikhak.txt`](licenses/texts/OFL-Mikhak.txt) |
| Vazirmatn | Copyright 2015 The Vazirmatn Project Authors | [`licenses/texts/OFL-Vazirmatn.txt`](licenses/texts/OFL-Vazirmatn.txt) |

See [`docs/FONTS.md`](docs/FONTS.md) for weights, usage and sources.

## Icons & project artwork

- **Lucide icons** (including Feather-derived icons): ISC License, Copyright
  (c) 2026 Lucide Icons and Contributors; Feather-derived icons Copyright
  (c) 2013-present Cole Bemis. Full text:
  [`licenses/texts/ISC-Lucide.txt`](licenses/texts/ISC-Lucide.txt). The app's
  generic UI, category, element, class and weapon placeholders are simple
  Android VectorDrawables derived from Lucide icon geometry; they are not
  official game icons.
- **Original game UI icon resources (full APK only):** a complete build
  overlays 88 original game icon resources (63 VectorDrawable XMLs and 25 PNGs,
  including rarity, class, element, weapon and brand icons) from the private
  external asset store into the generated build resources. They are game
  artwork © Gryphline / Hypergryph and are included only in the complete full
  APK for unofficial non-commercial fan reference; the public Git repository
  keeps neutral placeholder vectors instead.
- **Endfield Codex logo** (`ic_codex_logo`, adaptive launcher icons, splash
  logo): original artwork created for this fan project, MIT licensed
  ([`licenses/texts/MIT-Endfield-Codex.txt`](licenses/texts/MIT-Endfield-Codex.txt)).
  No official game emblem is included.

## Community guide content (CC BY-SA 4.0)

Operator, weapon and gear guide text, plus the **Learning Academy** lessons,
quizzes and glossary (10 stages, 50 lessons, 174 quiz questions, 97 terms) and
the **Codex** entries (50 items, 26 enemies, 7 world entries, 37 factory
facilities) adapted from **Endfield Talos Wiki** community content, are used
under the **Creative Commons Attribution-ShareAlike 4.0 International
(CC BY-SA 4.0)** license.

- Source: Endfield Talos Wiki (`https://endfield.wiki.gg`) — Cargo tables
  `Items`, `Enemies`, `Facilities`, `Operators`, `Weapons`, `Gears`,
  `GearSets`, plus wiki pages, reviewed 2026-12-28 for game version 1.7.
- Attribution: © Endfield Talos Wiki contributors.
- Full license text:
  [`licenses/texts/CC-BY-SA-4.0.txt`](licenses/texts/CC-BY-SA-4.0.txt)
- Adapted text remains available under CC BY-SA 4.0; attribution is shown in
  the app under Settings → Open Source Licenses → Assets.
- **Public repository:** no wiki or game images are tracked.
  `content/data/academy_assets.json` records the 120 image paths referenced by
  Academy/Codex lessons and entries (50 item icons, 26 enemy sprites, 37
  facility icons, 7 world images) in sanitized form (`status: "not_bundled"`)
  with source URLs and attribution for provenance. Source-only builds display
  neutral placeholders instead.
- **Complete full APK:** 120 guide images mirrored from the Endfield Talos Wiki
  (plus operator portraits, weapon and gear illustrations and game icons from
  the external asset store) are bundled for offline use. In that build
  `academy_assets.json` is generated with `status: "bundled_local"` and full
  attribution: game artwork © Gryphline / Hypergryph — unofficial
  non-commercial fan use; mirrored via Endfield Talos Wiki (wiki text CC BY-SA
  4.0). Missing assets use a neutral category placeholder and are recorded
  under `missing`; no other item's icon is substituted.

## Game names, data, videos & trademarks (proprietary)

Arknights: Endfield and all related game names, logos, icons, artwork,
character designs, portraits, weapon illustrations, gear icons, class/element/
weapon icons, textures, videos, animations and game data are the property of
**Gryphline / Hypergryph** and their respective rights holders.

These materials are **not** open-licensed. The public Git repository tracks
**no** game artwork, icons, textures, videos, animations or third-party-downloaded
media. Game names, item/enemy/facility names and factual data are referenced
only for informational, non-commercial fan use and are excluded from the MIT
license. The complete full APK (built locally from the private external asset
store and published as a GitHub Release asset) includes official game artwork,
icons, textures, facility/enemy/item images, guide images and operator
portraits for offline unofficial non-commercial fan use; the generated in-app
license registry describes this. 36 HD operator splash images and 25 showcase
videos remain optional on-demand downloads described by
`content/data/media_manifest.json` (verified URLs and SHA-256 are present only
in the full build; the public tree keeps them empty). Live News / Video /
Gallery content is fetched at runtime from endpoints configured locally by the
user. Endfield Codex is not affiliated with, endorsed by, sponsored by, or
approved by Gryphline / Hypergryph. Rights holders may contact
`@for_example_me` to request removal of any material.

## Trademarks & external services

YouTube, X (Twitter), Telegram and Android are trademarks of their respective
owners. Optional online features use the official public YouTube Atom feeds,
the YouTube IFrame Player API, and (when the user configures a secure proxy)
the YouTube Data API v3 and X API v2. Media and content from external sources
remain the property of their respective owners.
