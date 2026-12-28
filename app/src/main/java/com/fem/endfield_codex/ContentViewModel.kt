package com.fem.endfield_codex

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel for the online content feature. Displays Room data immediately and
 * triggers background refreshes (launch / resume / manual). All network work runs
 * inside ContentStore on Dispatchers.IO via HttpClient.
 */
class ContentViewModel(app: Application) : AndroidViewModel(app) {
    private val appContext = app.applicationContext
    private val store = ContentStore(appContext)
    private val db get() = Db.get(appContext)

    val news: StateFlow<List<NewsEntity>> = db.news().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val videos: StateFlow<List<VideoEntity>> = db.videos().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val gallery: StateFlow<List<GalleryEntity>> = db.gallery().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val statusRows: StateFlow<List<SourceStatusEntity>> = db.sources().observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    private val metaFlow: StateFlow<Map<String, String>> = db.syncMeta().observeAll()
        .map { list -> list.associate { it.key to it.value } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    private val prefsFlow: StateFlow<Preferences?> = appContext.prefs.data.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val syncing = MutableStateFlow(false)
    val loadingMoreNews = MutableStateFlow(false)
    val loadingMoreVideos = MutableStateFlow(false)
    val testingSource = MutableStateFlow<String?>(null)
    val syncError = MutableStateFlow<String?>(null)
    val online = MutableStateFlow(NetworkMonitor.isOnline(appContext))

    val lastSyncAt: StateFlow<Long> = metaFlow.map { it[SyncMetaKeys.LAST_SYNC]?.toLongOrNull() ?: 0L }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0L)
    val lastAttemptAt: StateFlow<Long> = metaFlow.map { it[SyncMetaKeys.LAST_ATTEMPT]?.toLongOrNull() ?: 0L }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0L)
    val lastSummary: StateFlow<SyncSummary?> = metaFlow.map { ContentStore.summaryFromJson(it[SyncMetaKeys.LAST_SUMMARY]) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val refreshHours: StateFlow<Int> = prefsFlow.map { refreshHoursOf(it) }.stateIn(viewModelScope, SharingStarted.Eagerly, 6)
    val proxyUrl: StateFlow<String> = prefsFlow.map { proxyUrlOf(it) }.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val proxyProblem: StateFlow<String> = prefsFlow.map { resolveContentProxy(proxyUrlOf(it)).problem }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    private val countsFlow: Flow<Map<String, Int>> = combine(news, videos, gallery) { n, v, g ->
        val m = HashMap<String, Int>()
        for (e in n) m[e.sourceId] = (m[e.sourceId] ?: 0) + 1
        for (e in v) m[e.sourceId] = (m[e.sourceId] ?: 0) + 1
        for (e in g) m[e.sourceId] = (m[e.sourceId] ?: 0) + 1
        m
    }

    val sourceInfos: StateFlow<List<SourceInfo>> = combine(statusRows, countsFlow, prefsFlow) { rows, counts, p ->
        val byId = rows.associateBy { it.sourceId }
        val disabled = disabledSourcesOf(p)
        val proxy = resolveContentProxy(proxyUrlOf(p))
        SourceCatalog.sources.map { def ->
            val row = byId[def.id]
            val enabled = def.id !in disabled
            val stored = row?.let { SourceState.of(it.state) } ?: SourceState.IDLE
            val needsConfig = def.requiresKey && proxy.baseUrl.isBlank()
            val state = when {
                !enabled -> SourceState.DISABLED
                stored != SourceState.IDLE -> stored
                needsConfig -> SourceState.NEEDS_CONFIG
                else -> SourceState.IDLE
            }
            val message = when {
                !enabled -> "Disabled in Content Sources"
                row != null && row.message.isNotBlank() -> row.message
                needsConfig -> if (proxy.problem.isNotBlank()) "${proxy.problem} · ${def.configHint}" else "Not configured · ${def.configHint}"
                else -> "Not synced yet"
            }
            SourceInfo(
                def = def,
                enabled = enabled,
                state = state,
                message = message,
                lastSyncAt = row?.lastSyncAt ?: 0L,
                lastAttemptAt = row?.lastAttemptAt ?: 0L,
                itemCount = counts[def.id] ?: 0,
                hasMore = enabled && store.hasMoreFor(def.id, row?.cursor)
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val newsHasMore: StateFlow<Boolean> = sourceInfos.map { list ->
        list.any { it.def.id == SourceCatalog.NEWS_SITE && it.enabled && it.hasMore }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val videosHasMore: StateFlow<Boolean> = sourceInfos.map { list ->
        list.any { it.def.id == SourceCatalog.VIDEOS_YT_DATA && it.enabled && it.hasMore }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private var lastForegroundCheck = 0L

    init {
        registerNetworkCallback()
        viewModelScope.launch {
            // Ensure the periodic worker reflects the saved interval.
            runCatching { SyncScheduler.apply(appContext, refreshHoursOf(appContext.prefs.data.first())) }
        }
        onAppForeground()
    }

    private fun registerNetworkCallback() {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        runCatching {
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { online.value = NetworkMonitor.isOnline(appContext) }
                override fun onLost(network: Network) { online.value = NetworkMonitor.isOnline(appContext) }
                override fun onCapabilitiesChanged(network: Network, caps: android.net.NetworkCapabilities) {
                    online.value = NetworkMonitor.isOnline(appContext)
                }
            })
        }
    }

    fun observeNews(id: String): Flow<NewsEntity?> = db.news().observe(id)
    fun observeVideo(id: String): Flow<VideoEntity?> = db.videos().observe(id)
    fun observeGallery(id: String): Flow<GalleryEntity?> = db.gallery().observe(id)

    // ------------------------------------------------------------------ sync triggers

    /** Called on launch and on every resume; refreshes only when the foreground freshness window elapsed. */
    fun onAppForeground() {
        val now = System.currentTimeMillis()
        if (now - lastForegroundCheck < 15_000L) return
        lastForegroundCheck = now
        online.value = NetworkMonitor.isOnline(appContext)
        viewModelScope.launch {
            val prefs = appContext.prefs.data.first()
            val hours = refreshHoursOf(prefs)
            if (NetworkMonitor.isOnline(appContext) && store.isForegroundSyncDue(hours)) {
                if (!syncing.value) {
                    syncing.value = true
                    try {
                        store.syncAll("foreground", manual = false)
                        syncError.value = null
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        syncError.value = e.message ?: "Sync failed"
                    } finally {
                        syncing.value = false
                    }
                }
            }
        }
    }

    fun refresh() {
        if (syncing.value) return
        viewModelScope.launch {
            syncing.value = true
            syncError.value = null
            try {
                store.syncAll("manual", manual = true)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                syncError.value = e.message ?: "Sync failed"
            } finally {
                syncing.value = false
            }
        }
    }

    fun loadMoreNews() {
        if (loadingMoreNews.value) return
        viewModelScope.launch {
            loadingMoreNews.value = true
            try {
                store.loadMoreNews()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                syncError.value = e.message ?: "Could not load more news"
            } finally {
                loadingMoreNews.value = false
            }
        }
    }

    fun loadMoreVideos() {
        if (loadingMoreVideos.value) return
        viewModelScope.launch {
            loadingMoreVideos.value = true
            try {
                store.loadMoreVideos()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                syncError.value = e.message ?: "Could not load more videos"
            } finally {
                loadingMoreVideos.value = false
            }
        }
    }

    // ------------------------------------------------------------------ item actions

    fun toggleNewsFavorite(id: String, on: Boolean) {
        viewModelScope.launch { runCatching { db.news().setFavorite(id, on) } }
    }

    fun toggleNewsReadLater(id: String, on: Boolean) {
        viewModelScope.launch { runCatching { db.news().setReadLater(id, on) } }
    }

    fun markNewsRead(id: String) {
        viewModelScope.launch { runCatching { db.news().markRead(id) } }
    }

    fun toggleVideoFavorite(id: String, on: Boolean) {
        viewModelScope.launch { runCatching { db.videos().setFavorite(id, on) } }
    }

    fun markVideoSeen(id: String) {
        viewModelScope.launch { runCatching { db.videos().markSeen(id) } }
    }

    /** Loads the full official article body if needed. Returns null on success or an error message. */
    suspend fun ensureNewsDetail(id: String): String? = try {
        store.refreshNewsDetail(id)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        e.message ?: "Could not load the full article"
    }

    // ------------------------------------------------------------------ settings

    fun setRefreshHours(hours: Int) {
        viewModelScope.launch {
            appContext.prefs.edit { it[ContentPrefKeys.RefreshHours] = hours.toString() }
            runCatching { SyncScheduler.apply(appContext, hours) }
        }
    }

    fun setSourceEnabled(sourceId: String, enabled: Boolean) {
        viewModelScope.launch { runCatching { store.setSourceEnabled(sourceId, enabled) } }
    }

    fun setProxyUrl(raw: String) {
        val cleaned = raw.trim().trimEnd('/')
        viewModelScope.launch {
            appContext.prefs.edit { it[ContentPrefKeys.ProxyUrl] = cleaned }
        }
    }

    fun testSource(sourceId: String) {
        if (testingSource.value != null) return
        viewModelScope.launch {
            testingSource.value = sourceId
            try {
                store.testSource(sourceId)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                syncError.value = e.message
            } finally {
                testingSource.value = ""
                testingSource.value = null
            }
        }
    }

    fun clearSyncError() { syncError.value = null }
}

/** Maps a sync summary / source state to a short localized label for the UI. */
@androidx.compose.runtime.Composable
fun sourceStateLabel(state: SourceState): String = when (state) {
    SourceState.OK -> t("Connected", "متصل")
    SourceState.EMPTY -> t("Connected · empty", "متصل · خالی")
    SourceState.NEEDS_CONFIG -> t("Needs API key", "نیاز به کلید API")
    SourceState.ERROR -> t("Error", "خطا")
    SourceState.OFFLINE -> t("Offline", "آفلاین")
    SourceState.DISABLED -> t("Disabled", "غیرفعال")
    SourceState.SYNCING -> t("Syncing…", "در حال همگام‌سازی…")
    SourceState.IDLE -> t("Not synced yet", "هنوز همگام نشده")
}
