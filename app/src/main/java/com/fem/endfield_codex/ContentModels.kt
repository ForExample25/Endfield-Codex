package com.fem.endfield_codex

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * Shared, source-agnostic content model for the online News Center, Video Center
 * and Media Gallery.
 *
 * Everything a provider fetches is normalised into the items below before it is
 * validated, de-duplicated and stored in Room. UI never talks to providers
 * directly; it only observes Room + repository state.
 */

// ------------------------------------------------------------------ categories

object NewsCat {
    const val OFFICIAL = "official_news"
    const val UPDATES = "game_updates"
    const val MAINTENANCE = "maintenance"
    const val EVENTS = "events"
    const val ANNOUNCEMENTS = "announcements"
    const val DEV = "developer_news"
    const val COMMUNITY = "community_news"

    val all = listOf(OFFICIAL, UPDATES, MAINTENANCE, EVENTS, ANNOUNCEMENTS, DEV, COMMUNITY)
}

object VideoCat {
    const val TRAILERS = "official_trailers"
    const val GAMEPLAY = "gameplay"
    const val CHARACTERS = "character_trailers"
    const val CINEMATICS = "cinematics"
    const val DEV = "developer_videos"
    const val EVENTS = "events"
    const val LIVESTREAMS = "livestreams"
    const val OTHER = "other_videos"

    val all = listOf(TRAILERS, GAMEPLAY, CHARACTERS, CINEMATICS, DEV, EVENTS, LIVESTREAMS, OTHER)
}

object GalleryCat {
    const val ARTWORK = "official_artwork"
    const val CHARACTER = "character_art"
    const val ENVIRONMENT = "environment"
    const val PROMOTIONAL = "promotional"
    const val WALLPAPERS = "wallpapers"
    const val EVENT = "event_images"
    const val NEWS = "news_images"

    val all = listOf(ARTWORK, CHARACTER, ENVIRONMENT, PROMOTIONAL, WALLPAPERS, EVENT, NEWS)
}

fun newsCatLabel(cat: String, fa: Boolean): String = when (cat) {
    NewsCat.OFFICIAL -> if (fa) "اخبار رسمی" else "Official News"
    NewsCat.UPDATES -> if (fa) "به‌روزرسانی بازی" else "Game Updates"
    NewsCat.MAINTENANCE -> if (fa) "تعمیر و نگهداری" else "Maintenance"
    NewsCat.EVENTS -> if (fa) "رویدادها" else "Events"
    NewsCat.ANNOUNCEMENTS -> if (fa) "اطلاعیه‌ها" else "Announcements"
    NewsCat.DEV -> if (fa) "اخبار توسعه‌دهندگان" else "Developer News"
    NewsCat.COMMUNITY -> if (fa) "اخبار انجمن" else "Community News"
    else -> cat
}

fun videoCatLabel(cat: String, fa: Boolean): String = when (cat) {
    VideoCat.TRAILERS -> if (fa) "تریلرهای رسمی" else "Official Trailers"
    VideoCat.GAMEPLAY -> if (fa) "گیم‌پلی" else "Gameplay"
    VideoCat.CHARACTERS -> if (fa) "تریلر شخصیت‌ها" else "Character Trailers"
    VideoCat.CINEMATICS -> if (fa) "سینمایی" else "Cinematics"
    VideoCat.DEV -> if (fa) "ویدیوهای توسعه‌دهندگان" else "Developer Videos"
    VideoCat.EVENTS -> if (fa) "رویدادها" else "Events"
    VideoCat.LIVESTREAMS -> if (fa) "پخش‌های زنده" else "Livestreams"
    VideoCat.OTHER -> if (fa) "ویدیوهای دیگر" else "Other Videos"
    else -> cat
}

fun galleryCatLabel(cat: String, fa: Boolean): String = when (cat) {
    GalleryCat.ARTWORK -> if (fa) "آرت‌ورک رسمی" else "Official Artwork"
    GalleryCat.CHARACTER -> if (fa) "آرت شخصیت‌ها" else "Character Art"
    GalleryCat.ENVIRONMENT -> if (fa) "محیط‌ها" else "Environment"
    GalleryCat.PROMOTIONAL -> if (fa) "تصاویر تبلیغاتی" else "Promotional Images"
    GalleryCat.WALLPAPERS -> if (fa) "والپیپرها" else "Wallpapers"
    GalleryCat.EVENT -> if (fa) "تصاویر رویدادها" else "Event Images"
    GalleryCat.NEWS -> if (fa) "تصاویر اخبار" else "News Images"
    else -> cat
}

// ------------------------------------------------------------------ provider catalog

enum class SourceKind(val key: String) {
    NEWS("news"), VIDEOS("videos"), GALLERY("gallery");

    companion object {
        fun of(key: String): SourceKind = entries.firstOrNull { it.key == key } ?: NEWS
    }
}

/**
 * Static description of a content source. Providers are looked up by [id]; adding
 * a new official source in a future release only needs a new entry here and a
 * provider module (plus, for REST sources, a base URL in the provider config).
 */
data class SourceDef(
    val id: String,
    val name: String,
    val description: String,
    val kind: SourceKind,
    val defaultEnabled: Boolean = true,
    /** True when the source cannot be called without a key that must live behind the secure proxy. */
    val requiresKey: Boolean = false,
    val homepage: String = "",
    val channelId: String = "",
    val configHint: String = ""
)

object SourceCatalog {
    // Endpoints, channel ids and channel labels are injected at build time from
    // local-only configuration (see app/build.gradle.kts). The public repository
    // ships empty placeholders; a source whose endpoint is not configured reports
    // NEEDS_CONFIG instead of calling anything.
    val CMS_BASE: String = BuildConfig.SRC_CMS_BASE
    val CMS_APP_CODE: String = BuildConfig.SRC_CMS_APP_CODE
    val SITE_BASE: String = BuildConfig.SRC_SITE_BASE
    val SITE_LANG: String = BuildConfig.SRC_SITE_LANG.ifBlank { "en-us" }
    val VIDEO_API: String get() = "$SITE_BASE/api/content/info_video"

    const val NEWS_SITE = "official_site_news"
    const val NEWS_X = "x_official"
    const val VIDEOS_SITE = "official_video_library"
    const val VIDEOS_YT_EN = "youtube_official_en"
    const val VIDEOS_YT_HYPERGRYPH = "youtube_hypergryph"
    const val VIDEOS_YT_JP = "youtube_official_jp"
    const val VIDEOS_YT_DATA = "youtube_data_api"
    const val MEDIA_OFFICIAL = "official_media"

    // Official channel ids / handle, injected from local-only configuration.
    val YT_CHANNEL_EN: String = BuildConfig.SRC_YT_EN
    val YT_CHANNEL_HYPERGRYPH: String = BuildConfig.SRC_YT_HYPERGRYPH
    val YT_CHANNEL_JP: String = BuildConfig.SRC_YT_JP
    val X_HANDLE: String = BuildConfig.SRC_X_HANDLE

    // Display labels for the YouTube feeds (real channel titles locally, generic placeholders publicly).
    val YT_EN_LABEL: String = BuildConfig.SRC_LABEL_YT_EN
    val YT_HYPERGRYPH_LABEL: String = BuildConfig.SRC_LABEL_YT_HYPERGRYPH
    val YT_JP_LABEL: String = BuildConfig.SRC_LABEL_YT_JP

    /** True when the official-site endpoints needed by the website providers are present in this build. */
    val siteConfigured: Boolean get() = CMS_BASE.isNotBlank() && SITE_BASE.isNotBlank()

    private fun ytHome(channelId: String): String =
        if (channelId.isBlank()) "" else "https://www.youtube.com/channel/$channelId"

    val sources: List<SourceDef> = listOf(
        SourceDef(
            id = NEWS_SITE,
            name = "Official Website · News Center",
            description = "News, notices and events published by the official game website.",
            kind = SourceKind.NEWS,
            homepage = if (SITE_BASE.isBlank()) "" else "$SITE_BASE/$SITE_LANG/news"
        ),
        SourceDef(
            id = NEWS_X,
            name = if (X_HANDLE.isBlank()) "Social updates · X (not configured)" else "X · @$X_HANDLE (Official)",
            description = "Posts from the official X account through the X API v2 via your secure proxy.",
            kind = SourceKind.NEWS,
            requiresKey = true,
            homepage = if (X_HANDLE.isBlank()) "" else "https://x.com/$X_HANDLE",
            configHint = "Needs an X API v2 Bearer token on your secure proxy (see Content proxy in Settings)."
        ),
        SourceDef(
            id = VIDEOS_SITE,
            name = "Official Website · Video Library",
            description = "Trailers, character stories and special videos listed in the official website video section.",
            kind = SourceKind.VIDEOS,
            homepage = if (SITE_BASE.isBlank()) "" else "$SITE_BASE/$SITE_LANG/video"
        ),
        SourceDef(
            id = VIDEOS_YT_EN,
            name = YT_EN_LABEL,
            description = "Uploads from an official English YouTube channel via its public Atom feed. When the YouTube Data API is configured, durations and view counts are added.",
            kind = SourceKind.VIDEOS,
            homepage = ytHome(YT_CHANNEL_EN),
            channelId = YT_CHANNEL_EN
        ),
        SourceDef(
            id = VIDEOS_YT_HYPERGRYPH,
            name = YT_HYPERGRYPH_LABEL,
            description = "Uploads from the publisher's official YouTube channel via its public Atom feed.",
            kind = SourceKind.VIDEOS,
            homepage = ytHome(YT_CHANNEL_HYPERGRYPH),
            channelId = YT_CHANNEL_HYPERGRYPH
        ),
        SourceDef(
            id = VIDEOS_YT_JP,
            name = YT_JP_LABEL,
            description = "Uploads from the official Japanese YouTube channel via its public Atom feed. Disabled by default.",
            kind = SourceKind.VIDEOS,
            defaultEnabled = false,
            homepage = ytHome(YT_CHANNEL_JP),
            channelId = YT_CHANNEL_JP
        ),
        SourceDef(
            id = VIDEOS_YT_DATA,
            name = "YouTube Data API v3 (secure proxy)",
            description = "Optional enhancement: official YouTube Data API v3 metadata (durations, view counts, extra uploads and paging). Requires the YouTube API key to be configured on your secure proxy.",
            kind = SourceKind.VIDEOS,
            requiresKey = true,
            homepage = "https://developers.google.com/youtube/v3",
            configHint = "Needs a YouTube Data API v3 key on your secure proxy (see Content proxy in Settings)."
        ),
        SourceDef(
            id = MEDIA_OFFICIAL,
            name = "Official Media Gallery",
            description = "Official character artwork, trailer key visuals and images published in official news, notices and events.",
            kind = SourceKind.GALLERY,
            homepage = if (SITE_BASE.isBlank()) "" else "$SITE_BASE/$SITE_LANG"
        )
    )

    fun byId(id: String): SourceDef? = sources.firstOrNull { it.id == id }
    fun name(id: String): String = byId(id)?.name ?: id
}

// ------------------------------------------------------------------ sync status

enum class SourceState(val key: String) {
    IDLE("idle"), SYNCING("syncing"), OK("ok"), EMPTY("empty"),
    NEEDS_CONFIG("needs_config"), ERROR("error"), OFFLINE("offline"), DISABLED("disabled");

    companion object {
        fun of(key: String?): SourceState = entries.firstOrNull { it.key == key } ?: IDLE
    }
}

/** UI-facing status of one configured source (catalog metadata + persisted runtime state). */
data class SourceInfo(
    val def: SourceDef,
    val enabled: Boolean,
    val state: SourceState,
    val message: String,
    val lastSyncAt: Long,
    val lastAttemptAt: Long,
    val itemCount: Int,
    val hasMore: Boolean
)

// ------------------------------------------------------------------ article body blocks

/** A single block of an article body rendered in the in-app reader. */
sealed interface BodyBlock {
    data class Text(val text: String, val heading: Boolean = false) : BodyBlock
    data class Image(val url: String, val width: Int = 0, val height: Int = 0, val caption: String = "") : BodyBlock
}

// ------------------------------------------------------------------ sync summary

data class SyncSummary(
    val attempted: Int = 0,
    val succeeded: Int = 0,
    val failed: Int = 0,
    val needsConfig: Int = 0,
    val newItems: Int = 0,
    val online: Boolean = true,
    val finishedAt: Long = 0L
)

// ------------------------------------------------------------------ formatting helpers

private val EnDate = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
private val EnDateShort = DateTimeFormatter.ofPattern("MMM d", Locale.US)
private val PersianMonths = arrayOf(
    "ژانویه", "فوریه", "مارس", "آپریل", "مه", "ژوئن",
    "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر"
)

/** Formats epoch seconds as a readable date (Gregorian, Persian digits + month names when [fa]). */
fun formatContentDate(epochSeconds: Long, fa: Boolean, withTime: Boolean = false): String {
    if (epochSeconds <= 0L) return if (fa) "نامشخص" else "Unknown"
    val zdt = Instant.ofEpochSecond(epochSeconds).atZone(ZoneId.systemDefault())
    return if (fa) {
        val text = "${zdt.dayOfMonth} ${PersianMonths[zdt.monthValue - 1]} ${zdt.year}" +
            if (withTime) String.format(Locale.US, " · %02d:%02d", zdt.hour, zdt.minute) else ""
        faDigits(text)
    } else {
        zdt.format(EnDate) + if (withTime) String.format(Locale.US, " · %02d:%02d", zdt.hour, zdt.minute) else ""
    }
}

/** Relative "time ago" label for recent timestamps, falling back to an absolute date. */
fun formatRelativeTime(epochMillis: Long, fa: Boolean, nowMillis: Long = System.currentTimeMillis()): String {
    if (epochMillis <= 0L) return if (fa) "نامشخص" else "Unknown"
    val diff = (nowMillis - epochMillis) / 1000L
    if (diff < 0) return formatContentDate(epochMillis / 1000, fa, withTime = true)
    return when {
        diff < 60 -> if (fa) "همین حالا" else "Just now"
        diff < 3600 -> {
            val m = (diff / 60).toInt()
            if (fa) "${persianNumber(m)} دقیقه پیش" else "$m min ago"
        }
        diff < 86400 -> {
            val h = (diff / 3600).toInt()
            if (fa) "${persianNumber(h)} ساعت پیش" else "${h}h ago"
        }
        diff < 86400 * 7 -> {
            val d = (diff / 86400).toInt()
            if (fa) "${persianNumber(d)} روز پیش" else "${d}d ago"
        }
        else -> formatContentDate(epochMillis / 1000, fa)
    }
}

/** "12:34" / "1:02:03" duration label. */
fun formatVideoDuration(totalSeconds: Int): String {
    if (totalSeconds <= 0) return ""
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
}

/** Human readable "12K views" / "1.2M views". */
fun formatViewCount(views: Long, fa: Boolean): String {
    val text = when {
        views >= 1_000_000 -> String.format(Locale.US, "%.1fM", views / 1_000_000.0)
        views >= 1_000 -> String.format(Locale.US, "%.1fK", views / 1_000.0)
        else -> views.toString()
    }
    return if (fa) "${faDigits(text)} بازدید" else "$text views"
}

/** Strips a leading/trailing ellipsis and normalises whitespace of provider summaries. */
fun cleanSummary(raw: String, maxChars: Int = 260): String {
    val text = raw.replace(Regex("\\s+"), " ").trim().trimEnd('…', '.', ' ').trim()
    if (text.isEmpty()) return ""
    return if (text.length <= maxChars) text else text.take(maxChars).trimEnd() + "…"
}

fun safeAbsWidthHeight(w: Int, h: Int): Float = when {
    w > 0 && h > 0 -> w.toFloat() / h.toFloat()
    else -> 16f / 9f
}

fun durationHoursBetween(fromMs: Long, toMs: Long): Long = abs(toMs - fromMs) / 3_600_000L
