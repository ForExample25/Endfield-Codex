package com.fem.endfield_codex

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject

object ContentPrefKeys {
    val RefreshHours = stringPreferencesKey("content_refresh_hours")
    val DisabledSources = stringSetPreferencesKey("content_disabled_sources")
    val ProxyUrl = stringPreferencesKey("content_proxy_url")
}

object SyncMetaKeys {
    const val LAST_SYNC = "last_sync_at"
    const val LAST_ATTEMPT = "last_attempt_at"
    const val LAST_SUMMARY = "last_summary"
    const val LAST_TRIGGER = "last_trigger"
}

val RefreshHourOptions = listOf(0, 1, 3, 6, 12, 24)

fun refreshHoursOf(prefs: Preferences?): Int {
    val v = prefs?.get(ContentPrefKeys.RefreshHours)?.toIntOrNull() ?: 6
    return if (v in RefreshHourOptions) v else 6
}

val defaultDisabledSources: Set<String> = SourceCatalog.sources.filter { !it.defaultEnabled }.map { it.id }.toSet()

/** Disabled source ids; sources that are off by default (e.g. the JP channel) are disabled until enabled. */
fun disabledSourcesOf(prefs: Preferences?): Set<String> =
    prefs?.get(ContentPrefKeys.DisabledSources) ?: defaultDisabledSources

/** Proxy URL comes from the in-app setting when present, otherwise from the optional build-time URL (never a key). */
fun proxyUrlOf(prefs: Preferences?): String {
    val saved = prefs?.get(ContentPrefKeys.ProxyUrl)?.trim().orEmpty()
    return saved.ifBlank { BuildConfig.CONTENT_PROXY_URL.trim() }
}

data class ProxyConfig(val baseUrl: String, val problem: String = "")

/** Accepts https URLs (http only for local emulator/loopback development hosts). */
fun resolveContentProxy(raw: String): ProxyConfig {
    val s = raw.trim().trimEnd('/')
    if (s.isEmpty()) return ProxyConfig("")
    val allowed = s.startsWith("https://") || s.startsWith("http://10.0.2.2") ||
        s.startsWith("http://127.0.0.1") || s.startsWith("http://localhost")
    if (!allowed) return ProxyConfig("", "Proxy URL must start with https://")
    val parsed = runCatching { java.net.URL(s) }.getOrNull()
    if (parsed == null || parsed.host.isNullOrBlank()) return ProxyConfig("", "Invalid proxy URL")
    return ProxyConfig(s)
}

private data class Applied(
    val sourceId: String,
    val state: SourceState,
    val message: String,
    val hasMore: Boolean,
    val cursor: String?,
    val newCount: Int
) {
    val success: Boolean get() = state == SourceState.OK || state == SourceState.EMPTY
}

/**
 * Single source of truth for online content: owns the providers, runs them with
 * failure isolation, merges results into Room (preserving favourites/read flags),
 * and exposes repository operations to the ViewModel and to WorkManager.
 */
class ContentStore(context: Context) {
    private val appContext = context.applicationContext
    private val db = Db.get(appContext)
    private val http = HttpClient()
    private val newsProvider = OfficialWebsiteNewsProvider(http)
    private val videoLibrary = OfficialVideoLibraryProvider(http)
    private val ytData = YouTubeDataApiProvider(http)
    private val xProvider = XSocialProvider(http)
    private val mediaProvider = OfficialMediaProvider(http, videoLibrary)
    private val rssProviders: Map<String, YouTubeRssProvider> = mapOf(
        SourceCatalog.VIDEOS_YT_EN to YouTubeRssProvider(SourceCatalog.VIDEOS_YT_EN, http, SourceCatalog.YT_CHANNEL_EN, SourceCatalog.YT_EN_LABEL),
        SourceCatalog.VIDEOS_YT_HYPERGRYPH to YouTubeRssProvider(SourceCatalog.VIDEOS_YT_HYPERGRYPH, http, SourceCatalog.YT_CHANNEL_HYPERGRYPH, SourceCatalog.YT_HYPERGRYPH_LABEL),
        SourceCatalog.VIDEOS_YT_JP to YouTubeRssProvider(SourceCatalog.VIDEOS_YT_JP, http, SourceCatalog.YT_CHANNEL_JP, SourceCatalog.YT_JP_LABEL)
    )

    private val prefs get() = appContext.prefs.data
    private val syncMutex = Mutex()
    private val pagingMutex = Mutex()
    private val videoPagingMutex = Mutex()

    private fun contextFromPrefs(p: Preferences): ProviderContext {
        val proxy = resolveContentProxy(proxyUrlOf(p))
        return ProviderContext(http, proxy.baseUrl, proxy.problem, System.currentTimeMillis() / 1000L)
    }

    private fun configMessage(def: SourceDef, ctx: ProviderContext): String {
        val hint = def.configHint.ifBlank { "Requires an API key on your secure proxy." }
        return if (ctx.proxyProblem.isNotBlank()) "${ctx.proxyProblem} · $hint" else "Not configured · $hint"
    }

    private suspend fun updateStatus(sourceId: String, transform: (SourceStatusEntity) -> SourceStatusEntity) {
        val cur = db.sources().get(sourceId) ?: SourceStatusEntity(sourceId)
        db.sources().upsert(transform(cur))
    }

    // ------------------------------------------------------------------ sync

    /** Full sync of all enabled providers. A second concurrent call returns immediately. */
    suspend fun syncAll(trigger: String, manual: Boolean = false): SyncSummary {
        if (!syncMutex.tryLock()) {
            return SyncSummary(attempted = 0, finishedAt = System.currentTimeMillis())
        }
        return try {
            doSync(trigger, manual)
        } finally {
            syncMutex.unlock()
        }
    }

    private suspend fun <T> safeAwait(job: Deferred<ProviderResult<T>>): ProviderResult<T> =
        try {
            job.await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            ProviderResult(state = SourceState.ERROR, message = e.message ?: "Provider failed")
        }

    private suspend fun doSync(trigger: String, @Suppress("UNUSED_PARAMETER") manual: Boolean): SyncSummary = coroutineScope {
        val nowMs = System.currentTimeMillis()
        val nowSec = nowMs / 1000
        val prefsNow = prefs.first()
        val disabled = disabledSourcesOf(prefsNow)
        val defs = SourceCatalog.sources.filter { it.id !in disabled }
        val proxy = resolveContentProxy(proxyUrlOf(prefsNow))
        val ctx = ProviderContext(http, proxy.baseUrl, proxy.problem, nowSec)
        fun enabled(id: String) = id !in disabled

        if (!NetworkMonitor.isOnline(appContext)) {
            var needsConfig = 0
            var offline = 0
            for (def in defs) {
                if (def.requiresKey && !ctx.proxyConfigured) {
                    needsConfig++
                    updateStatus(def.id) { it.copy(state = SourceState.NEEDS_CONFIG.key, message = configMessage(def, ctx), lastAttemptAt = nowMs) }
                } else {
                    offline++
                    updateStatus(def.id) { it.copy(state = SourceState.OFFLINE.key, message = "Offline — showing saved content", lastAttemptAt = nowMs) }
                }
            }
            db.syncMeta().put(SyncMetaEntity(SyncMetaKeys.LAST_ATTEMPT, nowMs.toString()))
            val summary = SyncSummary(attempted = defs.size, failed = offline, needsConfig = needsConfig, online = false, finishedAt = nowMs)
            db.syncMeta().put(SyncMetaEntity(SyncMetaKeys.LAST_SUMMARY, summaryToJson(summary)))
            return@coroutineScope summary
        }

        val existingNews = db.news().allNow().associateBy { it.id }
        val existingVideos = db.videos().allNow().associateBy { it.id }
        val existingGallery = db.gallery().allNow().associateBy { it.id }
        val baselineNews = SourceCatalog.sources.filter { it.kind == SourceKind.NEWS }
            .associate { it.id to existingNews.values.none { n -> n.sourceId == it.id } }
        val baselineVideos = existingVideos.isEmpty()
        val baselineGallery = existingGallery.isEmpty()
        val applied = ArrayList<Applied>()

        // ---- Phase 1: news + video providers in parallel
        val siteNewsJob = if (enabled(SourceCatalog.NEWS_SITE)) async { newsProvider.fetch(null, ctx) } else null
        val xJob = if (enabled(SourceCatalog.NEWS_X)) async { xProvider.fetch(null, ctx) } else null
        val libJob = if (enabled(SourceCatalog.VIDEOS_SITE)) async { videoLibrary.fetch(null, ctx) } else null
        val rssJobs = rssProviders.filterKeys { enabled(it) }.mapValues { (_, p) -> async { p.fetch(null, ctx) } }
        val ytDataJob = if (enabled(SourceCatalog.VIDEOS_YT_DATA)) async {
            ytData.fetch(db.sources().get(SourceCatalog.VIDEOS_YT_DATA)?.cursor, ctx)
        } else null

        siteNewsJob?.let { job ->
            val res = safeAwait(job)
            val ok = res.state == SourceState.OK || res.state == SourceState.EMPTY
            val added = if (ok) applyNewsResult(res.items, existingNews, baselineNews[SourceCatalog.NEWS_SITE] == true, nowSec) else 0
            if (ok) {
                val cur = db.sources().get(SourceCatalog.NEWS_SITE)?.cursor ?: ""
                val cursor = res.cursor ?: cur
                applied.add(Applied(SourceCatalog.NEWS_SITE, if (res.state == SourceState.OK && res.items.isEmpty()) SourceState.EMPTY else res.state, res.message, hasMoreFor(SourceCatalog.NEWS_SITE, cursor), cursor, added))
            } else {
                applied.add(Applied(SourceCatalog.NEWS_SITE, res.state, res.message, false, null, 0))
            }
        }
        xJob?.let { job ->
            val res = safeAwait(job)
            val ok = res.state == SourceState.OK || res.state == SourceState.EMPTY
            val added = if (ok) applyNewsResult(res.items, existingNews, baselineNews[SourceCatalog.NEWS_X] == true, nowSec) else 0
            applied.add(Applied(SourceCatalog.NEWS_X, res.state, res.message, false, null, added))
        }

        val videoResults = ArrayList<Pair<String, ProviderResult<VideoEntity>>>()
        libJob?.let { videoResults.add(SourceCatalog.VIDEOS_SITE to safeAwait(it)) }
        rssJobs.forEach { (id, job) -> videoResults.add(id to safeAwait(job)) }
        ytDataJob?.let { videoResults.add(SourceCatalog.VIDEOS_YT_DATA to safeAwait(it)) }

        val incomingVideos = videoResults.filter { it.second.state == SourceState.OK || it.second.state == SourceState.EMPTY }.flatMap { it.second.items }
        val newByProvider = if (incomingVideos.isNotEmpty()) applyVideoResults(incomingVideos, existingVideos, baselineVideos, nowSec) else emptyMap()
        for ((id, res) in videoResults) {
            val ok = res.state == SourceState.OK || res.state == SourceState.EMPTY
            val state = if (ok && res.state == SourceState.OK && res.items.isEmpty()) SourceState.EMPTY else res.state
            val cur = db.sources().get(id)?.cursor ?: ""
            val cursor = when {
                !ok -> null
                res.state == SourceState.NEEDS_CONFIG -> ""
                res.cursor != null -> res.cursor
                else -> cur
            }
            applied.add(Applied(id, state, res.message, ok && res.state != SourceState.NEEDS_CONFIG && res.hasMore, cursor, newByProvider[id] ?: 0))
        }

        // ---- Phase 2: prefetch full bodies of the newest official bulletins (in-app reader + gallery images)
        if (enabled(SourceCatalog.NEWS_SITE)) {
            runCatching { prefetchRecentDetails(ctx, PREFETCH_DETAILS_PER_SYNC) }
        }

        // ---- Phase 3: official media gallery (depends on news/video library data)
        if (enabled(SourceCatalog.MEDIA_OFFICIAL)) {
            val newsNow = db.news().allNow()
            val res = try {
                mediaProvider.fetch(ctx, newsNow)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                ProviderResult(state = SourceState.ERROR, message = e.message ?: "Gallery sync failed")
            }
            val ok = res.state == SourceState.OK || res.state == SourceState.EMPTY
            val added = if (ok) applyGalleryResult(res.items, existingGallery, baselineGallery, nowSec) else 0
            val state = if (ok && res.state == SourceState.OK && res.items.isEmpty()) SourceState.EMPTY else res.state
            applied.add(Applied(SourceCatalog.MEDIA_OFFICIAL, state, res.message, false, null, added))
        }

        // ---- Persist statuses
        for (a in applied) {
            updateStatus(a.sourceId) { cur ->
                cur.copy(
                    state = a.state.key,
                    message = a.message,
                    lastAttemptAt = nowMs,
                    lastSyncAt = if (a.success) nowMs else cur.lastSyncAt,
                    cursor = if (a.success) (a.cursor ?: cur.cursor) else cur.cursor
                )
            }
        }

        val anySuccess = applied.any { it.success }
        if (anySuccess) db.syncMeta().put(SyncMetaEntity(SyncMetaKeys.LAST_SYNC, nowMs.toString()))
        db.syncMeta().put(SyncMetaEntity(SyncMetaKeys.LAST_ATTEMPT, nowMs.toString()))
        db.syncMeta().put(SyncMetaEntity(SyncMetaKeys.LAST_TRIGGER, trigger))

        val summary = SyncSummary(
            attempted = applied.size,
            succeeded = applied.count { it.success },
            failed = applied.count { !it.success && it.state != SourceState.NEEDS_CONFIG },
            needsConfig = applied.count { it.state == SourceState.NEEDS_CONFIG },
            newItems = applied.sumOf { it.newCount },
            online = true,
            finishedAt = nowMs
        )
        db.syncMeta().put(SyncMetaEntity(SyncMetaKeys.LAST_SUMMARY, summaryToJson(summary)))
        summary
    }

    // ------------------------------------------------------------------ merge helpers

    private suspend fun applyNewsResult(items: List<NewsEntity>, existing: Map<String, NewsEntity>, baselineEmpty: Boolean, now: Long): Int {
        if (items.isEmpty()) return 0
        val nowMs = now * 1000
        var added = 0
        val merged = items.distinctBy { it.id }.map { inc ->
            val ex = existing[inc.id]
            if (ex == null) {
                added++
                inc.copy(isNew = !baselineEmpty, firstSeenAt = nowMs, updatedAt = nowMs)
            } else {
                inc.copy(
                    favorite = ex.favorite,
                    readLater = ex.readLater,
                    read = ex.read,
                    bodyBlocks = inc.bodyBlocks ?: ex.bodyBlocks,
                    bodyFetchedAt = if (inc.bodyBlocks != null) inc.bodyFetchedAt else ex.bodyFetchedAt,
                    detailError = if (inc.bodyBlocks != null || ex.bodyBlocks != null) null else ex.detailError,
                    summary = inc.summary.ifBlank { ex.summary },
                    imageUrl = inc.imageUrl.ifBlank { ex.imageUrl },
                    category = inc.category.ifBlank { ex.category },
                    isNew = ex.isNew,
                    firstSeenAt = ex.firstSeenAt,
                    updatedAt = nowMs
                )
            }
        }
        db.news().upsert(merged)
        return added
    }

    private fun videoPriority(sourceId: String): Int =
        listOf(
            SourceCatalog.VIDEOS_SITE, SourceCatalog.VIDEOS_YT_EN, SourceCatalog.VIDEOS_YT_HYPERGRYPH,
            SourceCatalog.VIDEOS_YT_JP, SourceCatalog.VIDEOS_YT_DATA
        ).indexOf(sourceId).let { if (it < 0) 99 else it }

    /**
     * Videos are keyed by YouTube id ("v_<id>") so the same upload coming from the
     * website library, a channel feed and the Data API collapses into one row.
     * Field precedence: official website library → official channel feeds → Data API.
     */
    private suspend fun applyVideoResults(incoming: List<VideoEntity>, existing: Map<String, VideoEntity>, baselineEmpty: Boolean, now: Long): Map<String, Int> {
        if (incoming.isEmpty()) return emptyMap()
        val nowMs = now * 1000
        val counts = HashMap<String, Int>()
        val merged = ArrayList<VideoEntity>()
        for ((id, group) in incoming.distinctBy { it.id }.groupBy { it.id }) {
            val sorted = group.sortedBy { videoPriority(it.sourceId) }
            val base = sorted.first()
            val desc = sorted.map { it.description }.filter { it.isNotBlank() }.maxByOrNull { it.length } ?: base.description
            val thumb = sorted.map { it.thumbnailUrl }.firstOrNull { it.isNotBlank() } ?: ""
            val channel = sorted.map { it.channelName }.firstOrNull { it.isNotBlank() } ?: ""
            val published = sorted.map { it.publishedAt }.filter { it > 0 }.minOrNull() ?: 0L
            val category = sorted.firstOrNull { it.sourceId == SourceCatalog.VIDEOS_SITE }?.category ?: base.category
            val duration = sorted.firstNotNullOfOrNull { it.durationSeconds }
            val views = sorted.mapNotNull { it.viewCount }.maxOrNull()
            val combined = base.copy(
                description = desc,
                thumbnailUrl = thumb,
                channelName = channel,
                publishedAt = published,
                category = category,
                durationSeconds = duration,
                viewCount = views,
                firstSeenAt = nowMs,
                updatedAt = nowMs
            )
            val ex = existing[id]
            if (ex == null) {
                merged.add(combined.copy(isNew = !baselineEmpty))
                counts[base.sourceId] = (counts[base.sourceId] ?: 0) + 1
            } else {
                merged.add(
                    combined.copy(
                        favorite = ex.favorite,
                        isNew = ex.isNew,
                        firstSeenAt = ex.firstSeenAt,
                        updatedAt = nowMs,
                        description = combined.description.ifBlank { ex.description },
                        thumbnailUrl = combined.thumbnailUrl.ifBlank { ex.thumbnailUrl },
                        channelName = combined.channelName.ifBlank { ex.channelName },
                        publishedAt = if (combined.publishedAt > 0) combined.publishedAt else ex.publishedAt,
                        category = combined.category.ifBlank { ex.category },
                        durationSeconds = combined.durationSeconds ?: ex.durationSeconds,
                        viewCount = combined.viewCount ?: ex.viewCount
                    )
                )
            }
        }
        db.videos().upsert(merged)
        return counts
    }

    private suspend fun applyGalleryResult(items: List<GalleryEntity>, existing: Map<String, GalleryEntity>, baselineEmpty: Boolean, now: Long): Int {
        if (items.isEmpty()) return 0
        val nowMs = now * 1000
        var added = 0
        val merged = items.distinctBy { it.id }.map { inc ->
            val ex = existing[inc.id]
            if (ex == null) {
                added++
                inc.copy(sourceId = SourceCatalog.MEDIA_OFFICIAL, sourceName = "Official Website", firstSeenAt = nowMs, updatedAt = nowMs)
            } else {
                inc.copy(
                    sourceId = SourceCatalog.MEDIA_OFFICIAL, sourceName = "Official Website",
                    firstSeenAt = ex.firstSeenAt, updatedAt = nowMs
                )
            }
        }
        db.gallery().upsert(merged)
        return added
    }

    // ------------------------------------------------------------------ details

    private suspend fun prefetchRecentDetails(ctx: ProviderContext, limit: Int) {
        val candidates = db.news().bySource(SourceCatalog.NEWS_SITE)
            .filter { it.bodyBlocks == null && (it.detailError == null || ctx.nowSec - it.bodyFetchedAt > 900) }
            .sortedByDescending { it.publishedAt }
            .take(limit)
        if (candidates.isEmpty()) return
        val gate = Semaphore(3)
        coroutineScope {
            candidates.map { entity -> async { gate.withPermit { fetchAndStoreDetail(entity, ctx) } } }.awaitAll()
        }
    }

    private suspend fun fetchAndStoreDetail(entity: NewsEntity, ctx: ProviderContext): String? {
        val res = newsProvider.fetchDetail(entity.remoteId, ctx)
        return res.fold(
            onSuccess = { detail ->
                val cur = db.news().get(entity.id) ?: entity
                val updated = cur.copy(
                    bodyBlocks = BodyBlocks.toJson(detail.blocks),
                    bodyFetchedAt = ctx.nowSec,
                    detailError = null,
                    summary = detail.summary.ifBlank { cur.summary },
                    imageUrl = detail.coverUrl.ifBlank { cur.imageUrl }
                )
                db.news().upsert(listOf(updated))
                addInlineGallery(updated, detail.blocks, ctx.nowSec)
                null
            },
            onFailure = { e ->
                if (e is CancellationException) throw e
                val err = e.message ?: "Could not load the full article"
                runCatching {
                    val cur = db.news().get(entity.id) ?: entity
                    db.news().upsert(listOf(cur.copy(detailError = err, updatedAt = ctx.nowSec * 1000)))
                }
                err
            }
        )
    }

    /** Extracts gallery-worthy inline images from an article body and stores them. */
    private suspend fun addInlineGallery(article: NewsEntity, blocks: List<BodyBlock>, nowSec: Long) {
        if (article.sourceId != SourceCatalog.NEWS_SITE) return
        val images = HtmlArticle.galleryImages(blocks, article.imageUrl)
        if (images.isEmpty()) return
        val isEvent = article.sourceTab == "events"
        val existing = db.gallery().allNow().associateBy { it.id }
        val nowMs = nowSec * 1000
        val entities = images.mapIndexed { idx, img ->
            val gid = "nimg_${article.remoteId}_${img.url.hashCode().toUInt().toString(16)}_$idx"
            val ex = existing[gid]
            GalleryEntity(
                id = gid,
                sourceId = SourceCatalog.MEDIA_OFFICIAL,
                sourceName = "Official Website",
                title = "${article.title.take(70)} · Image ${idx + 1}",
                imageUrl = img.url,
                thumbUrl = img.url,
                category = if (isEvent) GalleryCat.EVENT else GalleryCat.NEWS,
                pageUrl = article.url,
                publishedAt = article.publishedAt,
                width = img.width,
                height = img.height,
                credit = "Official bulletin image · ${article.title.take(80)}",
                saveAllowed = true,
                firstSeenAt = ex?.firstSeenAt ?: nowMs,
                updatedAt = nowMs
            )
        }
        db.gallery().upsert(entities)
    }

    /**
     * Loads the full official bulletin body on demand (article reader).
     * Returns null on success, or a short error message to show under the header.
     */
    suspend fun refreshNewsDetail(id: String): String? {
        val entity = db.news().get(id) ?: return "Article not found"
        if (entity.sourceId != SourceCatalog.NEWS_SITE || entity.remoteId.isBlank()) return null
        val now = System.currentTimeMillis()
        val fresh = entity.bodyBlocks != null && entity.bodyFetchedAt > 0 && now - entity.bodyFetchedAt < DETAIL_TTL_MS
        if (fresh) return null
        val prefsNow = prefs.first()
        if (!NetworkMonitor.isOnline(appContext)) {
            return if (entity.bodyBlocks == null) "You're offline. The full article will load when you're back online." else null
        }
        return fetchAndStoreDetail(entity, contextFromPrefs(prefsNow))
    }

    // ------------------------------------------------------------------ paging

    fun hasMoreFor(sourceId: String, cursor: String?): Boolean {
        if (cursor.isNullOrBlank()) return false
        return when (sourceId) {
            SourceCatalog.NEWS_SITE -> runCatching {
                val c = JSONObject(cursor)
                val pages = c.getJSONObject("pages")
                val totals = c.getJSONObject("totals")
                OfficialWebsiteNewsProvider.TABS.any { (pages.optInt(it, 0) * OfficialWebsiteNewsProvider.PAGE_SIZE) < totals.optInt(it, 0) }
            }.getOrDefault(false)
            SourceCatalog.VIDEOS_YT_DATA -> runCatching {
                (JSONObject(cursor).optJSONObject("tokens")?.length() ?: 0) > 0
            }.getOrDefault(false)
            else -> false
        }
    }

    /** Fetches the next page of official bulletins. Returns true when more pages remain. */
    suspend fun loadMoreNews(): Boolean {
        if (!pagingMutex.tryLock()) {
            return hasMoreFor(SourceCatalog.NEWS_SITE, db.sources().get(SourceCatalog.NEWS_SITE)?.cursor)
        }
        return try {
            val prefsNow = prefs.first()
            if (SourceCatalog.NEWS_SITE in disabledSourcesOf(prefsNow)) return false
            val status = db.sources().get(SourceCatalog.NEWS_SITE)
            val cursor = status?.cursor
            if (!hasMoreFor(SourceCatalog.NEWS_SITE, cursor)) return false
            if (!NetworkMonitor.isOnline(appContext)) return true
            val ctx = contextFromPrefs(prefsNow)
            val res = newsProvider.fetchNext(cursor, ctx)
            val nowMs = System.currentTimeMillis()
            if (res.state == SourceState.ERROR) {
                updateStatus(SourceCatalog.NEWS_SITE) { it.copy(state = res.state.key, message = res.message, lastAttemptAt = nowMs) }
                return true
            }
            val existing = db.news().allNow().associateBy { it.id }
            // Paged-in older items are not "new"; pass baselineEmpty = true.
            val added = applyNewsResult(res.items, existing, baselineEmpty = true, now = nowMs / 1000)
            val newCursor = res.cursor ?: cursor ?: ""
            updateStatus(SourceCatalog.NEWS_SITE) {
                it.copy(
                    state = res.state.key,
                    message = res.message + if (added > 0) " · $added new" else "",
                    lastAttemptAt = nowMs,
                    cursor = newCursor.orEmpty()
                )
            }
            res.hasMore
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            updateStatus(SourceCatalog.NEWS_SITE) { it.copy(state = SourceState.ERROR.key, message = e.message ?: "Could not load more news") }
            true
        } finally {
            pagingMutex.unlock()
        }
    }

    /** Fetches the next page from the YouTube Data API proxy when configured. */
    suspend fun loadMoreVideos(): Boolean {
        if (!videoPagingMutex.tryLock()) {
            return hasMoreFor(SourceCatalog.VIDEOS_YT_DATA, db.sources().get(SourceCatalog.VIDEOS_YT_DATA)?.cursor)
        }
        return try {
            val prefsNow = prefs.first()
            if (SourceCatalog.VIDEOS_YT_DATA in disabledSourcesOf(prefsNow)) return false
            val status = db.sources().get(SourceCatalog.VIDEOS_YT_DATA)
            val cursor = status?.cursor
            if (!hasMoreFor(SourceCatalog.VIDEOS_YT_DATA, cursor)) return false
            if (!NetworkMonitor.isOnline(appContext)) return true
            val ctx = contextFromPrefs(prefsNow)
            val res = ytData.fetchNext(cursor, ctx)
            val nowMs = System.currentTimeMillis()
            if (res.state == SourceState.ERROR) {
                updateStatus(SourceCatalog.VIDEOS_YT_DATA) { it.copy(state = res.state.key, message = res.message, lastAttemptAt = nowMs) }
                return true
            }
            val existing = db.videos().allNow().associateBy { it.id }
            applyVideoResults(res.items, existing, baselineEmpty = true, now = nowMs / 1000)
            updateStatus(SourceCatalog.VIDEOS_YT_DATA) {
                it.copy(state = res.state.key, message = res.message, lastAttemptAt = nowMs, cursor = res.cursor ?: cursor.orEmpty())
            }
            res.hasMore
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            updateStatus(SourceCatalog.VIDEOS_YT_DATA) { it.copy(state = SourceState.ERROR.key, message = e.message ?: "Could not load more videos") }
            true
        } finally {
            videoPagingMutex.unlock()
        }
    }

    // ------------------------------------------------------------------ sources settings

    suspend fun setSourceEnabled(sourceId: String, enabled: Boolean) {
        appContext.prefs.edit { p ->
            val cur = p[ContentPrefKeys.DisabledSources] ?: defaultDisabledSources
            p[ContentPrefKeys.DisabledSources] = if (enabled) cur - sourceId else cur + sourceId
        }
        updateStatus(sourceId) { cur ->
            if (!enabled) cur.copy(state = SourceState.DISABLED.key, message = "Disabled in Content Sources")
            else cur.copy(
                state = SourceState.IDLE.key,
                message = if (cur.lastSyncAt > 0) "Enabled — waiting for the next sync" else "Enabled — not synced yet"
            )
        }
    }

    /** Tests one source right now and updates its persisted status. */
    suspend fun testSource(sourceId: String) {
        val def = SourceCatalog.byId(sourceId) ?: return
        val prefsNow = prefs.first()
        val nowMs = System.currentTimeMillis()
        if (sourceId in disabledSourcesOf(prefsNow)) {
            updateStatus(sourceId) { it.copy(state = SourceState.DISABLED.key, message = "Disabled in Content Sources", lastAttemptAt = nowMs) }
            return
        }
        if (!NetworkMonitor.isOnline(appContext)) {
            val ctxOffline = contextFromPrefs(prefsNow)
            if (def.requiresKey && !ctxOffline.proxyConfigured) {
                updateStatus(sourceId) { it.copy(state = SourceState.NEEDS_CONFIG.key, message = configMessage(def, ctxOffline), lastAttemptAt = nowMs) }
            } else {
                updateStatus(sourceId) { it.copy(state = SourceState.OFFLINE.key, message = "Offline — connect to the internet to test this source", lastAttemptAt = nowMs) }
            }
            return
        }
        val ctx = contextFromPrefs(prefsNow)
        val res: ProviderResult<*> = when (sourceId) {
            SourceCatalog.NEWS_SITE -> newsProvider.test(ctx)
            SourceCatalog.NEWS_X -> xProvider.test(ctx)
            SourceCatalog.VIDEOS_SITE -> videoLibrary.test(ctx)
            SourceCatalog.VIDEOS_YT_DATA -> ytData.test(ctx)
            SourceCatalog.MEDIA_OFFICIAL -> mediaProvider.test(ctx)
            else -> rssProviders[sourceId]?.test(ctx) ?: ProviderResult(state = SourceState.ERROR, message = "No provider registered for this source")
        }
        updateStatus(sourceId) { it.copy(state = res.state.key, message = res.message, lastAttemptAt = nowMs) }
    }

    // ------------------------------------------------------------------ misc helpers

    suspend fun lastSyncAt(): Long = db.syncMeta().get(SyncMetaKeys.LAST_SYNC)?.toLongOrNull() ?: 0L
    suspend fun lastAttemptAt(): Long = db.syncMeta().get(SyncMetaKeys.LAST_ATTEMPT)?.toLongOrNull() ?: 0L
    suspend fun lastTrigger(): String = db.syncMeta().get(SyncMetaKeys.LAST_TRIGGER) ?: ""

    /** True when an automatic sync should run in the foreground for the given refresh interval. */
    suspend fun isForegroundSyncDue(refreshHours: Int): Boolean {
        if (refreshHours <= 0) return false
        val now = System.currentTimeMillis()
        val lastSync = lastSyncAt()
        val lastAttempt = lastAttemptAt()
        if (lastSync <= 0L) return now - lastAttempt >= 60_000L
        val last = maxOf(lastSync, lastAttempt)
        val staleMs = refreshHours * 3_600_000L
        return now - last >= staleMs
    }

    /** Used by WorkManager: runs only when the configured interval has actually elapsed. */
    suspend fun syncIfDue(refreshHours: Int, trigger: String): SyncSummary? {
        if (refreshHours <= 0) return null
        val now = System.currentTimeMillis()
        val last = maxOf(lastSyncAt(), lastAttemptAt())
        if (last > 0 && now - last < refreshHours * 3_600_000L * 9 / 10) return null
        return syncAll(trigger, manual = false)
    }

    companion object {
        const val PREFETCH_DETAILS_PER_SYNC = 6
        const val DETAIL_TTL_MS = 7L * 24 * 3_600_000L

        fun summaryToJson(s: SyncSummary): String = JSONObject()
            .put("attempted", s.attempted).put("succeeded", s.succeeded).put("failed", s.failed)
            .put("needsConfig", s.needsConfig).put("newItems", s.newItems).put("online", s.online)
            .put("finishedAt", s.finishedAt).toString()

        fun summaryFromJson(raw: String?): SyncSummary? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val o = JSONObject(raw)
                SyncSummary(
                    attempted = o.optInt("attempted"), succeeded = o.optInt("succeeded"), failed = o.optInt("failed"),
                    needsConfig = o.optInt("needsConfig"), newItems = o.optInt("newItems"), online = o.optBoolean("online", true),
                    finishedAt = o.optLong("finishedAt")
                )
            }.getOrNull()
        }
    }
}
