package com.fem.endfield_codex

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.zip.GZIPInputStream
import kotlin.coroutines.coroutineContext
import kotlin.random.Random

enum class HttpErrorKind { NETWORK, TIMEOUT, HTTP, TOO_LARGE, INVALID }

sealed interface HttpResult {
    data class Success(val code: Int, val body: String, val headers: Map<String, String> = emptyMap()) : HttpResult
    data class Failure(val kind: HttpErrorKind, val code: Int? = null, val message: String) : HttpResult
}

/**
 * Minimal HTTP client used by the online content providers.
 *
 * - runs on Dispatchers.IO only; never on the main thread
 * - exponential backoff retries for transient failures (network errors, 429, 5xx)
 * - honours Retry-After (capped), follows up to 5 redirects (http/https only)
 * - caps response size and never logs URLs, headers or API keys
 * - no third-party dependency: keeps the APK small
 */
class HttpClient(
    private val userAgent: String = "EndfieldCodex/${BuildConfig.VERSION_NAME} (Android)",
    private val connectTimeoutMs: Int = 12_000,
    private val readTimeoutMs: Int = 25_000
) {
    private data class Attempt(val result: HttpResult, val retryAfterMs: Long = 0L)

    suspend fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
        maxBytes: Int = 6_000_000,
        retries: Int = 2
    ): HttpResult = withContext(Dispatchers.IO) {
        var attempt = 0
        while (true) {
            coroutineContext.ensureActive()
            val outcome = requestOnce(url, headers, maxBytes)
            val result = outcome.result
            if (result is HttpResult.Success) return@withContext result
            result as HttpResult.Failure
            val retryable = result.kind == HttpErrorKind.NETWORK || result.kind == HttpErrorKind.TIMEOUT ||
                (result.kind == HttpErrorKind.HTTP && (result.code == 429 || (result.code ?: 0) in 500..599))
            if (!retryable || attempt >= 2) return@withContext result
            val base = 500L * (1L shl attempt) + Random.nextLong(0, 250)
            val waitMs = if (outcome.retryAfterMs > 0L) outcome.retryAfterMs else base
            delay(waitMs.coerceAtMost(8_000L))
            attempt++
        }
        @Suppress("UNREACHABLE_CODE")
        HttpResult.Failure(HttpErrorKind.NETWORK, null, "Request failed")
    }

    private suspend fun requestOnce(initialUrl: String, headers: Map<String, String>, maxBytes: Int): Attempt {
        var currentUrl = initialUrl
        var redirects = 0
        while (true) {
            coroutineContext.ensureActive()
            val parsed = runCatching { URL(currentUrl) }.getOrNull()
                ?: return Attempt(HttpResult.Failure(HttpErrorKind.INVALID, null, "Invalid URL"))
            if (parsed.protocol != "https" && parsed.protocol != "http") {
                return Attempt(HttpResult.Failure(HttpErrorKind.INVALID, null, "Unsupported URL scheme"))
            }
            var conn: HttpURLConnection? = null
            try {
                conn = (parsed.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = connectTimeoutMs
                    readTimeout = readTimeoutMs
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", userAgent)
                    setRequestProperty("Accept", "application/json, application/atom+xml, application/xml, text/xml, text/html;q=0.9, */*;q=0.5")
                    setRequestProperty("Accept-Encoding", "gzip")
                    for ((k, v) in headers) setRequestProperty(k, v)
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank() || redirects >= 5) {
                        return Attempt(HttpResult.Failure(HttpErrorKind.HTTP, code, "Too many or invalid redirects (HTTP $code)"))
                    }
                    val next = URL(parsed, location)
                    if (next.protocol != "https" && next.protocol != "http") {
                        return Attempt(HttpResult.Failure(HttpErrorKind.INVALID, null, "Redirect to unsupported scheme"))
                    }
                    if (parsed.protocol == "https" && next.protocol == "http") {
                        return Attempt(HttpResult.Failure(HttpErrorKind.INVALID, null, "Refused insecure redirect"))
                    }
                    currentUrl = next.toString()
                    redirects++
                    continue
                }
                val respHeaders = HashMap<String, String>()
                for ((k, v) in conn.headerFields) {
                    if (k != null && v != null && v.isNotEmpty()) respHeaders[k.lowercase()] = v.first()
                }
                if (code !in 200..299) {
                    runCatching { conn.errorStream?.use { it.read(ByteArray(2048)) } }
                    val failure = HttpResult.Failure(HttpErrorKind.HTTP, code, httpMessage(code))
                    val after = respHeaders["retry-after"]?.trim()?.toLongOrNull()
                    val wait = if ((code == 429 || code in 500..599) && after != null) (after * 1000L).coerceIn(0L, 8_000L) else 0L
                    return Attempt(failure, wait)
                }
                val gzip = conn.contentEncoding?.contains("gzip", ignoreCase = true) == true
                val body = conn.inputStream.use { raw ->
                    val stream: InputStream = if (gzip) GZIPInputStream(raw) else raw
                    readLimited(stream, maxBytes)
                } ?: return Attempt(HttpResult.Failure(HttpErrorKind.TOO_LARGE, code, "Response is larger than ${maxBytes / 1024} KB"))
                return Attempt(HttpResult.Success(code, body, respHeaders))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: SocketTimeoutException) {
                return Attempt(HttpResult.Failure(HttpErrorKind.TIMEOUT, null, "Request timed out"))
            } catch (e: UnknownHostException) {
                return Attempt(HttpResult.Failure(HttpErrorKind.NETWORK, null, "Host not found"))
            } catch (e: ConnectException) {
                return Attempt(HttpResult.Failure(HttpErrorKind.NETWORK, null, "Connection failed"))
            } catch (e: NoRouteToHostException) {
                return Attempt(HttpResult.Failure(HttpErrorKind.NETWORK, null, "Network unreachable"))
            } catch (e: IOException) {
                return Attempt(HttpResult.Failure(HttpErrorKind.NETWORK, null, e.javaClass.simpleName.ifBlank { "Network error" }))
            } finally {
                runCatching { conn?.disconnect() }
            }
        }
    }

    private fun httpMessage(code: Int): String = when (code) {
        400 -> "Bad request (HTTP 400)"
        401 -> "Unauthorized — check the API configuration (HTTP 401)"
        403 -> "Forbidden — access denied by the source (HTTP 403)"
        404 -> "Not found (HTTP 404)"
        429 -> "Rate limited by the source (HTTP 429)"
        in 500..599 -> "Source server error (HTTP $code)"
        else -> "HTTP $code"
    }

    private fun readLimited(stream: InputStream, maxBytes: Int): String? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val n = stream.read(buffer)
            if (n < 0) break
            total += n
            if (total > maxBytes) return null
            out.write(buffer, 0, n)
        }
        return out.toString(Charsets.UTF_8.name())
    }
}

/** Returns true when a validated internet connection is currently available. */
object NetworkMonitor {
    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

/** Tiny helpers for optional JSON fields that may be null or non-string in upstream payloads. */
fun JSONObject.optStringOrEmpty(key: String): String = if (isNull(key)) "" else optString(key, "").trim()

fun JSONObject.optLongOrZero(key: String): Long = if (isNull(key)) 0L else optLong(key, 0L)
