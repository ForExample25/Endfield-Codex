# Bundled Fonts

All interface text renders offline with fonts compiled into the APK. No font is
fetched at runtime, and no downloadable font provider (Google Fonts) is used.
Every bundled file is TrueType (`.ttf`) placed in `app/src/main/res/font/` and
wired through `Fonts.kt` (`endfieldTypography(fa)`), which chooses the family
set from the current language (Persian = `fa`, otherwise English).

## Families and usage

| Language | Role | Family | Bundled weights (resource names) | Family version | Source | License |
| --- | --- | --- | --- | --- | --- | --- |
| English | Display / headings | **Chakra Petch** | SemiBold (`chakra_petch_semibold.ttf`), Bold (`chakra_petch_bold.ttf`) | 1.000 | [google/fonts `ofl/chakrapetch`](https://github.com/google/fonts/tree/main/ofl/chakrapetch) (upstream: Cadson Demak / m4rc1e) | SIL OFL 1.1 |
| English | Body / UI | **Barlow** | Regular (`barlow_regular.ttf`), Medium (`barlow_medium.ttf`), SemiBold (`barlow_semibold.ttf`), Bold (`barlow_bold.ttf`) | 1.408 | [google/fonts `ofl/barlow`](https://github.com/google/fonts/tree/main/ofl/barlow) (upstream: Jeremy Tribby) | SIL OFL 1.1 |
| Persian | Display / headings | **Mikhak** | SemiBold (`mikhak_semibold.ttf`), Bold (`mikhak_bold.ttf`), Black (`mikhak_black.ttf`) | 3.4 | [aminabedi68/Mikhak](https://github.com/aminabedi68/Mikhak) | SIL OFL 1.1 |
| Persian | Body / UI | **Vazirmatn** | Regular (`vazirmatn_regular.ttf`), Medium (`vazirmatn_medium.ttf`), SemiBold (`vazirmatn_semibold.ttf`), Bold (`vazirmatn_bold.ttf`) | 33.003 | [rastikerdar/vazirmatn](https://github.com/rastikerdar/vazirmatn) | SIL OFL 1.1 |

Total: 13 TTF files.

## Weight mapping

`endfieldTypography(fa)` maps Material 3 `Typography` slots to the bundled
families:

- `displayLarge/Medium/Small`, `headline*`, `title*` → Chakra Petch (EN) / Mikhak (FA)
- `bodyLarge/Medium/Small`, `label*` → Barlow (EN) / Vazirmatn (FA)

Material 3 weights map as `Normal→Regular`, `Medium→Medium`,
`SemiBold→SemiBold`, `Bold/Black→Bold` (Mikhak also has a dedicated Black
weight). Persian glyph metrics (especially Mikhak's tall ascenders/descenders)
require extra line height, so for `fa` the line heights are derived from each
style's font size (1.45–1.5× for display/title, 1.65× for body, 1.55× for
labels) while English keeps Material defaults. `MaterialTheme` also switches
layout direction with the existing app language setting (`Fa` composition
local).

Mikhak and Vazirmatn include Latin glyphs, so mixed Persian/English strings
(such as operator names, numbers, or English catalog terms shown inside the
Persian UI) stay in one coherent family without per-span font switching.

## Licenses

All four families are distributed under the **SIL Open Font License, Version
1.1**. The full license texts (including each project's copyright line) are
shipped in the repository and inside the app's offline license registry
(Settings → Open Source Licenses):

- `licenses/texts/OFL-ChakraPetch.txt`
- `licenses/texts/OFL-Barlow.txt`
- `licenses/texts/OFL-Mikhak.txt`
- `licenses/texts/OFL-Vazirmatn.txt`

The font binaries are unmodified copies from the upstream releases / Google
Fonts repository. No Reserved Font Name is changed.

## Offline verification

- Fonts are Android `res/font` resources, packaged inside the APK; no network
  permission is required for text rendering.
- Verified on the emulator with both language settings: English renders in
  Chakra Petch / Barlow; Persian renders in Mikhak / Vazirmatn with correct RTL
  shaping and connected Persian letters.
- No missing-glyph boxes (tofu) were observed in the tested screens.

## Adding or changing a font

1. Place the TTF(s) under `app/src/main/res/font/` with lowercase
   underscore names (`a–z`, `0–9`, `_` only; Android resource naming rules).
2. Add `Font(R.font.<name>, FontWeight.<weight>)` entries in `Fonts.kt` and
   update the family/role constants there.
3. Add or update the OFL license text in `licenses/texts/` (and register the
   font in the asset notices in `app/build.gradle.kts`).
4. Rebuild and check both English and Persian/RTL screens for clipped glyphs
   and broken shaping; Persian line heights may need adjustment in
   `endfieldTypography`.
