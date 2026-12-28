package com.fem.endfield_codex

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import org.json.JSONArray
import org.json.JSONObject

// ------------------------------------------------------------------ localized text

/** Bilingual string used by every Academy lesson, chapter and Codex entry. */
data class LText(val en: String = "", val fa: String = "") {
    fun t(fa: Boolean): String {
        val persian = this.fa.ifBlank { en }
        return if (fa) persian else en.ifBlank { this.fa }
    }
    val isBlank: Boolean get() = en.isBlank() && fa.isBlank()
}

// ------------------------------------------------------------------ Academy models

data class AcademyMeta(
    val title: LText,
    val subtitle: LText,
    val gameVersion: String,
    val contentVersion: String,
    val lastUpdated: String,
    val passCorrect: Int,
    val chaptersCount: Int,
    val lessonsCount: Int,
    val sources: List<String>,
    val disclaimer: LText,
)

data class Achievement(
    val id: String,
    val title: LText,
    val desc: LText,
    val icon: String,
    val rule: String,
)

data class AcademyChapter(
    val id: String,
    val order: Int,
    val title: LText,
    val summary: LText,
    val icon: String,
    val color: String,
    val outcomes: List<LText>,
    val lessonIds: List<String>,
    val minutes: Int,
)

data class LessonLink(
    val kind: String,
    val id: String,
    val title: LText,
    val sub: LText? = null,
)

data class CardItem(val icon: String, val title: LText, val text: LText)

sealed interface LessonBlock

data class ParagraphBlock(val text: LText) : LessonBlock
data class HeadingBlock(val text: LText) : LessonBlock
data class CardsBlock(val title: LText, val items: List<CardItem>) : LessonBlock
data class StepsBlock(val title: LText, val items: List<LText>) : LessonBlock
enum class CalloutKind { TIP, WARN }
data class CalloutBlock(val kind: CalloutKind, val text: LText) : LessonBlock
data class ExampleBlock(val title: LText, val text: LText, val steps: List<LText>) : LessonBlock
data class TableBlock(val title: LText, val headers: List<LText>, val rows: List<List<LText>>) : LessonBlock
data class ImageBlock(
    val path: String,
    val title: LText,
    val caption: LText,
    val credit: String,
    val assetStatus: String,
) : LessonBlock
data class TermsBlock(val ids: List<String>) : LessonBlock
data class LinksBlock(val title: LText, val links: List<LessonLink>) : LessonBlock

data class QuizQuestion(
    val q: LText,
    val options: List<LText>,
    val answer: Int,
    val explain: LText,
)

data class AcademyLesson(
    val id: String,
    val chapter: String,
    val order: Int,
    val level: String,
    val minutes: Int,
    val title: LText,
    val summary: LText,
    val intro: LText,
    val heroInitials: String,
    val heroColor: String,
    val heroAsset: String?,
    val heroCredit: LText,
    val terms: List<String>,
    val summaryPoints: List<LText>,
    val related: List<String>,
    val links: List<LessonLink>,
    val blocks: List<LessonBlock>,
    val quiz: List<QuizQuestion>,
    val sources: List<String>,
    val outcomes: List<LText>,
    val gameVersion: String,
    val contentVersion: String,
    val lastUpdated: String,
    val verificationStatus: String,
    val verified: String,
)

// ------------------------------------------------------------------ Codex models

data class CodexMeta(
    val gameVersion: String,
    val contentVersion: String,
    val lastUpdated: String,
    val sources: List<String>,
    val disclaimer: LText,
)

data class CodexItem(
    val id: String,
    val name: String,
    val nameFa: String,
    val category: String,
    val rarity: Int,
    val wikiType: String,
    val icon: String,
    val assetStatus: String,
    val summary: LText,
    val use: LText,
    val relatedLessons: List<String>,
    val sourcePage: String,
    val sourceUrl: String,
    val gameVersion: String,
    val contentVersion: String,
    val lastUpdated: String,
    val verificationStatus: String,
) {
    fun displayName(fa: Boolean): String = if (fa) nameFa.ifBlank { name } else name
}

data class GlossaryEntry(
    val id: String,
    val term: String,
    val termFa: String,
    val category: String,
    val definition: LText,
    val gameVersion: String,
    val lastUpdated: String,
    val verificationStatus: String,
) {
    fun displayTerm(fa: Boolean): String = if (fa) termFa.ifBlank { term } else term
}

data class CodexEnemy(
    val id: String,
    val name: String,
    val nameFa: String,
    val type: String,
    val typeFa: String,
    val enemyClass: String,
    val classFa: String,
    val wikiId: String,
    val sprite: String,
    val assetStatus: String,
    val description: LText,
    val tip: LText,
    val verificationNote: LText,
    val relatedLessons: List<String>,
    val sourcePage: String,
    val sourceUrl: String,
    val gameVersion: String,
    val contentVersion: String,
    val lastUpdated: String,
    val verificationStatus: String,
) {
    fun displayName(fa: Boolean): String = if (fa) nameFa.ifBlank { name } else name
    fun displayType(fa: Boolean): String = if (fa) typeFa.ifBlank { type } else type
    fun displayClass(fa: Boolean): String = if (fa) classFa.ifBlank { enemyClass } else enemyClass
}

data class CodexWorld(
    val id: String,
    val name: LText,
    val kicker: LText,
    val summary: LText,
    val body: List<LText>,
    val facts: List<LText>,
    val image: String,
    val assetStatus: String,
    val relatedLessons: List<String>,
    val sourcePage: String,
    val sourceUrl: String,
    val gameVersion: String,
    val contentVersion: String,
    val lastUpdated: String,
    val verificationStatus: String,
)

data class CodexFactory(
    val id: String,
    val name: String,
    val nameFa: String,
    val category: String,
    val categoryLabel: LText,
    val wikiType: String,
    val rarity: Int,
    val power: Int,
    val icon: String,
    val assetStatus: String,
    val description: LText,
    val relatedLessons: List<String>,
    val sourcePage: String,
    val sourceUrl: String,
    val gameVersion: String,
    val contentVersion: String,
    val lastUpdated: String,
    val verificationStatus: String,
) {
    fun displayName(fa: Boolean): String = if (fa) nameFa.ifBlank { name } else name
}

class AcademyCodex(
    val meta: CodexMeta,
    val items: List<CodexItem>,
    val glossary: List<GlossaryEntry>,
    val enemies: List<CodexEnemy>,
    val world: List<CodexWorld>,
    val factory: List<CodexFactory>,
) {
    val itemById: Map<String, CodexItem> = items.associateBy { it.id }
    val glossaryById: Map<String, GlossaryEntry> = glossary.associateBy { it.id }
    val enemyById: Map<String, CodexEnemy> = enemies.associateBy { it.id }
    val worldById: Map<String, CodexWorld> = world.associateBy { it.id }
    val factoryById: Map<String, CodexFactory> = factory.associateBy { it.id }

    val itemCategories: List<String> = listOf("currency", "material", "resource", "permit", "rare")
    val glossaryCategories: List<String> = glossary.map { it.category }.distinct().sorted()
    val enemyTypes: List<String> = enemies.map { it.type }.filter { it.isNotBlank() }.distinct().sorted()
    val enemyClasses: List<String> = enemies.map { it.enemyClass }.filter { it.isNotBlank() }.distinct().sorted()
    val factoryCategories: List<String> = listOf("power", "extraction", "production", "logistics", "defense")
}

class AcademyContent(
    val meta: AcademyMeta,
    val achievements: List<Achievement>,
    val chapters: List<AcademyChapter>,
    val lessons: List<AcademyLesson>,
    val codex: AcademyCodex,
) {
    val chapterById: Map<String, AcademyChapter> = chapters.associateBy { it.id }
    val lessonById: Map<String, AcademyLesson> = lessons.associateBy { it.id }
    val orderedChapters: List<AcademyChapter> = chapters.sortedBy { it.order }
    val orderedLessons: List<AcademyLesson> = orderedChapters.flatMap { chapter ->
        chapter.lessonIds.mapNotNull { lessonById[it] }
    }
    val lessonIndex: Map<String, Int> = orderedLessons.withIndex().associate { (i, l) -> l.id to i }
}

// ------------------------------------------------------------------ progress

data class AcademyProgress(
    val completed: Set<String> = emptySet(),
    val quizBest: Map<String, Int> = emptyMap(),
    val lastLesson: String? = null,
) {
    fun isCompleted(lessonId: String): Boolean = lessonId in completed
    fun bestScore(lessonId: String): Int? = quizBest[lessonId]
}

/** DataStore keys stored in the existing `settings` preferences file (no schema migration). */
internal val AcademyDoneKey = stringSetPreferencesKey("academy_done")
internal val AcademyScoresKey = stringSetPreferencesKey("academy_score_best")
internal val AcademyLastKey = stringPreferencesKey("academy_last_lesson")

object AcademyProgressCodec {
    private const val SEP = "="

    fun encodeScores(scores: Map<String, Int>): Set<String> =
        scores.entries.map { "${it.key}$SEP${it.value}" }.toSet()

    fun parseScores(raw: Set<String>?): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        raw.orEmpty().forEach { line ->
            val i = line.lastIndexOf(SEP)
            if (i > 0) {
                val id = line.substring(0, i)
                val value = line.substring(i + 1).toIntOrNull()
                if (id.isNotBlank() && value != null && value >= 0) out[id] = value
            }
        }
        return out
    }

    fun fromPreferences(p: Preferences?): AcademyProgress = AcademyProgress(
        completed = p?.get(AcademyDoneKey) ?: emptySet(),
        quizBest = parseScores(p?.get(AcademyScoresKey)),
        lastLesson = p?.get(AcademyLastKey)?.takeIf { it.isNotBlank() },
    )
}

// ------------------------------------------------------------------ pure logic

enum class LessonState { COMPLETED, UP_NEXT, NOT_STARTED }

data class AchievementStats(
    val lessons: Int,
    val chapters: Int,
    val perfect: Int,
)

data class AcademyChip(
    val id: String,
    val en: String,
    val fa: String,
    val chapters: Set<String>,
) {
    fun label(fa: Boolean): String = if (fa) this.fa else en
}

val AcademyChips: List<AcademyChip> = listOf(
    AcademyChip("all", "All", "همه", emptySet()),
    AcademyChip("beginner", "Beginner", "مبتدی", setOf("stage_start")),
    AcademyChip("items", "Items", "اقلام", setOf("stage_items", "stage_shops")),
    AcademyChip("gacha", "Gacha", "گاچا", setOf("stage_gacha")),
    AcademyChip("operators", "Operators", "اپراتورها", setOf("stage_operators")),
    AcademyChip("combat", "Combat", "مبارزه", setOf("stage_combat")),
    AcademyChip("weapons", "Weapons", "سلاح‌ها", setOf("stage_weapons")),
    AcademyChip("exploration", "Exploration", "کاوش", setOf("stage_world")),
    AcademyChip("factory", "Factory", "کارخانه", setOf("stage_factory")),
    AcademyChip("advanced", "Advanced", "پیشرفته", setOf("stage_advanced")),
)

object AcademyLogic {

    fun chipById(id: String): AcademyChip = AcademyChips.firstOrNull { it.id == id } ?: AcademyChips.first()

    fun chapterMatchesChip(chapterId: String, chipId: String): Boolean {
        val chip = chipById(chipId)
        return chip.chapters.isEmpty() || chapterId in chip.chapters
    }

    fun blockSearchText(block: LessonBlock): String = when (block) {
        is ParagraphBlock -> block.text.en + " " + block.text.fa
        is HeadingBlock -> block.text.en + " " + block.text.fa
        is CardsBlock -> block.items.joinToString(" ") { "${it.title.en} ${it.title.fa} ${it.text.en} ${it.text.fa}" }
        is StepsBlock -> block.title.en + " " + block.title.fa + " " + block.items.joinToString(" ") { "${it.en} ${it.fa}" }
        is CalloutBlock -> block.text.en + " " + block.text.fa
        is ExampleBlock -> "${block.title.en} ${block.title.fa} ${block.text.en} ${block.text.fa} " +
            block.steps.joinToString(" ") { "${it.en} ${it.fa}" }
        is TableBlock -> block.title.en + " " + block.title.fa + " " +
            block.headers.joinToString(" ") { "${it.en} ${it.fa}" } + " " +
            block.rows.joinToString(" ") { row -> row.joinToString(" ") { "${it.en} ${it.fa}" } }
        is ImageBlock -> "${block.title.en} ${block.title.fa} ${block.caption.en} ${block.caption.fa}"
        is TermsBlock -> block.ids.joinToString(" ")
        is LinksBlock -> block.title.en + " " + block.title.fa + " " +
            block.links.joinToString(" ") { "${it.title.en} ${it.title.fa} ${it.sub?.en.orEmpty()} ${it.sub?.fa.orEmpty()}" }
    }

    fun lessonSearchText(content: AcademyContent, lesson: AcademyLesson): String = buildString {
        val chapter = content.chapterById[lesson.chapter]
        append(lesson.title.en).append(' ').append(lesson.title.fa).append(' ')
        append(lesson.summary.en).append(' ').append(lesson.summary.fa).append(' ')
        append(lesson.intro.en).append(' ').append(lesson.intro.fa).append(' ')
        append(lesson.level).append(' ')
        if (chapter != null) append(chapter.title.en).append(' ').append(chapter.title.fa).append(' ')
        lesson.outcomes.forEach { append(it.en).append(' ').append(it.fa).append(' ') }
        lesson.summaryPoints.forEach { append(it.en).append(' ').append(it.fa).append(' ') }
        lesson.blocks.forEach { append(blockSearchText(it)).append(' ') }
        lesson.terms.forEach { id ->
            content.codex.glossaryById[id]?.let { append(it.term).append(' ').append(it.termFa).append(' ') }
        }
    }

    fun matchesQuery(content: AcademyContent, lesson: AcademyLesson, query: String): Boolean {
        val q = query.trim()
        if (q.isBlank()) return true
        val text = lessonSearchText(content, lesson)
        return q.split(Regex("\\s+")).filter { it.isNotBlank() }.all { token ->
            text.contains(token, ignoreCase = true)
        }
    }

    fun filterLessons(content: AcademyContent, query: String, chipId: String): List<AcademyLesson> =
        content.orderedLessons.filter { lesson ->
            chapterMatchesChip(lesson.chapter, chipId) && matchesQuery(content, lesson, query)
        }

    fun chaptersForChip(content: AcademyContent, chipId: String): List<AcademyChapter> =
        content.orderedChapters.filter { chapterMatchesChip(it.id, chipId) }

    fun completedInChapter(chapter: AcademyChapter, progress: AcademyProgress): Int =
        chapter.lessonIds.count { it in progress.completed }

    fun chapterFraction(chapter: AcademyChapter, progress: AcademyProgress): Float {
        if (chapter.lessonIds.isEmpty()) return 0f
        return completedInChapter(chapter, progress).toFloat() / chapter.lessonIds.size
    }

    fun isChapterComplete(chapter: AcademyChapter, progress: AcademyProgress): Boolean =
        chapter.lessonIds.isNotEmpty() && chapter.lessonIds.all { it in progress.completed }

    fun overallCompleted(content: AcademyContent, progress: AcademyProgress): Int =
        content.orderedLessons.count { it.id in progress.completed }

    fun overallFraction(content: AcademyContent, progress: AcademyProgress): Float {
        val total = content.orderedLessons.size
        if (total == 0) return 0f
        return overallCompleted(content, progress).toFloat() / total
    }

    fun nextRecommendedLesson(content: AcademyContent, progress: AcademyProgress): AcademyLesson? =
        content.orderedLessons.firstOrNull { it.id !in progress.completed }

    fun continueLesson(content: AcademyContent, progress: AcademyProgress): AcademyLesson? {
        val ordered = content.orderedLessons
        if (ordered.isEmpty()) return null
        val last = progress.lastLesson?.let { content.lessonById[it] }
        if (last != null && last.id !in progress.completed) return last
        return ordered.firstOrNull { it.id !in progress.completed } ?: last ?: ordered.first()
    }

    fun lessonState(content: AcademyContent, lessonId: String, progress: AcademyProgress): LessonState {
        if (lessonId in progress.completed) return LessonState.COMPLETED
        if (nextRecommendedLesson(content, progress)?.id == lessonId) return LessonState.UP_NEXT
        return LessonState.NOT_STARTED
    }

    fun passThreshold(content: AcademyContent, lesson: AcademyLesson): Int =
        minOf(content.meta.passCorrect, lesson.quiz.size).coerceAtLeast(1)

    fun quizPassed(lesson: AcademyLesson, score: Int, passCorrect: Int): Boolean {
        val required = minOf(passCorrect, lesson.quiz.size).coerceAtLeast(1)
        return lesson.quiz.isNotEmpty() && score >= required
    }

    fun quizPassed(content: AcademyContent, lesson: AcademyLesson, score: Int): Boolean =
        quizPassed(lesson, score, content.meta.passCorrect)

    fun relatedLessonsForTerm(content: AcademyContent, termId: String): List<AcademyLesson> =
        content.orderedLessons.filter { lesson ->
            lesson.terms.contains(termId) || lesson.blocks.any { it is TermsBlock && it.ids.contains(termId) }
        }

    fun achievementStats(content: AcademyContent, progress: AcademyProgress): AchievementStats {
        val completedLessons = overallCompleted(content, progress)
        val completedChapters = content.chapters.count { isChapterComplete(it, progress) }
        val perfect = content.lessons.count { lesson ->
            lesson.quiz.isNotEmpty() && (progress.quizBest[lesson.id] ?: -1) >= lesson.quiz.size
        }
        return AchievementStats(completedLessons, completedChapters, perfect)
    }

    /** Rules are stored in the bundled JSON as `metric>=target` (lessons/chapters/perfect). */
    fun evaluateRule(rule: String, stats: AchievementStats): Boolean {
        val m = Regex("^\\s*(lessons|chapters|perfect)\\s*>=\\s*(\\d+)\\s*$").matchEntire(rule) ?: return false
        val value = when (m.groupValues[1]) {
            "lessons" -> stats.lessons
            "chapters" -> stats.chapters
            "perfect" -> stats.perfect
            else -> return false
        }
        return value >= m.groupValues[2].toInt()
    }

    fun unlockedAchievements(content: AcademyContent, progress: AcademyProgress): Set<String> {
        val stats = achievementStats(content, progress)
        return content.achievements.filter { evaluateRule(it.rule, stats) }.map { it.id }.toSet()
    }

    fun prevLesson(content: AcademyContent, lessonId: String): AcademyLesson? {
        val idx = content.lessonIndex[lessonId] ?: return null
        return content.orderedLessons.getOrNull(idx - 1)
    }

    fun nextLesson(content: AcademyContent, lessonId: String): AcademyLesson? {
        val idx = content.lessonIndex[lessonId] ?: return null
        return content.orderedLessons.getOrNull(idx + 1)
    }

    fun matchingItems(codex: AcademyCodex, query: String, category: String, rarity: Int): List<CodexItem> {
        val q = query.trim()
        return codex.items.filter { item ->
            (category.isBlank() || item.category == category) &&
                (rarity == 0 || item.rarity == rarity) &&
                (q.isBlank() || item.name.contains(q, true) || item.nameFa.contains(q) ||
                    item.summary.en.contains(q, true) || item.summary.fa.contains(q) ||
                    item.use.en.contains(q, true) || item.use.fa.contains(q) || item.category.contains(q, true))
        }
    }

    fun matchingGlossary(codex: AcademyCodex, query: String, category: String): List<GlossaryEntry> {
        val q = query.trim()
        return codex.glossary.filter { g ->
            (category.isBlank() || g.category == category) &&
                (q.isBlank() || g.term.contains(q, true) || g.termFa.contains(q) ||
                    g.definition.en.contains(q, true) || g.definition.fa.contains(q) || g.category.contains(q, true))
        }
    }

    fun matchingEnemies(codex: AcademyCodex, query: String, type: String, enemyClass: String): List<CodexEnemy> {
        val q = query.trim()
        return codex.enemies.filter { e ->
            (type.isBlank() || e.type == type) &&
                (enemyClass.isBlank() || e.enemyClass == enemyClass) &&
                (q.isBlank() || e.name.contains(q, true) || e.nameFa.contains(q) ||
                    e.description.en.contains(q, true) || e.description.fa.contains(q) ||
                    e.tip.en.contains(q, true) || e.tip.fa.contains(q) || e.type.contains(q, true))
        }
    }

    fun matchingWorld(codex: AcademyCodex, query: String): List<CodexWorld> {
        val q = query.trim()
        if (q.isBlank()) return codex.world
        return codex.world.filter { w ->
            w.name.en.contains(q, true) || w.name.fa.contains(q) ||
                w.summary.en.contains(q, true) || w.summary.fa.contains(q) ||
                w.body.any { it.en.contains(q, true) || it.fa.contains(q) } ||
                w.kicker.en.contains(q, true) || w.kicker.fa.contains(q)
        }
    }

    fun matchingFactory(codex: AcademyCodex, query: String, category: String): List<CodexFactory> {
        val q = query.trim()
        return codex.factory.filter { f ->
            (category.isBlank() || f.category == category) &&
                (q.isBlank() || f.name.contains(q, true) || f.nameFa.contains(q) ||
                    f.description.en.contains(q, true) || f.description.fa.contains(q) ||
                    f.categoryLabel.en.contains(q, true) || f.categoryLabel.fa.contains(q))
        }
    }

    fun schemeList(section: String): List<String> = when (section) {
        "items" -> listOf("items")
        "glossary" -> listOf("glossary")
        "enemies" -> listOf("enemies")
        "world" -> listOf("world")
        "factory" -> listOf("factory")
        else -> emptyList()
    }
}

// ------------------------------------------------------------------ localization of structured values

fun locLevel(level: String, fa: Boolean): String = if (!fa) level else when (level) {
    "Beginner" -> "مبتدی"
    "Intermediate" -> "متوسط"
    "Advanced" -> "پیشرفته"
    else -> level
}

fun locItemCategory(category: String, fa: Boolean): String = if (!fa) category.replaceFirstChar { it.uppercase() } else when (category) {
    "currency" -> "ارز"
    "material" -> "متریال"
    "resource" -> "منبع طبیعی"
    "permit" -> "مجوز"
    "rare" -> "کمیاب"
    else -> category
}

fun locGlossaryCategory(category: String, fa: Boolean): String = if (!fa) category else when (category) {
    "Basics" -> "مبانی"
    "Factory" -> "کارخانه"
    "Economy" -> "اقتصاد"
    "Gacha" -> "گاچا"
    "Combat" -> "مبارزه"
    "World" -> "جهان"
    "Progression" -> "پیشرفت"
    "Modes" -> "حالت‌ها"
    "Gear" -> "تجهیزات"
    else -> category
}

fun locFactoryCategory(category: String, fa: Boolean): String = if (!fa) category.replaceFirstChar { it.uppercase() } else when (category) {
    "power" -> "نیرو"
    "extraction" -> "استخراج"
    "production" -> "تولید"
    "logistics" -> "لجستیک"
    "defense" -> "دفاع"
    else -> category
}

fun locEnemyClass(enemyClass: String, fa: Boolean): String = if (!fa) enemyClass else when (enemyClass) {
    "Common" -> "معمولی"
    "Advanced" -> "پیشرفته"
    "Elite" -> "نخبه"
    "Boss" -> "باس"
    "Alpha" -> "آلفا"
    else -> enemyClass
}

fun locVerification(status: String, fa: Boolean): String = when (status) {
    "verified" -> if (fa) "تأییدشده" else "Verified"
    "needs_verification" -> if (fa) "نیازمند بررسی" else "Needs verification"
    else -> status
}

fun codexSectionTitle(section: String, fa: Boolean): String = when (section) {
    "items" -> if (fa) "کدکس اقلام" else "Item Codex"
    "glossary" -> if (fa) "واژه‌نامه" else "Glossary"
    "enemies" -> if (fa) "کدکس دشمنان" else "Enemy Codex"
    "world" -> if (fa) "کدکس جهان" else "World Codex"
    "factory" -> if (fa) "کدکس تأسیسات" else "Facility Codex"
    else -> if (fa) "کدکس" else "Codex"
}

fun codexSectionKicker(section: String, fa: Boolean): String = when (section) {
    "items" -> if (fa) "کدکس · اقلام" else "CODEX · ITEMS"
    "glossary" -> if (fa) "کدکس · واژه‌ها" else "CODEX · GLOSSARY"
    "enemies" -> if (fa) "کدکس · دشمنان" else "CODEX · ENEMIES"
    "world" -> if (fa) "کدکس · جهان" else "CODEX · WORLD"
    "factory" -> if (fa) "کدکس · تأسیسات" else "CODEX · FACILITIES"
    else -> if (fa) "کدکس" else "CODEX"
}

fun codexSectionSubtitle(section: String, fa: Boolean): String = when (section) {
    "items" -> if (fa) "ارزها، متریال‌ها، منابع، مجوزها و اقلام کمیاب با کمیابی، کاربرد و منابع."
    else "Currencies, materials, resources, permits and rare items with rarity, uses and sources."
    "glossary" -> if (fa) "اصطلاحات گاچا، مبارزه، کارخانه، اقتصاد و پیشرفت — قابل جست‌وجو به هر دو زبان."
    else "Gacha, combat, factory, economy and progression terms — searchable in English and Persian."
    "enemies" -> if (fa) "خانواده‌ها، رده‌ها و نکات نبرد برای دشمنان و باس‌های تأییدشده."
    else "Verified enemy families, classes and combat tips."
    "world" -> if (fa) "مناطق، سازمان‌ها و پدیده‌های تالوس-II با واقعیت‌های کلیدی."
    else "Regions, factions and phenomena of Talos-II with key facts."
    "factory" -> if (fa) "همهٔ تأسیسات AIC: نیرو، استخراج، تولید، لجستیک و دفاع."
    else "Every AIC facility: power, extraction, production, logistics and defense."
    else -> ""
}

// ------------------------------------------------------------------ JSON parsing

private fun JSONObject.objects(): List<JSONObject> {
    val out = ArrayList<JSONObject>()
    val keys = keys()
    while (keys.hasNext()) {
        val o = optJSONObject(keys.next())
        if (o != null) out.add(o)
    }
    return out
}

private fun JSONArray?.objects(): List<JSONObject> {
    if (this == null) return emptyList()
    val out = ArrayList<JSONObject>()
    for (i in 0 until length()) {
        val o = optJSONObject(i)
        if (o != null) out.add(o)
    }
    return out
}

private fun JSONArray?.strings(): List<String> {
    if (this == null) return emptyList()
    val out = ArrayList<String>()
    for (i in 0 until length()) {
        if (isNull(i)) continue
        val s = optString(i)
        if (s.isNotBlank()) out.add(s)
    }
    return out
}

private fun JSONArray?.ltexts(): List<LText> {
    if (this == null) return emptyList()
    val out = ArrayList<LText>()
    for (i in 0 until length()) {
        when (val v = opt(i)) {
            is JSONObject -> out.add(LText(v.optString("en"), v.optString("fa")))
            is String -> out.add(LText(v, v))
        }
    }
    return out
}

private fun JSONObject.ltext(key: String): LText {
    return when (val v = opt(key)) {
        is JSONObject -> LText(v.optString("en"), v.optString("fa"))
        is String -> LText(v, v)
        else -> LText()
    }
}

private fun parseLink(o: JSONObject): LessonLink = LessonLink(
    kind = o.optString("kind"),
    id = o.optString("id"),
    title = o.ltext("title"),
    sub = if (o.has("sub") && !o.isNull("sub")) o.ltext("sub") else null,
)

private fun parseBlock(o: JSONObject): LessonBlock? = when (o.optString("type")) {
    "p" -> ParagraphBlock(o.ltext("text"))
    "h" -> HeadingBlock(o.ltext("text"))
    "cards" -> CardsBlock(
        title = o.ltext("title"),
        items = o.optJSONArray("items").objects().map {
            CardItem(it.optString("icon"), it.ltext("title"), it.ltext("text"))
        },
    )
    "steps" -> StepsBlock(o.ltext("title"), o.optJSONArray("items").ltexts())
    "tip" -> CalloutBlock(CalloutKind.TIP, o.ltext("text"))
    "warn" -> CalloutBlock(CalloutKind.WARN, o.ltext("text"))
    "example" -> ExampleBlock(
        title = o.ltext("title"),
        text = o.ltext("text"),
        steps = o.optJSONArray("steps").ltexts(),
    )
    "table" -> TableBlock(
        title = o.ltext("title"),
        headers = o.optJSONArray("headers").ltexts(),
        rows = o.optJSONArray("rows")?.let { rows ->
            (0 until rows.length()).map { i -> rows.optJSONArray(i).ltexts() }
        } ?: emptyList(),
    )
    "image" -> ImageBlock(
        path = o.optString("path"),
        title = o.ltext("title"),
        caption = o.ltext("caption"),
        credit = o.optString("credit"),
        assetStatus = o.optString("assetStatus"),
    )
    "terms" -> TermsBlock(o.optJSONArray("ids").strings())
    "links" -> LinksBlock(o.ltext("title"), o.optJSONArray("links").objects().map { parseLink(it) })
    else -> null
}

private fun parseQuiz(o: JSONObject): QuizQuestion = QuizQuestion(
    q = o.ltext("q"),
    options = o.optJSONArray("options").ltexts(),
    answer = o.optInt("answer", 0),
    explain = o.ltext("explain"),
)

private fun parseLesson(o: JSONObject): AcademyLesson = AcademyLesson(
    id = o.optString("id"),
    chapter = o.optString("chapter"),
    order = o.optInt("order", 0),
    level = o.optString("level", "Beginner"),
    minutes = o.optInt("minutes", 0),
    title = o.ltext("title"),
    summary = o.ltext("summary"),
    intro = o.ltext("intro"),
    heroInitials = o.optString("heroInitials", "AC"),
    heroColor = o.optString("heroColor", "#F2A900"),
    heroAsset = o.optString("heroAsset").takeIf { it.isNotBlank() },
    heroCredit = o.ltext("heroCredit"),
    terms = o.optJSONArray("terms").strings(),
    summaryPoints = o.optJSONArray("summaryPoints").ltexts(),
    related = o.optJSONArray("related").strings(),
    links = o.optJSONArray("links").objects().map { parseLink(it) },
    blocks = o.optJSONArray("blocks").objects().mapNotNull { parseBlock(it) },
    quiz = o.optJSONArray("quiz").objects().map { parseQuiz(it) },
    sources = o.optJSONArray("sources").strings(),
    outcomes = o.optJSONArray("outcomes").ltexts(),
    gameVersion = o.optString("gameVersion"),
    contentVersion = o.optString("contentVersion"),
    lastUpdated = o.optString("lastUpdated"),
    verificationStatus = o.optString("verificationStatus", "verified"),
    verified = o.optString("verified"),
)

private fun parseChapter(o: JSONObject): AcademyChapter = AcademyChapter(
    id = o.optString("id"),
    order = o.optInt("order", 0),
    title = o.ltext("title"),
    summary = o.ltext("summary"),
    icon = o.optString("icon", "academy"),
    color = o.optString("color", "#F2A900"),
    outcomes = o.optJSONArray("outcomes").ltexts(),
    lessonIds = o.optJSONArray("lessons").strings(),
    minutes = o.optInt("minutes", 0),
)

private fun parseAchievement(o: JSONObject): Achievement = Achievement(
    id = o.optString("id"),
    title = o.ltext("title"),
    desc = o.ltext("desc"),
    icon = o.optString("icon", "trophy"),
    rule = o.optString("rule"),
)

fun parseAcademyCodex(root: JSONObject): AcademyCodex {
    val metaObj = root.optJSONObject("meta") ?: JSONObject()
    val meta = CodexMeta(
        gameVersion = metaObj.optString("gameVersion"),
        contentVersion = metaObj.optString("contentVersion"),
        lastUpdated = metaObj.optString("lastUpdated"),
        sources = metaObj.optJSONArray("sources").strings(),
        disclaimer = metaObj.ltext("disclaimer"),
    )
    val items = root.optJSONArray("items").objects().map { o ->
        CodexItem(
            id = o.optString("id"),
            name = o.optString("name"),
            nameFa = o.optString("nameFa"),
            category = o.optString("category"),
            rarity = o.optInt("rarity", 1),
            wikiType = o.optString("wikiType"),
            icon = o.optString("icon"),
            assetStatus = o.optString("assetStatus"),
            summary = o.ltext("summary"),
            use = o.ltext("use"),
            relatedLessons = o.optJSONArray("relatedLessons").strings(),
            sourcePage = o.optString("sourcePage"),
            sourceUrl = o.optString("sourceUrl"),
            gameVersion = o.optString("gameVersion"),
            contentVersion = o.optString("contentVersion"),
            lastUpdated = o.optString("lastUpdated"),
            verificationStatus = o.optString("verificationStatus", "verified"),
        )
    }
    val glossary = root.optJSONArray("glossary").objects().map { o ->
        GlossaryEntry(
            id = o.optString("id"),
            term = o.optString("term"),
            termFa = o.optString("termFa"),
            category = o.optString("category"),
            definition = o.ltext("definition"),
            gameVersion = o.optString("gameVersion"),
            lastUpdated = o.optString("lastUpdated"),
            verificationStatus = o.optString("verificationStatus", "verified"),
        )
    }
    val enemies = root.optJSONArray("enemies").objects().map { o ->
        CodexEnemy(
            id = o.optString("id"),
            name = o.optString("name"),
            nameFa = o.optString("nameFa"),
            type = o.optString("type"),
            typeFa = o.optString("typeFa"),
            enemyClass = o.optString("class"),
            classFa = o.optString("classFa"),
            wikiId = o.optString("wikiId"),
            sprite = o.optString("sprite"),
            assetStatus = o.optString("assetStatus"),
            description = o.ltext("description"),
            tip = o.ltext("tip"),
            verificationNote = o.ltext("verificationNote"),
            relatedLessons = o.optJSONArray("relatedLessons").strings(),
            sourcePage = o.optString("sourcePage"),
            sourceUrl = o.optString("sourceUrl"),
            gameVersion = o.optString("gameVersion"),
            contentVersion = o.optString("contentVersion"),
            lastUpdated = o.optString("lastUpdated"),
            verificationStatus = o.optString("verificationStatus", "verified"),
        )
    }
    val world = root.optJSONArray("world").objects().map { o ->
        CodexWorld(
            id = o.optString("id"),
            name = o.ltext("name"),
            kicker = o.ltext("kicker"),
            summary = o.ltext("summary"),
            body = o.optJSONArray("body").ltexts(),
            facts = o.optJSONArray("facts").ltexts(),
            image = o.optString("image"),
            assetStatus = o.optString("assetStatus"),
            relatedLessons = o.optJSONArray("relatedLessons").strings(),
            sourcePage = o.optString("sourcePage"),
            sourceUrl = o.optString("sourceUrl"),
            gameVersion = o.optString("gameVersion"),
            contentVersion = o.optString("contentVersion"),
            lastUpdated = o.optString("lastUpdated"),
            verificationStatus = o.optString("verificationStatus", "verified"),
        )
    }
    val factory = root.optJSONArray("factory").objects().map { o ->
        CodexFactory(
            id = o.optString("id"),
            name = o.optString("name"),
            nameFa = o.optString("nameFa"),
            category = o.optString("category"),
            categoryLabel = o.ltext("categoryLabel"),
            wikiType = o.optString("wikiType"),
            rarity = o.optInt("rarity", 1),
            power = o.optInt("power", 0),
            icon = o.optString("icon"),
            assetStatus = o.optString("assetStatus"),
            description = o.ltext("description"),
            relatedLessons = o.optJSONArray("relatedLessons").strings(),
            sourcePage = o.optString("sourcePage"),
            sourceUrl = o.optString("sourceUrl"),
            gameVersion = o.optString("gameVersion"),
            contentVersion = o.optString("contentVersion"),
            lastUpdated = o.optString("lastUpdated"),
            verificationStatus = o.optString("verificationStatus", "verified"),
        )
    }
    return AcademyCodex(meta, items, glossary, enemies, world, factory)
}

fun parseAcademy(academyJson: JSONObject, codex: AcademyCodex): AcademyContent {
    val metaObj = academyJson.optJSONObject("meta") ?: JSONObject()
    val meta = AcademyMeta(
        title = metaObj.ltext("title"),
        subtitle = metaObj.ltext("subtitle"),
        gameVersion = metaObj.optString("gameVersion"),
        contentVersion = metaObj.optString("contentVersion"),
        lastUpdated = metaObj.optString("lastUpdated"),
        passCorrect = metaObj.optInt("passCorrect", 3),
        chaptersCount = metaObj.optInt("chaptersCount", 0),
        lessonsCount = metaObj.optInt("lessonsCount", 0),
        sources = metaObj.optJSONArray("sources").strings(),
        disclaimer = metaObj.ltext("disclaimer"),
    )
    val achievements = academyJson.optJSONArray("achievements").objects().map { parseAchievement(it) }
    val chapters = academyJson.optJSONArray("chapters").objects().map { parseChapter(it) }
    val lessons = academyJson.optJSONArray("lessons").objects().map { parseLesson(it) }
    return AcademyContent(meta, achievements, chapters, lessons, codex)
}

object AcademyLoader {
    /** Reads the bundled, offline-first JSON files copied by the generated-assets Gradle task. */
    fun load(context: Context): AcademyContent {
        val academyText = context.assets.open("data/academy.json").bufferedReader().use { it.readText() }
        val codexText = context.assets.open("data/academy_codex.json").bufferedReader().use { it.readText() }
        return parseAcademy(JSONObject(academyText), parseAcademyCodex(JSONObject(codexText)))
    }
}
