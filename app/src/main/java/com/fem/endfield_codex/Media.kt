package com.fem.endfield_codex

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

// ------------------------------------------------------------------ preferences

val WifiOnly = booleanPreferencesKey("wifi_only")
val MediaQualityPref = stringPreferencesKey("media_quality")

enum class MediaQuality { OPTIMIZED, ORIGINAL }

fun mediaQualityOf(prefs: androidx.datastore.preferences.core.Preferences?): MediaQuality =
    if (prefs?.get(MediaQualityPref) == "original") MediaQuality.ORIGINAL else MediaQuality.OPTIMIZED

// ------------------------------------------------------------------ manifest model

/** A single optional media file (user-initiated download) described by data/media_manifest.json. */
data class MediaAsset(
    val assetId: String,
    val operatorId: String,
    val type: String,
    /** For videos: "entrance" (in-game entrance animation) or "story" (official Operator Story preview). */
    val kind: String = "",
    val url: String,
    val format: String,
    val fileSize: Long,
    val width: Int,
    val height: Int,
    val resolution: String,
    val version: String,
    val sha256: String,
    val source: String,
    val durationMs: Int? = null,
    val hasAudio: Boolean? = null,
    val optimized: MediaVariant? = null
)

/** The smaller optimized variant that can be served from a configured CDN. */
data class MediaVariant(
    val cdnPath: String,
    val format: String,
    val fileSize: Long,
    val width: Int,
    val height: Int,
    val resolution: String,
    val sha256: String,
    val durationMs: Int? = null,
    val hasAudio: Boolean? = null
)

data class MediaManifest(
    val manifestVersion: String,
    val generatedAt: String,
    val cdnBaseUrl: String,
    val cdnBaseUrlNote: String,
    val assets: List<MediaAsset>
) {
    val byId: Map<String, MediaAsset> = assets.associateBy { it.assetId }
    val byOperator: Map<String, List<MediaAsset>> = assets.groupBy { it.operatorId }
    val cdnConfigured: Boolean get() = cdnBaseUrl.isNotBlank()
}

object MediaManifestLoader {
    fun load(context: Context): MediaManifest {
        val text = context.assets.open("data/media_manifest.json").bufferedReader().use { it.readText() }
        val root = JSONObject(text)
        val config = root.optJSONObject("config") ?: JSONObject()
        val array = root.getJSONArray("assets")
        val assets = ArrayList<MediaAsset>(array.length())
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            val opt = o.optJSONObject("optimized")
            assets += MediaAsset(
                assetId = o.getString("assetId"),
                operatorId = o.getString("operatorId"),
                type = o.getString("type"),
                kind = o.optString("kind"),
                url = o.getString("url"),
                format = o.getString("format"),
                fileSize = o.getLong("fileSize"),
                width = o.optInt("width"),
                height = o.optInt("height"),
                resolution = o.optString("resolution"),
                version = o.optString("version"),
                sha256 = o.getString("sha256").lowercase(Locale.US),
                source = o.optString("source"),
                durationMs = if (o.has("durationMs")) o.getInt("durationMs") else null,
                hasAudio = if (o.has("hasAudio")) o.getBoolean("hasAudio") else null,
                optimized = opt?.let { v ->
                    MediaVariant(
                        cdnPath = v.getString("cdnPath"),
                        format = v.optString("format", "webp"),
                        fileSize = v.getLong("fileSize"),
                        width = v.optInt("width"),
                        height = v.optInt("height"),
                        resolution = v.optString("resolution"),
                        sha256 = v.getString("sha256").lowercase(Locale.US),
                        durationMs = if (v.has("durationMs")) v.getInt("durationMs") else null,
                        hasAudio = if (v.has("hasAudio")) v.getBoolean("hasAudio") else null
                    )
                }
            )
        }
        return MediaManifest(
            manifestVersion = config.optString("manifestVersion", "1"),
            generatedAt = config.optString("generatedAt"),
            cdnBaseUrl = config.optString("cdnBaseUrl").trim(),
            cdnBaseUrlNote = config.optString("cdnBaseUrlNote"),
            assets = assets
        )
    }
}

// ------------------------------------------------------------------ repository

/**
 * Where a single download comes from, including pinned integrity metadata.
 * If a CDN is configured and the "optimized" quality is selected, the optimized
 * variant's URL, size and SHA-256 are used; otherwise the original upstream URL
 * and its SHA-256 are used. No URL is ever synthesized from an asset ID.
 */
data class ResolvedDownload(
    val asset: MediaAsset,
    val kind: String,
    val url: String,
    val expectedSize: Long,
    val expectedSha256: String,
    val format: String,
    val resolution: String,
    val durationMs: Int?,
    val hasAudio: Boolean?,
    val usingCdn: Boolean
) {
    val cacheKey: String get() = "${asset.assetId}:$kind"
    val fileName: String get() = "${asset.assetId}__$kind.${format.lowercase(Locale.US)}"
    val qualityLabel: String get() = if (usingCdn) "optimized" else "source"
}

data class CachedAsset(
    val assetId: String,
    val kind: String,
    val file: File,
    val bytes: Long
) {
    val cacheKey: String get() = "$assetId:$kind"
}

enum class DownloadError { WIFI_ONLY, NO_NETWORK, HTTP, CHECKSUM, IO, STORAGE }

sealed interface DownloadOutcome {
    data class Success(val cached: CachedAsset) : DownloadOutcome
    data class Failure(val error: DownloadError, val detail: String? = null) : DownloadOutcome
}

sealed interface TransferState {
    data class Downloading(val progress: Float?) : TransferState
    data class Failed(val error: DownloadError, val detail: String? = null) : TransferState
}

/**
 * AssetRepository abstraction for optional media (splash art + showcase videos).
 *
 * - Assets, versions, sizes, formats and SHA-256 digests come from the manifest.
 * - Downloads always stream to a temporary ".part" file, are size/SHA-256 checked,
 *   and only then atomically renamed into the local media cache.
 * - Only files inside filesDir/media_cache are ever deleted; Room data and
 *   DataStore preferences are never touched by this class.
 */
interface AssetRepository {
    val manifest: MediaManifest
    fun assetsForOperator(operatorId: String): List<MediaAsset>
    fun asset(assetId: String): MediaAsset?
    fun resolve(asset: MediaAsset, quality: MediaQuality): ResolvedDownload
    fun cacheFile(resolved: ResolvedDownload): File
    suspend fun scanCache(): Map<String, CachedAsset>
    suspend fun download(asset: MediaAsset, quality: MediaQuality, onProgress: (Float?) -> Unit): DownloadOutcome
    fun deleteAsset(assetId: String): Int
    fun clearCache(): Int
}

class MediaRepository(context: Context) : AssetRepository {
    private val appContext = context.applicationContext
    override val manifest: MediaManifest = MediaManifestLoader.load(appContext)
    private val cacheDir: File = File(appContext.filesDir, "media_cache")

    override fun assetsForOperator(operatorId: String): List<MediaAsset> =
        manifest.byOperator[operatorId].orEmpty()

    override fun asset(assetId: String): MediaAsset? = manifest.byId[assetId]

    override fun resolve(asset: MediaAsset, quality: MediaQuality): ResolvedDownload {
        val opt = asset.optimized
        return if (manifest.cdnConfigured && opt != null && quality == MediaQuality.OPTIMIZED) {
            ResolvedDownload(
                asset = asset,
                kind = "optimized",
                url = manifest.cdnBaseUrl.trimEnd('/') + "/" + opt.cdnPath.trimStart('/'),
                expectedSize = opt.fileSize,
                expectedSha256 = opt.sha256,
                format = opt.format,
                resolution = opt.resolution,
                durationMs = opt.durationMs ?: asset.durationMs,
                hasAudio = opt.hasAudio ?: asset.hasAudio,
                usingCdn = true
            )
        } else {
            ResolvedDownload(
                asset = asset,
                kind = "source",
                url = asset.url,
                expectedSize = asset.fileSize,
                expectedSha256 = asset.sha256,
                format = asset.format,
                resolution = asset.resolution,
                durationMs = asset.durationMs,
                hasAudio = asset.hasAudio,
                usingCdn = false
            )
        }
    }

    override fun cacheFile(resolved: ResolvedDownload): File = File(cacheDir, resolved.fileName)

    private fun expectedFiles(): Map<String, Triple<String, Long, String>> {
        // file name -> (cacheKey, expected size, expected sha256)
        val map = HashMap<String, Triple<String, Long, String>>()
        for (asset in manifest.assets) {
            val sourceResolved = ResolvedDownload(
                asset, "source", asset.url, asset.fileSize, asset.sha256, asset.format,
                asset.resolution, asset.durationMs, asset.hasAudio, false
            )
            map[sourceResolved.fileName] = Triple(sourceResolved.cacheKey, asset.fileSize, asset.sha256)
            val opt = asset.optimized ?: continue
            val optResolved = ResolvedDownload(
                asset, "optimized", "", opt.fileSize, opt.sha256, opt.format,
                opt.resolution, opt.durationMs ?: asset.durationMs, opt.hasAudio ?: asset.hasAudio, true
            )
            map[optResolved.fileName] = Triple(optResolved.cacheKey, opt.fileSize, opt.sha256)
        }
        return map
    }

    override suspend fun scanCache(): Map<String, CachedAsset> = withContext(Dispatchers.IO) {
        val result = LinkedHashMap<String, CachedAsset>()
        if (!cacheDir.exists()) return@withContext result
        val expected = expectedFiles()
        val files = cacheDir.listFiles() ?: return@withContext result
        for (file in files) {
            if (!file.isFile) {
                file.deleteRecursively()
                continue
            }
            // Remove any interrupted temporary download.
            if (file.name.contains(".part-")) {
                file.delete()
                continue
            }
            val info = expected[file.name]
            if (info == null) {
                // Unknown/stale cache file (e.g. manifest version removed this asset).
                file.delete()
                continue
            }
            val (key, size, sha) = info
            val valid = file.length() == size && sha256(file) == sha
            if (valid) {
                result[key] = CachedAsset(key.substringBefore(':'), key.substringAfter(':'), file, file.length())
            } else {
                file.delete()
            }
        }
        result
    }

    override suspend fun download(
        asset: MediaAsset,
        quality: MediaQuality,
        onProgress: (Float?) -> Unit
    ): DownloadOutcome = withContext(Dispatchers.IO) {
        val resolved = resolve(asset, quality)
        val expectedSize = resolved.expectedSize
        val expectedSha = resolved.expectedSha256.lowercase(Locale.US)
        val finalFile = cacheFile(resolved)
        val tmp = File(cacheDir, resolved.fileName + ".part-" + UUID.randomUUID().toString().take(8))
        var connection: HttpURLConnection? = null
        try {
            if (!resolved.url.startsWith("https://") && !resolved.url.startsWith("http://")) {
                return@withContext DownloadOutcome.Failure(DownloadError.IO, "Media source URL is not configured in this build")
            }
            if (!cacheDir.exists() && !cacheDir.mkdirs()) {
                return@withContext DownloadOutcome.Failure(DownloadError.STORAGE, "Cannot create media cache directory")
            }
            connection = openConnection(resolved.url)
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                return@withContext DownloadOutcome.Failure(DownloadError.HTTP, "HTTP $code")
            }
            val declared = connection.contentLengthLong
            if (declared > 0 && expectedSize > 0 && declared != expectedSize) {
                return@withContext DownloadOutcome.Failure(
                    DownloadError.CHECKSUM,
                    "Unexpected file size (${declared} bytes, expected $expectedSize)"
                )
            }
            val digest = MessageDigest.getInstance("SHA-256")
            var written = 0L
            connection.inputStream.use { input ->
                FileOutputStream(tmp).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        written += read
                        val fraction = when {
                            expectedSize > 0 -> (written.toDouble() / expectedSize).toFloat()
                            declared > 0 -> (written.toDouble() / declared).toFloat()
                            else -> 0f
                        }
                        onProgress(fraction.coerceIn(0f, 0.995f))
                    }
                    output.flush()
                }
            }
            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            if (expectedSize > 0 && written != expectedSize) {
                tmp.delete()
                return@withContext DownloadOutcome.Failure(
                    DownloadError.CHECKSUM,
                    "Size mismatch after download ($written bytes, expected $expectedSize)"
                )
            }
            if (actualSha != expectedSha) {
                tmp.delete()
                return@withContext DownloadOutcome.Failure(
                    DownloadError.CHECKSUM,
                    "SHA-256 mismatch after download"
                )
            }
            if (finalFile.exists()) finalFile.delete()
            if (!tmp.renameTo(finalFile)) {
                tmp.copyTo(finalFile, overwrite = true)
                tmp.delete()
            }
            // Only one variant of an asset is kept: drop the source/optimized alternative.
            val otherPrefix = "${asset.assetId}__"
            cacheDir.listFiles()?.forEach { f ->
                if (f.isFile && f.name.startsWith(otherPrefix) && f.name != finalFile.name) f.delete()
            }
            onProgress(1f)
            DownloadOutcome.Success(CachedAsset(asset.assetId, resolved.kind, finalFile, written))
        } catch (e: CancellationException) {
            tmp.delete()
            throw e
        } catch (e: Exception) {
            tmp.delete()
            DownloadOutcome.Failure(classifyNetworkError(e), e.message ?: e.javaClass.simpleName)
        } finally {
            connection?.disconnect()
        }
    }

    private fun classifyNetworkError(e: Exception): DownloadError = when (e) {
        is UnknownHostException, is ConnectException, is NoRouteToHostException, is SocketTimeoutException ->
            DownloadError.NO_NETWORK
        else -> DownloadError.IO
    }

    private fun openConnection(rawUrl: String): HttpURLConnection {
        var url = URL(rawUrl)
        var redirects = 0
        while (true) {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 30_000
                requestMethod = "GET"
                setRequestProperty("Accept", "*/*")
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("User-Agent", "EndfieldCodex/${BuildConfig.VERSION_NAME} (Android)")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank() || redirects >= 5) {
                    throw java.io.IOException("Too many or invalid HTTP redirects ($code)")
                }
                url = URL(url, location)
                redirects++
                continue
            }
            return conn
        }
    }

    override fun deleteAsset(assetId: String): Int {
        if (!cacheDir.exists()) return 0
        var removed = 0
        cacheDir.listFiles()?.forEach { f ->
            if (f.isFile && f.name.startsWith("${assetId}__")) {
                if (f.delete()) removed++
            }
        }
        return removed
    }

    override fun clearCache(): Int {
        if (!cacheDir.exists()) return 0
        var removed = 0
        cacheDir.listFiles()?.forEach { f ->
            if (f.isDirectory) {
                f.deleteRecursively()
                removed++
            } else if (f.delete()) {
                removed++
            }
        }
        return removed
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                md.update(buffer, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}

internal fun mediaNotificationLabel(asset: MediaAsset): String {
    val op = asset.operatorId.replace('_', ' ').split(' ').filter { it.isNotBlank() }
        .joinToString(" ") { s -> s.replaceFirstChar { it.uppercase() } }
    val kind = when {
        asset.type == "splash" -> "splash art"
        asset.type == "video" && asset.kind == "story" -> "story video"
        asset.type == "video" && asset.kind == "entrance" -> "entrance animation"
        asset.type == "video" -> "video"
        else -> asset.type
    }
    return "$op · $kind"
}

// ------------------------------------------------------------------ view model

class MediaViewModel(app: Application) : AndroidViewModel(app) {
    private val repo: AssetRepository = MediaRepository(app)
    val manifest: MediaManifest get() = repo.manifest

    private val _available = MutableStateFlow<Map<String, CachedAsset>>(emptyMap())
    val available: StateFlow<Map<String, CachedAsset>> = _available.asStateFlow()

    private val _transfers = MutableStateFlow<Map<String, TransferState>>(emptyMap())
    val transfers: StateFlow<Map<String, TransferState>> = _transfers.asStateFlow()

    private val jobs = ConcurrentHashMap<String, Job>()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            _available.value = repo.scanCache()
        }
    }

    fun assetFor(operatorId: String, type: String): MediaAsset? =
        manifest.byOperator[operatorId]?.firstOrNull { it.type == type }

    fun resolve(asset: MediaAsset, quality: MediaQuality): ResolvedDownload = repo.resolve(asset, quality)

    fun cached(asset: MediaAsset, quality: MediaQuality): CachedAsset? =
        _available.value[repo.resolve(asset, quality).cacheKey]

    fun stateFor(asset: MediaAsset, quality: MediaQuality): TransferState? =
        _transfers.value[repo.resolve(asset, quality).cacheKey]

    fun download(asset: MediaAsset, quality: MediaQuality) {
        val resolved = repo.resolve(asset, quality)
        val key = resolved.cacheKey
        if (_transfers.value[key] is TransferState.Downloading) return
        _transfers.update { it + (key to TransferState.Downloading(null)) }
        jobs.remove(key)?.cancel()
        jobs[key] = viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val appCtx = ctx.applicationContext
            val label = mediaNotificationLabel(asset)
            val total = resolved.expectedSize
            try {
                val prefs = ctx.prefs.data.first()
                if (prefs[WifiOnly] == true && !isOnUnmeteredNetwork(ctx)) {
                    _transfers.update { it + (key to TransferState.Failed(DownloadError.WIFI_ONLY)) }
                    return@launch
                }
                // Live status-bar progress (silent no-op when POST_NOTIFICATIONS is not granted).
                DownloadNotifications.ensureChannels(appCtx)
                DownloadNotifications.notifyMediaProgress(appCtx, key, label, 0f, 0L, total)
                var lastNotifPct = 0
                val outcome = repo.download(asset, quality) { progress ->
                    _transfers.update { current ->
                        if (current[key] is TransferState.Downloading) {
                            current + (key to TransferState.Downloading(progress))
                        } else current
                    }
                    val pct = progress?.let { (it * 100).toInt().coerceIn(0, 100) } ?: -1
                    if (pct != lastNotifPct && (pct - lastNotifPct >= 3 || pct == 100)) {
                        lastNotifPct = pct
                        val bytes = if (progress != null && total > 0L) (total * progress).toLong() else 0L
                        DownloadNotifications.notifyMediaProgress(appCtx, key, label, progress, bytes, total)
                    }
                }
                when (outcome) {
                    is DownloadOutcome.Success -> {
                        // Publish the cached file before clearing the transfer state so the UI
                        // goes straight from "Downloading" to the player without flickering back
                        // to the download button.
                        _available.value = repo.scanCache()
                        _transfers.update { it - key }
                        DownloadNotifications.notifyMediaDone(appCtx, key, label)
                    }
                    is DownloadOutcome.Failure -> {
                        _transfers.update { it + (key to TransferState.Failed(outcome.error, outcome.detail)) }
                        DownloadNotifications.notifyMediaFailed(appCtx, key, label)
                    }
                }
            } catch (ce: CancellationException) {
                _transfers.update { it - key }
                DownloadNotifications.cancelMedia(appCtx, key)
                throw ce
            } catch (e: Exception) {
                _transfers.update { it + (key to TransferState.Failed(DownloadError.IO, e.message)) }
                DownloadNotifications.notifyMediaFailed(appCtx, key, label)
            } finally {
                jobs.remove(key)
            }
        }
    }

    fun cancelDownload(asset: MediaAsset, quality: MediaQuality) {
        val key = repo.resolve(asset, quality).cacheKey
        jobs.remove(key)?.cancel()
        _transfers.update { it - key }
    }

    fun removeAsset(asset: MediaAsset) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteAsset(asset.assetId)
            _transfers.update { current -> current.filterKeys { !it.startsWith("${asset.assetId}:") } }
            _available.value = repo.scanCache()
        }
    }

    fun clearCache() {
        viewModelScope.launch(Dispatchers.IO) {
            jobs.values.forEach { it.cancel() }
            jobs.clear()
            repo.clearCache()
            _transfers.value = emptyMap()
            _available.value = repo.scanCache()
        }
    }
}

// ------------------------------------------------------------------ helpers

fun isOnUnmeteredNetwork(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
}

fun formatBytes(bytes: Long): String = when {
    bytes >= 1_048_576L -> String.format(Locale.US, "%.2f MB", bytes / 1_048_576.0)
    bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}

fun formatDuration(ms: Int?): String? = if (ms == null || ms <= 0) null
else String.format(Locale.US, "%.1f s", ms / 1000.0)
