package com.fem.endfield_codex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** JVM unit tests for the pure content logic (no Android framework required). */
class ContentLogicTest {

    @Test fun newsCategoriesMatchOfficialTitles() {
        assertEquals(NewsCat.MAINTENANCE, ContentClassify.newsCategory("notices", "[At the Wake of Spring] Version Update & Maintenance Preview"))
        assertEquals(NewsCat.UPDATES, ContentClassify.newsCategory("notices", "[Meeting You in the World o'Shrooms] Version Update Notes"))
        assertEquals(NewsCat.UPDATES, ContentClassify.newsCategory("notices", "[Sanctuary of Ink] Version Pre-Download & Update Notice"))
        assertEquals(NewsCat.DEV, ContentClassify.newsCategory("notices", "Arknights: Endfield [Meeting You in the World o'Shrooms] Development Insights"))
        assertEquals(NewsCat.DEV, ContentClassify.newsCategory("news", "Arknights: Endfield [Homecoming] Core Chapter Version DEV Comm"))
        assertEquals(NewsCat.EVENTS, ContentClassify.newsCategory("events", "Arknights: Endfield Is Now Officially Available on Steam!"))
        assertEquals(NewsCat.EVENTS, ContentClassify.newsCategory("notices", "[Precious Scarlet] RE-Factor Headhunting #1 Available"))
        assertEquals(NewsCat.EVENTS, ContentClassify.newsCategory("notices", "[Casual Roamer Issue] LTO Details"))
        assertEquals(NewsCat.COMMUNITY, ContentClassify.newsCategory("notices", "Discord Camille First Impressions Sharing Event Opens"))
        assertEquals(NewsCat.ANNOUNCEMENTS, ContentClassify.newsCategory("notices", "Security Risk Warning for Using Unofficial Tools"))
        assertEquals(NewsCat.OFFICIAL, ContentClassify.newsCategory("news", "A Heartfelt Thank You | A Gift of Appreciation for Endministrators"))
        assertEquals(NewsCat.OFFICIAL, ContentClassify.newsCategory("x", "Thank you for joining the anniversary stream!"))
    }

    @Test fun videoCategoriesCoverOfficialLibraryAndFeeds() {
        assertEquals(VideoCat.CHARACTERS, ContentClassify.videoCategory("Arknights: Endfield Operator Story [Kay: A Very New Journey]", "", "CHARACTER"))
        assertEquals(VideoCat.CHARACTERS, ContentClassify.videoCategory("// Mimino - Operator Showcase", ""))
        assertEquals(VideoCat.CHARACTERS, ContentClassify.videoCategory("Arknights: Endfield Operator Artwork - Mimino", ""))
        assertEquals(VideoCat.TRAILERS, ContentClassify.videoCategory("Arknights: Endfield [Meeting You in the World o'Shrooms] Version Trailer", "", "VERSION"))
        assertEquals(VideoCat.TRAILERS, ContentClassify.videoCategory("Arknights: Endfield Special Trailer | The Foundation", "", "SPECIAL"))
        assertEquals(VideoCat.GAMEPLAY, ContentClassify.videoCategory("Arknights: Endfield Gameplay Demo 03", "", "SPECIAL"))
        assertEquals(VideoCat.CINEMATICS, ContentClassify.videoCategory("Arknights: Endfield CG Trailer", "", "SPECIAL"))
        assertEquals(VideoCat.LIVESTREAMS, ContentClassify.videoCategory("Arknights: Endfield Anniversary Celebration & Version 2.0 Preview Special Program", ""))
        assertEquals(VideoCat.DEV, ContentClassify.videoCategory("Arknights: Endfield [Meeting You in the World o'Shrooms] Version Update Notes", ""))
        assertEquals(VideoCat.OTHER, ContentClassify.videoCategory("A barren desert, fraught with peril.", "Special Program airs Dec 29.", null, isShort = true))
        assertEquals(VideoCat.TRAILERS, ContentClassify.videoCategory("Arknights: Endfield TGA 2026 Promo Trailer", ""))
    }

    @Test fun htmlArticleProducesTextImagesAndHeadings() {
        val html = "<img src=\"https://cdn.example.com/cover.jpg\" data-width=\"1650\" data-height=\"300\">" +
            "<p><span>Intro &amp; welcome</span></p><p><br></p>" +
            "<p><strong>▼// Update Time</strong></p>" +
            "<p>Line one<br>Line two</p>" +
            "<img src=\"https://cdn.example.com/info.png\" data-width=\"1000\" data-height=\"8000\">" +
            "<img src=\"https://cdn.example.com/full.png\" data-width=\"1200\" data-height=\"675\">" +
            "<img src=\"https://cdn.example.com/tiny.png\" data-width=\"1\" data-height=\"1\">"
        val blocks = HtmlArticle.parse(html)
        val texts = blocks.filterIsInstance<BodyBlock.Text>()
        assertEquals("Intro & welcome", texts[0].text)
        assertFalse(texts[0].heading)
        assertTrue(texts[1].heading)
        assertEquals("▼// Update Time", texts[1].text)
        assertEquals("Line one\nLine two", texts[2].text)
        val images = blocks.filterIsInstance<BodyBlock.Image>()
        assertEquals(3, images.size)
        assertEquals(1650, images[0].width)
        // Gallery extraction skips tiny pixels and very tall infographics
        val gallery = HtmlArticle.galleryImages(blocks, "https://cdn.example.com/cover.jpg")
        assertEquals(1, gallery.size)
        assertEquals("https://cdn.example.com/full.png", gallery[0].url)
    }

    @Test fun htmlEntitiesDecode() {
        assertEquals("A & B < C > D \"quoted\" 'x' ©", HtmlText.decode("A &amp; B &lt; C &gt; D &quot;quoted&quot; &#39;x&#39; &copy;"))
        assertEquals("” — …", HtmlText.decode("&rdquo; &mdash; &hellip;"))
        assertEquals("A\nB", HtmlText.plainText("<p>A</p><p>B</p>"))
    }

    @Test fun bodyBlocksRoundTrip() {
        val blocks = listOf(
            BodyBlock.Text("Hello", heading = true),
            BodyBlock.Image("https://cdn.example.com/a.jpg", 1280, 720, "cap")
        )
        val json = BodyBlocks.toJson(blocks)
        val back = BodyBlocks.fromJson(json)
        assertEquals(blocks, back)
        assertTrue(BodyBlocks.fromJson(null).isEmpty())
        assertTrue(BodyBlocks.fromJson("not json").isEmpty())
    }

    @Test fun youtubeIdParsing() {
        assertEquals("ArzooiVoePE", ParseHelpers.youtubeId("https://www.youtube.com/embed/ArzooiVoePE"))
        assertEquals("mwF4cJn6ekA", ParseHelpers.youtubeId("https://youtu.be/mwF4cJn6ekA"))
        assertEquals("7xexUq5np-8", ParseHelpers.youtubeId("https://www.youtube.com/watch?v=7xexUq5np-8&t=10s"))
        assertEquals("cB_y5NTbWJU", ParseHelpers.youtubeId("https://www.youtube.com/shorts/cB_y5NTbWJU"))
        assertNull(ParseHelpers.youtubeId("https://example.com/video"))
        assertNull(ParseHelpers.youtubeId("short"))
        assertTrue(ParseHelpers.isValidYoutubeId("ArzooiVoePE"))
        assertFalse(ParseHelpers.isValidYoutubeId("bad id!"))
    }

    @Test fun formattingHelpers() {
        assertEquals("1:02:03", formatVideoDuration(3723))
        assertEquals("2:05", formatVideoDuration(125))
        assertEquals("", formatVideoDuration(0))
        assertEquals("12.3K", formatViewCount(12345, false).removeSuffix(" views"))
        assertNotNull(cleanSummary("  Hello   world…  ", 50))
        assertEquals("Hello world", cleanSummary("  Hello   world…  ", 50))
        assertTrue(cleanSummary("x".repeat(100), 20).endsWith("…"))
    }

    @Test fun proxyValidationRequiresHttpsOrLocalDev() {
        assertTrue(resolveContentProxy("").baseUrl.isEmpty())
        assertEquals("https://proxy.example.com", resolveContentProxy("https://proxy.example.com/").baseUrl)
        assertTrue(resolveContentProxy("http://proxy.example.com").problem.isNotBlank())
        assertTrue(resolveContentProxy("ftp://proxy.example.com").problem.isNotBlank())
        assertEquals("http://10.0.2.2:8787", resolveContentProxy("http://10.0.2.2:8787").baseUrl)
    }

    @Test fun syncSummaryJsonRoundTrip() {
        val s = SyncSummary(attempted = 7, succeeded = 5, failed = 1, needsConfig = 2, newItems = 9, online = true, finishedAt = 123L)
        assertEquals(s, ContentStore.summaryFromJson(ContentStore.summaryToJson(s)))
        assertNull(ContentStore.summaryFromJson(""))
    }

    @Test fun refreshIntervalParsing() {
        assertEquals(6, refreshHoursOf(null))
        assertEquals(0, RefreshHourOptions.first())
        assertTrue(RefreshHourOptions.contains(24))
    }
}

/** Feed parsing tests with a realistic YouTube Atom feed sample (parsed with KXmlParser). */
class YouTubeFeedParserTest {

    private val sampleFeed = """
        <?xml version="1.0" encoding="UTF-8"?>
        <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns:media="http://search.yahoo.com/mrss/" xmlns="http://www.w3.org/2005/Atom">
         <link rel="self" href="http://www.youtube.com/feeds/videos.xml?channel_id=UCowPaVRBzg8CE6K4CB6LJfw"/>
         <id>yt:channel:owPaVRBzg8CE6K4CB6LJfw</id>
         <yt:channelId>owPaVRBzg8CE6K4CB6LJfw</yt:channelId>
         <title>Arknights: Endfield</title>
         <link rel="alternate" href="https://www.youtube.com/channel/UCowPaVRBzg8CE6K4CB6LJfw"/>
         <author><name>Arknights: Endfield</name><uri>https://www.youtube.com/channel/UCowPaVRBzg8CE6K4CB6LJfw</uri></author>
         <published>2022-03-08T09:41:01+00:00</published>
         <entry>
          <id>yt:video:cB_y5NTbWJU</id>
          <yt:videoId>cB_y5NTbWJU</yt:videoId>
          <yt:channelId>UCowPaVRBzg8CE6K4CB6LJfw</yt:channelId>
          <title>A barren desert, fraught with peril.</title>
          <link rel="alternate" href="https://www.youtube.com/shorts/cB_y5NTbWJU"/>
          <author><name>Arknights: Endfield</name><uri>https://www.youtube.com/channel/UCowPaVRBzg8CE6K4CB6LJfw</uri></author>
          <published>2026-12-27T10:00:20+00:00</published>
          <updated>2026-12-27T10:00:26+00:00</updated>
          <media:group>
           <media:title>A barren desert, fraught with peril.</media:title>
           <media:content url="https://www.youtube.com/v/cB_y5NTbWJU?version=3" type="application/x-shockwave-flash" width="640" height="390"/>
           <media:thumbnail url="https://i4.ytimg.com/vi/cB_y5NTbWJU/hqdefault.jpg" width="480" height="360"/>
           <media:description>Arknights: Endfield Anniversary Celebration &amp; Version 2.0 Preview Special Program airs on Dec. 29 at 19:30 (UTC+8).</media:description>
           <media:community>
            <media:starRating count="2701" average="5.00" min="1" max="5"/>
            <media:statistics views="45232"/>
           </media:community>
          </media:group>
         </entry>
         <entry>
          <id>yt:video:7xexUq5np-8</id>
          <yt:videoId>7xexUq5np-8</yt:videoId>
          <title>Arknights: Endfield TGA 2026 Promo Trailer</title>
          <link rel="alternate" href="https://www.youtube.com/watch?v=7xexUq5np-8"/>
          <published>2026-12-11T02:37:11+00:00</published>
          <media:group>
           <media:thumbnail url="https://i2.ytimg.com/vi/7xexUq5np-8/hqdefault.jpg" width="480" height="360"/>
           <media:description>Welcome back to Rhodes Island, Endministrator.</media:description>
           <media:community><media:statistics views="120000"/></media:community>
          </media:group>
         </entry>
        </feed>
    """.trimIndent()

    private fun parse(namespaces: Boolean): Pair<String, List<FeedVideo>> {
        val parser = org.kxml2.io.KXmlParser()
        parser.setFeature(org.xmlpull.v1.XmlPullParser.FEATURE_PROCESS_NAMESPACES, namespaces)
        parser.setInput(java.io.StringReader(sampleFeed))
        return parseYouTubeFeed(parser)
    }

    @Test fun parsesFeedWithLocalNames() {
        val (title, videos) = parse(namespaces = true)
        assertEquals("Arknights: Endfield", title)
        assertEquals(2, videos.size)
        val first = videos[0]
        assertEquals("cB_y5NTbWJU", first.videoId)
        assertEquals("A barren desert, fraught with peril.", first.title)
        assertEquals("2026-12-27T10:00:20+00:00", first.published)
        assertEquals("https://www.youtube.com/shorts/cB_y5NTbWJU", first.link)
        assertEquals("https://i4.ytimg.com/vi/cB_y5NTbWJU/hqdefault.jpg", first.thumb)
        assertTrue(first.description.startsWith("Arknights: Endfield Anniversary Celebration & Version 2.0"))
        assertEquals(45232L, first.views)
        assertEquals("Arknights: Endfield", first.author)
        assertTrue(ContentClassify.isShortLink(first.link))
        val second = videos[1]
        assertEquals("7xexUq5np-8", second.videoId)
        assertEquals("Arknights: Endfield TGA 2026 Promo Trailer", second.title)
        assertFalse(ContentClassify.isShortLink(second.link))
        assertEquals(120000L, second.views)
        assertEquals(VideoCat.TRAILERS, ContentClassify.videoCategory(second.title, second.description))
        assertEquals(VideoCat.OTHER, ContentClassify.videoCategory(first.title, first.description, null, isShort = true))
    }

    @Test fun parsesFeedWithQualifiedNames() {
        val (title, videos) = parse(namespaces = false)
        assertEquals("Arknights: Endfield", title)
        assertEquals(2, videos.size)
        assertEquals("cB_y5NTbWJU", videos[0].videoId)
        assertEquals(45232L, videos[0].views)
        assertEquals("7xexUq5np-8", videos[1].videoId)
    }
}
