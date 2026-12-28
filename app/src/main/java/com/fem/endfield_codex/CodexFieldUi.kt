package com.fem.endfield_codex

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val UnknownTypeFilter = "__unknown__"

@Composable
private fun CodexEntriesCount(shown: Int, total: Int, nounEn: String, nounFa: String) {
    val fa = Fa.current
    Text(
        if (fa) "${persianNumber(shown)} از ${persianNumber(total)} $nounFa"
        else "$shown of $total $nounEn",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun CodexBulletRows(items: List<String>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.padding(top = 7.dp).size(6.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                )
                Text(line, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
            }
        }
    }
}

@Composable
private fun CodexNotePanel(label: String, text: String, tint: Color, icon: Int) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = Cut,
        color = tint.copy(alpha = 0.09f),
        border = androidx.compose.foundation.BorderStroke(1.dp, tint.copy(alpha = 0.42f))
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Icon(painterResource(icon), null, Modifier.size(20.dp), tint = tint)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text(text, style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
            }
        }
    }
}

@Composable
private fun CodexRelatedLessons(
    lessons: List<AcademyLesson>,
    content: AcademyContent,
    progress: AcademyProgress,
    onOpenLesson: (String) -> Unit,
    keyPrefix: String,
) {
    if (lessons.isEmpty()) return
    SectionTitle(t("Related lessons", "درس‌های مرتبط"))
    Spacer(Modifier.height(10.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        lessons.forEach { lesson ->
            AcademyLessonRow(
                lesson = lesson,
                content = content,
                progress = progress,
                modifier = Modifier,
                showStage = true
            ) { onOpenLesson(lesson.id) }
        }
    }
}

// ------------------------------------------------------------------ Enemy Codex

@Composable
fun CodexEnemiesScreen(
    codex: AcademyCodex,
    onOpenEnemy: (String) -> Unit,
) {
    val fa = Fa.current
    var query by rememberSaveable { mutableStateOf("") }
    var typeFilter by rememberSaveable { mutableStateOf("") }
    var classFilter by rememberSaveable { mutableStateOf("") }
    val typeOptions = remember(codex) {
        codex.enemies.map { it.type }.distinct().sortedBy { if (it.isBlank()) "zzzz" else it.lowercase() }
    }
    val results = remember(codex, query, typeFilter, classFilter) {
        when (typeFilter) {
            UnknownTypeFilter -> AcademyLogic.matchingEnemies(codex, query, "", classFilter).filter { it.type.isBlank() }
            else -> AcademyLogic.matchingEnemies(codex, query, typeFilter, classFilter)
        }
    }
    Screen {
        item("enemies-header") {
            PageHeader(
                codexSectionKicker("enemies", fa),
                codexSectionTitle("enemies", fa),
                codexSectionSubtitle("enemies", fa)
            )
        }
        item("enemies-search") {
            SearchField(
                value = query,
                onChange = { query = it },
                label = t("Search enemies", "جست‌وجوی دشمنان"),
                placeholder = t("Name, family or tip", "نام، خانواده یا نکته")
            )
        }
        item("enemies-type-chips") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Chip(t("All families", "همهٔ خانواده‌ها"), typeFilter.isEmpty(), { typeFilter = "" })
                }
                items(typeOptions, key = { "etype-${it.ifBlank { "unknown" }}" }) { type ->
                    val label = codex.enemies.firstOrNull { it.type == type }?.displayType(fa)
                        ?: t("Unknown", "نامشخص")
                    val value = if (type.isBlank()) UnknownTypeFilter else type
                    Chip(label, typeFilter == value, { typeFilter = value })
                }
            }
        }
        item("enemies-class-chips") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Chip(t("All classes", "همهٔ رده‌ها"), classFilter.isEmpty(), { classFilter = "" })
                }
                items(codex.enemyClasses, key = { "eclass-$it" }) { cls ->
                    Chip(locEnemyClass(cls, fa), classFilter == cls, { classFilter = cls })
                }
            }
        }
        item("enemies-count") { CodexEntriesCount(results.size, codex.enemies.size, "enemies", "دشمن") }
        if (results.isEmpty()) {
            item("enemies-empty") {
                EmptyState(
                    R.drawable.ic_target,
                    t("No enemies found", "دشمنی پیدا نشد"),
                    t("Try another keyword, family or class.", "کلیدواژه، خانواده یا ردهٔ دیگری را امتحان کنید.")
                )
            }
        } else {
            items(results, key = { "enemy-${it.id}" }) { enemy ->
                CodexEnemyCard(enemy, Modifier.animateItem()) { onOpenEnemy(enemy.id) }
            }
        }
    }
}

@Composable
private fun CodexEnemyCard(enemy: CodexEnemy, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val fa = Fa.current
    val exists = assetExists(enemy.sprite)
    Panel(modifier, onClick = onClick) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(Modifier.size(76.dp)) {
                Art(
                    enemy.sprite,
                    enemy.displayName(fa),
                    Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    shape = CutSmall,
                    initials = enemy.name.take(2)
                )
                if (!exists) {
                    Icon(
                        painterResource(R.drawable.ic_image_off),
                        contentDescription = t("Placeholder image", "جانگهدار تصویر"),
                        modifier = Modifier.align(Alignment.TopStart).padding(4.dp).size(14.dp),
                        tint = Amber
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    enemy.displayName(fa),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tag(enemy.displayType(fa), tint = MaterialTheme.colorScheme.primary)
                    Tag(enemy.displayClass(fa), tint = rarityColor(enemyClassRarity(enemy.enemyClass)))
                }
                Text(
                    enemy.description.t(fa),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp
                )
            }
        }
    }
}

/** Visual hint only: higher enemy classes get warmer accent colours. */
private fun enemyClassRarity(enemyClass: String): Int = when (enemyClass) {
    "Boss" -> 6
    "Alpha" -> 5
    "Elite" -> 4
    "Advanced" -> 3
    "Common" -> 2
    else -> 1
}

@Composable
fun CodexEnemyDetailScreen(
    enemy: CodexEnemy,
    content: AcademyContent,
    progress: AcademyProgress,
    onOpenLesson: (String) -> Unit,
) {
    val fa = Fa.current
    val codex = content.codex
    val classAccent = rarityColor(enemyClassRarity(enemy.enemyClass))
    val related = enemy.relatedLessons.mapNotNull { content.lessonById[it] }
    Screen {
        item("enemy-hero-${enemy.id}") {
            Panel {
                Column {
                    Box(Modifier.fillMaxWidth().height(200.dp)) {
                        Art(
                            enemy.sprite,
                            enemy.displayName(fa),
                            Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                            shape = RectangleShape,
                            initials = enemy.name.take(2)
                        )
                    }
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AcademyTagRow {
                            Tag(enemy.displayType(fa), R.drawable.ic_target, tint = MaterialTheme.colorScheme.primary)
                            Tag(enemy.displayClass(fa), R.drawable.ic_layers, tint = classAccent)
                            VerificationTag(enemy.verificationStatus)
                        }
                        Text(
                            enemy.displayName(fa),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black
                        )
                        val altName = if (fa) enemy.name else enemy.nameFa
                        if (altName.isNotBlank() && altName != enemy.displayName(fa)) {
                            Text(altName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (!enemy.description.isBlank) {
            item("enemy-desc-${enemy.id}") {
                Text(
                    enemy.description.t(fa),
                    Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    lineHeight = 27.sp
                )
            }
        }
        if (!enemy.tip.isBlank) {
            item("enemy-tip-title-${enemy.id}") { SectionTitle(t("Combat tip", "نکتهٔ نبرد")) }
            item("enemy-tip-${enemy.id}") {
                CodexNotePanel(
                    label = t("HOW TO HANDLE IT", "روش مقابله"),
                    text = enemy.tip.t(fa),
                    tint = MaterialTheme.colorScheme.primary,
                    icon = R.drawable.ic_target
                )
            }
        }
        if (!enemy.verificationNote.isBlank) {
            item("enemy-note-${enemy.id}") {
                CodexNotePanel(
                    label = t("VERIFICATION NOTE", "یادداشت بررسی"),
                    text = enemy.verificationNote.t(fa),
                    tint = Amber,
                    icon = R.drawable.ic_info
                )
            }
        }
        if (related.isNotEmpty()) {
            item("enemy-related-${enemy.id}") {
                CodexRelatedLessons(related, content, progress, onOpenLesson, "enemy-${enemy.id}")
            }
        }
        item("enemy-meta-title-${enemy.id}") { SectionTitle(t("Sources & metadata", "منابع و فراداده")) }
        item("enemy-meta-${enemy.id}") {
            CodexMetaPanel(
                gameVersion = enemy.gameVersion,
                lastUpdated = enemy.lastUpdated,
                verificationStatus = enemy.verificationStatus,
                sourcePage = enemy.sourcePage,
                sourceUrl = enemy.sourceUrl,
                disclaimer = codex.meta.disclaimer.t(fa),
                contentVersion = enemy.contentVersion,
                assetPath = enemy.sprite,
                assetStatus = enemy.assetStatus,
                extraRows = buildList {
                    if (enemy.wikiId.isNotBlank()) add(t("Wiki ID", "شناسهٔ ویکی") to enemy.wikiId)
                }
            )
        }
    }
}

// ------------------------------------------------------------------ World Codex

@Composable
fun CodexWorldScreen(
    codex: AcademyCodex,
    onOpenWorld: (String) -> Unit,
) {
    val fa = Fa.current
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(codex, query) { AcademyLogic.matchingWorld(codex, query) }
    Screen {
        item("world-header") {
            PageHeader(
                codexSectionKicker("world", fa),
                codexSectionTitle("world", fa),
                codexSectionSubtitle("world", fa)
            )
        }
        item("world-search") {
            SearchField(
                value = query,
                onChange = { query = it },
                label = t("Search world entries", "جست‌وجوی مدخل‌های جهان"),
                placeholder = t("Region, faction or phenomenon", "منطقه، سازمان یا پدیده")
            )
        }
        item("world-count") { CodexEntriesCount(results.size, codex.world.size, "entries", "مدخل") }
        if (results.isEmpty()) {
            item("world-empty") {
                EmptyState(
                    R.drawable.ic_map,
                    t("No world entries found", "مدخلی پیدا نشد"),
                    t("Try another keyword.", "کلیدواژهٔ دیگری را امتحان کنید.")
                )
            }
        } else {
            items(results, key = { "world-${it.id}" }) { entry ->
                CodexWorldCard(entry, Modifier.animateItem()) { onOpenWorld(entry.id) }
            }
        }
    }
}

@Composable
private fun CodexWorldCard(entry: CodexWorld, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val fa = Fa.current
    Panel(modifier, onClick = onClick) {
        Column {
            Box(Modifier.fillMaxWidth().height(132.dp)) {
                Art(
                    entry.image,
                    entry.name.t(fa),
                    Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    shape = RectangleShape,
                    initials = entry.name.en.take(2)
                )
            }
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    entry.kicker.t(fa),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
                Text(
                    entry.name.t(fa),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    entry.summary.t(fa),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

@Composable
fun CodexWorldDetailScreen(
    entry: CodexWorld,
    content: AcademyContent,
    progress: AcademyProgress,
    onOpenLesson: (String) -> Unit,
) {
    val fa = Fa.current
    val codex = content.codex
    val related = entry.relatedLessons.mapNotNull { content.lessonById[it] }
    Screen {
        item("world-hero-${entry.id}") {
            Panel {
                Column {
                    Box(Modifier.fillMaxWidth().height(200.dp)) {
                        Art(
                            entry.image,
                            entry.name.t(fa),
                            Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            shape = RectangleShape,
                            initials = entry.name.en.take(2)
                        )
                    }
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AcademyTagRow {
                            Tag(entry.kicker.t(fa), R.drawable.ic_map, tint = MaterialTheme.colorScheme.primary)
                            VerificationTag(entry.verificationStatus)
                        }
                        Text(
                            entry.name.t(fa),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            entry.summary.t(fa),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 24.sp
                        )
                    }
                }
            }
        }
        entry.body.forEachIndexed { index, paragraph ->
            item("world-body-${entry.id}-$index") {
                Text(
                    paragraph.t(fa),
                    Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    lineHeight = 27.sp
                )
            }
        }
        if (entry.facts.isNotEmpty()) {
            item("world-facts-title-${entry.id}") { SectionTitle(t("Key facts", "واقعیت‌های کلیدی")) }
            item("world-facts-${entry.id}") {
                Panel {
                    CodexBulletRows(entry.facts.map { it.t(fa) }, Modifier.padding(16.dp))
                }
            }
        }
        if (related.isNotEmpty()) {
            item("world-related-${entry.id}") {
                CodexRelatedLessons(related, content, progress, onOpenLesson, "world-${entry.id}")
            }
        }
        item("world-meta-title-${entry.id}") { SectionTitle(t("Sources & metadata", "منابع و فراداده")) }
        item("world-meta-${entry.id}") {
            CodexMetaPanel(
                gameVersion = entry.gameVersion,
                lastUpdated = entry.lastUpdated,
                verificationStatus = entry.verificationStatus,
                sourcePage = entry.sourcePage,
                sourceUrl = entry.sourceUrl,
                disclaimer = codex.meta.disclaimer.t(fa),
                contentVersion = entry.contentVersion,
                assetPath = entry.image,
                assetStatus = entry.assetStatus,
            )
        }
    }
}

// ------------------------------------------------------------------ Facility Codex

@Composable
fun CodexFactoryScreen(
    codex: AcademyCodex,
    onOpenFactory: (String) -> Unit,
) {
    val fa = Fa.current
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    val results = remember(codex, query, category) {
        AcademyLogic.matchingFactory(codex, query, category)
    }
    Screen {
        item("factory-header") {
            PageHeader(
                codexSectionKicker("factory", fa),
                codexSectionTitle("factory", fa),
                codexSectionSubtitle("factory", fa)
            )
        }
        item("factory-search") {
            SearchField(
                value = query,
                onChange = { query = it },
                label = t("Search facilities", "جست‌وجوی تأسیسات"),
                placeholder = t("Name, category or purpose", "نام، دسته یا کارکرد")
            )
        }
        item("factory-chips") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Chip(t("All categories", "همهٔ دسته‌ها"), category.isEmpty(), { category = "" })
                }
                items(codex.factoryCategories, key = { "fcat-$it" }) { cat ->
                    Chip(locFactoryCategory(cat, fa), category == cat, { category = cat })
                }
            }
        }
        item("factory-count") { CodexEntriesCount(results.size, codex.factory.size, "facilities", "تأسیسات") }
        if (results.isEmpty()) {
            item("factory-empty") {
                EmptyState(
                    R.drawable.ic_factory,
                    t("No facilities found", "تأسیسی پیدا نشد"),
                    t("Try another keyword or category.", "کلیدواژه یا دستهٔ دیگری را امتحان کنید.")
                )
            }
        } else {
            items(results, key = { "facility-${it.id}" }) { facility ->
                CodexFactoryCard(facility, Modifier.animateItem()) { onOpenFactory(facility.id) }
            }
        }
    }
}

@Composable
private fun CodexFactoryCard(facility: CodexFactory, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val fa = Fa.current
    val accent = MaterialTheme.colorScheme.primary
    Panel(modifier, onClick = onClick) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Art(
                facility.icon,
                facility.displayName(fa),
                Modifier.size(68.dp),
                contentScale = ContentScale.Fit,
                shape = CutSmall,
                initials = facility.name.take(2)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    facility.displayName(fa),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Tag(facility.categoryLabel.t(fa).ifBlank { locFactoryCategory(facility.category, fa) }, tint = accent)
                    if (facility.rarity > 0) {
                        RarityStars(facility.rarity, tint = rarityColor(facility.rarity), iconSize = 11.dp, spacing = 1.dp)
                    }
                    if (facility.power > 0) {
                        Text(
                            if (fa) "توان ${persianNumber(facility.power)}" else "Power ${facility.power}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    facility.description.t(fa),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp
                )
            }
        }
    }
}

@Composable
fun CodexFactoryDetailScreen(
    facility: CodexFactory,
    content: AcademyContent,
    progress: AcademyProgress,
    onOpenLesson: (String) -> Unit,
) {
    val fa = Fa.current
    val codex = content.codex
    val accent = MaterialTheme.colorScheme.primary
    val related = facility.relatedLessons.mapNotNull { content.lessonById[it] }
    Screen {
        item("facility-hero-${facility.id}") {
            Panel {
                Column {
                    Box(Modifier.fillMaxWidth().height(190.dp)) {
                        Art(
                            facility.icon,
                            facility.displayName(fa),
                            Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                            shape = RectangleShape,
                            initials = facility.name.take(2)
                        )
                    }
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AcademyTagRow {
                            Tag(
                                facility.categoryLabel.t(fa).ifBlank { locFactoryCategory(facility.category, fa) },
                                R.drawable.ic_factory,
                                tint = accent
                            )
                            if (facility.rarity > 0) {
                                Tag(
                                    if (fa) "${persianNumber(facility.rarity)} ستاره" else "${facility.rarity}-star",
                                    R.drawable.ic_rarity_star,
                                    tint = rarityColor(facility.rarity)
                                )
                            }
                            if (facility.power > 0) {
                                Tag(
                                    if (fa) "توان ${persianNumber(facility.power)}" else "Power ${facility.power}",
                                    R.drawable.ic_sparkles,
                                    tint = accent
                                )
                            }
                            VerificationTag(facility.verificationStatus)
                        }
                        Text(
                            facility.displayName(fa),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black
                        )
                        val altName = if (fa) facility.name else facility.nameFa
                        if (altName.isNotBlank() && altName != facility.displayName(fa)) {
                            Text(altName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (!facility.description.isBlank) {
            item("facility-desc-title-${facility.id}") { SectionTitle(t("Overview", "معرفی")) }
            item("facility-desc-${facility.id}") {
                Panel {
                    Text(
                        facility.description.t(fa),
                        Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 24.sp
                    )
                }
            }
        }
        if (related.isNotEmpty()) {
            item("facility-related-${facility.id}") {
                CodexRelatedLessons(related, content, progress, onOpenLesson, "facility-${facility.id}")
            }
        }
        item("facility-meta-title-${facility.id}") { SectionTitle(t("Sources & metadata", "منابع و فراداده")) }
        item("facility-meta-${facility.id}") {
            CodexMetaPanel(
                gameVersion = facility.gameVersion,
                lastUpdated = facility.lastUpdated,
                verificationStatus = facility.verificationStatus,
                sourcePage = facility.sourcePage,
                sourceUrl = facility.sourceUrl,
                disclaimer = codex.meta.disclaimer.t(fa),
                contentVersion = facility.contentVersion,
                assetPath = facility.icon,
                assetStatus = facility.assetStatus,
                extraRows = buildList {
                    if (facility.wikiType.isNotBlank()) add(t("Wiki type", "نوع ویکی") to facility.wikiType)
                    if (facility.rarity > 0) {
                        add(
                            t("Rarity", "کمیابی") to if (fa) "${persianNumber(facility.rarity)} ستاره" else "${facility.rarity}-star"
                        )
                    }
                    if (facility.power > 0) {
                        add(t("Power", "توان") to if (fa) persianNumber(facility.power) else facility.power.toString())
                    }
                }
            )
        }
    }
}
