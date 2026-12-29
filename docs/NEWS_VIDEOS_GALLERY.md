# News Center, Video Center & Media Gallery (online content)

This document covers the online content subsystem added for the News / Videos /
Gallery feature set: architecture, connected sources, category rules, offline
behaviour, security, test coverage and current limitations.

> Version note: the feature was developed on top of **v0.5 (versionCode 5)**
> and initially versioned as **v0.6 (versionCode 6)**. The project was
> subsequently re-versioned for its public **Endfield Codex Beta 0.1.0**
> (`versionName 0.1.0-beta`, `versionCode 1001`) release; the content feature is
> part of that build. See `README.md` for the current release identity.

## 1. What was added

| Area | Entry point | Notes |
| --- | --- | --- |
| News Center | Bottom nav **News** → **News** sub-tab | Official website news, notices and events; search, category/source filters, Favorites, Read later, incremental loading, "Load older bulletins" paging, refresh + last-sync status, full in-app reader with images and original-source link |
| Video Center | Bottom nav **News** → **Videos** sub-tab | Official website video library + official YouTube channel Atom feeds (+ optional YouTube Data API v3 through a secure proxy); search, category/source filters, Favorites, sorting newest-first, incremental loading; in-app playback |
| Media Gallery | Bottom nav **News** → **Gallery** sub-tab | 2-column adaptive grid of official operator artwork, trailer key visuals and bulletin images; search, category/source filters; full-screen pager with pinch/double-tap zoom, pan, previous/next, save-to-Pictures, share link, source info |
| Home → Latest Updates | Home | Latest news, latest video, latest official trailer and newest images from the local cache |
| Settings → Content Sources | Settings | Per-source enable/disable, status, item counts, last sync, Test connection, automatic update interval, secure proxy URL |
| Background sync | WorkManager | `ContentSyncWorker` + `SyncScheduler`, network-constrained, interval 1/3/6/12/24 h or Manual only |

## 2. Architecture

```
official websites / YouTube feeds / (proxy: YouTube Data API, X API)
        │  HttpClient (IO, retries, timeouts, gzip, HTTPS-only, size caps)
        ▼
Providers (independent adapters, isolated failures)
  OfficialWebsiteNewsProvider   OfficialWebsiteNewsProvider.fetchDetail
  OfficialVideoLibraryProvider  YouTubeRssProvider (x3 channels)
  YouTubeDataApiProvider (proxy, needs key)  XSocialProvider (proxy, needs key)
  OfficialMediaProvider (operator artwork, video covers, bulletin & inline images)
        │  validated + normalised entities, de-duplicated & merged
        ▼
ContentStore (sync orchestration, merge rules, paging cursors, per-source status)
        │
        ├── Room (Db v3): news_items, video_items, gallery_items, source_status, sync_meta
        ├── DataStore preferences: refresh interval, disabled sources, proxy URL
        └── WorkManager: periodic background sync
        ▼
ContentViewModel (StateFlows) ──► Compose screens
```

Key files (package `com.fem.endfield_codex`):

| File | Responsibility |
| --- | --- |
| `ContentModels.kt` | Source catalog, categories, labels, formatting helpers, sync status models |
| `ContentClassify.kt` | Deterministic category classifiers, HTML entity decoder, article HTML → `BodyBlock` parser, YouTube id parser, YouTube Atom feed parser, body JSON codec |
| `ContentNet.kt` | `HttpClient` (retries with exponential backoff, `Retry-After`, redirects, gzip, size cap, no logging of URLs/headers), `NetworkMonitor` |
| `ContentProviders.kt` | All providers / adapters (one class per source) |
| `ContentDb.kt` | Room entities + DAOs for news, videos, gallery, source status, sync metadata |
| `ContentStore.kt` | Repository: parallel sync, failure isolation, merge/de-dup, read/favourite preservation, paging, detail fetch, source tests |
| `ContentViewModel.kt` | UI state, sync triggers (launch / resume debounce / manual), paging, item actions, settings |
| `ContentSyncWorker.kt` | `CoroutineWorker` + `SyncScheduler` (unique periodic work) |
| `ContentUi.kt` | Shared widgets, News Center, News reader, Home Latest Updates |
| `VideoUi.kt` | Video Center, video detail, in-app player controls & fullscreen |
| `YouTubePlayer.kt` + `assets/youtube_player.html` | Official YouTube IFrame Player API wrapper inside a WebView with a JavaScript bridge |
| `GalleryUi.kt` | Gallery grid, full-screen viewer, zoom/pan, save/share |
| `ContentSettingsUi.kt` | Settings → Content Sources panel |
| `ContentActions.kt` | Open external links, share sheet, MediaStore image saving |
| `Data.kt` | `Db` v3 (adds five content tables to the existing database) |

All network work runs on `Dispatchers.IO`; UI observes Room/StateFlow only.

## 3. Connected sources (real, enabled by default unless noted)

Endpoints and channel ids are compiled into `BuildConfig` from local-only
configuration (`local.properties` / environment variables, see
`local.properties.example`); the public repository ships placeholders and
unconfigured sources report **Needs config** instead of calling anything.
Counts and statuses in the table below are from a development verification run
with live source configuration; a clean clone starts empty until sources are
configured locally, and no online media is bundled in the repository.

| Source id | Provider | What it provides | Auth | Status |
| --- | --- | --- | --- | --- |
| `official_site_news` | `OfficialWebsiteNewsProvider` | 148 official bulletins (news 31, notices 105, events 12) via the official website CMS JSON API; full article HTML + inline images via `/api/bulletin/{id}` | none | **Connected** |
| `official_video_library` | `OfficialVideoLibraryProvider` | 36 official videos (CHARACTER 15, SPECIAL 13, VERSION 8) with covers, YouTube ids, official categories and publish dates | none | **Connected** |
| `youtube_official_en` | `YouTubeRssProvider` | Latest 15 uploads of the official English channel (`UCowPaVRBzg8CE6K4CB6LJfw`) via the public Atom feed (title, description, thumbnail, publish date, views, shorts/watch link) | none | **Connected** (15 entries) |
| `youtube_hypergryph` | `YouTubeRssProvider` | Public Atom feed of the HYPERGRYPH channel (`UCM4f_gYp1xiw6N2ys3GwqXQ`) | none | Connected, feed currently empty upstream |
| `youtube_official_jp` | `YouTubeRssProvider` | Official Japanese channel (`UCGVCAOZvDH7_fmuRVxkusFQ`) | none | Connected (15 entries) · **disabled by default** |
| `official_media` | `OfficialMediaProvider` | Operator artwork from the official operator page (Character Art), video-library covers (Artwork / Promotional / Character), bulletin covers + inline images (News / Event images) — 138 images after the first sync | none | **Connected** |
| `youtube_data_api` | `YouTubeDataApiProvider` | Official YouTube Data API v3: durations, exact view counts, extra uploads, token paging | **API key on secure proxy** | Implemented · **Needs API key** |
| `x_official` | `XSocialProvider` | Posts of the official X account through the official X API v2 | **Bearer token on secure proxy** | Implemented · **Needs API key** |

Publisher/developer website: the global game site `endfield.gryphline.com`
(operated by Gryphline/Hypergryph) is the official structured source and is
connected. The corporate Hypergryph site exposes no structured Endfield news
feed, and the Hypergryph YouTube channel feed is currently empty; both are
represented honestly rather than filled with placeholder data.

## 4. Category rules

- **News** (`ContentClassify.newsCategory`): Maintenance (title mentions
  maintenance) → Developer News (DEV Comm, Development Insights, …) → Community
  News (Discord, Fan Content, Creator, sharing events, …) → Events (official
  `events` tab or event/headhunting/LTO/web-event/collab keywords) → Game Updates
  (version update notes, pre-download, patch/content update notes, new-version
  guides, tool updates) → Announcements (notices tab or notice/policy/FAQ/… ) →
  Official News (fallback, e.g. general news-tab posts).
- **Videos** (`ContentClassify.videoCategory`): official `CHARACTER` category or
  operator story/showcase/artwork/footage keywords → Character Trailers;
  special program/livestream keywords → Livestreams; gameplay/demo → Gameplay;
  CG/cinematic → Cinematics; DEV Comm/update notes → Developer Videos;
  event keywords → Events; official `VERSION` trailers, trailer/teaser/PV →
  Official Trailers; everything else (including Shorts) → Other Videos.
- **Gallery**: Character Art (`character_art`), Official Artwork (version trailer
  covers), Promotional Images (special trailer covers), Event Images (events tab
  covers/inline images), News Images (news/notices covers and inline images).
  Environment and Wallpapers are present as categories but stay empty until an
  official source actually publishes such images — nothing is fabricated.

## 5. Sync, de-duplication, offline behaviour

- **Immediate cache first**: every screen renders Room data instantly; refresh
  runs in the background.
- **Triggers**: app launch (if never synced or data older than the foreground
  window), app resume (`ON_START`), manual refresh buttons, *Sync all sources
  now* in Settings, and WorkManager periodic work at the configured interval.
- **Refresh interval** (Settings → Content Sources): Manual only, 1, 3, 6
  (default), 12 or 24 hours. Foreground checks run when data is older than
  `min(interval, 1 hour)`; background work runs at the selected interval with a
  network constraint (`syncIfDue` skips a run when a recent sync already happened).
- **Failure isolation**: providers run in parallel; each result is applied
  independently; a broken source is marked **Error** with the reason and never
  blocks others. Disabled sources are skipped and keep showing saved items.
- **De-duplication / merging**:
  - News items are keyed by source + remote id (`site_<cid>`, `x_<tweetId>`).
  - Videos are keyed by YouTube id (`v_<videoId>`) across the website library,
    Atom feeds and the Data API; precedence for fields is website library →
    official channel feed → Data API, while missing durations/views/descriptions
    are filled from whichever source has them.
  - Gallery items use deterministic ids (`char_<key>`, `vcover_<cid>`,
    `ncover_<cid>`, `nimg_<cid>_<hash>_<index>`).
- **User state**: `favorite`, `readLater`, `read` and `isNew` survive every
  refresh. Items discovered after the first sync of a source are flagged **NEW**;
  opening an article/video clears its NEW flag (and marks news as read). Older
  pages fetched via *Load older bulletins* are not flagged NEW.
- **Paging**: first sync loads page 1 of each official tab (52 items); *Load older
  bulletins from the official site* fetches remaining CMS pages (up to 148);
  the UI reveals lists progressively (12 news / 10 videos per step, 24 images per
  grid page with automatic load near the end). YouTube Data API paging tokens are
  stored per channel when a proxy is configured.
- **Offline**: saved news, full article bodies (7-day TTL, refreshed on open),
  video metadata and gallery metadata remain browsable; cached images remain
  visible through Coil's disk cache; the SyncBar switches to
  “Offline — showing saved content”; actions that need network show a short
  error instead of breaking the screen. Article bodies for the 6 newest
  bulletins are prefetched after each sync so the reader works offline.
- **Full text fallback**: if an article body cannot be fetched (offline/error) the
  reader shows the summary, the error reason, a retry button and the original
  source link. X posts store their full text as body blocks.

## 6. In-app video playback

- Playback uses **YouTube's official IFrame Player API** inside a WebView whose
  base URL is `https://www.youtube.com` (the embedded player runs on YouTube's
  own origin). Nothing is extracted, proxied or downloaded; if playback is
  impossible the UI offers **Open on YouTube**.
- Custom controls: center play/replay button, play/pause, mute, volume slider,
  seek bar with current/total time, fullscreen toggle and "Open on YouTube".
  State is reported through a small `@JavascriptInterface` bridge
  (`onReady`, `onState`, `onTime`, `onBuffer`, `onError`).
- **Fullscreen** hides the app bars and system bars (immersive), expands the same
  player composable in place (the WebView is never recreated, so playback
  continues), restores bars on exit/back; `configChanges` on the activity keeps
  rotation from recreating the player.
- Errors (invalid id, removed/private video, embedding disabled, player script
  unreachable, network failure) show the thumbnail, a localized explanation,
  **Retry** and **Open on YouTube**.
- Playback pauses when the app goes to the background (`ON_STOP`).

## 7. Media Gallery behaviour

- Grid thumbnails load at view size (Coil `size` cap, typically ≤ 480 px); the
  viewer requests a larger decode (≤ 2560 px) only for the image being viewed,
  and long infographic images are opened on demand rather than decoded inline.
- Viewer: `HorizontalPager` + custom zoom/pan (`1×–6×`), double-tap zoom, arrows
  and swipe, zoom state disables paging so panning works, previous/next arrows,
  category/counter, credit line, save/share/source buttons.
- **Save image** downloads the original file and writes it to
  `Pictures/Endfield Codex` via MediaStore on Android 10+ (legacy storage
  permission is requested only on Android 8–9), with a clear attribution note
  (© Gryphline / Hypergryph, official media). Items without save permission hide
  the button. **Share link** shares the official image URL and title.

## 8. Security & privacy

- No API keys exist in source, `BuildConfig`, resources or the APK. Key-based
  sources call a user-configured HTTPS proxy (`docs/CONTENT_PROXY.md`).
- The HTTP client never logs URLs, headers or bodies; error messages contain only
  status/host-level information.
- Cleartext traffic is disabled globally (`network_security_config.xml`) except
  loopback/emulator hosts for local proxy development; HTTPS→HTTP redirects are
  refused.
- Only official, public endpoints are used: the website's own JSON APIs, the
  official operator page, official YouTube Atom feeds and the official YouTube
  embed. No scraping bypasses, no rate-limit circumvention, no X scraping.

## 9. Testing & verification

Automated:

- `app/src/test/java/.../ContentLogicTest.kt` — 12 JVM unit tests: news/video
  classification against real official titles, HTML article parsing (headings,
  images, entities, gallery filtering), body JSON round-trip, YouTube URL/id
  parsing, duration/view formatting, proxy URL validation, summary JSON, refresh
  options, and YouTube Atom feed parsing with both namespace-aware and
  qualified-name parsers (`KXmlParser`).
- Local-only live health check (not part of this repository; reads a local
  `local.properties` with configured endpoints) — verifies the website APIs,
  operator page and YouTube feeds. Latest development run:
  `news total=148`, `video_library total=36`, `operator_page 37 artworks`,
  `youtube_official_en 15 entries`, `youtube_hypergryph empty upstream`,
  `youtube_official_jp 15 entries`, result **PASS**.

On-device (Xiaomi / Android 15, `com.fem.endfield_codex`):

- Home: Latest Updates shows the newest real bulletin, video cards and image
  tiles after the first sync; light and dark themes checked.
- News Center: 52 real official bulletins from page 1 of news/notices/events,
  cover images, category chips, source filter, Favorites / Read later toggles.
- News reader: real article body fetched and rendered in-app, action row, source
  block, "NEW" cleared and read state stored.
- Video Center: 36 official website videos listed with real covers and official
  categories (before the Atom feed parser fix; see below).
- Gallery: 131–138 real official images in the adaptive grid across News,
  Event, Artwork, Promotional and Character Art categories.
- Room database inspected from a debug build: source statuses, cursors,
  timestamps, categories and counts verified.

Fixed during testing:

- The YouTube Atom feed parser previously produced zero entries because the
  parser pushed consumed `<title>`/`<yt:videoId>` elements on its parent stack,
  losing the `entry` parent for subsequent fields. It is now namespace-agnostic
  and covered by unit tests with a realistic feed sample.
- `ParseHelpers.youtubeId` did not recognise `/watch?v=` URLs; fixed and tested.

Not verifiable during this session: the test phone was locked by its owner
before the final signed build could be installed, so the last rebuild (YouTube
feed fix, JS-bridge `onState` typing, release build) could not be re-run on the
device. The earlier debug build on the device predates those two small fixes;
final release builds are generated locally by Gradle under `app/build/`.
The complete signed full release APK for `0.1.0-beta` is built locally from the
private external asset store (outside Git) into `dist/` by
`tools/build-full-release.sh` and published as a GitHub Release asset with its
SHA-256 checksum; no APK/AAB is tracked in the public repository.

> Verification note for this public repository: live counts above were
> recorded during development against configured official endpoints. The public
> repository ships placeholder endpoint configuration and no bundled media.
> Offline tests (`gradle :app:testDebugUnitTest`) and Android lint cover the
> build without live endpoints.

## 10. Known limitations

- **X / Twitter** and **YouTube Data API v3** need a proxy with keys; without it
  they report *Needs API key* (no fake data). Durations, view counts and paging
  for YouTube therefore require the proxy; the key-free feed provides up to 15
  latest uploads per channel without durations.
- **HYPERGRYPH** channel feed returns no entries upstream at the moment.
- **Environment** and **Wallpapers** gallery categories have no official source
  yet, and the corporate Hypergryph site has no structured Endfield news feed.
- Official website content is English only; Persian localization covers the app
  UI, labels, dates and messages, while article/video text stays in its original
  language.
- In-app video playback requires internet access (the embedded YouTube player is
  not downloadable); metadata, thumbnails and descriptions remain available
  offline.
- Room uses `fallbackToDestructiveMigration()` (pre-existing project pattern);
  schema changes keep the version bumped (v3 now) and catalog data is re-seeded
  on start.
