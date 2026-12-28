package com.fem.endfield_codex

import android.util.Xml
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * Online content providers. Each provider is an independent adapter that talks to
 * one source, validates/normalises its payload into Room entities and reports a
 * [SourceState]. Repositories run providers in parallel and isolate failures, so
 * one broken source never disables the others.
 */

data class ProviderResult<T>(
    val items: List<T> = emptyList(),
    val cursor: String? = null,
    val state: SourceState = SourceState.OK,
    val message: String = "",
    val hasMore: Boolean = false
)

class ProviderContext(
    val http: HttpClient,
    val proxyBaseUrl: String = "",
    val proxyProblem: String = "",
    val nowSec: Long = System.currentTimeMillis() / 1000L
) {
    val proxyConfigured: Boolean get() = proxyBaseUrl.isNotBlank()
}

fun parseIsoSeconds(raw: String?): Long {
    if (raw.isNullOrBlank()) return 0L
    val s = raw.trim()
    return runCatching { OffsetDateTime.parse(s).toEpochSecond() }.getOrElse {
        runCatching { Instant.parse(s).epochSecond }.getOrElse {
            runCatching { LocalDateTime.parse(s.substringBefore('.').removeSuffix("Z")).toEpochSecond(ZoneOffset.UTC) }.getOrDefault(0L)
        }
    }
}

private fun failureMessage(f: HttpResult.Failure): String = f.message

// ====================================================================== Official website news (CMS)

/**
 * Official website bulletin API (the public JSON API used by the official site's
 * news section). Provides three official tabs — news, notices and events — with
 * paging, and full bulletin bodies + inline images via the per-bulletin endpoint.
 * Only public, official endpoints are used; the base URL is injected at build time.
 */
class OfficialWebsiteNewsProvider(private val http: HttpClient) {
    val id: String = SourceCatalog.NEWS_SITE

    private val webHeaders = mapOf(
        "Origin" to SourceCatalog.SITE_BASE,
        "Referer" to "${SourceCatalog.SITE_BASE}/${SourceCatalog.SITE_LANG}/news"
    )

    data class TabPage(val items: List<NewsEntity>, val total: Int)

    private suspend fun fetchPage(tab: String, page: Int, ctx: ProviderContext): Result<TabPage> = runCatching {
        val url = "${SourceCatalog.CMS_BASE}/api/bulletin?lang=${SourceCatalog.SITE_LANG}" +
            "&code=${SourceCatalog.CMS_APP_CODE}&page=$page&pageSize=$PAGE_SIZE&tabs[]=${URLEncoder.encode(tab, "UTF-8")}"
        when (val res = ctx.http.get(url, webHeaders, maxBytes = 1_500_000)) {
            is HttpResult.Failure -> throw ProviderException(failureMessage(res))
            is HttpResult.Success -> {
                val root = JSONObject(res.body)
                if (root.optInt("code", -1) != 0) throw ProviderException("Official API error: ${root.optString("msg").ifBlank { "unknown" }}")
                val data = root.optJSONObject("data") ?: throw ProviderException("Malformed response from official API")
                val arr = data.optJSONArray("list") ?: JSONArray()
                val now = ctx.nowSec
                val items = ArrayList<NewsEntity>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val cid = o.optStringOrEmpty("cid")
                    val title = o.optStringOrEmpty("title")
                    val published = o.optLongOrZero("displayTime")
                    if (cid.isBlank() || title.isBlank() || published <= 0L) continue
                    val tabName = o.optStringOrEmpty("tab").ifBlank { tab }
                    val cover = normalizeImageUrl(o.optStringOrEmpty("cover"))
                    items.add(
                        NewsEntity(
                            id = "site_$cid",
                            sourceId = id,
                            sourceName = "Official Website",
                            remoteId = cid,
                            title = title,
                            summary = cleanSummary(o.optStringOrEmpty("brief"), 300),
                            imageUrl = cover,
                            category = ContentClassify.newsCategory(tabName, title),
                            sourceTab = tabName,
                            url = "${SourceCatalog.SITE_BASE}/${SourceCatalog.SITE_LANG}/news/$cid",
                            publishedAt = published,
                            firstSeenAt = now,
                            updatedAt = now
                        )
                    )
                }
                TabPage(items, data.optInt("total", items.size))
            }
        }
    }

    private fun normalizeImageUrl(raw: String): String {
        val s = raw.trim()
        return when {
            s.startsWith("//") -> "https:$s"
            s.startsWith("http://") -> "https://" + s.removePrefix("http://")
            else -> s
        }
    }

    private fun notConfigured(): ProviderResult<NewsEntity>? =
        if (SourceCatalog.siteConfigured) null
        else ProviderResult(state = SourceState.NEEDS_CONFIG, message = "Source endpoint is not configured in this build")

    /** Initial sync: first page of each official tab. */
    suspend fun fetch(cursor: String?, ctx: ProviderContext): ProviderResult<NewsEntity> = coroutineScope {
        notConfigured()?.let { return@coroutineScope it }
        val tabs = TABS
        val results = tabs.map { tab -> async { tab to fetchPage(tab, 1, ctx) } }.awaitAll()
        val items = ArrayList<NewsEntity>()
        val pages = JSONObject()
        val totals = JSONObject()
        val errors = ArrayList<String>()
        for ((tab, res) in results) {
            res.onSuccess { page ->
                items.addAll(page.items)
                pages.put(tab, 1)
                totals.put(tab, page.total)
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                errors.add("$tab: ${e.message ?: "failed"}")
            }
        }
        if (items.isEmpty() && errors.isNotEmpty()) {
            return@coroutineScope ProviderResult(state = SourceState.ERROR, message = errors.joinToString("; "))
        }
        val cursorJson = JSONObject().put("v", 1).put("pages", pages).put("totals", totals).toString()
        val total = totals.keys().asSequence().sumOf { totals.optInt(it) }
        val hasMore = tabs.any { (pages.optInt(it, 0) * PAGE_SIZE) < totals.optInt(it, 0) }
        val message = buildString {
            append("Connected · ").append(total).append(" official bulletins")
            if (errors.isNotEmpty()) append(" · partial: ").append(errors.joinToString("; "))
        }
        ProviderResult(items = items, cursor = cursorJson, state = SourceState.OK, message = message, hasMore = hasMore)
    }

    /** Loads the next page of every tab that still has older entries. */
    suspend fun fetchNext(cursorJson: String?, ctx: ProviderContext): ProviderResult<NewsEntity> = coroutineScope {
        notConfigured()?.let { return@coroutineScope it }
        val cursor = runCatching { JSONObject(cursorJson ?: "{}") }.getOrDefault(JSONObject())
        val pages = cursor.optJSONObject("pages") ?: JSONObject()
        val totals = cursor.optJSONObject("totals") ?: JSONObject()
        val due = TABS.mapNotNull { tab ->
            val current = pages.optInt(tab, 0)
            val total = totals.optInt(tab, 0)
            if (current > 0 && current * PAGE_SIZE < total) tab to (current + 1) else null
        }
        if (due.isEmpty()) {
            return@coroutineScope ProviderResult(state = SourceState.OK, cursor = cursorJson, message = "All official bulletins are already loaded", hasMore = false)
        }
        val results = due.map { (tab, page) -> async { Triple(tab, page, fetchPage(tab, page, ctx)) } }.awaitAll()
        val items = ArrayList<NewsEntity>()
        val errors = ArrayList<String>()
        var changed = false
        for ((tab, page, res) in results) {
            res.onSuccess { p ->
                items.addAll(p.items)
                pages.put(tab, page)
                totals.put(tab, p.total)
                changed = true
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                errors.add("$tab p$page: ${e.message ?: "failed"}")
            }
        }
        val newCursor = JSONObject().put("v", 1).put("pages", pages).put("totals", totals).toString()
        val hasMore = TABS.any { (pages.optInt(it, 0) * PAGE_SIZE) < totals.optInt(it, 0) }
        when {
            !changed && errors.isNotEmpty() ->
                ProviderResult(state = SourceState.ERROR, cursor = cursorJson, message = errors.joinToString("; "))
            else -> ProviderResult(
                items = items, cursor = newCursor, state = SourceState.OK,
                message = if (errors.isEmpty()) "Loaded ${items.size} more bulletins" else "Loaded ${items.size} more · partial: ${errors.joinToString("; ")}",
                hasMore = hasMore
            )
        }
    }

    data class DetailOutcome(
        val blocks: List<BodyBlock>,
        val summary: String,
        val coverUrl: String,
        val title: String
    )

    /** Full bulletin body (HTML → blocks) for the in-app reader and gallery images. */
    suspend fun fetchDetail(remoteId: String, ctx: ProviderContext): Result<DetailOutcome> = runCatching {
        if (!SourceCatalog.siteConfigured) throw ProviderException("Source endpoint is not configured in this build")
        val url = "${SourceCatalog.CMS_BASE}/api/bulletin/$remoteId?lang=${SourceCatalog.SITE_LANG}&code=${SourceCatalog.CMS_APP_CODE}"
        when (val res = ctx.http.get(url, webHeaders, maxBytes = 2_500_000)) {
            is HttpResult.Failure -> throw ProviderException(failureMessage(res))
            is HttpResult.Success -> {
                val root = JSONObject(res.body)
                if (root.optInt("code", -1) != 0) throw ProviderException("Official API error: ${root.optString("msg").ifBlank { "unknown" }}")
                val data = root.optJSONObject("data") ?: throw ProviderException("Malformed bulletin response")
                val html = data.optStringOrEmpty("data")
                val brief = cleanSummary(data.optStringOrEmpty("brief"), 320)
                val blocks = ArrayList<BodyBlock>()
                if (html.isNotBlank()) {
                    val parsed = HtmlArticle.parse(html)
                    // Drop a leading hero image that duplicates the cover to avoid showing it twice.
                    val cover = normalizeImageUrl(data.optStringOrEmpty("cover"))
                    val filtered = if (parsed.firstOrNull() is BodyBlock.Image && (parsed.first() as BodyBlock.Image).url == cover) parsed.drop(1) else parsed
                    blocks.addAll(filtered)
                }
                if (brief.isNotBlank() && blocks.none { it is BodyBlock.Text }) blocks.add(0, BodyBlock.Text(brief))
                DetailOutcome(
                    blocks = blocks,
                    summary = brief.ifBlank { (blocks.firstOrNull { it is BodyBlock.Text } as? BodyBlock.Text)?.text?.let { cleanSummary(it, 300) } ?: "" },
                    coverUrl = normalizeImageUrl(data.optStringOrEmpty("cover")),
                    title = data.optStringOrEmpty("title")
                )
            }
        }
    }

    suspend fun test(ctx: ProviderContext): ProviderResult<NewsEntity> {
        notConfigured()?.let { return it }
        val res = fetchPage("news", 1, ctx)
        return res.fold(
            onSuccess = { ProviderResult(state = SourceState.OK, message = "Connected · ${it.total} official news entries in the news tab") },
            onFailure = { ProviderResult(state = SourceState.ERROR, message = it.message ?: "Connection test failed") }
        )
    }

    companion object {
        const val PAGE_SIZE = 20
        val TABS = listOf("news", "notices", "events")
    }
}

class ProviderException(message: String) : Exception(message)

// ====================================================================== YouTube RSS (public Atom feed)

/**
 * Reads the official public Atom feed of a YouTube channel
 * (https://www.youtube.com/feeds/videos.xml?channel_id=...). No API key needed;
 * yields the latest ~15 uploads with title, link, publish date, thumbnail,
 * description and view count. Durations are added by the YouTube Data API
 * provider when a secure proxy is configured.
 */
class YouTubeRssProvider(
    val id: String,
    private val http: HttpClient,
    val channelId: String,
    private val channelLabel: String
) {

    suspend fun fetch(cursor: String?, ctx: ProviderContext): ProviderResult<VideoEntity> {
        if (channelId.isBlank()) {
            return ProviderResult(state = SourceState.NEEDS_CONFIG, message = "YouTube channel is not configured in this build")
        }
        val url = "https://www.youtube.com/feeds/videos.xml?channel_id=$channelId"
        val body = when (val res = ctx.http.get(url, maxBytes = 2_000_000)) {
            is HttpResult.Failure -> return ProviderResult(state = SourceState.ERROR, message = failureMessage(res))
            is HttpResult.Success -> res.body
        }
        val parsed = runCatching { parseFeed(body) }.getOrElse { e ->
            if (e is kotlinx.coroutines.CancellationException) throw e
            return ProviderResult(state = SourceState.ERROR, message = "Could not parse YouTube feed: ${e.message ?: "invalid XML"}")
        }
        val (feedTitle, videos) = parsed
        val channelName = feedTitle.ifBlank { channelLabel }
        val now = ctx.nowSec
        val items = ArrayList<VideoEntity>()
        for (v in videos) {
            if (!ParseHelpers.isValidYoutubeId(v.videoId) || v.title.isBlank()) continue
            val published = parseIsoSeconds(v.published)
            if (published <= 0L) continue
            val isShort = ContentClassify.isShortLink(v.link)
            val url = v.link.ifBlank { "https://www.youtube.com/watch?v=${v.videoId}" }
            val thumb = v.thumb.ifBlank { "https://i.ytimg.com/vi/${v.videoId}/hqdefault.jpg" }
            val category = ContentClassify.videoCategory(v.title, v.description, null, isShort)
            items.add(
                VideoEntity(
                    id = "v_${v.videoId}",
                    sourceId = id,
                    sourceName = "YouTube · $channelName",
                    videoId = v.videoId,
                    title = v.title,
                    description = v.description,
                    thumbnailUrl = thumb,
                    channelName = channelName,
                    category = category,
                    contentType = if (isShort) "short" else if (url.contains("/live/")) "stream" else "video",
                    url = url,
                    publishedAt = published,
                    durationSeconds = null,
                    viewCount = v.views,
                    firstSeenAt = now,
                    updatedAt = now
                )
            )
        }
        val distinct = items.distinctBy { it.id }
        return if (distinct.isEmpty()) {
            ProviderResult(state = SourceState.EMPTY, message = "Connected · the channel feed currently lists no uploads")
        } else {
            ProviderResult(state = SourceState.OK, message = "Connected · ${distinct.size} recent uploads", items = distinct)
        }
    }

    suspend fun test(ctx: ProviderContext): ProviderResult<VideoEntity> = fetch(null, ctx).let { r ->
        if (r.state == SourceState.OK) r.copy(message = r.message.replace("recent uploads", "recent uploads in the public feed")) else r
    }

    private fun parseFeed(xml: String): Pair<String, List<FeedVideo>> {
        val parser = Xml.newPullParser()
        runCatching { parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false) }
        parser.setInput(StringReader(xml))
        return parseYouTubeFeed(parser)
    }
}

// ====================================================================== Official website video library

/**
 * Official website video section API. Lists official trailers, character
 * stories, special trailers and version trailers with their YouTube link,
 * official cover image, category and publish date.
 */
class OfficialVideoLibraryProvider(private val http: HttpClient) {
    val id: String = SourceCatalog.VIDEOS_SITE

    data class RawVideo(
        val cid: String,
        val title: String,
        val videoId: String,
        val coverUrl: String,
        val cate: String,
        val publishedAt: Long
    )

    private data class RawPage(val items: List<RawVideo>, val total: Int)

    private suspend fun fetchPage(page: Int, ctx: ProviderContext): Result<RawPage> = runCatching {
        val url = "${SourceCatalog.VIDEO_API}?lang=${SourceCatalog.SITE_LANG}&page=$page&pageSize=$PAGE_SIZE"
        val headers = mapOf("Referer" to "${SourceCatalog.SITE_BASE}/${SourceCatalog.SITE_LANG}/video")
        when (val res = ctx.http.get(url, headers, maxBytes = 1_500_000)) {
            is HttpResult.Failure -> throw ProviderException(failureMessage(res))
            is HttpResult.Success -> {
                val root = JSONObject(res.body)
                if (root.optInt("code", -1) != 0) throw ProviderException("Official video API error")
                val data = root.optJSONObject("data") ?: throw ProviderException("Malformed video response")
                val arr = data.optJSONArray("list") ?: JSONArray()
                val out = ArrayList<RawVideo>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val cid = o.optStringOrEmpty("cid")
                    val content = o.optJSONObject("content") ?: continue
                    val videoId = ParseHelpers.youtubeId(content.optStringOrEmpty("video")) ?: continue
                    val title = content.optStringOrEmpty("title")
                    if (cid.isBlank() || title.isBlank()) continue
                    val cover = normalizeUrl(content.optJSONObject("cover")?.optStringOrEmpty("url") ?: "")
                    val published = parseIsoSeconds(content.optStringOrEmpty("displayTime"))
                    val cate = content.optStringOrEmpty("cate").uppercase()
                    out.add(RawVideo(cid, title, videoId, cover, cate, published))
                }
                RawPage(out, data.optInt("total", out.size))
            }
        }
    }

    private fun normalizeUrl(raw: String): String {
        val s = raw.trim()
        return when {
            s.startsWith("//") -> "https:$s"
            s.startsWith("http://") -> "https://" + s.removePrefix("http://")
            else -> s
        }
    }

    /** Fetches every page of the official video library (4 pages / 36 videos today). */
    suspend fun fetchAllRaw(ctx: ProviderContext): Result<List<RawVideo>> = runCatching {
        if (!SourceCatalog.siteConfigured) throw ProviderException("Source endpoint is not configured in this build")
        val all = ArrayList<RawVideo>()
        var page = 1
        var total = Int.MAX_VALUE
        while (page <= MAX_PAGES) {
            val p = fetchPage(page, ctx).getOrThrow()
            all.addAll(p.items)
            total = p.total
            if (p.items.isEmpty() || page * PAGE_SIZE >= total) break
            page++
        }
        all.distinctBy { it.cid }
    }

    suspend fun fetch(cursor: String?, ctx: ProviderContext): ProviderResult<VideoEntity> {
        if (!SourceCatalog.siteConfigured) {
            return ProviderResult(state = SourceState.NEEDS_CONFIG, message = "Source endpoint is not configured in this build")
        }
        val raw = fetchAllRaw(ctx).getOrElse { e ->
            if (e is kotlinx.coroutines.CancellationException) throw e
            return ProviderResult(state = SourceState.ERROR, message = e.message ?: "Official video library unavailable")
        }
        val now = ctx.nowSec
        val items = raw.map { v ->
            VideoEntity(
                id = "v_${v.videoId}",
                sourceId = id,
                sourceName = "Official Website",
                videoId = v.videoId,
                title = v.title,
                description = "",
                thumbnailUrl = v.coverUrl,
                channelName = SourceCatalog.YT_EN_LABEL,
                category = ContentClassify.videoCategory(v.title, "", v.cate.ifBlank { null }, false),
                contentType = "video",
                url = "https://www.youtube.com/watch?v=${v.videoId}",
                publishedAt = v.publishedAt,
                durationSeconds = null,
                viewCount = null,
                firstSeenAt = now,
                updatedAt = now
            )
        }
        return if (items.isEmpty()) {
            ProviderResult(state = SourceState.EMPTY, message = "Connected · the official video library is currently empty")
        } else {
            ProviderResult(items = items, state = SourceState.OK, message = "Connected · ${items.size} official videos")
        }
    }

    suspend fun test(ctx: ProviderContext): ProviderResult<VideoEntity> {
        if (!SourceCatalog.siteConfigured) {
            return ProviderResult(state = SourceState.NEEDS_CONFIG, message = "Source endpoint is not configured in this build")
        }
        val res = fetchPage(1, ctx)
        return res.fold(
            onSuccess = { ProviderResult(state = SourceState.OK, message = "Connected · ${it.total} official videos in the library") },
            onFailure = { ProviderResult(state = SourceState.ERROR, message = it.message ?: "Connection test failed") }
        )
    }

    companion object {
        const val PAGE_SIZE = 10
        const val MAX_PAGES = 10
    }
}

// ====================================================================== YouTube Data API v3 (via secure proxy)

/**
 * Official YouTube Data API v3 adapter. The API key never ships in the APK: the
 * app calls a user-configured secure proxy which injects the key server-side.
 * See docs/CONTENT_PROXY.md for the small JSON contract.
 */
class YouTubeDataApiProvider(private val http: HttpClient) {
    val id: String = SourceCatalog.VIDEOS_YT_DATA

    private val channels = listOfNotNull(
        SourceCatalog.YT_CHANNEL_EN.takeIf { it.isNotBlank() }?.let { it to SourceCatalog.YT_EN_LABEL },
        SourceCatalog.YT_CHANNEL_HYPERGRYPH.takeIf { it.isNotBlank() }?.let { it to SourceCatalog.YT_HYPERGRYPH_LABEL }
    )

    private fun notConfigured(ctx: ProviderContext): ProviderResult<VideoEntity>? {
        if (channels.isEmpty()) return ProviderResult(state = SourceState.NEEDS_CONFIG, message = "YouTube channels are not configured in this build")
        if (ctx.proxyConfigured) return null
        val hint = SourceCatalog.byId(id)?.configHint ?: "Requires a secure content proxy"
        val msg = if (ctx.proxyProblem.isNotBlank()) "${ctx.proxyProblem} · $hint" else "Not configured · $hint"
        return ProviderResult(state = SourceState.NEEDS_CONFIG, message = msg, hasMore = false)
    }

    private suspend fun callChannel(channelId: String, pageToken: String?, ctx: ProviderContext): Result<Pair<List<VideoEntity>, String>> = runCatching {
        val tokenPart = if (pageToken.isNullOrBlank()) "" else "&pageToken=${URLEncoder.encode(pageToken, "UTF-8")}"
        val url = "${ctx.proxyBaseUrl.trimEnd('/')}/youtube/channel-videos?channelId=${URLEncoder.encode(channelId, "UTF-8")}&maxResults=25$tokenPart"
        when (val res = ctx.http.get(url, maxBytes = 2_000_000)) {
            is HttpResult.Failure -> throw ProviderException(failureMessage(res))
            is HttpResult.Success -> {
                val root = JSONObject(res.body)
                val arr = root.optJSONArray("items") ?: JSONArray()
                val now = ctx.nowSec
                val out = ArrayList<VideoEntity>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val videoId = o.optStringOrEmpty("videoId")
                    val title = o.optStringOrEmpty("title")
                    if (!ParseHelpers.isValidYoutubeId(videoId) || title.isBlank()) continue
                    val desc = o.optStringOrEmpty("description")
                    val published = parseIsoSeconds(o.optStringOrEmpty("publishedAt"))
                    if (published <= 0L) continue
                    val isShort = o.optBoolean("isShort", false) || o.optStringOrEmpty("url").contains("/shorts/")
                    val live = o.optStringOrEmpty("liveBroadcastContent")
                    val channelTitle = o.optStringOrEmpty("channelTitle")
                    val thumb = o.optStringOrEmpty("thumbnailUrl").ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }
                    val duration = o.optInt("durationSeconds", 0).takeIf { it > 0 }
                    val views = o.optLong("viewCount", -1L).takeIf { it >= 0 }
                    out.add(
                        VideoEntity(
                            id = "v_$videoId",
                            sourceId = id,
                            sourceName = "YouTube Data API",
                            videoId = videoId,
                            title = title,
                            description = desc,
                            thumbnailUrl = thumb,
                            channelName = channelTitle.ifBlank { "YouTube" },
                            category = ContentClassify.videoCategory(title, desc, null, isShort),
                            contentType = if (isShort) "short" else if (live == "live" || live == "upcoming") "stream" else "video",
                            url = "https://www.youtube.com/watch?v=$videoId",
                            publishedAt = published,
                            durationSeconds = duration,
                            viewCount = views,
                            firstSeenAt = now,
                            updatedAt = now
                        )
                    )
                }
                out to root.optStringOrEmpty("nextPageToken")
            }
        }
    }

    suspend fun fetch(cursor: String?, ctx: ProviderContext): ProviderResult<VideoEntity> = coroutineScope {
        notConfigured(ctx)?.let { return@coroutineScope it }
        val results = channels.map { (ch, _) -> async { ch to callChannel(ch, null, ctx) } }.awaitAll()
        val items = ArrayList<VideoEntity>()
        val tokens = JSONObject()
        val errors = ArrayList<String>()
        for ((ch, res) in results) {
            res.onSuccess { (list, next) ->
                items.addAll(list)
                if (next.isNotBlank()) tokens.put(ch, next)
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                errors.add(e.message ?: "request failed")
            }
        }
        if (items.isEmpty() && errors.isNotEmpty()) {
            return@coroutineScope ProviderResult(state = SourceState.ERROR, message = "Proxy / YouTube API error: ${errors.joinToString("; ")}")
        }
        val distinct = items.distinctBy { it.id }
        val cursorJson = JSONObject().put("v", 1).put("tokens", tokens).toString()
        ProviderResult(
            items = distinct,
            cursor = cursorJson,
            state = if (distinct.isEmpty() && errors.isEmpty()) SourceState.EMPTY else SourceState.OK,
            message = if (errors.isEmpty()) "Connected · ${distinct.size} videos from YouTube Data API" else "Partial: ${errors.joinToString("; ")}",
            hasMore = tokens.length() > 0
        )
    }

    suspend fun fetchNext(cursorJson: String?, ctx: ProviderContext): ProviderResult<VideoEntity> = coroutineScope {
        notConfigured(ctx)?.let { return@coroutineScope it }
        val cursor = runCatching { JSONObject(cursorJson ?: "{}") }.getOrDefault(JSONObject())
        val tokens = cursor.optJSONObject("tokens") ?: JSONObject()
        val due = channels.mapNotNull { (ch, _) -> tokens.optStringOrEmpty(ch).takeIf { it.isNotBlank() }?.let { ch to it } }
        if (due.isEmpty()) {
            return@coroutineScope ProviderResult(state = SourceState.OK, cursor = cursorJson, message = "No more pages", hasMore = false)
        }
        val results = due.map { (ch, token) -> async { ch to callChannel(ch, token, ctx) } }.awaitAll()
        val items = ArrayList<VideoEntity>()
        val newTokens = JSONObject()
        val errors = ArrayList<String>()
        for ((ch, res) in results) {
            res.onSuccess { (list, next) ->
                items.addAll(list)
                if (next.isNotBlank()) newTokens.put(ch, next)
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                errors.add(e.message ?: "request failed")
                // Keep the previous token so the user can retry this channel later.
                tokens.optStringOrEmpty(ch).takeIf { it.isNotBlank() }?.let { newTokens.put(ch, it) }
            }
        }
        val distinct = items.distinctBy { it.id }
        val nextCursor = JSONObject().put("v", 1).put("tokens", newTokens).toString()
        ProviderResult(
            items = distinct,
            cursor = nextCursor,
            state = if (distinct.isEmpty() && errors.isNotEmpty()) SourceState.ERROR else SourceState.OK,
            message = if (errors.isEmpty()) "Loaded ${distinct.size} more videos" else "Partial: ${errors.joinToString("; ")}",
            hasMore = newTokens.length() > 0
        )
    }

    suspend fun test(ctx: ProviderContext): ProviderResult<VideoEntity> {
        notConfigured(ctx)?.let { return it }
        val url = "${ctx.proxyBaseUrl.trimEnd('/')}/youtube/channel-videos?channelId=${SourceCatalog.YT_CHANNEL_EN}&maxResults=1"
        return when (val res = ctx.http.get(url, maxBytes = 500_000)) {
            is HttpResult.Failure -> ProviderResult(state = SourceState.ERROR, message = "YouTube API test failed: ${failureMessage(res)}")
            is HttpResult.Success -> {
                val root = runCatching { JSONObject(res.body) }.getOrNull()
                val count = root?.optJSONArray("items")?.length() ?: 0
                if (root != null && count >= 0) ProviderResult(state = SourceState.OK, message = "Connected · YouTube Data API reachable through the proxy")
                else ProviderResult(state = SourceState.ERROR, message = "Proxy returned an unexpected response")
            }
        }
    }
}

// ====================================================================== X / Twitter (via secure proxy)

/**
 * Official X API v2 adapter for the configured official account. Uses the same
 * secure proxy as YouTube Data API; the Bearer token is stored server-side only.
 */
class XSocialProvider(private val http: HttpClient) {
    val id: String = SourceCatalog.NEWS_X

    private fun notConfigured(ctx: ProviderContext): ProviderResult<NewsEntity>? {
        if (SourceCatalog.X_HANDLE.isBlank()) return ProviderResult(state = SourceState.NEEDS_CONFIG, message = "X account is not configured in this build")
        if (ctx.proxyConfigured) return null
        val hint = SourceCatalog.byId(id)?.configHint ?: "Requires a secure content proxy"
        val msg = if (ctx.proxyProblem.isNotBlank()) "${ctx.proxyProblem} · $hint" else "Not configured · $hint"
        return ProviderResult(state = SourceState.NEEDS_CONFIG, message = msg)
    }

    private fun mapTweets(body: String, now: Long): List<NewsEntity> {
        val root = JSONObject(body)
        val arr = root.optJSONArray("items") ?: JSONArray()
        val out = ArrayList<NewsEntity>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val tweetId = o.optStringOrEmpty("id")
            val text = o.optStringOrEmpty("text")
            if (tweetId.isBlank() || text.isBlank()) continue
            val published = parseIsoSeconds(o.optStringOrEmpty("createdAt"))
            if (published <= 0L) continue
            val media = o.optJSONArray("mediaUrls")
            val firstMedia = if (media != null && media.length() > 0) media.optString(0, "").trim() else ""
            val titleSource = text.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: text
            val title = if (titleSource.length <= 120) titleSource else titleSource.take(117).trimEnd() + "…"
            val url = o.optStringOrEmpty("url").ifBlank { "https://x.com/${SourceCatalog.X_HANDLE}/status/$tweetId" }
            val blocks = listOf(BodyBlock.Text(text, heading = false))
            out.add(
                NewsEntity(
                    id = "x_$tweetId",
                    sourceId = id,
                    sourceName = "X · @${SourceCatalog.X_HANDLE}",
                    remoteId = tweetId,
                    title = title,
                    summary = cleanSummary(text, 300),
                    imageUrl = if (firstMedia.startsWith("https://")) firstMedia else "",
                    category = ContentClassify.newsCategory("x", title),
                    sourceTab = "x",
                    url = url,
                    publishedAt = published,
                    bodyBlocks = BodyBlocks.toJson(blocks),
                    bodyFetchedAt = now,
                    detailError = null,
                    firstSeenAt = now,
                    updatedAt = now
                )
            )
        }
        return out.distinctBy { it.id }
    }

    suspend fun fetch(cursor: String?, ctx: ProviderContext): ProviderResult<NewsEntity> {
        notConfigured(ctx)?.let { return it }
        val url = "${ctx.proxyBaseUrl.trimEnd('/')}/x/user-tweets?username=${SourceCatalog.X_HANDLE}&maxResults=25"
        return when (val res = ctx.http.get(url, maxBytes = 1_500_000)) {
            is HttpResult.Failure -> ProviderResult(state = SourceState.ERROR, message = "Proxy / X API error: ${failureMessage(res)}")
            is HttpResult.Success -> {
                val items = runCatching { mapTweets(res.body, ctx.nowSec) }.getOrElse { e ->
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    return ProviderResult(state = SourceState.ERROR, message = "Could not parse X response")
                }
                if (items.isEmpty()) ProviderResult(state = SourceState.EMPTY, message = "Connected · no recent posts returned by the X API")
                else ProviderResult(items = items, state = SourceState.OK, message = "Connected · ${items.size} recent posts from @${SourceCatalog.X_HANDLE}")
            }
        }
    }

    suspend fun test(ctx: ProviderContext): ProviderResult<NewsEntity> {
        notConfigured(ctx)?.let { return it }
        val url = "${ctx.proxyBaseUrl.trimEnd('/')}/x/user-tweets?username=${SourceCatalog.X_HANDLE}&maxResults=1"
        return when (val res = ctx.http.get(url, maxBytes = 300_000)) {
            is HttpResult.Failure -> ProviderResult(state = SourceState.ERROR, message = "X API test failed: ${failureMessage(res)}")
            is HttpResult.Success -> ProviderResult(state = SourceState.OK, message = "Connected · X API v2 reachable through the proxy")
        }
    }
}

// ====================================================================== Official media gallery

/**
 * Builds the Media Gallery from official sources only:
 *  - operator artwork from the official website operator page (Character Art)
 *  - cover art from the official website video library (Artwork / Promotional / Character)
 *  - cover images and inline images of official bulletins (News / Event images)
 *
 * Images that the official sources do not publish (e.g. dedicated wallpapers) are
 * simply not invented; those categories stay empty with an explanatory state.
 */
class OfficialMediaProvider(
    private val http: HttpClient,
    private val videoLibrary: OfficialVideoLibraryProvider
) {
    val id: String = SourceCatalog.MEDIA_OFFICIAL

    private val operatorImageRegex = Regex(
        "OperatorItem_image[^\"]*\"\\s+data-key=\"([A-Za-z0-9_]+)\"[^>]*?background-image:url\\(([^)]+)\\)"
    )
    private val operatorBlockRegex = Regex("OperatorItem_operatorItem__[A-Za-z0-9_]+")
    private val nameRegex = Regex("OperatorItem_nameText[^\"]*\"[^>]*>([^<]+)<")
    private val rarityRegex = Regex("data-rarity=\"(\\d+)\"")

    suspend fun fetchOperators(ctx: ProviderContext): Result<List<GalleryEntity>> = runCatching {
        val url = "${SourceCatalog.SITE_BASE}/${SourceCatalog.SITE_LANG}/operator"
        when (val res = ctx.http.get(url, maxBytes = 2_500_000)) {
            is HttpResult.Failure -> throw ProviderException(failureMessage(res))
            is HttpResult.Success -> {
                val html = res.body
                val now = ctx.nowSec
                val out = LinkedHashMap<String, GalleryEntity>()
                // Split on the repeated operator card marker so name/rarity/image stay associated.
                val starts = operatorBlockRegex.findAll(html).map { it.range.first }.toList()
                for (i in starts.indices) {
                    val end = if (i + 1 < starts.size) starts[i + 1] else minOf(html.length, starts[i] + 4000)
                    val block = html.substring(starts[i], end)
                    val img = operatorImageRegex.find(block) ?: continue
                    val key = img.groupValues[1]
                    val imageUrl = img.groupValues[2].trim().let { if (it.startsWith("//")) "https:$it" else it }
                    if (!imageUrl.startsWith("https://")) continue
                    val name = nameRegex.find(block)?.groupValues?.get(1)?.let { HtmlText.decode(it).trim() }.orEmpty().ifBlank { key }
                    val rarity = rarityRegex.find(block)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                    val gid = "char_$key"
                    if (out.containsKey(gid)) continue
                    out[gid] = GalleryEntity(
                        id = gid,
                        sourceId = this.id,
                        sourceName = "Official Website",
                        title = name,
                        imageUrl = imageUrl,
                        thumbUrl = imageUrl,
                        category = GalleryCat.CHARACTER,
                        pageUrl = url,
                        publishedAt = 0L,
                        width = 0,
                        height = 0,
                        credit = if (rarity > 0) "Official operator artwork · $rarity★ · © Gryphline / Hypergryph" else "Official operator artwork · © Gryphline / Hypergryph",
                        saveAllowed = true,
                        firstSeenAt = now,
                        updatedAt = now
                    )
                }
                if (out.isEmpty()) throw ProviderException("Official operator page returned no artwork (the page layout may have changed)")
                out.values.toList()
            }
        }
    }

    suspend fun fetch(ctx: ProviderContext, news: List<NewsEntity>): ProviderResult<GalleryEntity> {
        if (!SourceCatalog.siteConfigured) {
            return ProviderResult(state = SourceState.NEEDS_CONFIG, message = "Source endpoint is not configured in this build")
        }
        val now = ctx.nowSec
        val items = LinkedHashMap<String, GalleryEntity>()
        val notes = ArrayList<String>()

        // 1) Official operator artwork (Character Art)
        fetchOperators(ctx).onSuccess { list ->
            for (g in list) items[g.id] = g.copy(sourceId = this.id, sourceName = "Official Website")
        }.onFailure { e ->
            if (e is kotlinx.coroutines.CancellationException) throw e
            notes.add("operator art: ${e.message ?: "unavailable"}")
        }

        // 2) Official video covers (Official Artwork / Promotional / Character Art)
        videoLibrary.fetchAllRaw(ctx).onSuccess { videos ->
            for (v in videos) {
                if (v.coverUrl.isBlank()) continue
                val category = when (v.cate) {
                    "VERSION" -> GalleryCat.ARTWORK
                    "CHARACTER" -> GalleryCat.CHARACTER
                    else -> GalleryCat.PROMOTIONAL
                }
                val gid = "vcover_${v.cid}"
                items[gid] = GalleryEntity(
                    id = gid,
                    sourceId = id,
                    sourceName = "Official Website",
                    title = v.title,
                    imageUrl = v.coverUrl,
                    thumbUrl = v.coverUrl,
                    category = category,
                    pageUrl = "${SourceCatalog.SITE_BASE}/${SourceCatalog.SITE_LANG}/video",
                    publishedAt = v.publishedAt,
                    width = 0,
                    height = 0,
                    credit = "Official video cover · © Gryphline / Hypergryph",
                    saveAllowed = true,
                    firstSeenAt = now,
                    updatedAt = now
                )
            }
        }.onFailure { e ->
            if (e is kotlinx.coroutines.CancellationException) throw e
            notes.add("video covers: ${e.message ?: "unavailable"}")
        }

        // 3) Official bulletin covers and inline images
        for (n in news) {
            if (n.sourceId != SourceCatalog.NEWS_SITE) continue
            val isEvent = n.sourceTab == "events"
            if (n.imageUrl.isNotBlank()) {
                val gid = "ncover_${n.remoteId}"
                items[gid] = GalleryEntity(
                    id = gid,
                    sourceId = id,
                    sourceName = "Official Website",
                    title = n.title,
                    imageUrl = n.imageUrl,
                    thumbUrl = n.imageUrl,
                    category = if (isEvent) GalleryCat.EVENT else GalleryCat.NEWS,
                    pageUrl = n.url,
                    publishedAt = n.publishedAt,
                    width = 0,
                    height = 0,
                    credit = "Official bulletin image · ${n.title.take(80)}",
                    saveAllowed = true,
                    firstSeenAt = now,
                    updatedAt = now
                )
            }
            val blocks = BodyBlocks.fromJson(n.bodyBlocks)
            val inline = HtmlArticle.galleryImages(blocks, n.imageUrl)
            inline.forEachIndexed { idx, img ->
                val gid = "nimg_${n.remoteId}_${img.url.hashCode().toUInt().toString(16)}_$idx"
                items[gid] = GalleryEntity(
                    id = gid,
                    sourceId = id,
                    sourceName = "Official Website",
                    title = "${n.title.take(70)} · Image ${idx + 1}",
                    imageUrl = img.url,
                    thumbUrl = img.url,
                    category = if (isEvent) GalleryCat.EVENT else GalleryCat.NEWS,
                    pageUrl = n.url,
                    publishedAt = n.publishedAt,
                    width = img.width,
                    height = img.height,
                    credit = "Official bulletin image · ${n.title.take(80)}",
                    saveAllowed = true,
                    firstSeenAt = now,
                    updatedAt = now
                )
            }
        }

        if (items.isEmpty()) {
            return ProviderResult(
                state = SourceState.ERROR,
                message = notes.joinToString("; ").ifBlank { "No official images could be loaded" }
            )
        }
        val message = buildString {
            append("Connected · ").append(items.size).append(" official images")
            if (notes.isNotEmpty()) append(" · partial: ").append(notes.joinToString("; "))
        }
        return ProviderResult(items = items.values.toList(), state = SourceState.OK, message = message)
    }

    suspend fun test(ctx: ProviderContext): ProviderResult<GalleryEntity> =
        if (!SourceCatalog.siteConfigured) ProviderResult(state = SourceState.NEEDS_CONFIG, message = "Source endpoint is not configured in this build")
        else fetchOperators(ctx).fold(
            onSuccess = { ProviderResult(state = SourceState.OK, message = "Connected · ${it.size} official operator artworks found") },
            onFailure = { ProviderResult(state = SourceState.ERROR, message = it.message ?: "Connection test failed") }
        )
}
