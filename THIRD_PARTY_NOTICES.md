# Third-Party Notices

Endfield Codex is an unofficial, non-commercial fan companion app for
Arknights: Endfield. The MIT license in [`LICENSE`](LICENSE) covers only the
original source code and original assets created by `@for_example_me`. The
materials listed below remain under their own licenses and copyrights.

This public repository is **source-and-text only** and bundles no official game
artwork, icons, textures, videos, animations or third-party-downloaded media.
See [`README.md`](README.md#media-policy-of-this-public-repository).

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
- **No wiki or game images are bundled.** `content/data/academy_assets.json`
  records the 120 image paths referenced by Academy/Codex lessons and entries
  (50 item icons, 26 enemy sprites, 37 facility icons, 7 world images) for
  provenance only, with their source URLs, attribution and
  `status: "not_bundled"`. The app displays neutral placeholders instead.

## Game names, data, videos & trademarks (proprietary)

Arknights: Endfield and all related game names, logos, icons, artwork,
character designs, portraits, weapon illustrations, gear icons, class/element/
weapon icons, textures, videos, animations and game data are the property of
**Gryphline / Hypergryph** and their respective rights holders.

These materials are **not** open-licensed. This public repository bundles **no**
game artwork, icons, textures, videos, animations or third-party-downloaded
media, and does not redistribute them. Game names, item/enemy/facility names and
factual data are referenced only for informational, non-commercial fan use and
are excluded from the MIT license. Any optional media downloads are disabled in
the public build and only become available if a local build is configured with
URLs for sources the builder is permitted to use; live News / Video / Gallery
content is fetched at runtime from endpoints configured locally by the user.
Endfield Codex is not affiliated with, endorsed by, sponsored by, or approved by
Gryphline / Hypergryph. Rights holders may contact `@for_example_me` to request
removal of any material.

## Trademarks & external services

YouTube, X (Twitter), Telegram and Android are trademarks of their respective
owners. Optional online features use the official public YouTube Atom feeds,
the YouTube IFrame Player API, and (when the user configures a secure proxy)
the YouTube Data API v3 and X API v2. Media and content from external sources
remain the property of their respective owners.
