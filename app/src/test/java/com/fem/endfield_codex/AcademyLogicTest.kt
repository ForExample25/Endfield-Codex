package com.fem.endfield_codex

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** JVM tests for the offline Academy + Codex models, content files and pure learning logic. */
class AcademyLogicTest {

    private fun resolve(rel: String): File? =
        listOf(File(rel), File("..", rel), File("../..", rel)).firstOrNull { it.exists() }

    private fun loadContent(): AcademyContent {
        val academyFile = resolve("content/data/academy.json")
        val codexFile = resolve("content/data/academy_codex.json")
        assumeTrue("academy.json must be reachable from the test working directory", academyFile != null)
        assumeTrue("academy_codex.json must be reachable from the test working directory", codexFile != null)
        val codex = parseAcademyCodex(JSONObject(codexFile!!.readText()))
        return parseAcademy(JSONObject(academyFile!!.readText()), codex)
    }

    @Test fun bundledContentParsesWithValidatedStructure() {
        val content = loadContent()
        assertEquals(10, content.chapters.size)
        assertEquals(10, content.orderedChapters.size)
        assertEquals(50, content.lessons.size)
        assertEquals(50, content.orderedLessons.size)
        assertEquals(50, content.lessonIndex.size)
        assertEquals(3, content.meta.passCorrect)
        assertTrue(content.meta.gameVersion.isNotBlank())
        assertTrue(content.meta.contentVersion.isNotBlank())
        assertTrue(content.meta.lastUpdated.isNotBlank())
        assertTrue(content.meta.sources.isNotEmpty())
        assertFalse(content.meta.disclaimer.isBlank)
        assertTrue(content.meta.disclaimer.fa.isNotBlank())
        assertEquals(10, content.meta.chaptersCount)
        assertEquals(50, content.meta.lessonsCount)

        content.orderedChapters.forEachIndexed { index, chapter ->
            assertEquals(index + 1, chapter.order)
            assertEquals(5, chapter.lessonIds.size)
            assertTrue(chapter.title.en.isNotBlank())
            assertTrue(chapter.title.fa.isNotBlank())
            assertTrue(chapter.summary.fa.isNotBlank())
            assertTrue(chapter.outcomes.isNotEmpty())
            chapter.lessonIds.forEach { id ->
                val lesson = content.lessonById[id]
                assertNotNull("chapter ${chapter.id} references missing lesson $id", lesson)
                assertEquals(chapter.id, lesson!!.chapter)
            }
        }

        content.orderedLessons.forEachIndexed { idx, lesson ->
            assertEquals((idx % 5) + 1, lesson.order)
            assertTrue(lesson.title.en.isNotBlank() && lesson.title.fa.isNotBlank())
            assertTrue(lesson.summary.en.isNotBlank() && lesson.summary.fa.isNotBlank())
            assertTrue(lesson.intro.en.isNotBlank() && lesson.intro.fa.isNotBlank())
            assertTrue(lesson.outcomes.isNotEmpty())
            assertTrue(lesson.summaryPoints.isNotEmpty())
            assertTrue(lesson.sources.isNotEmpty())
            assertEquals("1.7", lesson.gameVersion)
            assertEquals("verified", lesson.verificationStatus)
            assertTrue(lesson.quiz.size in 2..5)
            lesson.quiz.forEach { q ->
                assertTrue(q.q.en.isNotBlank() && q.q.fa.isNotBlank())
                assertTrue(q.options.size >= 2)
                q.options.forEach { opt -> assertTrue(opt.en.isNotBlank() && opt.fa.isNotBlank()) }
                assertTrue("bad answer index in ${lesson.id}", q.answer in q.options.indices)
                assertTrue(q.explain.en.isNotBlank() && q.explain.fa.isNotBlank())
            }
            assertTrue("inline image missing in ${lesson.id}", lesson.blocks.any { it is ImageBlock })
            lesson.blocks.filterIsInstance<ImageBlock>().forEach { img ->
                assertTrue(img.path.isNotBlank())
                assertEquals("not_bundled", img.assetStatus)
                assertTrue(img.title.fa.isNotBlank())
            }
            assertTrue("no terms in ${lesson.id}", lesson.terms.isNotEmpty())
            lesson.terms.forEach { term ->
                assertNotNull("unknown term $term in ${lesson.id}", content.codex.glossaryById[term])
            }
            lesson.related.forEach { rel ->
                assertNotNull("related lesson $rel missing in ${lesson.id}", content.lessonById[rel])
            }
            val hasLinks = lesson.links.isNotEmpty() || lesson.blocks.any { it is LinksBlock }
            assertTrue("no links in ${lesson.id}", hasLinks)
        }
    }

    @Test fun referencedAssetsAreNotBundledInPublicTree() {
        val content = loadContent()
        val assetRoot = resolve("app/src/main/assets")
        assumeTrue("app/src/main/assets must be reachable from the test working directory", assetRoot != null)
        val assetsDir = assetRoot!!
        val checked = linkedSetOf<String>()
        content.orderedLessons.forEach { lesson ->
            // Hero art is optional: lessons without a dedicated non-portrait guide image
            // fall back to the initials/color hero, so only validate heroes that exist.
            val hero = lesson.heroAsset
            if (hero != null) checked.add(hero)
            lesson.blocks.filterIsInstance<ImageBlock>().forEach {
                checked.add(it.path)
                assertEquals("not_bundled", it.assetStatus)
            }
        }
        content.codex.items.forEach { checked.add(it.icon); assertEquals("not_bundled", it.assetStatus) }
        content.codex.enemies.forEach { checked.add(it.sprite); assertEquals("not_bundled", it.assetStatus) }
        content.codex.world.forEach { checked.add(it.image); assertEquals("not_bundled", it.assetStatus) }
        content.codex.factory.forEach { checked.add(it.icon); assertEquals("not_bundled", it.assetStatus) }
        assertTrue(checked.size >= 100)
        checked.forEach { path ->
            val file = File(assetsDir, path)
            assertFalse("public build must not bundle game media at $path", file.exists())
        }
        listOf("operators", "weapons", "gear", "guides").forEach { dir ->
            assertFalse("public build must not bundle assets/$dir", File(assetsDir, dir).exists())
        }
        val mediaFiles = assetsDir.walkTopDown()
            .filter { it.isFile && it.extension.lowercase() in setOf("png", "jpg", "jpeg", "webp", "gif", "mp4", "webm") }
            .toList()
        assertTrue("unexpected media files under app/src/main/assets: $mediaFiles", mediaFiles.isEmpty())
        assertTrue("YouTube player asset must stay bundled", File(assetsDir, "youtube_player.html").exists())

        val assetsManifestFile = resolve("content/data/academy_assets.json")
        assertNotNull("academy_assets.json must be reachable from the test working directory", assetsManifestFile)
        val assetsManifest = JSONObject(assetsManifestFile!!.readText())
        assertTrue(assetsManifest.getString("policy").contains("not bundled"))
        val records = assetsManifest.getJSONArray("assets")
        assertEquals(120, records.length())
        val manifestPaths = linkedSetOf<String>()
        for (i in 0 until records.length()) {
            val rec = records.getJSONObject(i)
            assertEquals("not_bundled", rec.getString("status"))
            assertTrue(rec.getString("sourceUrl").startsWith("https://"))
            assertTrue(rec.getString("license").contains("not bundled"))
            manifestPaths.add(rec.getString("path"))
        }
        assertTrue("manifest paths should cover the Academy/Codex references", checked.containsAll(manifestPaths))
        assertEquals(0, assetsManifest.getJSONObject("counts").getInt("missing"))

        val mediaManifestFile = resolve("content/data/media_manifest.json")
        assertNotNull("media_manifest.json must be reachable from the test working directory", mediaManifestFile)
        val mediaManifest = JSONObject(mediaManifestFile!!.readText())
        val mediaAssets = mediaManifest.getJSONArray("assets")
        assertEquals(61, mediaAssets.length())
        for (i in 0 until mediaAssets.length()) {
            val asset = mediaAssets.getJSONObject(i)
            assertEquals("public media URLs must stay empty", "", asset.getString("url"))
            assertTrue(asset.getString("sha256").length == 64)
        }
    }

    @Test fun codexContentIsCompleteAndCrossLinked() {
        val content = loadContent()
        val codex = content.codex
        assertTrue("expected at least 15 items", codex.items.size >= 15)
        assertEquals(50, codex.items.size)
        assertEquals(50, codex.itemById.size)
        assertTrue("expected at least 10 glossary terms", codex.glossary.size >= 10)
        assertTrue(codex.glossary.size >= 90)
        assertTrue(codex.enemies.isNotEmpty())
        assertTrue(codex.world.isNotEmpty())
        assertTrue(codex.factory.isNotEmpty())
        assertTrue(codex.meta.sources.isNotEmpty())
        assertTrue(codex.meta.disclaimer.en.isNotBlank())
        assertTrue(codex.meta.disclaimer.fa.isNotBlank())
        assertEquals("1.7", codex.meta.gameVersion)
        assertTrue(codex.meta.lastUpdated.isNotBlank())

        codex.items.forEach { item ->
            assertTrue(item.summary.en.isNotBlank() && item.summary.fa.isNotBlank())
            assertTrue(item.use.en.isNotBlank() && item.use.fa.isNotBlank())
            assertTrue(item.rarity in 1..6)
            assertTrue(item.category in codex.itemCategories)
            assertTrue(item.sourceUrl.startsWith("https://"))
            assertTrue(item.relatedLessons.isNotEmpty())
            item.relatedLessons.forEach { id ->
                assertNotNull("item ${item.id} links to missing lesson $id", content.lessonById[id])
            }
        }
        codex.glossary.forEach { g ->
            assertTrue(g.definition.en.isNotBlank() && g.definition.fa.isNotBlank())
            assertTrue(g.term.isNotBlank())
        }
        codex.enemies.forEach { e ->
            assertTrue(e.description.en.isNotBlank() && e.description.fa.isNotBlank())
            assertTrue(e.tip.en.isNotBlank() && e.tip.fa.isNotBlank())
            e.relatedLessons.forEach { id ->
                assertNotNull("enemy ${e.id} links to missing lesson $id", content.lessonById[id])
            }
        }
        codex.world.forEach { w ->
            assertTrue(w.name.en.isNotBlank() && w.name.fa.isNotBlank())
            assertTrue(w.body.isNotEmpty())
            assertTrue(w.facts.isNotEmpty())
            w.relatedLessons.forEach { id ->
                assertNotNull("world ${w.id} links to missing lesson $id", content.lessonById[id])
            }
        }
        codex.factory.forEach { f ->
            assertTrue(f.description.en.isNotBlank() && f.description.fa.isNotBlank())
            assertTrue(f.category in codex.factoryCategories)
            f.relatedLessons.forEach { id ->
                assertNotNull("facility ${f.id} links to missing lesson $id", content.lessonById[id])
            }
        }
    }

    @Test fun localizedTextFallsBackToAvailableLanguage() {
        assertEquals("Hello", LText("Hello", "سلام").t(false))
        assertEquals("سلام", LText("Hello", "سلام").t(true))
        assertEquals("Only English", LText("Only English", "").t(true))
        assertEquals("فقط فارسی", LText("", "فقط فارسی").t(false))
        assertEquals("", LText("", "").t(true))
        assertTrue(LText("", "").isBlank)
        assertFalse(LText("x", "").isBlank)
        assertTrue(LText("", "فا").fa.isNotBlank())
    }

    @Test fun categoryChipsPartitionStagesAndLessons() {
        val content = loadContent()
        val all = AcademyLogic.filterLessons(content, "", "all")
        assertEquals(50, all.size)
        assertEquals(50, AcademyLogic.chaptersForChip(content, "unknown-chip").sumOf { it.lessonIds.size })

        val covered = mutableSetOf<String>()
        AcademyChips.filter { it.id != "all" }.forEach { chip ->
            val lessons = AcademyLogic.filterLessons(content, "", chip.id)
            val chapters = AcademyLogic.chaptersForChip(content, chip.id)
            assertTrue("chip ${chip.id} should match at least one stage", chapters.isNotEmpty())
            assertEquals(chapters.sumOf { it.lessonIds.size }, lessons.size)
            lessons.forEach { lesson ->
                assertTrue("duplicate lesson ${lesson.id} across chips", covered.add(lesson.id))
            }
        }
        assertEquals(50, covered.size)

        assertEquals(5, AcademyLogic.filterLessons(content, "", "beginner").size)
        assertEquals(10, AcademyLogic.filterLessons(content, "", "items").size)
        val itemsChapters = AcademyLogic.chaptersForChip(content, "items").map { it.id }.toSet()
        assertEquals(setOf("stage_items", "stage_shops"), itemsChapters)
        assertEquals(5, AcademyLogic.filterLessons(content, "", "advanced").size)
        assertEquals(5, AcademyLogic.filterLessons(content, "", "factory").size)
        assertEquals("همه", AcademyLogic.chipById("all").label(true))
        assertEquals("Items", AcademyLogic.chipById("items").label(false))
    }

    @Test fun bilingualFullTextSearchFindsLessons() {
        val content = loadContent()
        val first = content.orderedLessons.first()
        assertTrue(AcademyLogic.lessonSearchText(content, first).contains("Endministrator"))
        assertTrue(AcademyLogic.matchesQuery(content, first, first.title.en))
        val faToken = first.title.fa.split(" ").first { it.length >= 3 }
        assertTrue("Persian query '$faToken' should match", AcademyLogic.matchesQuery(content, first, faToken))
        assertTrue(AcademyLogic.matchesQuery(content, first, "${first.title.en} $faToken"))
        assertFalse(AcademyLogic.matchesQuery(content, first, "zzzz-no-such-term-999"))
        assertFalse(AcademyLogic.matchesQuery(content, first, "${first.title.en} zzzz-no-such-term-999"))

        val hits = AcademyLogic.filterLessons(content, first.title.en, "all")
        assertTrue(hits.any { it.id == first.id })
        // Search also covers the body blocks: a word from the lesson body must find the lesson.
        val bodyText = first.blocks.filterIsInstance<ParagraphBlock>().firstOrNull()?.text?.en
            ?: first.blocks.filterIsInstance<StepsBlock>().first().items.first().en
        val bodyToken = bodyText.split(Regex("\\s+")).first { it.length >= 5 }.trim('.', ',', ':', ';', '(', ')')
        assertTrue(AcademyLogic.filterLessons(content, bodyToken, "all").any { it.id == first.id })
        // Chip + query combine with AND semantics.
        val beginnerHits = AcademyLogic.filterLessons(content, first.title.en, "beginner")
        assertTrue(beginnerHits.all { it.chapter == "stage_start" })
        assertTrue(beginnerHits.any { it.id == first.id })
        val gachaHits = AcademyLogic.filterLessons(content, first.title.en, "gacha")
        assertFalse(gachaHits.any { it.id == first.id })
    }

    @Test fun progressMathAndLessonOrder() {
        val content = loadContent()
        val lessons = content.orderedLessons
        val empty = AcademyProgress()
        assertEquals(0, AcademyLogic.overallCompleted(content, empty))
        assertEquals(0f, AcademyLogic.overallFraction(content, empty), 0.0001f)
        assertEquals(lessons.first().id, AcademyLogic.nextRecommendedLesson(content, empty)?.id)
        assertEquals(lessons.first().id, AcademyLogic.continueLesson(content, empty)?.id)
        assertEquals(LessonState.UP_NEXT, AcademyLogic.lessonState(content, lessons[0].id, empty))
        assertEquals(LessonState.NOT_STARTED, AcademyLogic.lessonState(content, lessons[1].id, empty))
        assertNull(AcademyLogic.prevLesson(content, lessons.first().id))
        assertNull(AcademyLogic.nextLesson(content, lessons.last().id))
        assertEquals(lessons[1].id, AcademyLogic.nextLesson(content, lessons[0].id)?.id)
        assertEquals(lessons[0].id, AcademyLogic.prevLesson(content, lessons[1].id)?.id)

        val firstChapter = content.orderedChapters.first()
        val threeDone = AcademyProgress(completed = lessons.take(3).map { it.id }.toSet())
        assertEquals(3, AcademyLogic.overallCompleted(content, threeDone))
        assertEquals(3f / 50f, AcademyLogic.overallFraction(content, threeDone), 0.0001f)
        assertEquals(3, AcademyLogic.completedInChapter(firstChapter, threeDone))
        assertEquals(0.6f, AcademyLogic.chapterFraction(firstChapter, threeDone), 0.0001f)
        assertFalse(AcademyLogic.isChapterComplete(firstChapter, threeDone))
        assertEquals(lessons[3].id, AcademyLogic.nextRecommendedLesson(content, threeDone)?.id)
        assertEquals(LessonState.COMPLETED, AcademyLogic.lessonState(content, lessons[0].id, threeDone))
        assertEquals(LessonState.UP_NEXT, AcademyLogic.lessonState(content, lessons[3].id, threeDone))
        assertEquals(LessonState.NOT_STARTED, AcademyLogic.lessonState(content, lessons[4].id, threeDone))

        // Continue Learning prefers the last opened lesson while it is incomplete.
        val lastOpened = AcademyProgress(completed = setOf(lessons[0].id), lastLesson = lessons[4].id)
        assertEquals(lessons[4].id, AcademyLogic.continueLesson(content, lastOpened)?.id)
        // Once that lesson is completed it falls back to the next incomplete lesson in order.
        val lastOpenedDone = lastOpened.copy(completed = lastOpened.completed + lessons[4].id)
        assertEquals(lessons[1].id, AcademyLogic.continueLesson(content, lastOpenedDone)?.id)

        val chapterOneDone = AcademyProgress(completed = firstChapter.lessonIds.toSet())
        assertTrue(AcademyLogic.isChapterComplete(firstChapter, chapterOneDone))
        assertEquals(1f, AcademyLogic.chapterFraction(firstChapter, chapterOneDone), 0.0001f)
        assertEquals(5, AcademyLogic.overallCompleted(content, chapterOneDone))
        assertEquals(lessons[5].id, AcademyLogic.nextRecommendedLesson(content, chapterOneDone)?.id)

        val everything = AcademyProgress(completed = lessons.map { it.id }.toSet(), lastLesson = lessons[7].id)
        assertEquals(50, AcademyLogic.overallCompleted(content, everything))
        assertEquals(1f, AcademyLogic.overallFraction(content, everything), 0.0001f)
        assertNull(AcademyLogic.nextRecommendedLesson(content, everything))
        assertEquals(lessons[7].id, AcademyLogic.continueLesson(content, everything)?.id)
        assertTrue(content.chapters.all { AcademyLogic.isChapterComplete(it, everything) })
    }

    @Test fun quizPassThresholdAndScoring() {
        val content = loadContent()
        content.orderedLessons.forEach { lesson ->
            assertEquals(3, AcademyLogic.passThreshold(content, lesson))
            assertTrue(AcademyLogic.quizPassed(content, lesson, 3))
            assertFalse(AcademyLogic.quizPassed(content, lesson, 2))
            if (lesson.quiz.size == 4) assertTrue(AcademyLogic.quizPassed(content, lesson, 4))
        }
        // Pass threshold never exceeds the number of available questions.
        val tiny = content.orderedLessons.first().copy(
            quiz = content.orderedLessons.first().quiz.take(2)
        )
        assertEquals(2, AcademyLogic.passThreshold(content, tiny))
        assertTrue(AcademyLogic.quizPassed(content, tiny, 2))
        assertFalse(AcademyLogic.quizPassed(content, tiny, 1))
        val emptyQuiz = tiny.copy(quiz = emptyList())
        assertFalse(AcademyLogic.quizPassed(content, emptyQuiz, 0))
        assertFalse(AcademyLogic.quizPassed(emptyQuiz, 5, 3))
    }

    @Test fun achievementRulesEvaluateFromProgress() {
        val content = loadContent()
        val lessons = content.orderedLessons
        val noProgress = AcademyProgress()
        assertTrue(AcademyLogic.unlockedAchievements(content, noProgress).isEmpty())
        val stats0 = AcademyLogic.achievementStats(content, noProgress)
        assertFalse(AcademyLogic.evaluateRule("lessons>=1", stats0))
        assertFalse(AcademyLogic.evaluateRule("bogus>=1", stats0))
        assertFalse(AcademyLogic.evaluateRule("lessons>=abc", stats0))

        val first = lessons.first()
        val firstDone = AcademyProgress(
            completed = setOf(first.id),
            quizBest = mapOf(first.id to first.quiz.size)
        )
        val stats1 = AcademyLogic.achievementStats(content, firstDone)
        assertEquals(1, stats1.lessons)
        assertEquals(0, stats1.chapters)
        assertEquals(1, stats1.perfect)
        val unlocked1 = AcademyLogic.unlockedAchievements(content, firstDone)
        assertTrue("first_lesson" in unlocked1)
        assertTrue("perfect_quiz" in unlocked1)
        assertFalse("chapter_clear" in unlocked1)
        assertFalse("academy_graduate" in unlocked1)

        val twentyFive = AcademyProgress(
            completed = lessons.take(25).map { it.id }.toSet(),
            quizBest = mapOf(first.id to first.quiz.size)
        )
        val stats25 = AcademyLogic.achievementStats(content, twentyFive)
        assertEquals(25, stats25.lessons)
        assertEquals(5, stats25.chapters)
        assertEquals(1, stats25.perfect)
        val unlocked25 = AcademyLogic.unlockedAchievements(content, twentyFive)
        assertTrue("twentyfive_lessons" in unlocked25)
        assertTrue("five_chapters" in unlocked25)
        assertTrue("ten_lessons" in unlocked25)
        assertFalse("academy_graduate" in unlocked25)

        val all = AcademyProgress(
            completed = lessons.map { it.id }.toSet(),
            quizBest = lessons.associate { it.id to it.quiz.size }
        )
        val allUnlocked = AcademyLogic.unlockedAchievements(content, all)
        assertEquals(content.achievements.map { it.id }.toSet(), allUnlocked)
        content.achievements.forEach { a ->
            assertTrue(a.title.en.isNotBlank() && a.title.fa.isNotBlank())
            assertTrue(a.desc.en.isNotBlank() && a.desc.fa.isNotBlank())
        }
    }

    @Test fun progressCodecEncodesAndParsesScores() {
        val scores = mapOf("welcome_to_talos" to 3, "first_steps" to 4, "boss_mechanics" to 0)
        val encoded = AcademyProgressCodec.encodeScores(scores)
        assertEquals(setOf("welcome_to_talos=3", "first_steps=4", "boss_mechanics=0"), encoded)
        assertEquals(scores, AcademyProgressCodec.parseScores(encoded))
        assertEquals(emptyMap<String, Int>(), AcademyProgressCodec.parseScores(null))
        assertEquals(emptyMap<String, Int>(), AcademyProgressCodec.parseScores(emptySet()))
        assertEquals(emptyMap<String, Int>(), AcademyProgressCodec.parseScores(setOf("bad")))
        val parsed = AcademyProgressCodec.parseScores(
            setOf("a=3", "b=4", "bad", "=2", "c=x", "d=0", "e=-1", "id=with=equals=2")
        )
        assertEquals(3, parsed["a"])
        assertEquals(4, parsed["b"])
        assertEquals(0, parsed["d"])
        assertEquals(2, parsed["id=with=equals"])
        assertNull(parsed["bad"])
        assertNull(parsed["c"])
        assertNull(parsed["e"])

        val empty = AcademyProgressCodec.fromPreferences(null)
        assertEquals(emptySet<String>(), empty.completed)
        assertTrue(empty.quizBest.isEmpty())
        assertNull(empty.lastLesson)
        val p = AcademyProgress(completed = setOf("a"), quizBest = mapOf("a" to 3), lastLesson = "a")
        assertTrue(p.isCompleted("a"))
        assertFalse(p.isCompleted("b"))
        assertEquals(3, p.bestScore("a"))
        assertNull(p.bestScore("b"))
    }

    @Test fun codexFiltersSearchAndCrossLinksWork() {
        val content = loadContent()
        val codex = content.codex
        assertEquals(50, AcademyLogic.matchingItems(codex, "", "", 0).size)
        val currencies = AcademyLogic.matchingItems(codex, "", "currency", 0)
        assertEquals(14, currencies.size)
        assertTrue(currencies.all { it.category == "currency" })
        val sixStar = AcademyLogic.matchingItems(codex, "", "", 6)
        assertTrue(sixStar.isNotEmpty())
        assertTrue(sixStar.all { it.rarity == 6 })
        val both = AcademyLogic.matchingItems(codex, "", "material", 6)
        assertTrue(both.all { it.category == "material" && it.rarity == 6 })
        val origeometry = codex.itemById["origeometry"]
        assertNotNull(origeometry)
        val byName = AcademyLogic.matchingItems(codex, "Origeometry", "", 0)
        assertTrue(byName.any { it.id == "origeometry" })
        val faName = origeometry!!.nameFa
        if (faName != origeometry.name) {
            assertTrue(AcademyLogic.matchingItems(codex, faName, "", 0).any { it.id == "origeometry" })
        }
        assertTrue(AcademyLogic.matchingItems(codex, "zzzz-nothing", "", 0).isEmpty())

        assertEquals(codex.glossary.size, AcademyLogic.matchingGlossary(codex, "", "").size)
        val gachaTerms = AcademyLogic.matchingGlossary(codex, "", "Gacha")
        assertTrue(gachaTerms.isNotEmpty())
        assertTrue(gachaTerms.all { it.category == "Gacha" })
        assertTrue(AcademyLogic.matchingGlossary(codex, "Academy", "").any { it.id == "academy" })
        assertTrue(AcademyLogic.matchingGlossary(codex, "zzzz-nothing", "").isEmpty())

        assertEquals(codex.enemies.size, AcademyLogic.matchingEnemies(codex, "", "", "").size)
        val bosses = AcademyLogic.matchingEnemies(codex, "", "", "Boss")
        assertTrue(bosses.isNotEmpty())
        assertTrue(bosses.all { it.enemyClass == "Boss" })
        val wildlife = AcademyLogic.matchingEnemies(codex, "", "Wildlife", "")
        assertTrue(wildlife.isNotEmpty())
        assertTrue(wildlife.all { it.type == "Wildlife" })
        val wildlifeBoss = AcademyLogic.matchingEnemies(codex, "", "Wildlife", "Boss")
        assertTrue(wildlifeBoss.all { it.type == "Wildlife" && it.enemyClass == "Boss" })
        val firstEnemy = codex.enemies.first()
        assertTrue(AcademyLogic.matchingEnemies(codex, firstEnemy.name, "", "").any { it.id == firstEnemy.id })

        assertEquals(codex.world.size, AcademyLogic.matchingWorld(codex, "").size)
        assertTrue(AcademyLogic.matchingWorld(codex, "Talos").isNotEmpty())
        assertTrue(AcademyLogic.matchingWorld(codex, "zzzz-nothing").isEmpty())

        assertEquals(codex.factory.size, AcademyLogic.matchingFactory(codex, "", "").size)
        val power = AcademyLogic.matchingFactory(codex, "", "power")
        assertEquals(5, power.size)
        assertTrue(power.all { it.category == "power" })
        assertTrue(AcademyLogic.matchingFactory(codex, "Pylon", "").any { it.id == "electric_pylon" })
        assertTrue(AcademyLogic.matchingFactory(codex, "zzzz-nothing", "").isEmpty())

        // Glossary cross-links: terms used by lessons resolve back to those lessons.
        val welcome = content.lessonById["welcome_to_talos"]!!
        val term = welcome.terms.first()
        val related = AcademyLogic.relatedLessonsForTerm(content, term)
        assertTrue(related.any { it.id == "welcome_to_talos" })
        assertTrue(AcademyLogic.relatedLessonsForTerm(content, "no_such_term").isEmpty())
        // Every lesson's terms and blocks are searchable through lessonSearchText.
        val blockTypes = content.orderedLessons.flatMap { it.blocks }.map { it::class.simpleName }.toSet()
        assertTrue(blockTypes.containsAll(setOf("ParagraphBlock", "ImageBlock", "CardsBlock", "StepsBlock", "TableBlock")))
        assertEquals("QuizQuestion", content.orderedLessons.first().quiz.first()::class.simpleName)
        assertEquals(listOf("items"), AcademyLogic.schemeList("items"))
        assertTrue(AcademyLogic.schemeList("unknown").isEmpty())
    }

    @Test fun localizationHelpersCoverCodexAndLessonLabels() {
        assertEquals("مبتدی", locLevel("Beginner", true))
        assertEquals("Intermediate", locLevel("Intermediate", false))
        assertEquals("Advanced", locLevel("Advanced", false))
        assertEquals("ارز", locItemCategory("currency", true))
        assertEquals("Material", locItemCategory("material", false))
        assertEquals("گاچا", locGlossaryCategory("Gacha", true))
        assertEquals("Basics", locGlossaryCategory("Basics", false))
        assertEquals("نیرو", locFactoryCategory("power", true))
        assertEquals("Extraction", locFactoryCategory("extraction", false))
        assertEquals("باس", locEnemyClass("Boss", true))
        assertEquals("Elite", locEnemyClass("Elite", false))
        assertEquals("تأییدشده", locVerification("verified", true))
        assertEquals("Needs verification", locVerification("needs_verification", false))
        assertTrue(codexSectionTitle("items", true).contains("اقلام"))
        assertTrue(codexSectionSubtitle("factory", false).contains("facility", ignoreCase = true))
        assertEquals("کدکس", codexSectionKicker("unknown", true))
        assertEquals(
            if (BuildConfig.BUNDLED_ASSETS) "بسته‌بندی نشده" else "در نسخهٔ عمومی بسته‌بندی نشده",
            locAssetStatus("not_bundled", true)
        )
        assertEquals(
            if (BuildConfig.BUNDLED_ASSETS) "Not bundled" else "Not bundled in public build",
            locAssetStatus("not_bundled", false)
        )
        assertEquals("تصویر محلی بسته‌بندی‌شده", locAssetStatus("bundled_local", true))
        assertTrue(locAssetStatus("missing", false).contains("Missing"))
        assertEquals("کدکس اقلام", codexSectionTitle("items", true))
        assertEquals("Glossary", codexSectionTitle("glossary", false))
    }
}
