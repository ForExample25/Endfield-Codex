package com.fem.endfield_codex

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/** Small Android helpers shared by the news / video / gallery screens. */
object ContentActions {

    fun openExternal(context: Context, url: String): Boolean {
        if (url.isBlank()) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * Opens a Telegram channel, preferring the installed Telegram app (tg:// deep link)
     * and falling back to the browser / system handler for the https://t.me/... URL.
     */
    fun openTelegramChannel(context: Context, username: String, webUrl: String): Boolean {
        if (username.isNotBlank()) {
            val viaApp = runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("tg://resolve?domain=$username"))
                    .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (viaApp) return true
        }
        return openExternal(context, webUrl)
    }

    fun shareText(context: Context, text: String, chooserTitle: String): Boolean {
        if (text.isBlank()) return false
        return runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(send, chooserTitle).apply {
                if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun youtubeWatchUrl(videoId: String): String = "https://www.youtube.com/watch?v=$videoId"

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw.lowercase(Locale.US).replace(Regex("[^a-z0-9_-]+"), "_").trim('_')
        return cleaned.take(48).ifBlank { "image" }
    }

    fun needsLegacyStoragePermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }.take(12)

    /**
     * Downloads an image (the original-resolution file) and saves it to the device
     * Pictures collection ("Endfield Codex"). Only call for gallery items whose
     * credit marks them as official, freely shareable media.
     */
    suspend fun saveImage(context: Context, url: String, baseName: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && needsLegacyStoragePermission(context)) {
                throw IllegalStateException("Storage permission is required to save images on Android 8–9.")
            }
            val downloaded = downloadImage(url)
            val bytes = downloaded.first
            val mime = downloaded.second
            val ext = when (mime) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                else -> "jpg"
            }
            val displayName = "endfield_codex_${sanitizeFileName(baseName)}_${sha256(bytes)}.$ext"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Endfield Codex")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create a gallery entry")
                try {
                    resolver.openOutputStream(uri)?.use { out -> out.write(bytes) }
                        ?: throw IllegalStateException("Could not write the image")
                    val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                    resolver.update(uri, done, null, null)
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
                "Saved to Pictures/Endfield Codex"
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Endfield Codex")
                if (!dir.exists() && !dir.mkdirs()) throw IllegalStateException("Could not create the pictures folder")
                val file = File(dir, displayName)
                file.outputStream().use { out -> out.write(bytes) }
                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mime), null)
                "Saved to ${file.absolutePath}"
            }
        }
    }

    private fun downloadImage(rawUrl: String): Pair<ByteArray, String> {
        var url = URL(rawUrl)
        var redirects = 0
        while (true) {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "EndfieldCodex/${BuildConfig.VERSION_NAME} (Android)")
                setRequestProperty("Accept", "image/*,*/*;q=0.8")
                setRequestProperty("Accept-Encoding", "identity")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank() || redirects >= 5) throw IllegalStateException("Too many redirects")
                url = URL(url, location)
                if (url.protocol != "https" && url.protocol != "http") throw IllegalStateException("Unsupported image URL")
                redirects++
                continue
            }
            try {
                if (code != HttpURLConnection.HTTP_OK) throw IllegalStateException("Image server returned HTTP $code")
                val declared = conn.contentLengthLong
                if (declared > MAX_IMAGE_BYTES) throw IllegalStateException("Image is too large to save (${declared / 1_048_576} MB)")
                val contentType = conn.contentType?.substringBefore(';')?.trim()?.lowercase(Locale.US).orEmpty()
                if (contentType.isNotBlank() && !contentType.startsWith("image/")) {
                    throw IllegalStateException("The link did not return an image")
                }
                val out = ByteArrayOutputStream()
                conn.inputStream.use { input ->
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_IMAGE_BYTES) throw IllegalStateException("Image is too large to save")
                        out.write(buf, 0, n)
                    }
                }
                val mime = when {
                    contentType.startsWith("image/") -> contentType
                    url.path.lowercase(Locale.US).endsWith(".png") -> "image/png"
                    url.path.lowercase(Locale.US).endsWith(".webp") -> "image/webp"
                    else -> "image/jpeg"
                }
                return out.toByteArray() to mime
            } finally {
                conn.disconnect()
            }
        }
    }

    const val MAX_IMAGE_BYTES = 48L * 1024 * 1024
}
