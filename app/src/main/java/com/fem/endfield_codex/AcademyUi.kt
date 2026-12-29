package com.fem.endfield_codex

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val AcademyGreen = Color(0xFF4CAF7A)

sealed interface AcademyLoadState {
    data object Loading : AcademyLoadState
    data class Ready(val content: AcademyContent) : AcademyLoadState
    data class Error(val message: String) : AcademyLoadState
}

@Composable
fun rememberAcademyState(): AcademyLoadState {
    val context = androidx.compose.ui.platform.LocalContext.current
    var state by remember { mutableStateOf<AcademyLoadState>(AcademyLoadState.Loading) }
    LaunchedEffect(context) {
        state = withContext(Dispatchers.IO) {
            runCatching { AcademyLoader.load(context.applicationContext) }
                .fold(
                    onSuccess = { AcademyLoadState.Ready(it) },
                    onFailure = { AcademyLoadState.Error(it.message ?: it.javaClass.simpleName) }
                )
        }
    }
    return state
}

@Composable
fun AcademyLoadingPane() {
    Box(Modifier.fillMaxSize().padding(16.dp)) {
        LoadingPanel(t("Loading Academy…", "در حال بارگذاری آکادمی…"))
    }
}

@Composable
fun AcademyErrorPane(message: String) {
    Box(Modifier.fillMaxSize().padding(16.dp)) {
        EmptyState(
            R.drawable.ic_image_off,
            t("Could not load the Academy", "بارگذاری آکادمی ناموفق بود"),
            message
        )
    }
}

/** Renders [content] once the bundled Academy + Codex JSON has loaded, otherwise a loading or error pane. */
@Composable
fun AcademyGate(state: AcademyLoadState, content: @Composable (AcademyContent) -> Unit) {
    when (state) {
        AcademyLoadState.Loading -> AcademyLoadingPane()
        is AcademyLoadState.Error -> AcademyErrorPane(state.message)
        is AcademyLoadState.Ready -> content(state.content)
    }
}

@Composable
fun MissingEntryPane(icon: Int = R.drawable.ic_book_open) {
    Box(Modifier.fillMaxSize().padding(16.dp)) {
        EmptyState(
            icon,
            t("Entry not found", "مدخل پیدا نشد"),
            t("Go back and choose another entry.", "بازگردید و مدخل دیگری انتخاب کنید.")
        )
    }
}

// ------------------------------------------------------------------ visual helpers

internal fun parseAcademyColor(hex: String, fallback: Color = Amber): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

internal fun academyIcon(name: String): Int = when (name) {
    "compass" -> R.drawable.ic_compass
    "package" -> R.drawable.ic_package
    "ticket" -> R.drawable.ic_ticket
    "person" -> R.drawable.ic_person
    "target" -> R.drawable.ic_target
    "layers" -> R.drawable.ic_layers
    "map" -> R.drawable.ic_map
    "factory" -> R.drawable.ic_factory
    "store" -> R.drawable.ic_store
    "award" -> R.drawable.ic_award
    "trophy" -> R.drawable.ic_trophy
    "sparkles" -> R.drawable.ic_sparkles
    "book_marked" -> R.drawable.ic_book_marked
    "book_open" -> R.drawable.ic_book_open
    "route" -> R.drawable.ic_route
    "clock" -> R.drawable.ic_clock
    "alert" -> R.drawable.ic_alert
    "lock" -> R.drawable.ic_lock
    "coins" -> R.drawable.ic_coins
    "clipboard" -> R.drawable.ic_clipboard
    "quiz" -> R.drawable.ic_quiz
    "academy" -> R.drawable.ic_academy
    "info" -> R.drawable.ic_info
    "check" -> R.drawable.ic_check
    "circle_check", "circle" -> R.drawable.ic_circle_check
    "operators" -> R.drawable.ic_operators
    "weapons", "sword" -> R.drawable.ic_weapons
    "license" -> R.drawable.ic_license
    "shield" -> R.drawable.ic_lock
    "leaf" -> R.drawable.ic_package
    "skull" -> R.drawable.ic_target
    "heart" -> R.drawable.ic_sparkles
    "bridge" -> R.drawable.ic_route
    "bolt", "battery", "flame", "snow" -> R.drawable.ic_sparkles
    else -> R.drawable.ic_academy
}

@Composable
internal fun forwardChevronIcon(): Int =
    if (Fa.current) R.drawable.ic_chevron_left else R.drawable.ic_chevron_right

internal fun linkIconName(kind: String, id: String): String = when (kind) {
    "lesson" -> "book_open"
    "op" -> "person"
    "weapon" -> "weapons"
    "entry" -> "book_marked"
    "codex" -> when (id) {
        "items" -> "package"
        "glossary" -> "book_open"
        "enemies" -> "target"
        "world" -> "map"
        "factory" -> "factory"
        else -> "book_open"
    }
    "route" -> when (id) {
        "calc" -> "layers"
        "list" -> "operators"
        "weapons" -> "weapons"
        "timeline" -> "clock"
        "settings/licenses" -> "license"
        "map" -> "map"
        else -> "route"
    }
    "materials" -> "package"
    "currencies" -> "coins"
    "banners", "permits", "banner" -> "ticket"
    "shops" -> "store"
    "glossary" -> "book_open"
    "timeline" -> "clock"
    else -> "route"
}

@Composable
internal fun AcademyProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    height: androidx.compose.ui.unit.Dp = 8.dp,
) {
    val f = fraction.coerceIn(0f, 1f)
    Box(
        modifier.fillMaxWidth().height(height).clip(CutSmall)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (f > 0f) {
            Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(color))
        }
    }
}

@Composable
internal fun BlockTitle(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(4.dp).height(16.dp).background(MaterialTheme.colorScheme.primary, CutSmall))
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun MetaRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            label,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            Modifier.weight(1.5f),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

@Composable
internal fun AcademyTagRow(content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) { content() }
}

@Composable
internal fun VerificationTag(status: String) {
    val verified = status == "verified"
    Tag(
        locVerification(status, Fa.current),
        if (verified) R.drawable.ic_circle_check else R.drawable.ic_alert,
        tint = if (verified) AcademyGreen else Amber
    )
}

@Composable
internal fun StageBadge(order: Int, modifier: Modifier = Modifier) {
    val fa = Fa.current
    Text(
        text = if (fa) "مرحلهٔ ${persianNumber(order)}" else "STAGE ${order.toString().padStart(2, '0')}",
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        letterSpacing = if (fa) 0.sp else 1.4.sp
    )
}

// ------------------------------------------------------------------ Guides hub (Academy / Codex / Field Notes)

private data class NoteCategory(val value: String, val en: String, val fa: String)

private val NoteCategories = listOf(
    NoteCategory("", "All", "همه"),
    NoteCategory("Beginner", "Beginner", "مبتدی"),
    NoteCategory("Operator Builds", "Operator Builds", "بیلد اپراتور"),
    NoteCategory("Team Building", "Team Building", "تیم‌سازی"),
    NoteCategory("Combat", "Combat", "مبارزه"),
    NoteCategory("Boss", "Boss", "باس"),
    NoteCategory("Quest", "Quest", "ماموریت"),
    NoteCategory("Tips", "Tips", "نکته‌ها"),
)

@Composable
fun GuidesHub(
    entries: List<Entry>,
    academyState: AcademyLoadState,
    progress: AcademyProgress,
    onOpenLesson: (String) -> Unit,
    onOpenStage: (String) -> Unit,
    onOpenEntry: (String) -> Unit,
    onOpenTerm: (String) -> Unit,
    onOpenCodexSection: (String) -> Unit,
    onOpenRoute: (String) -> Unit,
    onLessonLink: (LessonLink) -> Unit,
) {
    val fa = Fa.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var chip by rememberSaveable { mutableStateOf("all") }
    var noteCategory by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(tab) { listState.scrollToItem(0) }
    LaunchedEffect(chip) { listState.scrollToItem(0) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item("hub-header") {
            PageHeader(
                t("LIBRARY", "کتابخانه"),
                t("Guides", "راهنماها"),
                t(
                    "Academy lessons, the text-offline Codex and short field notes in one library.",
                    "درس‌های آکادمی، کدکس با داده‌های متنی آفلاین و یادداشت‌های کوتاه میدانی در یک کتابخانه."
                )
            )
        }
        item("hub-tabs") {
            Segmented(
                listOf(t("Academy", "آکادمی"), t("Codex", "کدکس"), t("Field Notes", "یادداشت‌ها")),
                tab
            ) { tab = it }
        }
        when (tab) {
            0 -> when (academyState) {
                AcademyLoadState.Loading -> item("academy-loading") {
                    LoadingPanel(t("Loading Academy…", "در حال بارگذاری آکادمی…"))
                }
                is AcademyLoadState.Error -> item("academy-error") {
                    EmptyState(
                        R.drawable.ic_image_off,
                        t("Could not load the Academy", "بارگذاری آکادمی ناموفق بود"),
                        academyState.message
                    )
                }
                is AcademyLoadState.Ready -> {
                    val content = academyState.content
                    if (query.isBlank() && chip == "all") {
                        item("academy-hero") { AcademyHeroPanel(content, progress) }
                        item("academy-continue") { AcademyContinueCard(content, progress, onOpenLesson) }
                    }
                    item("academy-search") {
                        SearchField(
                            value = query,
                            onChange = { query = it },
                            label = t("Search lessons", "جست‌وجوی درس‌ها"),
                            placeholder = t("Name, topic or keyword", "نام، موضوع یا کلیدواژه")
                        )
                    }
                    item("academy-chips") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AcademyChips, key = { it.id }) { c ->
                                Chip(c.label(fa), chip == c.id, { chip = c.id })
                            }
                        }
                    }
                    if (query.isNotBlank()) {
                        val results = AcademyLogic.filterLessons(content, query, chip)
                        item("academy-results-title") {
                            SectionTitle(t("Search results", "نتایج جست‌وجو"))
                        }
                        item("academy-results-count") {
                            Text(
                                if (fa) "${persianNumber(results.size)} درس پیدا شد"
                                else "${results.size} lesson${if (results.size == 1) "" else "s"} found",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (results.isEmpty()) {
                            item("academy-results-empty") {
                                EmptyState(
                                    R.drawable.ic_search,
                                    t("No lessons found", "درسی پیدا نشد"),
                                    t("Try another keyword or category.", "کلیدواژه یا دستهٔ دیگری را امتحان کنید.")
                                )
                            }
                        } else {
                            items(results, key = { "result-${it.id}" }) { lesson ->
                                AcademyLessonRow(
                                    lesson = lesson,
                                    content = content,
                                    progress = progress,
                                    modifier = Modifier.animateItem(),
                                    showStage = true,
                                ) { onOpenLesson(lesson.id) }
                            }
                        }
                    } else if (chip != "all") {
                        val chapters = AcademyLogic.chaptersForChip(content, chip)
                        val chipLessonCount = chapters.sumOf { it.lessonIds.size }
                        item("academy-chip-title") {
                            SectionTitle(t("Stages in this category", "مرحله‌های این دسته"))
                        }
                        item("academy-chip-count") {
                            Text(
                                if (fa) "${persianNumber(chapters.size)} مرحله · ${persianNumber(chipLessonCount)} درس"
                                else "${chapters.size} stage${if (chapters.size == 1) "" else "s"} · $chipLessonCount lessons",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(chapters, key = { "chapter-${it.id}" }) { chapter ->
                            AcademyStageCard(chapter, content, progress, Modifier.animateItem()) {
                                onOpenStage(chapter.id)
                            }
                        }
                    } else {
                        item("academy-path-title") {
                            SectionTitle(t("Learning path", "مسیر یادگیری"))
                        }
                        item("academy-path-count") {
                            Text(
                                if (fa) "10 مرحله · 50 درس — هر مرحله پنج درس دارد."
                                else "10 stages · 50 lessons — five lessons per stage.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(content.orderedChapters, key = { "chapter-${it.id}" }) { chapter ->
                            AcademyStageCard(chapter, content, progress, Modifier.animateItem()) {
                                onOpenStage(chapter.id)
                            }
                        }
                        item("academy-achievements-title") {
                            SectionTitle(t("Achievements", "دستاوردها"))
                        }
                        item("academy-achievements") { AchievementStrip(content, progress) }
                    }
                }
            }
            1 -> when (academyState) {
                AcademyLoadState.Loading -> item("codex-loading") {
                    LoadingPanel(t("Loading Codex…", "در حال بارگذاری کدکس…"))
                }
                is AcademyLoadState.Error -> item("codex-error") {
                    EmptyState(
                        R.drawable.ic_image_off,
                        t("Could not load the Codex", "بارگذاری کدکس ناموفق بود"),
                        academyState.message
                    )
                }
                is AcademyLoadState.Ready -> codexHubItems(academyState.content.codex, onOpenCodexSection, onOpenRoute)
            }
            else -> {
                val guides = entries.filter { it.kind == "guide" }
                item("notes-intro") {
                    Panel {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                t("FIELD NOTES", "یادداشت‌های میدانی"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp
                            )
                            Text(
                                t(
                                    "Short legacy guides kept alongside the Academy for quick reference.",
                                    "راهنماهای کوتاه پیشین که در کنار آکادمی برای مرور سریع نگه داشته شده‌اند."
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                item("notes-chips") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NoteCategories, key = { it.value }) { c ->
                            Chip(c.fa.takeIf { fa } ?: c.en, noteCategory == c.value, { noteCategory = c.value })
                        }
                    }
                }
                val shown = guides.filter { noteCategory.isEmpty() || it.category == noteCategory }
                if (shown.isEmpty()) {
                    item("notes-empty") {
                        EmptyState(
                            R.drawable.ic_guides,
                            t("No field notes in this category.", "یادداشتی در این دسته نیست."),
                            t("Try another category.", "دستهٔ دیگری را امتحان کنید.")
                        )
                    }
                } else {
                    items(shown, key = { "note-${it.id}" }) { entry ->
                        EntryItem(entry, onOpenEntry, Modifier.animateItem())
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Academy home components

@Composable
private fun AcademyHeroPanel(content: AcademyContent, progress: AcademyProgress) {
    val fa = Fa.current
    val done = AcademyLogic.overallCompleted(content, progress)
    val total = content.orderedLessons.size
    val fraction = AcademyLogic.overallFraction(content, progress)
    val unlocked = remember(content, progress) { AcademyLogic.unlockedAchievements(content, progress) }
    val percent = (fraction * 100).toInt()
    Panel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(50.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), CutSmall),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(R.drawable.ic_academy), null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        t("ACADEMY", "آکادمی"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp
                    )
                    Text(
                        content.meta.title.t(fa),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        content.meta.subtitle.t(fa),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (fa) "${persianNumber(done)} از ${persianNumber(total)} درس"
                    else "$done of $total lessons",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (fa) "${persianNumber(percent)}%" else "$percent%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            AcademyProgressBar(fraction)
            AcademyTagRow {
                Tag(
                    if (fa) "${persianNumber(content.chapters.size)} مرحله · ${persianNumber(total)} درس"
                    else "${content.chapters.size} stages · $total lessons"
                )
                Tag(
                    if (fa) "نسخهٔ بازی ${faDigits(content.meta.gameVersion)}" else "Game v${content.meta.gameVersion}"
                )
                Tag(
                    if (fa) "بازبینی ${faDigits(content.meta.lastUpdated)}" else "Reviewed ${content.meta.lastUpdated}"
                )
                Tag(
                    if (fa) "دستاورد ${persianNumber(unlocked.size)} از ${persianNumber(content.achievements.size)}"
                    else "Achievements ${unlocked.size}/${content.achievements.size}",
                    icon = R.drawable.ic_trophy
                )
            }
        }
    }
}

@Composable
private fun AcademyContinueCard(content: AcademyContent, progress: AcademyProgress, onOpenLesson: (String) -> Unit) {
    val fa = Fa.current
    val next = remember(content, progress) { AcademyLogic.continueLesson(content, progress) } ?: return
    val done = AcademyLogic.overallCompleted(content, progress)
    val total = content.orderedLessons.size
    val complete = total > 0 && done >= total
    val chapter = content.chapterById[next.chapter]
    val chapterFraction = chapter?.let { AcademyLogic.chapterFraction(it, progress) } ?: 0f
    val numberInChapter = (chapter?.lessonIds?.indexOf(next.id) ?: 0) + 1
    Panel(onClick = { onOpenLesson(next.id) }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier.size(42.dp).background(
                        (if (complete) AcademyGreen else MaterialTheme.colorScheme.primary).copy(alpha = 0.18f),
                        CutSmall
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(if (complete) R.drawable.ic_trophy else R.drawable.ic_play_circle),
                        null,
                        Modifier.size(24.dp),
                        tint = if (complete) AcademyGreen else MaterialTheme.colorScheme.primary
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        if (complete) t("ACADEMY COMPLETE", "آکادمی کامل شد") else t("CONTINUE LEARNING", "ادامهٔ یادگیری"),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (complete) AcademyGreen else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                    Text(
                        next.title.t(fa),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val detail = if (complete) {
                        t("Review any lesson or retake a quiz.", "هر درس را مرور کنید یا آزمونش را دوباره بدهید.")
                    } else {
                        buildString {
                            if (chapter != null) {
                                append(chapter.title.t(fa)).append(" · ")
                                append(
                                    if (fa) "درس ${persianNumber(numberInChapter)} از ${persianNumber(chapter.lessonIds.size)}"
                                    else "Lesson $numberInChapter of ${chapter.lessonIds.size}"
                                )
                                append(" · ")
                            }
                            append(if (fa) "${persianNumber(next.minutes)} دقیقه" else "${next.minutes} min")
                        }
                    }
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(painterResource(forwardChevronIcon()), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            }
            if (!complete) AcademyProgressBar(chapterFraction)
        }
    }
}

@Composable
private fun AchievementStrip(content: AcademyContent, progress: AcademyProgress) {
    val unlocked = remember(content, progress) { AcademyLogic.unlockedAchievements(content, progress) }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(content.achievements, key = { it.id }) { achievement ->
            AchievementBadge(achievement, achievement.id in unlocked)
        }
    }
}

@Composable
private fun AchievementBadge(achievement: Achievement, unlocked: Boolean) {
    val fa = Fa.current
    val tint = if (unlocked) AcademyGreen else MaterialTheme.colorScheme.onSurfaceVariant
    Panel(Modifier.width(208.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.size(34.dp).background(tint.copy(alpha = 0.14f), CutSmall),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(academyIcon(achievement.icon)), null, Modifier.size(19.dp), tint = tint)
                }
                Text(
                    achievement.title.t(fa),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                achievement.desc.t(fa),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(
                    painterResource(if (unlocked) R.drawable.ic_circle_check else R.drawable.ic_lock),
                    null,
                    Modifier.size(14.dp),
                    tint = tint
                )
                Text(
                    if (unlocked) t("Unlocked", "باز شد") else t("Locked", "قفل"),
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
internal fun AcademyStageCard(
    chapter: AcademyChapter,
    content: AcademyContent,
    progress: AcademyProgress,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val fa = Fa.current
    val accent = parseAcademyColor(chapter.color)
    val done = AcademyLogic.completedInChapter(chapter, progress)
    val total = chapter.lessonIds.size
    val complete = total > 0 && done == total
    Panel(modifier, onClick = onClick) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier.size(52.dp).background(accent.copy(alpha = 0.16f), CutSmall),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(academyIcon(chapter.icon)), null, Modifier.size(28.dp), tint = accent)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StageBadge(chapter.order, Modifier.weight(1f))
                        if (complete) {
                            Icon(
                                painterResource(R.drawable.ic_circle_check),
                                null,
                                Modifier.size(18.dp),
                                tint = AcademyGreen
                            )
                        }
                    }
                    Text(
                        chapter.title.t(fa),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (fa) "${persianNumber(total)} درس · ${persianNumber(chapter.minutes)} دقیقه"
                        else "$total lessons · ${chapter.minutes} min",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                chapter.summary.t(fa),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 22.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AcademyProgressBar(
                    AcademyLogic.chapterFraction(chapter, progress),
                    Modifier.weight(1f),
                    color = if (complete) AcademyGreen else accent
                )
                Text(
                    if (fa) "${persianNumber(done)}/${persianNumber(total)}" else "$done/$total",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (complete) AcademyGreen else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun AcademyLessonRow(
    lesson: AcademyLesson,
    content: AcademyContent,
    progress: AcademyProgress,
    modifier: Modifier = Modifier,
    showStage: Boolean = false,
    number: Int? = null,
    onClick: () -> Unit,
) {
    val fa = Fa.current
    val state = AcademyLogic.lessonState(content, lesson.id, progress)
    val chapter = content.chapterById[lesson.chapter]
    val accent = when (state) {
        LessonState.COMPLETED -> AcademyGreen
        LessonState.UP_NEXT -> MaterialTheme.colorScheme.primary
        LessonState.NOT_STARTED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Panel(modifier, onClick = onClick) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(40.dp).background(accent.copy(alpha = if (state == LessonState.NOT_STARTED) 0.10f else 0.18f), CutSmall),
                contentAlignment = Alignment.Center
            ) {
                when (state) {
                    LessonState.COMPLETED -> Icon(
                        painterResource(R.drawable.ic_circle_check), null, Modifier.size(22.dp), tint = accent
                    )
                    LessonState.UP_NEXT -> Icon(
                        painterResource(R.drawable.ic_play_circle), null, Modifier.size(22.dp), tint = accent
                    )
                    LessonState.NOT_STARTED -> Text(
                        number?.let { if (fa) persianNumber(it) else it.toString() } ?: "•",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    lesson.title.t(fa),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildString {
                    if (showStage && chapter != null) {
                        append(chapter.title.t(fa)).append(" · ")
                    }
                    append(locLevel(lesson.level, fa)).append(" · ")
                    append(if (fa) "${persianNumber(lesson.minutes)} دقیقه" else "${lesson.minutes} min")
                }
                Text(
                    meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            when (state) {
                LessonState.COMPLETED -> Tag(t("Done", "انجام‌شده"), R.drawable.ic_check, tint = AcademyGreen)
                LessonState.UP_NEXT -> Tag(t("Next", "بعدی"), R.drawable.ic_play_circle, tint = accent)
                LessonState.NOT_STARTED -> {}
            }
        }
    }
}

// ------------------------------------------------------------------ Stage screen

@Composable
fun StageScreen(
    chapterId: String,
    content: AcademyContent,
    progress: AcademyProgress,
    onOpenLesson: (String) -> Unit,
) {
    val fa = Fa.current
    val chapter = content.chapterById[chapterId]
    if (chapter == null) {
        Screen {
            item {
                EmptyState(
                    R.drawable.ic_map,
                    t("Stage not found", "مرحله پیدا نشد"),
                    t("Go back and pick a stage from the learning path.", "بازگردید و مرحله‌ای از مسیر یادگیری انتخاب کنید.")
                )
            }
        }
        return
    }
    val accent = parseAcademyColor(chapter.color)
    val done = AcademyLogic.completedInChapter(chapter, progress)
    val total = chapter.lessonIds.size
    val complete = total > 0 && done == total
    Screen {
        item("stage-hero") {
            Panel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            Modifier.size(58.dp).background(accent.copy(alpha = 0.16f), CutSmall),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(painterResource(academyIcon(chapter.icon)), null, Modifier.size(32.dp), tint = accent)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            StageBadge(chapter.order)
                            Text(
                                chapter.title.t(fa),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                    Text(
                        chapter.summary.t(fa),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 26.sp
                    )
                    AcademyTagRow {
                        Tag(
                            if (fa) "${persianNumber(total)} درس" else "$total lessons",
                            R.drawable.ic_book_open,
                            tint = accent
                        )
                        Tag(
                            if (fa) "${persianNumber(chapter.minutes)} دقیقه" else "${chapter.minutes} min",
                            R.drawable.ic_clock
                        )
                        if (complete) Tag(t("Stage complete", "مرحله کامل شد"), R.drawable.ic_circle_check, tint = AcademyGreen)
                    }
                }
            }
        }
        item("stage-progress") {
            Panel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (fa) "${persianNumber(done)} از ${persianNumber(total)} درس تکمیل شده"
                            else "$done of $total lessons completed",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (fa) "${persianNumber((AcademyLogic.chapterFraction(chapter, progress) * 100).toInt())}%"
                            else "${(AcademyLogic.chapterFraction(chapter, progress) * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (complete) AcademyGreen else accent
                        )
                    }
                    AcademyProgressBar(
                        AcademyLogic.chapterFraction(chapter, progress),
                        color = if (complete) AcademyGreen else accent
                    )
                }
            }
        }
        if (chapter.outcomes.isNotEmpty()) {
            item("stage-outcomes-title") { SectionTitle(t("What you'll learn", "چه می‌آموزید")) }
            item("stage-outcomes") {
                Panel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        chapter.outcomes.forEach { outcome ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                Icon(
                                    painterResource(R.drawable.ic_circle_check),
                                    null,
                                    Modifier.padding(top = 2.dp).size(18.dp),
                                    tint = accent
                                )
                                Text(outcome.t(fa), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
                            }
                        }
                    }
                }
            }
        }
        item("stage-lessons-title") { SectionTitle(t("Lessons", "درس‌ها")) }
        itemsIndexed(chapter.lessonIds, key = { _, id -> "stage-lesson-$id" }) { index, lessonId ->
            val lesson = content.lessonById[lessonId] ?: return@itemsIndexed
            AcademyLessonRow(
                lesson = lesson,
                content = content,
                progress = progress,
                modifier = Modifier.animateItem(),
                number = index + 1
            ) { onOpenLesson(lesson.id) }
        }
    }
}
