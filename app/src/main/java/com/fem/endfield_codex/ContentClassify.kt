package com.fem.endfield_codex

import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.net.URLDecoder

/**
 * Deterministic, side-effect free classifiers and parsers used by the content
 * providers. Kept free of Android imports so behaviour is easy to reason about
 * and test.
 */
object ContentClassify {

    private fun String.hasAny(vararg keys: String): Boolean = keys.any { contains(it) }

    // -------------------------------------------------------------- news

    /**
     * Maps an official website tab (news / notices / events) plus its title into
     * one of the News Center categories. [tab] is "x" for X posts.
     */
    fun newsCategory(tab: String, title: String): String {
        val t = title.lowercase()
        if ("maintenance" in t && !t.hasAny("compensation")) return NewsCat.MAINTENANCE
        if (t.hasAny("dev comm", "dev//", "developer", "development insights", "producer", "letter from", "behind the scenes", "design team")) {
            return NewsCat.DEV
        }
        if (t.hasAny(
                "community", "fan content", "creator", "discord", "share & win", "sharing event",
                "first impressions", "prize event", "blueprint showcase", "survey", "questionnaire",
                "streaming guidelines", "official social media"
            )
        ) return NewsCat.COMMUNITY
        if (tab == "events" || t.hasAny(
                "event", "headhunting", "chartered", "re-factor", "lto details", "limited-time",
                "limited time", "sign-in", "log-in", "login", "celebration", "fest", "web event",
                "collab", "photographer", "giveaway", "tribute", "wishlist", "release celebration",
                "gift box", "fun & games", "themed gallery"
            )
        ) return NewsCat.EVENTS
        if (t.hasAny(
                "version update", "update notes", "pre-download", "content update", "patch notes",
                "new version guide", "version guide page", "update preview", "updates to map tools",
                "game tools updated", "game tools guide", "smart features", "new version"
            )
        ) return NewsCat.UPDATES
        if (tab == "notices" || t.hasAny(
                "notice", "announcement", "statement", "policy", "guidelines", "fair play", "security",
                "suspension", "regarding", "faq", "warning", "update on", "officially ended",
                "now available", "now live", "now open", "coming soon", "release details", "recruitment"
            )
        ) return NewsCat.ANNOUNCEMENTS
        return NewsCat.OFFICIAL
    }

    // -------------------------------------------------------------- videos

    /**
     * Maps a video's title (and official website category, when present) into a
     * Video Center category. [officialCate] is the CMS value CHARACTER / VERSION /
     * SPECIAL for videos from the official website video library.
     */
    fun videoCategory(title: String, description: String, officialCate: String? = null, isShort: Boolean = false): String {
        val t = title.lowercase()
        val cate = officialCate?.uppercase()
        if (cate == "CHARACTER") return VideoCat.CHARACTERS
        if (t.hasAny("operator story", "operator showcase", "operator artwork", "character trailer", "operator footage", "operator pv")) {
            return VideoCat.CHARACTERS
        }
        if (t.hasAny(
                "special program", "livestream", "live stream", "live broadcast", "anniversary celebration",
                "pre-show", "countdown stream", "preview special"
            )
        ) return VideoCat.LIVESTREAMS
        if (t.hasAny("gameplay", "game play", "gameplay demo", "walkthrough", "combat showcase", "boss fight")) {
            return VideoCat.GAMEPLAY
        }
        if (t.hasAny("cinematic", "cg trailer", "cg pv", "animated short", "story trailer")) return VideoCat.CINEMATICS
        if (t.hasAny("dev comm", "dev//", "developer", "development", "update notes", "patch notes", "behind the scenes", "making of", "producer")) {
            return VideoCat.DEV
        }
        if (t.hasAny("event", "headhunting", "fest", "collab", "giveaway")) return VideoCat.EVENTS
        if (cate == "VERSION" || cate == "SPECIAL") return VideoCat.TRAILERS
        if (t.hasAny("trailer", "teaser", " pv", "pv ", "preview", "reveal", "official release", "opening")) {
            return VideoCat.TRAILERS
        }
        if (!isShort) {
            // Secondary signal for uploads whose title is a quote (common for teasers).
            val d = description.lowercase()
            if ("trailer" in d && !d.hasAny("watch the trailer", "trailer coming")) return VideoCat.TRAILERS
        }
        return VideoCat.OTHER
    }

    fun isShortLink(url: String): Boolean = url.contains("/shorts/")
}

// ------------------------------------------------------------------ HTML entity decoding

object HtmlText {
    private val EntityRegex = Regex("&(#x?[0-9a-fA-F]+|[a-zA-Z]+);")

    fun decode(input: String): String {
        if ('&' !in input) return input
        return EntityRegex.replace(input) { m ->
            val key = m.groupValues[1]
            when {
                key.startsWith("#x") || key.startsWith("#X") ->
                    key.drop(2).toIntOrNull(16)?.let { codePoint(it) } ?: m.value
                key.startsWith("#") ->
                    key.drop(1).toIntOrNull()?.let { codePoint(it) } ?: m.value
                else -> when (key.lowercase()) {
                    "amp" -> "&"
                    "lt" -> "<"
                    "gt" -> ">"
                    "quot" -> "\""
                    "apos" -> "'"
                    "nbsp" -> " "
                    "ndash" -> "–"
                    "mdash" -> "—"
                    "hellip" -> "…"
                    "ldquo" -> "“"
                    "rdquo" -> "”"
                    "lsquo" -> "‘"
                    "rsquo" -> "’"
                    "middot" -> "·"
                    "times" -> "×"
                    "copy" -> "©"
                    "reg" -> "®"
                    "trade" -> "™"
                    "bull" -> "•"
                    "laquo" -> "«"
                    "raquo" -> "»"
                    else -> m.value
                }
            }
        }
    }

    private fun codePoint(cp: Int): String =
        if (Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else ""

    fun plainText(html: String): String {
        val noTags = html.replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(p|div|li|tr|h[1-6])>"), "\n")
            .replace(Regex("<[^>]+>"), " ")
        return decode(noTags).replace('\u00A0', ' ').lines()
            .joinToString("\n") { it.replace(Regex("[ \\t]+"), " ").trim() }
            .replace(Regex("\\n{3,}"), "\n\n").trim()
    }
}

// ------------------------------------------------------------------ article HTML parsing

/**
 * Lightweight HTML → [BodyBlock] converter for official bulletin bodies. The CMS
 * returns simple rich text (p / span / strong / br / img / headings / links), so
 * no heavyweight HTML library is bundled.
 */
object HtmlArticle {
    private val TokenRegex = Regex("(?s)<[^>]+>|[^<]+")
    private val TagNameRegex = Regex("^</?\\s*([a-zA-Z0-9]+)")
    private val AttrRegex = Regex("([a-zA-Z_:][-a-zA-Z0-9_:.]*)\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))")

    private fun attrs(tag: String): Map<String, String> {
        val map = HashMap<String, String>()
        for (m in AttrRegex.findAll(tag)) {
            val name = m.groupValues[1].lowercase()
            val value = m.groups[3]?.value ?: m.groups[4]?.value ?: m.groups[5]?.value ?: ""
            map[name] = HtmlText.decode(value)
        }
        return map
    }

    private fun isBlock(tag: String) = tag in setOf("p", "div", "li", "tr", "h1", "h2", "h3", "h4", "h5", "h6", "table", "ul", "ol", "blockquote", "section")

    fun parse(html: String, maxBlocks: Int = 500): List<BodyBlock> {
        val blocks = ArrayList<BodyBlock>()
        val text = StringBuilder()
        var headingTag = 0
        var boldChars = 0
        var plainChars = 0
        var strongDepth = 0
        var skipDepth = 0

        fun flush() {
            val raw = text.toString()
            text.setLength(0)
            val bChars = boldChars
            val pChars = plainChars
            boldChars = 0
            plainChars = 0
            if (raw.isBlank()) return
            val normalized = raw.replace('\u00A0', ' ')
                .lines()
                .joinToString("\n") { it.replace(Regex("[ \\t]+"), " ").trim() }
                .replace(Regex("\\n{3,}"), "\n\n")
                .trim()
            if (normalized.isEmpty()) return
            val heading = headingTag > 0 || (bChars > 0 && pChars == 0 && normalized.length <= 170) ||
                normalized.startsWith("▼//") || (normalized.startsWith("■") && normalized.length <= 170)
            if (blocks.size < maxBlocks) blocks.add(BodyBlock.Text(normalized, heading))
        }

        for (m in TokenRegex.findAll(html)) {
            val tok = m.value
            if (tok.startsWith("<")) {
                if (tok.startsWith("<!--")) continue
                val closing = tok.startsWith("</")
                val name = TagNameRegex.find(tok)?.groupValues?.get(1)?.lowercase() ?: continue
                if (name == "script" || name == "style") {
                    if (!closing) skipDepth++ else if (skipDepth > 0) skipDepth--
                    continue
                }
                if (skipDepth > 0) continue
                when {
                    name == "br" -> { text.append('\n'); plainChars++ }
                    name == "img" -> {
                        flush()
                        val a = attrs(tok)
                        val src = (a["src"] ?: a["data-src"] ?: "").trim()
                        val w = a["data-width"]?.toIntOrNull() ?: a["width"]?.toIntOrNull() ?: 0
                        val h = a["data-height"]?.toIntOrNull() ?: a["height"]?.toIntOrNull() ?: 0
                        val absolute = if (src.startsWith("//")) "https:$src" else src
                        if (absolute.startsWith("http://") || absolute.startsWith("https://")) {
                            if (w == 0 || h == 0 || (w >= 120 && h >= 60)) {
                                if (blocks.size < maxBlocks) blocks.add(BodyBlock.Image(absolute, w, h, a["alt"] ?: ""))
                            }
                        }
                    }
                    isBlock(name) -> {
                        if (closing) {
                            if (name.startsWith("h") && name.length == 2) headingTag = (headingTag - 1).coerceAtLeast(0)
                            flush()
                        } else {
                            flush()
                            if (name.startsWith("h") && name.length == 2 && name[1] in '1'..'6') headingTag++
                            if (name == "li" && text.isEmpty()) { text.append("• "); plainChars++ }
                        }
                    }
                    name == "strong" || name == "b" -> {
                        if (closing) strongDepth = (strongDepth - 1).coerceAtLeast(0) else strongDepth++
                    }
                }
            } else {
                if (skipDepth > 0) continue
                val decoded = HtmlText.decode(tok)
                text.append(decoded)
                val len = decoded.length
                if (headingTag > 0 || strongDepth > 0) boldChars += len else plainChars += len
            }
        }
        flush()
        return blocks
    }

    /** Images suitable for the Media Gallery (skips tracking pixels and very tall infographic strips). */
    fun galleryImages(blocks: List<BodyBlock>, coverUrl: String): List<BodyBlock.Image> =
        blocks.filterIsInstance<BodyBlock.Image>().filter { img ->
            if (img.url == coverUrl) return@filter false
            if (img.width > 0 && img.height > 0) {
                val ratio = img.height.toFloat() / img.width.toFloat()
                img.width >= 480 && img.height >= 240 && img.height <= 3200 && ratio <= 3.2f
            } else {
                true
            }
        }.distinctBy { it.url }.take(12)
}

// ------------------------------------------------------------------ body block JSON

object BodyBlocks {
    fun toJson(blocks: List<BodyBlock>): String {
        val arr = JSONArray()
        for (b in blocks) {
            val o = JSONObject()
            when (b) {
                is BodyBlock.Text -> {
                    o.put("t", "text"); o.put("x", b.text); o.put("h", b.heading)
                }
                is BodyBlock.Image -> {
                    o.put("t", "image"); o.put("url", b.url); o.put("w", b.width); o.put("h", b.height); o.put("c", b.caption)
                }
            }
            arr.put(o)
        }
        return arr.toString()
    }

    fun fromJson(json: String?): List<BodyBlock> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            val list = ArrayList<BodyBlock>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                when (o.optString("t")) {
                    "text" -> {
                        val x = o.optString("x")
                        if (x.isNotBlank()) list.add(BodyBlock.Text(x, o.optBoolean("h")))
                    }
                    "image" -> {
                        val u = o.optString("url")
                        if (u.isNotBlank()) list.add(BodyBlock.Image(u, o.optInt("w"), o.optInt("h"), o.optString("c")))
                    }
                }
            }
            list
        }.getOrDefault(emptyList())
    }
}

// ------------------------------------------------------------------ misc parsing helpers

object ParseHelpers {
    /** Parses a YouTube video id from any common YouTube URL (embed, watch, youtu.be, shorts, live). */
    fun youtubeId(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val s = raw.trim()
        val patterns = listOf(
            Regex("youtube(?:-nocookie)?\\.com/(?:embed|shorts|live|v)/([A-Za-z0-9_-]{11})"),
            Regex("youtube(?:-nocookie)?\\.com/watch\\?(?:[^#]*&)?v=([A-Za-z0-9_-]{11})"),
            Regex("youtu\\.be/([A-Za-z0-9_-]{11})"),
            Regex("^([A-Za-z0-9_-]{11})$")
        )
        for (p in patterns) {
            val id = p.find(s)?.groupValues?.get(1)
            if (id != null && id.length == 11) return id
        }
        return null
    }

    fun isValidYoutubeId(id: String?): Boolean = id != null && Regex("^[A-Za-z0-9_-]{11}$").matches(id)

    /** Decodes a percent-encoded redirect target such as YouTube's `&q=` or `uddg=`. */
    fun decodeUrlComponent(raw: String): String = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
}


// ------------------------------------------------------------------ YouTube Atom feed parsing

/** One entry of a YouTube channel Atom feed before it is validated into a VideoEntity. */
data class FeedVideo(
    var videoId: String = "",
    var title: String = "",
    var published: String = "",
    var link: String = "",
    var thumb: String = "",
    var description: String = "",
    var views: Long? = null,
    var author: String = ""
)

/**
 * Parses a YouTube channel Atom feed (https://www.youtube.com/feeds/videos.xml?channel_id=...).
 * Namespace-prefix agnostic: works whether the parser exposes qualified names
 * ("yt:videoId", "media:thumbnail") or local names with a separate prefix, which
 * differs between Android's KXmlParser and plain JVM parsers.
 */
fun parseYouTubeFeed(parser: XmlPullParser): Pair<String, List<FeedVideo>> {
    var feedTitle = ""
    val items = ArrayList<FeedVideo>()
    var cur: FeedVideo? = null
    val stack = ArrayList<String>()
    fun localOf(name: String?): String = (name ?: "").substringAfter(':').lowercase()
    fun attr(name: String): String? = parser.getAttributeValue(null, name)
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
        when (event) {
            XmlPullParser.START_TAG -> {
                val local = localOf(parser.name)
                val parentLocal = localOf(stack.lastOrNull())
                // `pushed` doubles as "handled": elements consumed via nextText() must NOT be pushed on the stack.
                var pushed = false
                val c = cur
                if (local == "entry") {
                    cur = FeedVideo()
                    stack.add(local); pushed = true
                } else if (c != null) {
                    when {
                        local == "videoid" -> { c.videoId = parser.nextText().trim(); pushed = true }
                        local == "title" && parentLocal == "entry" -> { c.title = HtmlText.decode(parser.nextText()).trim(); pushed = true }
                        local == "published" && parentLocal == "entry" -> { c.published = parser.nextText().trim(); pushed = true }
                        local == "link" && parentLocal == "entry" -> {
                            val rel = attr("rel")
                            val href = attr("href")
                            if (!href.isNullOrBlank() && (rel == null || rel == "alternate")) c.link = href.trim()
                        }
                        local == "thumbnail" -> {
                            val u = attr("url")
                            if (!u.isNullOrBlank() && c.thumb.isBlank()) c.thumb = u.trim()
                        }
                        local == "description" -> { c.description = HtmlText.decode(parser.nextText()).trim(); pushed = true }
                        local == "statistics" -> c.views = attr("views")?.toLongOrNull() ?: c.views
                        local == "name" && parentLocal == "author" -> {
                            val n = HtmlText.decode(parser.nextText()).trim()
                            if (c.author.isBlank()) c.author = n
                            pushed = true
                        }
                    }
                } else if (local == "title" && parentLocal == "feed") {
                    feedTitle = HtmlText.decode(parser.nextText()).trim()
                    pushed = true
                }
                if (!pushed) stack.add(local)
            }
            XmlPullParser.END_TAG -> {
                val local = localOf(parser.name)
                if (local == "entry") {
                    cur?.let { if (it.author.isBlank()) it.author = feedTitle; items.add(it) }
                    cur = null
                }
                if (stack.isNotEmpty()) stack.removeAt(stack.size - 1)
            }
            else -> {}
        }
        event = parser.next()
    }
    return feedTitle to items
}
