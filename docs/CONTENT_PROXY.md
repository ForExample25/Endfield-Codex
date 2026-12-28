# Secure Content Proxy (optional — for API-key sources)

Endfield Codex fetches **news, videos and gallery images** from official sources
without shipping a single API key:

| Source | Needs a key? | Works without a proxy? |
| --- | --- | --- |
| Official website · News Center (news / notices / events) | No | Yes — public website CMS API |
| Official website · Video Library | No | Yes — public website video API |
| Official website · Operator artwork & bulletin images (Gallery) | No | Yes |
| YouTube official channels (public Atom feeds) | No | Yes — latest uploads, thumbnails, descriptions, view counts |
| YouTube Data API v3 (durations, view counts, extra uploads, paging) | **Yes** | No — reports **Needs API key** |
| X / Twitter @AKEndfield (official X API v2) | **Yes** (Bearer token) | No — reports **Needs API key** |

The two key-based sources are implemented as real adapters
(`YouTubeDataApiProvider`, `XSocialProvider`) that call **your** secure proxy.
The proxy holds the keys server-side; the app only knows the proxy's HTTPS base
URL. Keys never appear in the source tree, `BuildConfig`, the APK, logs or crash
output. Without a configured proxy those two sources clearly display
“Needs API key” and every key-free source keeps working.

## Configuring the app

1. Deploy the proxy (see the reference Worker below) with two secrets:
   - `YOUTUBE_API_KEY` — a YouTube Data API v3 key
   - `X_BEARER_TOKEN` — an X API v2 Bearer token (app-only)
2. In the app open **Settings → Content Sources → Secure proxy** and enter the
   proxy base URL (for example `https://content-proxy.example.com`), then tap
   **Save proxy URL**.
3. Tap **Test connection** on *YouTube Data API v3 (secure proxy)* and
   *X · @AKEndfield (Official)*, or run **Sync all sources now**.

For local development the URL may also be supplied at build time through
`local.properties` (`endfield.contentProxyUrl=https://…`) or the
`ENDFIELD_CONTENT_PROXY_URL` environment variable. Only an URL is stored there,
never a key. `http://` is accepted only for `10.0.2.2`, `127.0.0.1` and
`localhost` (local emulator proxy); everything else must be `https://`.

## Proxy contract

All responses are JSON (`Content-Type: application/json`). The app treats any
non-2xx status, malformed JSON or missing fields as a source error and keeps
showing cached content. Never echo request headers or keys in responses.

### `GET /youtube/channel-videos`

| Query parameter | Required | Description |
| --- | --- | --- |
| `channelId` | yes | YouTube channel id (`UC…`) |
| `maxResults` | no | 1–50 (the app sends 25 for sync, 1 for tests) |
| `pageToken` | no | Opaque token returned in `nextPageToken` |

Response:

```json
{
  "items": [
    {
      "videoId": "dQw4w9WgXcQ",
      "title": "Arknights: Endfield — Version Trailer",
      "description": "Short description from the video snippet.",
      "publishedAt": "2026-11-21T11:03:59Z",
      "thumbnailUrl": "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
      "channelId": "UCowPaVRBzg8CE6K4CB6LJfw",
      "channelTitle": "Arknights: Endfield",
      "durationSeconds": 92,
      "viewCount": 1234567,
      "liveBroadcastContent": "none",
      "isShort": false
    }
  ],
  "nextPageToken": "CAUQAA"
}
```

Notes
- `videoId` must be a valid 11-character YouTube id; items without one are ignored by the app.
- `publishedAt` is ISO-8601 (`Z` or offset). `durationSeconds` and `viewCount` may be omitted if unknown.
- `isShort` is optional (defaults to `false`). `liveBroadcastContent` is `none`, `live` or `upcoming`.
- `nextPageToken` may be omitted or empty on the last page.
- The app merges these items with the key-free website library and Atom feeds by
  `videoId`, so duplicates never appear twice.

### `GET /x/user-tweets`

| Query parameter | Required | Description |
| --- | --- | --- |
| `username` | yes | Handle without `@` (the app sends the configured official handle) |
| `maxResults` | no | 1–100 (the app sends 25 for sync, 1 for tests) |

Response:

```json
{
  "items": [
    {
      "id": "1860000000000000000",
      "text": "Full post text, including line breaks.",
      "createdAt": "2026-12-20T09:30:00.000Z",
      "url": "https://x.com/AKEndfield/status/1860000000000000000",
      "mediaUrls": ["https://pbs.twimg.com/media/EXAMPLE.jpg"]
    }
  ]
}
```

Notes
- `text` is required (the post body is stored and shown in the in-app reader).
- `mediaUrls` is optional; the first URL is used as the card image. Only `https://` URLs are accepted.
- `url` is optional; the app falls back to `https://x.com/{username}/status/{id}`.
- `createdAt` is ISO-8601. Items with an unparseable date are ignored.

## Reference implementation (Cloudflare Worker, JavaScript module)

This is a minimal, self-contained example. Pin it to your own domain, add
caching and rate limiting appropriate for your traffic, and never commit the
secrets (`wrangler secret put YOUTUBE_API_KEY`, `wrangler secret put X_BEARER_TOKEN`).

```js
const json = (data, status = 200) =>
  new Response(JSON.stringify(data), { status, headers: { 'content-type': 'application/json; charset=utf-8', 'cache-control': 'public, max-age=300' } });

function isoDurationToSeconds(d) {
  const m = /^P(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?$/.exec(d || '');
  if (!m) return null;
  return (Number(m[1] || 0) * 86400) + (Number(m[2] || 0) * 3600) + (Number(m[3] || 0) * 60) + Number(m[4] || 0);
}

async function youtubeChannelVideos(url, env) {
  const channelId = url.searchParams.get('channelId') || '';
  const maxResults = Math.min(Math.max(Number(url.searchParams.get('maxResults') || 25), 1), 50);
  const pageToken = url.searchParams.get('pageToken') || '';
  if (!/^UC[A-Za-z0-9_-]{22}$/.test(channelId)) return json({ error: 'invalid channelId' }, 400);
  const key = env.YOUTUBE_API_KEY;
  if (!key) return json({ error: 'server not configured' }, 503);

  const ch = await fetch(`https://www.googleapis.com/youtube/v3/channels?part=contentDetails&id=${channelId}&key=${key}`).then(r => r.json());
  const uploads = ch.items?.[0]?.contentDetails?.relatedPlaylists?.uploads;
  if (!uploads) return json({ error: 'channel not found' }, 404);

  const pl = await fetch(`https://www.googleapis.com/youtube/v3/playlistItems?part=snippet,contentDetails&playlistId=${uploads}&maxResults=${maxResults}&key=${key}` + (pageToken ? `&pageToken=${encodeURIComponent(pageToken)}` : '')).then(r => r.json());
  const ids = (pl.items || []).map(i => i.contentDetails?.videoId).filter(Boolean);
  if (!ids.length) return json({ items: [], nextPageToken: pl.nextPageToken || '' });

  const vids = await fetch(`https://www.googleapis.com/youtube/v3/videos?part=snippet,contentDetails,statistics,liveStreamingDetails&id=${ids.join(',')}&key=${key}`).then(r => r.json());
  const items = (vids.items || []).map(v => ({
    videoId: v.id,
    title: v.snippet?.title || '',
    description: v.snippet?.description || '',
    publishedAt: v.snippet?.publishedAt || '',
    thumbnailUrl: v.snippet?.thumbnails?.high?.url || v.snippet?.thumbnails?.medium?.url || `https://i.ytimg.com/vi/${v.id}/hqdefault.jpg`,
    channelId: v.snippet?.channelId || channelId,
    channelTitle: v.snippet?.channelTitle || '',
    durationSeconds: isoDurationToSeconds(v.contentDetails?.duration),
    viewCount: v.statistics?.viewCount ? Number(v.statistics.viewCount) : null,
    liveBroadcastContent: v.snippet?.liveBroadcastContent || 'none',
    isShort: false
  }));
  return json({ items, nextPageToken: pl.nextPageToken || '' });
}

async function xUserTweets(url, env) {
  const username = (url.searchParams.get('username') || '').replace(/^@/, '');
  const maxResults = Math.min(Math.max(Number(url.searchParams.get('maxResults') || 25), 1), 100);
  if (!/^[A-Za-z0-9_]{1,15}$/.test(username)) return json({ error: 'invalid username' }, 400);
  const token = env.X_BEARER_TOKEN;
  if (!token) return json({ error: 'server not configured' }, 503);
  const headers = { authorization: `Bearer ${token}` };

  const u = await fetch(`https://api.x.com/2/users/by/username/${username}`, { headers }).then(r => r.json());
  const userId = u.data?.id;
  if (!userId) return json({ error: 'user not found' }, 404);

  const q = new URLSearchParams({
    max_results: String(maxResults),
    'tweet.fields': 'created_at,text,attachments',
    'expansions': 'attachments.media_keys',
    'media.fields': 'url,preview_image_url,type'
  });
  const t = await fetch(`https://api.x.com/2/users/${userId}/tweets?${q}`, { headers }).then(r => r.json());
  const mediaByKey = new Map((t.includes?.media || []).map(m => [m.media_key, m]));
  const items = (t.data || []).map(tw => ({
    id: tw.id,
    text: tw.text || '',
    createdAt: tw.created_at || '',
    url: `https://x.com/${username}/status/${tw.id}`,
    mediaUrls: (tw.attachments?.media_keys || [])
      .map(k => mediaByKey.get(k))
      .map(m => m?.url || m?.preview_image_url)
      .filter(u => typeof u === 'string' && u.startsWith('https://'))
  }));
  return json({ items });
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method !== 'GET') return json({ error: 'method not allowed' }, 405);
    if (url.pathname === '/youtube/channel-videos') return youtubeChannelVideos(url, env);
    if (url.pathname === '/x/user-tweets') return xUserTweets(url, env);
    if (url.pathname === '/health') return json({ ok: true });
    return json({ error: 'not found' }, 404);
  }
};
```

## Error handling in the app

- **HTTP errors** (401/403/404/429/5xx) are mapped to readable source statuses; keys and headers are never logged.
- **Rate limits**: HTTP 429 and 5xx responses are retried up to twice with exponential backoff and `Retry-After` (capped at 8 s) before the source is marked as an error.
- **Timeouts**: 12 s connect / 25 s read, capped response size, at most 5 redirects (HTTPS only; HTTPS→HTTP downgrade refused).
- **Isolation**: providers run in parallel; a failing or misconfigured source never blocks the others, and cached Room content stays available offline.
- **Pagination**: `nextPageToken` from the YouTube proxy is stored per channel and used by *Load more from YouTube Data API* in the Video Center.
