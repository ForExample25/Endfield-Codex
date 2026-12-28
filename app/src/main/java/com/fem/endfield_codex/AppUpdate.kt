package com.fem.endfield_codex

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

// ---------------------------------------------------------------------------
// GitHub Releases update checker + APK installer (Settings → App updates)
//
// Flow:
//   1. GET https://api.github.com/repos/ForExample25/Endfield-Codex/releases
//      and pick the first non-draft release that has an .apk asset.
//   2. Compare the release version with BuildConfig.VERSION_NAME.
//   3. When a newer version exists, download the APK into cacheDir/updates
//      while posting live progress notifications, then verify it is a valid
//      APK for this package.
//   4. Hand it to the system package installer through FileProvider, asking
//      the user for "Install unknown apps" permission when needed.
//
// The check runs only when the user taps "Check for updates". The download is
// owned by AppUpdateManager (not the Settings screen), so it keeps running and
// keeps updating its notification while the user navigates around the app.
// ---------------------------------------------------------------------------

data class AppRelease(
    val tag: String,
    val title: String,
    val notes: String,
    val publishedAt: String,
    val prerelease: Boolean,
    val pageUrl: String,
    val apkName: String,
    val apkUrl: String,
    val apkSize: Long
) {
    val versionLabel: String get() = tag.ifBlank { title }.ifBlank { apkName }
}

enum class UpdateError { NOT_FOUND, RATE_LIMIT, NETWORK, SERVER, DOWNLOAD, INVALID_APK }

class UpdateException(val reason: UpdateError, message: String, cause: Throwable? = null) : Exception(message, cause)

data class UpdateState(
    val checking: Boolean = false,
    val checked: Boolean = false,
    val release: AppRelease? = null,
    val checkError: UpdateError? = null,
    val downloading: Boolean = false,
    val progress: Float? = null,
    val downloadedBytes: Long = 0L,
    val downloadTotal: Long = 0L,
    val downloadedPath: String? = null,
    val downloadError: UpdateError? = null
)

object AppUpdateRepository {
    const val GITHUB_REPO = "ForExample25/Endfield-Codex"
    const val RELEASES_PAGE = "https://github.com/$GITHUB_REPO/releases"
    const val DEFAULT_FEED = "https://api.github.com/repos/$GITHUB_REPO/releases?per_page=20"

    private const val MAX_APK_BYTES = 512L * 1024L * 1024L

    /** BuildConfig.UPDATE_FEED_URL can override the feed for local testing/forks; blank uses GitHub. */
    val feedUrl: String get() = BuildConfig.UPDATE_FEED_URL.ifBlank { DEFAULT_FEED }

    fun versionParts(label: String): List<Int> =
        Regex("\\d+(?:\\.\\d+)*").findAll(label).map { it.value }.toList()
            .let { all -> all.firstOrNull { '.' in it } ?: all.firstOrNull() }
            ?.split('.')?.mapNotNull { it.toIntOrNull() }?.take(4).orEmpty()

    /** (stage, number): alpha < beta < rc < stable, so 0.2.0 is newer than 0.2.0-beta. */
    private fun stage(label: String): Pair<Int, Int> {
        val m = Regex("(?i)(?<![a-z])(alpha|beta|rc)(?![a-z])(?:[._ -]?(\\d+)(?!\\d*\\.\\d))?").find(label)
            ?: return 3 to 0
        val rank = when (m.groupValues[1].lowercase()) { "alpha" -> 0; "beta" -> 1; else -> 2 }
        return rank to (m.groupValues[2].toIntOrNull() ?: 0)
    }

    fun isNewer(remoteLabel: String, currentLabel: String = BuildConfig.VERSION_NAME): Boolean {
        val remote = versionParts(remoteLabel)
        val current = versionParts(currentLabel)
        if (remote.isEmpty() || current.isEmpty()) {
            return remoteLabel.isNotBlank() && remoteLabel != currentLabel
        }
        for (i in 0 until maxOf(remote.size, current.size)) {
            val r = remote.getOrElse(i) { 0 }
            val c = current.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        val (remoteRank, remoteNo) = stage(remoteLabel)
        val (currentRank, currentNo) = stage(currentLabel)
        return if (remoteRank != currentRank) remoteRank > currentRank else remoteNo > currentNo
    }

    /** Uses the most specific parseable label: tag name, then release title, then APK file name. */
    fun isReleaseNewer(release: AppRelease, currentLabel: String = BuildConfig.VERSION_NAME): Boolean {
        val candidates = listOf(release.tag, release.title, release.apkName).filter { it.isNotBlank() }
        val preferred = candidates.firstOrNull { versionParts(it).isNotEmpty() } ?: candidates.firstOrNull() ?: return false
        return isNewer(preferred, currentLabel)
    }

    fun formatSize(bytes: Long): String = when {
        bytes <= 0L -> ""
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        else -> "$bytes B"
    }

    /** Fetches the GitHub releases feed and returns the latest published release with an APK, or null if none. */
    suspend fun fetchLatest(): Result<AppRelease?> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(feedUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "EndfieldCodex/${BuildConfig.VERSION_NAME} (Android)")
            }
            try {
                val code = conn.responseCode
                when (code) {
                    200 -> {
                        val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        try {
                            parseReleases(body)
                        } catch (e: JSONException) {
                            throw UpdateException(UpdateError.SERVER, "Invalid releases feed", e)
                        }
                    }
                    404 -> throw UpdateException(UpdateError.NOT_FOUND, "Repository or releases not found")
                    403, 429 -> throw UpdateException(UpdateError.RATE_LIMIT, "GitHub rate limit reached")
                    else -> throw UpdateException(UpdateError.SERVER, "GitHub HTTP $code")
                }
            } finally {
                conn.disconnect()
            }
        }.recoverCatching { e ->
            throw if (e is UpdateException) e else UpdateException(UpdateError.NETWORK, e.message ?: "Network error", e)
        }
    }

    internal fun parseReleases(body: String): AppRelease? {
        val array = JSONArray(body)
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            if (o.optBoolean("draft", false)) continue
            val assets = o.optJSONArray("assets") ?: continue
            var apkName = ""
            var apkUrl = ""
            var apkSize = 0L
            for (j in 0 until assets.length()) {
                val a = assets.optJSONObject(j) ?: continue
                val name = a.optString("name")
                val url = a.optString("browser_download_url")
                if (name.endsWith(".apk", ignoreCase = true) && (url.startsWith("https://") || url.startsWith("http://"))) {
                    apkName = name
                    apkUrl = url
                    apkSize = a.optLong("size", 0L)
                    break
                }
            }
            if (apkUrl.isBlank()) continue
            val htmlUrl = o.optString("html_url")
            val pageUrl = if (htmlUrl.startsWith("https://") || htmlUrl.startsWith("http://")) htmlUrl else RELEASES_PAGE
            return AppRelease(
                tag = o.optString("tag_name"),
                title = o.optString("name"),
                notes = o.optString("body"),
                publishedAt = o.optString("published_at").take(10),
                prerelease = o.optBoolean("prerelease", false),
                pageUrl = pageUrl,
                apkName = apkName,
                apkUrl = apkUrl,
                apkSize = apkSize
            )
        }
        return null
    }

    /** Downloads the release APK into cacheDir/updates/update.apk with progress reporting (0..1, or null if unknown). */
    suspend fun downloadApk(context: Context, release: AppRelease, onProgress: (Float?) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "updates")
            if (!dir.exists() && !dir.mkdirs()) {
                throw UpdateException(UpdateError.DOWNLOAD, "Cannot create update cache directory")
            }
            dir.listFiles()?.forEach { if (it.isFile) it.delete() }
            val target = File(dir, "update.apk")
            val tmp = File(dir, "update.apk.part")
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    setRequestProperty("Accept", "application/octet-stream")
                    setRequestProperty("User-Agent", "EndfieldCodex/${BuildConfig.VERSION_NAME} (Android)")
                }
                val code = conn.responseCode
                if (code != HttpURLConnection.HTTP_OK) {
                    throw UpdateException(UpdateError.SERVER, "Download HTTP $code")
                }
                val total = conn.contentLengthLong.takeIf { it > 0L } ?: release.apkSize
                if (total > MAX_APK_BYTES) throw UpdateException(UpdateError.DOWNLOAD, "APK is too large")
                var copied = 0L
                var lastReport = 0L
                conn.inputStream.use { input ->
                    FileOutputStream(tmp).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                            copied += n
                            if (copied > MAX_APK_BYTES) throw UpdateException(UpdateError.DOWNLOAD, "APK is too large")
                            if (total > 0L) {
                                if (copied - lastReport >= 128L * 1024L || copied >= total) {
                                    lastReport = copied
                                    onProgress((copied.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                                }
                            } else if (copied - lastReport >= 256L * 1024L) {
                                lastReport = copied
                                onProgress(null)
                            }
                        }
                    }
                }
                if (copied <= 0L) throw UpdateException(UpdateError.DOWNLOAD, "Empty download")
                if (release.apkSize > 0L && copied != release.apkSize) {
                    throw UpdateException(UpdateError.DOWNLOAD, "Downloaded size does not match the release asset")
                }
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                onProgress(1f)
                target
            } catch (e: UpdateException) {
                tmp.delete()
                throw e
            } catch (e: Exception) {
                tmp.delete()
                throw UpdateException(UpdateError.NETWORK, e.message ?: "Download failed", e)
            } finally {
                conn?.disconnect()
            }
        }

    /** Ensures the downloaded file is a parseable APK for this application's package. */
    fun validateApk(context: Context, file: File): Boolean {
        val info = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0) ?: return false
        return info.packageName == context.packageName
    }

    fun canInstallPackages(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
        }
    }

    /** Builds the system-installer intent for the cached APK, granting the FileProvider URI read access. */
    fun buildInstallIntent(context: Context, file: File): Intent? = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            clipData = ClipData.newRawUri("apk", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }.getOrNull()

    /** Opens the system package installer for the downloaded APK via FileProvider. */
    fun installApk(context: Context, file: File): Boolean = runCatching {
        val intent = buildInstallIntent(context, file) ?: return false
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

/**
 * Application-scoped update controller. Keeping the coroutine here (instead of a
 * composable scope) means leaving Settings does not cancel the download, and the
 * status-bar notification keeps updating live until the APK is ready.
 */
object AppUpdateManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(UpdateState())
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    fun check(context: Context) {
        val ctx = context.applicationContext
        val current = _state.value
        if (current.checking || current.downloading) return
        DownloadNotifications.ensureChannels(ctx)
        _state.value = UpdateState(checking = true)
        scope.launch {
            val result = AppUpdateRepository.fetchLatest()
            result.onSuccess { rel ->
                _state.value = UpdateState(checked = true, release = rel)
                if (rel != null && AppUpdateRepository.isReleaseNewer(rel)) {
                    DownloadNotifications.notifyUpdateAvailable(ctx, rel.versionLabel, rel.title, rel.apkSize)
                } else {
                    DownloadNotifications.cancelUpdateAvailable(ctx)
                }
            }.onFailure { e ->
                _state.value = UpdateState(
                    checked = true,
                    checkError = (e as? UpdateException)?.reason ?: UpdateError.NETWORK
                )
            }
        }
    }

    fun download(context: Context, release: AppRelease) {
        val ctx = context.applicationContext
        val current = _state.value
        if (current.downloading) return
        DownloadNotifications.ensureChannels(ctx)
        _state.value = current.copy(
            checking = false,
            checked = true,
            checkError = null,
            downloading = true,
            progress = null,
            downloadedBytes = 0L,
            downloadTotal = release.apkSize,
            downloadedPath = null,
            downloadError = null
        )
        DownloadNotifications.cancelUpdateDownload(ctx)
        DownloadNotifications.notifyUpdateProgress(ctx, release.versionLabel, 0f, 0L, release.apkSize)
        scope.launch {
            var lastPct = 0
            var lastNotifyAt = 0L
            try {
                val file = AppUpdateRepository.downloadApk(ctx, release) { p ->
                    // Called from the IO download thread; keep notifications/state updates light and throttled.
                    val pct = p?.let { (it * 100).toInt().coerceIn(0, 100) } ?: -1
                    val now = SystemClock.elapsedRealtime()
                    if (pct != lastPct && (pct - lastPct >= 2 || pct == 100 || now - lastNotifyAt >= 700L)) {
                        lastPct = pct
                        lastNotifyAt = now
                        val total = release.apkSize
                        val bytes = if (p != null && total > 0L) (total * p).toLong() else 0L
                        DownloadNotifications.notifyUpdateProgress(ctx, release.versionLabel, p, bytes, total)
                    }
                    scope.launch {
                        val s = _state.value
                        if (s.downloading) {
                            val total = release.apkSize
                            _state.value = s.copy(
                                progress = p,
                                downloadedBytes = if (p != null && total > 0L) (total * p).toLong() else 0L,
                                downloadTotal = total
                            )
                        }
                    }
                }
                if (!AppUpdateRepository.validateApk(ctx, file)) {
                    file.delete()
                    throw UpdateException(UpdateError.INVALID_APK, "Downloaded file is not a valid APK for this app")
                }
                _state.value = _state.value.copy(
                    downloading = false,
                    progress = 1f,
                    downloadedBytes = release.apkSize,
                    downloadedPath = file.absolutePath,
                    downloadError = null
                )
                DownloadNotifications.notifyUpdateReady(ctx, release.versionLabel, file)
            } catch (e: Exception) {
                val reason = (e as? UpdateException)?.reason ?: UpdateError.NETWORK
                _state.value = _state.value.copy(downloading = false, progress = null, downloadError = reason)
                DownloadNotifications.notifyUpdateFailed(ctx, release.versionLabel, updateErrorMessageEn(reason))
            }
        }
    }
}

private fun updateErrorMessageEn(reason: UpdateError?): String = when (reason) {
    UpdateError.NOT_FOUND -> "No GitHub repository or releases were found yet."
    UpdateError.RATE_LIMIT -> "GitHub rate limit reached."
    UpdateError.SERVER -> "GitHub returned an unexpected response."
    UpdateError.DOWNLOAD -> "The update could not be downloaded completely."
    UpdateError.INVALID_APK -> "The downloaded file is not a valid Endfield Codex APK."
    UpdateError.NETWORK, null -> "Network error. Check your connection and try again."
}

private fun updateErrorMessage(reason: UpdateError?, fa: Boolean): String = when (reason) {
    UpdateError.NOT_FOUND -> if (fa) "مخزن یا نسخه‌ای در گیت‌هاب یافت نشد."
    else "No GitHub repository or releases were found yet."
    UpdateError.RATE_LIMIT -> if (fa) "محدودیت نرخ گیت‌هاب پر شد. لطفاً بعداً تلاش کنید یا صفحه انتشار را باز کنید."
    else "GitHub rate limit reached. Please try again later or open the releases page."
    UpdateError.SERVER -> if (fa) "گیت‌هاب پاسخ غیرمنتظره‌ای داد. بعداً دوباره تلاش کنید."
    else "GitHub returned an unexpected response. Try again later."
    UpdateError.DOWNLOAD -> if (fa) "دانلود به‌روزرسانی کامل نشد. دوباره تلاش کنید."
    else "The update could not be downloaded completely. Try again."
    UpdateError.INVALID_APK -> if (fa) "فایل دانلودشده یک APK معتبر Endfield Codex نیست."
    else "The downloaded file is not a valid Endfield Codex APK."
    UpdateError.NETWORK, null -> if (fa) "خطای شبکه یا بررسی به‌روزرسانی ممکن نشد. اتصال خود را بررسی و دوباره تلاش کنید."
    else "Network error. Check your connection and try again."
}

@Composable
fun UpdatePanel() {
    val context = LocalContext.current
    val fa = Fa.current
    val state by AppUpdateManager.state.collectAsState()
    var notice by remember { mutableStateOf("") }
    var noticeIsError by remember { mutableStateOf(false) }
    var notifGranted by remember { mutableStateOf(DownloadNotifications.hasPermission(context)) }
    var wasDownloading by remember { mutableStateOf(state.downloading) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifGranted = granted || DownloadNotifications.hasPermission(context)
        if (notifGranted) {
            // Re-post the current update state in case a result arrived while the permission dialog was open.
            val s = AppUpdateManager.state.value
            val r = s.release
            if (r != null) {
                when {
                    s.downloadedPath != null -> DownloadNotifications.notifyUpdateReady(context, r.versionLabel, File(s.downloadedPath!!))
                    s.downloading -> DownloadNotifications.notifyUpdateProgress(context, r.versionLabel, s.progress, s.downloadedBytes, s.downloadTotal)
                    s.checked && AppUpdateRepository.isReleaseNewer(r) ->
                        DownloadNotifications.notifyUpdateAvailable(context, r.versionLabel, r.title, r.apkSize)
                }
            }
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifGranted = DownloadNotifications.hasPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun setNotice(text: String, isError: Boolean) {
        notice = text
        noticeIsError = isError
    }

    fun startInstall(file: File) {
        if (!AppUpdateRepository.canInstallPackages(context)) {
            setNotice(
                if (fa) "برای نصب، در صفحه تنظیمات به Endfield Codex اجازه «نصب برنامه‌های ناشناس» را بدهید، سپس برگردید و روی «نصب اکنون» بزنید."
                else "Allow \"Install unknown apps\" for Endfield Codex in the settings screen, then come back and tap Install now.",
                true
            )
            AppUpdateRepository.openInstallPermissionSettings(context)
            return
        }
        if (AppUpdateRepository.installApk(context, file)) {
            setNotice(
                if (fa) "نصب‌کننده سیستم باز شد. مراحل نصب را تکمیل کنید."
                else "The system installer was opened. Follow the prompts to finish installing.",
                false
            )
        } else {
            setNotice(if (fa) "باز کردن نصب‌کننده سیستم ممکن نشد." else "Could not open the system installer.", true)
        }
    }

    fun requestNotificationsAndContinue(action: () -> Unit) {
        if (!notifGranted && Build.VERSION.SDK_INT >= 33) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        action()
    }

    // When a download started on this screen finishes, open the installer right away.
    LaunchedEffect(state.downloading, state.downloadedPath) {
        if (wasDownloading && !state.downloading && state.downloadedPath != null && state.downloadError == null) {
            startInstall(File(state.downloadedPath!!))
        }
        wasDownloading = state.downloading
    }

    val errorText = when {
        state.checkError != null -> updateErrorMessage(state.checkError, fa)
        state.downloadError != null -> updateErrorMessage(state.downloadError, fa)
        else -> ""
    }

    val versionLine = if (fa) {
        "نسخه نصب‌شده: ${faDigits(BuildConfig.VERSION_NAME)} (بیلد ${persianNumber(BuildConfig.VERSION_CODE)})"
    } else {
        "Installed version: ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})"
    }

    Surface(
        Modifier.fillMaxWidth(),
        shape = Cut,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    painterResource(R.drawable.ic_update),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    t("APP UPDATES", "به‌روزرسانی برنامه"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                t(
                    "Checks GitHub Releases for the latest Endfield Codex APK. If a newer version exists, you can download it with live progress in the status bar and open the system installer.",
                    "آخرین نسخه APK برنامه Endfield Codex را از نسخه‌های گیت‌هاب بررسی می‌کند. اگر نسخه جدیدتری وجود داشته باشد، می‌توانید آن را با نمایش زنده پیشرفت در نوار وضعیت دانلود کرده و نصب‌کننده سیستم را باز کنید."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 19.sp
            )
            Text(
                versionLine,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )

            if (!notifGranted) {
                Surface(
                    shape = CutSmall,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            t(
                                "Notifications are off. Allow notifications to see live download progress and update alerts in the status bar.",
                                "اعلان‌ها خاموش هستند. برای دیدن پیشرفت زنده دانلود و هشدارهای به‌روزرسانی در نوار وضعیت، اعلان‌ها را فعال کنید."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= 33) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            shape = CutSmall,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(t("Enable notifications", "فعال‌سازی اعلان‌ها"))
                        }
                    }
                }
            }

            Button(
                onClick = { requestNotificationsAndContinue { AppUpdateManager.check(context) } },
                enabled = !state.checking && !state.downloading,
                shape = CutSmall,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.checking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(painterResource(R.drawable.ic_update), null, Modifier.size(16.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(if (state.checking) t("Checking…", "در حال بررسی…") else t("Check for updates", "بررسی به‌روزرسانی"))
            }

            if (errorText.isNotBlank()) {
                Text(
                    errorText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    lineHeight = 18.sp
                )
            }

            if (state.checked && state.release == null && state.checkError == null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    t(
                        "No APK release has been published on GitHub yet.",
                        "هنوز هیچ نسخه APK در گیت‌هاب منتشر نشده است."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val rel = state.release
            if (rel != null) {
                val newer = AppUpdateRepository.isReleaseNewer(rel)
                if (state.checked && !state.downloading && state.downloadError == null && state.downloadedPath == null && !newer) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "✓",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                t("You have the latest version", "شما آخرین نسخه را دارید"),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                t(
                                    "Latest release on GitHub: ${rel.versionLabel}",
                                    "آخرین نسخه در گیت‌هاب: ${faDigits(rel.versionLabel)}"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (newer) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            when {
                                state.downloadedPath != null -> t("Update ready to install", "به‌روزرسانی آماده نصب است")
                                state.downloading -> t("Downloading update", "در حال دانلود به‌روزرسانی")
                                else -> t("Update available", "به‌روزرسانی موجود است")
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Tag(rel.versionLabel)
                        if (rel.prerelease) Tag(t("Pre-release", "پیش‌انتشار"))
                    }
                    if (rel.title.isNotBlank() && rel.title != rel.versionLabel) {
                        Text(rel.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    val meta = buildList {
                        if (rel.apkSize > 0L) add(AppUpdateRepository.formatSize(rel.apkSize))
                        if (rel.publishedAt.isNotBlank()) add(rel.publishedAt)
                        add(rel.apkName)
                    }.joinToString(" · ")
                    Text(
                        if (fa) faDigits(meta) else meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (rel.notes.isNotBlank()) {
                        Text(
                            t("Release notes", "یادداشت‌های انتشار"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            rel.notes.trim().let { if (it.length > 1600) it.take(1600).trimEnd() + "…" else it },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                    if (state.downloading) {
                        val p = state.progress
                        if (p != null) {
                            LinearProgressIndicator(
                                progress = { p },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                t(
                                    "Downloading… ${(p * 100).toInt()}%",
                                    "در حال دانلود… ${faDigits((p * 100).toInt().toString())}%"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                t("Downloading…", "در حال دانلود…"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            t(
                                "You can leave this screen — the download continues in the background and progress stays visible in the status bar.",
                                "می‌توانید این صفحه را ترک کنید — دانلود در پس‌زمینه ادامه می‌یابد و پیشرفت آن در نوار وضعیت نمایش داده می‌شود."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )
                    } else if (state.downloadedPath != null) {
                        Button(
                            onClick = { startInstall(File(state.downloadedPath!!)) },
                            shape = CutSmall,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(painterResource(R.drawable.ic_download), null, Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(t("Install now", "نصب اکنون"))
                        }
                        OutlinedButton(
                            onClick = {
                                requestNotificationsAndContinue { AppUpdateManager.download(context, rel) }
                            },
                            shape = CutSmall,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(t("Download again", "دانلود دوباره"))
                        }
                    } else {
                        Button(
                            onClick = {
                                requestNotificationsAndContinue { AppUpdateManager.download(context, rel) }
                            },
                            enabled = !state.checking && !state.downloading,
                            shape = CutSmall,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(painterResource(R.drawable.ic_download), null, Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(t("Download & install", "دانلود و نصب"))
                        }
                    }
                }
            }

            if (notice.isNotBlank()) {
                Text(
                    notice,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (noticeIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    lineHeight = 18.sp
                )
            }

            OutlinedButton(
                onClick = {
                    val url = state.release?.pageUrl ?: AppUpdateRepository.RELEASES_PAGE
                    ContentActions.openExternal(context, url)
                },
                shape = CutSmall,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(painterResource(R.drawable.ic_open_external), null, Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(t("Open releases page on GitHub", "باز کردن صفحه انتشار در گیت‌هاب"))
            }
        }
    }
}
