package com.fem.endfield_codex

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ------------------------------------------------------------------ lesson screen

@Composable
fun LessonScreen(
    lessonId: String,
    content: AcademyContent,
    progress: AcademyProgress,
    onOpenLesson: (String) -> Unit,
    onOpenTerm: (String) -> Unit,
    onLessonLink: (LessonLink) -> Unit,
    onMarkComplete: (String) -> Unit,
    onRecordQuiz: (String, Int) -> Unit,
    onVisited: (String) -> Unit,
) {
    val fa = Fa.current
    val lesson = content.lessonById[lessonId]
    if (lesson == null) {
        Screen {
            item("lesson-missing") {
                EmptyState(
                    R.drawable.ic_book_open,
                    t("Lesson not found", "درس پیدا نشد"),
                    t("Go back and choose a lesson from the Academy.", "بازگردید و درسی از آکادمی انتخاب کنید.")
                )
            }
        }
        return
    }
    LaunchedEffect(lesson.id) { onVisited(lesson.id) }
    val chapter = content.chapterById[lesson.chapter]
    val completed = progress.isCompleted(lesson.id)
    val bestScore = progress.bestScore(lesson.id)
    val prev = AcademyLogic.prevLesson(content, lesson.id)
    val next = AcademyLogic.nextLesson(content, lesson.id)
    val related = lesson.related.mapNotNull { content.lessonById[it] }

    Screen {
        item("lesson-hero-${lesson.id}") { LessonHero(lesson, chapter, completed) }
        if (!lesson.intro.isBlank) {
            item("lesson-intro-${lesson.id}") {
                Text(
                    lesson.intro.t(fa),
                    Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    lineHeight = 27.sp
                )
            }
        }
        if (lesson.outcomes.isNotEmpty()) {
            item("lesson-outcomes-title-${lesson.id}") { SectionTitle(t("What you'll learn", "چه می‌آموزید")) }
            item("lesson-outcomes-${lesson.id}") {
                Panel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        lesson.outcomes.forEach { outcome ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                Icon(
                                    painterResource(R.drawable.ic_circle_check),
                                    null,
                                    Modifier.padding(top = 2.dp).size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(outcome.t(fa), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
                            }
                        }
                    }
                }
            }
        }
        itemsIndexed(lesson.blocks, key = { index, _ -> "lesson-block-${lesson.id}-$index" }) { _, block ->
            LessonBlockView(block, content.codex, onOpenTerm, onLessonLink)
        }
        if (lesson.summaryPoints.isNotEmpty()) {
            item("lesson-summary-title-${lesson.id}") { SectionTitle(t("Key takeaways", "چکیدهٔ درس")) }
            item("lesson-summary-${lesson.id}") {
                Panel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        lesson.summaryPoints.forEach { point ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                Box(
                                    Modifier.padding(top = 7.dp).size(6.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                                )
                                Text(point.t(fa), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
                            }
                        }
                    }
                }
            }
        }
        item("lesson-quiz-${lesson.id}") {
            key(lesson.id) {
                LessonQuiz(
                    lesson = lesson,
                    passCorrect = content.meta.passCorrect,
                    bestScore = bestScore,
                    completed = completed,
                    onRecordQuiz = { score -> onRecordQuiz(lesson.id, score) },
                    onMarkComplete = { onMarkComplete(lesson.id) },
                )
            }
        }
        item("lesson-nav-${lesson.id}") { LessonPrevNext(prev, next, onOpenLesson) }
        if (related.isNotEmpty()) {
            item("lesson-related-title-${lesson.id}") { SectionTitle(t("Related lessons", "درس‌های مرتبط")) }
            items(related, key = { "related-${lesson.id}-${it.id}" }) { rel ->
                AcademyLessonRow(rel, content, progress, Modifier.animateItem(), showStage = true) { onOpenLesson(rel.id) }
            }
        }
        item("lesson-meta-title-${lesson.id}") { SectionTitle(t("Sources & review", "منابع و بازبینی")) }
        item("lesson-meta-${lesson.id}") { LessonMetaPanel(lesson, content.meta) }
    }
}

/** Topical lesson artwork only: operator/character portraits never belong in Academy lessons. */
internal fun AcademyLesson.heroImageAsset(): String? =
    heroAsset?.takeIf { it.isNotBlank() && !it.startsWith("operators/") }

@Composable
private fun LessonHero(lesson: AcademyLesson, chapter: AcademyChapter?, completed: Boolean) {
    val fa = Fa.current
    val heroAsset = lesson.heroImageAsset()
    Panel {
        Column {
            if (heroAsset != null) {
                Box(Modifier.fillMaxWidth().height(190.dp)) {
                    Art(
                        heroAsset,
                        lesson.title.t(fa),
                        Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                        shape = RectangleShape,
                        initials = lesson.heroInitials.ifBlank { "AC" }
                    )
                }
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AcademyTagRow {
                    if (chapter != null) Tag(chapter.title.t(fa), R.drawable.ic_map)
                    Tag(locLevel(lesson.level, fa), R.drawable.ic_layers)
                    Tag(
                        if (fa) "${persianNumber(lesson.minutes)} دقیقه" else "${lesson.minutes} min",
                        R.drawable.ic_clock
                    )
                    VerificationTag(lesson.verificationStatus)
                    if (completed) Tag(t("Completed", "تکمیل‌شده"), R.drawable.ic_circle_check, tint = AcademyGreen)
                }
                Text(
                    lesson.title.t(fa),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black
                )
                Text(
                    lesson.summary.t(fa),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 23.sp
                )
            }
        }
    }
}

// ------------------------------------------------------------------ block renderer

@Composable
internal fun LessonBlockView(
    block: LessonBlock,
    codex: AcademyCodex,
    onOpenTerm: (String) -> Unit,
    onOpenLink: (LessonLink) -> Unit,
) {
    when (block) {
        is ParagraphBlock -> {
            val fa = Fa.current
            Text(
                block.text.t(fa),
                Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodyLarge,
                lineHeight = 27.sp
            )
        }
        is HeadingBlock -> {
            val fa = Fa.current
            Box(Modifier.padding(top = 4.dp)) { SectionTitle(block.text.t(fa)) }
        }
        is CardsBlock -> CardsBlockView(block)
        is StepsBlock -> StepsBlockView(block)
        is CalloutBlock -> CalloutBlockView(block)
        is ExampleBlock -> ExampleBlockView(block)
        is TableBlock -> TableBlockView(block)
        is ImageBlock -> ImageBlockView(block)
        is TermsBlock -> TermsBlockView(block.ids, codex, onOpenTerm)
        is LinksBlock -> LinksBlockView(block, onOpenLink)
    }
}

@Composable
private fun CardsBlockView(block: CardsBlock) {
    val fa = Fa.current
    Panel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!block.title.isBlank) BlockTitle(block.title.t(fa))
            block.items.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier.size(36.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), CutSmall),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painterResource(academyIcon(item.icon)),
                            null,
                            Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.title.t(fa), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(item.text.t(fa), style = MaterialTheme.typography.bodyMedium, lineHeight = 22.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepsBlockView(block: StepsBlock) {
    val fa = Fa.current
    Panel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!block.title.isBlank) BlockTitle(block.title.t(fa))
            block.items.forEachIndexed { index, step ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier.size(26.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), CutSmall),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (fa) persianNumber(index + 1) else (index + 1).toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(step.t(fa), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, lineHeight = 22.sp)
                }
            }
        }
    }
}

@Composable
private fun CalloutBlockView(block: CalloutBlock) {
    val fa = Fa.current
    val warn = block.kind == CalloutKind.WARN
    val tint = if (warn) Color(0xFFE5483A) else MaterialTheme.colorScheme.primary
    val label = if (warn) t("WARNING", "هشدار") else t("TIP", "نکته")
    val icon = if (warn) R.drawable.ic_alert else R.drawable.ic_info
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = Cut,
        color = tint.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.42f))
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Icon(painterResource(icon), null, Modifier.size(22.dp), tint = tint)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text(block.text.t(fa), style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
            }
        }
    }
}

@Composable
private fun ExampleBlockView(block: ExampleBlock) {
    val fa = Fa.current
    Panel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!block.title.isBlank) BlockTitle(block.title.t(fa))
            if (!block.text.isBlank) {
                Text(block.text.t(fa), style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
            }
            block.steps.forEach { step ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Icon(
                        painterResource(R.drawable.ic_circle_check),
                        null,
                        Modifier.padding(top = 2.dp).size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(step.t(fa), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp)
                }
            }
        }
    }
}

@Composable
private fun TableBlockView(block: TableBlock) {
    val fa = Fa.current
    val columns = maxOf(block.headers.size, block.rows.maxOfOrNull { it.size } ?: 0)
    Panel {
        Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!block.title.isBlank) {
                Box(Modifier.padding(horizontal = 16.dp)) { BlockTitle(block.title.t(fa)) }
            }
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                Row(Modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
                    for (i in 0 until columns) {
                        AcademyTableCell(block.headers.getOrNull(i)?.t(fa).orEmpty(), header = true)
                    }
                }
                block.rows.forEachIndexed { rowIndex, row ->
                    Row(
                        Modifier.background(
                            if (rowIndex % 2 == 0) Color.Transparent
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        for (i in 0 until columns) {
                            AcademyTableCell(row.getOrNull(i)?.t(fa).orEmpty(), bold = i == 0)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AcademyTableCell(text: String, header: Boolean = false, bold: Boolean = false) {
    Text(
        text,
        Modifier.width(168.dp).padding(horizontal = 12.dp, vertical = 10.dp),
        style = if (header) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
        fontWeight = if (header || bold) FontWeight.Bold else FontWeight.Normal,
        color = if (header) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        lineHeight = if (header) 16.sp else 20.sp
    )
}

@Composable
private fun ImageBlockView(block: ImageBlock) {
    val fa = Fa.current
    val exists = assetExists(block.path)
    Panel {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Art(
                block.path,
                block.title.t(fa),
                Modifier.fillMaxWidth().height(200.dp),
                contentScale = ContentScale.Fit,
                shape = CutSmall
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    block.title.t(fa),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Tag(
                    when {
                        exists -> t("Bundled image", "تصویر بسته‌بندی‌شده")
                        BuildConfig.BUNDLED_ASSETS -> t("Placeholder shown", "جانگهدار نمایش داده می‌شود")
                        else -> t("Placeholder — not bundled", "جانگهدار — بسته‌بندی نشده")
                    },
                    icon = if (exists) R.drawable.ic_image else R.drawable.ic_image_off,
                    tint = if (exists) AcademyGreen else Amber
                )
            }
            if (!block.caption.isBlank) {
                Text(
                    block.caption.t(fa),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )
            }
            if (block.credit.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                    Icon(
                        painterResource(R.drawable.ic_info),
                        null,
                        Modifier.padding(top = 1.dp).size(13.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        block.credit,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun TermsBlockView(ids: List<String>, codex: AcademyCodex, onOpenTerm: (String) -> Unit) {
    val fa = Fa.current
    val terms = ids.mapNotNull { codex.glossaryById[it] }
    if (terms.isEmpty()) return
    Panel {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BlockTitle(t("Key terms", "اصطلاحات کلیدی"))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                terms.forEach { term ->
                    Chip(term.displayTerm(fa), false, { onOpenTerm(term.id) })
                }
            }
            Text(
                t("Tap a term to open its glossary entry.", "برای دیدن تعریف، روی اصطلاح بزنید."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LinksBlockView(block: LinksBlock, onOpenLink: (LessonLink) -> Unit) {
    val fa = Fa.current
    if (block.links.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!block.title.isBlank) SectionTitle(block.title.t(fa))
        block.links.forEach { link ->
            LessonLinkRow(link) { onOpenLink(link) }
        }
    }
}

@Composable
internal fun LessonLinkRow(link: LessonLink, iconRes: Int? = null, onClick: () -> Unit) {
    val fa = Fa.current
    Panel(onClick = onClick) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(36.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), CutSmall),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(iconRes ?: academyIcon(linkIconName(link.kind, link.id))),
                    null,
                    Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    link.title.t(fa),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = link.sub?.t(fa).orEmpty()
                if (sub.isNotBlank()) {
                    Text(
                        sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                painterResource(forwardChevronIcon()),
                null,
                Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ------------------------------------------------------------------ quiz

@Composable
private fun LessonQuiz(
    lesson: AcademyLesson,
    passCorrect: Int,
    bestScore: Int?,
    completed: Boolean,
    onRecordQuiz: (Int) -> Unit,
    onMarkComplete: () -> Unit,
) {
    val fa = Fa.current
    val quiz = lesson.quiz
    if (quiz.isEmpty()) return
    val required = minOf(passCorrect, quiz.size).coerceAtLeast(1)
    var answers by remember(lesson.id) { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var submitted by remember(lesson.id) { mutableStateOf(false) }
    var lastScore by remember(lesson.id) { mutableStateOf<Int?>(null) }
    val bestPassed = (bestScore ?: 0) >= required
    val passedNow = submitted && (lastScore ?: 0) >= required
    val unlocked = completed || bestPassed || passedNow
    val allAnswered = quiz.indices.all { answers.containsKey(it) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle(t("Knowledge check", "آزمون درس"))
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                painterResource(R.drawable.ic_quiz),
                null,
                Modifier.padding(top = 2.dp).size(20.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                t(
                    "Answer all questions, then check your answers. Explanations appear after you submit. You can retry as often as you like; your best score is kept.",
                    "به همهٔ پرسش‌ها پاسخ دهید و سپس پاسخ‌ها را بررسی کنید. توضیح‌ها پس از ثبت نمایش داده می‌شوند. هر چند بار که بخواهید می‌توانید دوباره تلاش کنید؛ بهترین نتیجه نگه داشته می‌شود."
                ),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 21.sp
            )
        }
        if (bestScore != null) {
            Text(
                if (fa) "بهترین نتیجهٔ شما: ${persianNumber(bestScore)} از ${persianNumber(quiz.size)}"
                else "Your best score: $bestScore / ${quiz.size}",
                style = MaterialTheme.typography.labelMedium,
                color = if (bestPassed) AcademyGreen else MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
        quiz.forEachIndexed { qi, question ->
            QuizQuestionCard(
                number = qi + 1,
                question = question,
                selected = answers[qi],
                submitted = submitted,
                onSelect = { option ->
                    if (!submitted) answers = answers + (qi to option)
                }
            )
        }
        if (submitted) {
            val score = lastScore ?: 0
            val passed = score >= required
            Panel {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            painterResource(if (passed) R.drawable.ic_award else R.drawable.ic_alert),
                            null,
                            Modifier.size(20.dp),
                            tint = if (passed) AcademyGreen else MaterialTheme.colorScheme.error
                        )
                        Text(
                            if (passed) {
                                if (fa) "قبول شدید — ${persianNumber(score)} از ${persianNumber(quiz.size)}"
                                else "Passed — $score / ${quiz.size}"
                            } else {
                                if (fa) "هنوز نه — ${persianNumber(score)} از ${persianNumber(quiz.size)}"
                                else "Not yet — $score / ${quiz.size}"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (passed) AcademyGreen else MaterialTheme.colorScheme.error
                        )
                    }
                    Text(
                        if (passed) {
                            if (fa) "پاسخ‌های درست کافی بود. اگر آماده‌اید درس را تکمیل‌شده علامت بزنید."
                            else "You answered enough correctly. Mark the lesson as completed when you are ready."
                        } else {
                            if (fa) "برای قبولی به حداقل ${persianNumber(required)} پاسخ درست از ${persianNumber(quiz.size)} نیاز دارید. توضیح‌های بالا را مرور کنید و دوباره تلاش کنید."
                            else "You need at least $required of ${quiz.size} correct. Review the explanations above and try again."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                }
            }
        }
        if (completed) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(R.drawable.ic_circle_check), null, Modifier.size(20.dp), tint = AcademyGreen)
                Text(
                    t("This lesson is completed.", "این درس تکمیل شده است."),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = AcademyGreen
                )
            }
        } else if (unlocked) {
            Button(
                onClick = onMarkComplete,
                shape = CutSmall,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(t("Mark as Completed", "علامت‌زدن به‌عنوان تکمیل‌شده"))
            }
            if (!submitted) {
                Text(
                    t(
                        "You already passed this quiz. Mark the lesson complete, or retake the quiz below to improve your best score.",
                        "شما قبلاً در این آزمون قبول شده‌اید. درس را تکمیل‌شده علامت بزنید یا برای بهتر کردن بهترین نتیجه، آزمون را دوباره بدهید."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )
            }
        } else if (!submitted) {
            Text(
                if (fa) "برای باز شدن «تکمیل شد» حداقل ${persianNumber(required)} پاسخ درست از ${persianNumber(quiz.size)} لازم است."
                else "Pass with at least $required of ${quiz.size} correct to unlock Mark as Completed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (!submitted) {
                Button(
                    onClick = {
                        val score = quiz.indices.count { answers[it] == quiz[it].answer }
                        lastScore = score
                        submitted = true
                        onRecordQuiz(score)
                    },
                    enabled = allAnswered,
                    shape = CutSmall,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(painterResource(R.drawable.ic_quiz), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(t("Check answers", "بررسی پاسخ‌ها"))
                }
            } else {
                OutlinedButton(
                    onClick = {
                        answers = emptyMap()
                        submitted = false
                        lastScore = null
                    },
                    shape = CutSmall,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(painterResource(R.drawable.ic_refresh), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(t("Try again", "تلاش دوباره"))
                }
            }
        }
    }
}

@Composable
private fun QuizQuestionCard(
    number: Int,
    question: QuizQuestion,
    selected: Int?,
    submitted: Boolean,
    onSelect: (Int) -> Unit,
) {
    val fa = Fa.current
    Panel {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.size(26.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), CutSmall),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (fa) persianNumber(number) else number.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    question.q.t(fa),
                    Modifier.weight(1f).padding(top = 2.dp),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 22.sp
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                question.options.forEachIndexed { optionIndex, option ->
                    QuizOptionRow(
                        text = option.t(fa),
                        selected = selected == optionIndex,
                        correct = submitted && optionIndex == question.answer,
                        wrong = submitted && selected == optionIndex && optionIndex != question.answer,
                        submitted = submitted,
                        onClick = { onSelect(optionIndex) }
                    )
                }
            }
            if (submitted) {
                val isCorrect = selected == question.answer
                val tint = if (isCorrect) AcademyGreen else MaterialTheme.colorScheme.error
                Surface(
                    shape = CutSmall,
                    color = tint.copy(alpha = 0.09f),
                    border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
                ) {
                    Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        Icon(
                            painterResource(if (isCorrect) R.drawable.ic_circle_check else R.drawable.ic_info),
                            null,
                            Modifier.padding(top = 1.dp).size(16.dp),
                            tint = tint
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                if (isCorrect) t("Correct", "درست") else t("Not quite", "نادرست"),
                                style = MaterialTheme.typography.labelSmall,
                                color = tint,
                                fontWeight = FontWeight.Bold
                            )
                            Text(question.explain.t(fa), style = MaterialTheme.typography.bodySmall, lineHeight = 20.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizOptionRow(
    text: String,
    selected: Boolean,
    correct: Boolean,
    wrong: Boolean,
    submitted: Boolean,
    onClick: () -> Unit,
) {
    val tint = when {
        correct -> AcademyGreen
        wrong -> MaterialTheme.colorScheme.error
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val background = when {
        correct -> AcademyGreen.copy(alpha = 0.10f)
        wrong -> MaterialTheme.colorScheme.error.copy(alpha = 0.08f)
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
        else -> Color.Transparent
    }
    Row(
        Modifier.fillMaxWidth().clip(CutSmall).background(background).border(1.dp, tint, CutSmall)
            .clickable(enabled = !submitted) { onClick() }
            .padding(start = 2.dp, end = 10.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = !submitted,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Text(
            text,
            Modifier.weight(1f).padding(vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            lineHeight = 21.sp
        )
        if (correct) {
            Icon(painterResource(R.drawable.ic_circle_check), null, Modifier.size(18.dp), tint = AcademyGreen)
        } else if (wrong) {
            Icon(painterResource(R.drawable.ic_circle_x), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
        }
    }
}

// ------------------------------------------------------------------ prev / next & metadata

@Composable
private fun LessonPrevNext(prev: AcademyLesson?, next: AcademyLesson?, onOpenLesson: (String) -> Unit) {
    val fa = Fa.current
    val prevIcon = if (fa) R.drawable.ic_chevron_right else R.drawable.ic_chevron_left
    val nextIcon = if (fa) R.drawable.ic_chevron_left else R.drawable.ic_chevron_right
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (prev != null) {
            Panel(Modifier.weight(1f).fillMaxHeight(), onClick = { onOpenLesson(prev.id) }) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(painterResource(prevIcon), null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            t("Previous", "درس قبلی"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        prev.title.t(fa),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (next != null) {
            Panel(Modifier.weight(1f).fillMaxHeight(), onClick = { onOpenLesson(next.id) }) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            t("Next", "درس بعدی"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(painterResource(nextIcon), null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        next.title.t(fa),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun LessonMetaPanel(lesson: AcademyLesson, meta: AcademyMeta) {
    val fa = Fa.current
    val verified = lesson.verificationStatus == "verified"
    Panel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MetaRow(
                t("Game version", "نسخهٔ بازی"),
                if (fa) faDigits(lesson.gameVersion) else lesson.gameVersion
            )
            MetaRow(t("Content version", "نسخهٔ محتوا"), lesson.contentVersion)
            MetaRow(
                t("Last updated", "آخرین به‌روزرسانی"),
                if (fa) faDigits(lesson.lastUpdated) else lesson.lastUpdated
            )
            val verifyText = if (lesson.verified.isNotBlank()) {
                locVerification(lesson.verificationStatus, fa) + " · " +
                    (if (fa) faDigits(lesson.verified) else lesson.verified)
            } else {
                locVerification(lesson.verificationStatus, fa)
            }
            MetaRow(
                t("Verification", "وضعیت تأیید"),
                verifyText,
                valueColor = if (verified) AcademyGreen else Amber
            )
            MetaRow(t("Lesson level", "سطح درس"), locLevel(lesson.level, fa))
            val heroAsset = lesson.heroImageAsset()
            if (heroAsset != null && !lesson.heroCredit.isBlank) {
                val heroExists = assetExists(heroAsset)
                MetaRow(
                    t("Hero image credit", "اعتبار تصویر درس"),
                    lesson.heroCredit.t(fa) +
                        if (!heroExists) " · " + t("placeholder shown", "جانگهدار نمایش داده می‌شود") else ""
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                t("Sources", "منابع"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(2.dp))
            lesson.sources.forEach { source ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier.padding(top = 7.dp).size(5.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    )
                    Text(
                        source,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                }
                Spacer(Modifier.height(4.dp))
            }
            if (!meta.disclaimer.isBlank) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    meta.disclaimer.t(fa),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )
            }
        }
    }
}
