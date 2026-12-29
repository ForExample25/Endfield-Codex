package com.fem.endfield_codex

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ------------------------------------------------------------------ shared codex helpers

internal fun locAssetStatus(status: String, fa: Boolean): String = when (status) {
    "not_bundled" -> if (BuildConfig.BUNDLED_ASSETS) {
        if (fa) "بسته‌بندی نشده" else "Not bundled"
    } else {
        if (fa) "در نسخهٔ عمومی بسته‌بندی نشده" else "Not bundled in public build"
    }
    "bundled_local" -> if (fa) "تصویر محلی بسته‌بندی‌شده" else "Bundled local asset"
    "missing" -> if (fa) "ناموجود — جانگهدار جایگزین" else "Missing — placeholder shown"
    "needs_verification" -> if (fa) "نیازمند بررسی" else "Needs verification"
    "" -> if (fa) "نامشخص" else "Unknown"
    else -> status
}

/** Shared metadata/source footer used by every Codex detail screen. */
@Composable
internal fun CodexMetaPanel(
    gameVersion: String,
    lastUpdated: String,
    verificationStatus: String,
    sourcePage: String = "",
    sourceUrl: String = "",
    disclaimer: String? = null,
    contentVersion: String? = null,
    assetPath: String? = null,
    assetStatus: String? = null,
    extraRows: List<Pair<String, String>> = emptyList(),
) {
    val fa = Fa.current
    val uriHandler = LocalUriHandler.current
    val verified = verificationStatus == "verified"
    Panel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MetaRow(
                t("Game version", "نسخهٔ بازی"),
                if (fa) faDigits(gameVersion) else gameVersion
            )
            if (!contentVersion.isNullOrBlank()) {
                MetaRow(t("Content version", "نسخهٔ محتوا"), contentVersion)
            }
            MetaRow(
                t("Last updated", "آخرین به‌روزرسانی"),
                if (fa) faDigits(lastUpdated) else lastUpdated
            )
            MetaRow(
                t("Verification", "وضعیت تأیید"),
                locVerification(verificationStatus, fa),
                valueColor = if (verified) AcademyGreen else Amber
            )
            extraRows.forEach { (label, value) -> MetaRow(label, value) }
            if (!assetPath.isNullOrBlank()) {
                MetaRow(t("Asset path", "مسیر فایل"), assetPath)
                val exists = assetExists(assetPath)
                MetaRow(
                    t("Asset status", "وضعیت تصویر"),
                    locAssetStatus(assetStatus.orEmpty(), fa) +
                        if (!exists) " · " + t("placeholder shown", "جانگهدار نمایش داده می‌شود") else "",
                    valueColor = when {
                        exists -> AcademyGreen
                        assetStatus == "not_bundled" -> if (BuildConfig.BUNDLED_ASSETS) Color(0xFFE5483A) else Amber
                        else -> Color(0xFFE5483A)
                    }
                )
            }
            if (sourcePage.isNotBlank() || sourceUrl.isNotBlank()) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                if (sourcePage.isNotBlank()) {
                    MetaRow(t("Source page", "صفحهٔ منبع"), sourcePage)
                }
                if (sourceUrl.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        sourceUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { runCatching { uriHandler.openUri(sourceUrl) } },
                        shape = CutSmall,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(painterResource(R.drawable.ic_open_external), null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(t("Open source page", "بازکردن صفحهٔ منبع"))
                    }
                }
            }
            if (!disclaimer.isNullOrBlank()) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    disclaimer,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

private data class CodexHubSection(
    val id: String,
    val icon: String,
    val count: Int,
)

/** Codex tab content inside the Guides hub (rendered into the hub LazyColumn). */
fun LazyListScope.codexHubItems(
    codex: AcademyCodex,
    onOpenSection: (String) -> Unit,
    onOpenRoute: (String) -> Unit,
) {
    item("codex-intro") {
        val fa = Fa.current
        Panel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    t("CODEX", "کدکس"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp
                )
                Text(
                    t("Offline reference library", "کتابخانهٔ مرجع آفلاین"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black
                )
                Text(
                    if (BuildConfig.BUNDLED_ASSETS) t(
                        "Every entry's text, rarity, category, sources and artwork are stored offline.",
                        "متن، کمیابی، دسته، منابع و تصویر همهٔ مدخل‌ها به‌صورت آفلاین ذخیره شده‌اند."
                    ) else t(
                        "Every entry's text, rarity, category and sources are stored offline. Game artwork is not bundled in this source-only build, so neutral placeholders are shown where an image is unavailable.",
                        "متن، کمیابی، دسته و منابع همهٔ مدخل‌ها به‌صورت آفلاین ذخیره شده‌اند. تصاویر بازی در این نسخهٔ منبع‌محور بسته‌بندی نشده‌اند، بنابراین هرجا تصویری موجود نباشد جانگهدار خنثی نمایش داده می‌شود."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )
                AcademyTagRow {
                    Tag(
                        if (fa) "${persianNumber(codex.items.size)} قلم" else "${codex.items.size} items",
                        R.drawable.ic_package
                    )
                    Tag(
                        if (fa) "${persianNumber(codex.glossary.size)} واژه" else "${codex.glossary.size} terms",
                        R.drawable.ic_book_open
                    )
                    Tag(
                        if (fa) "${persianNumber(codex.enemies.size)} دشمن" else "${codex.enemies.size} enemies",
                        R.drawable.ic_target
                    )
                    Tag(
                        if (fa) "${persianNumber(codex.world.size)} مدخل جهان" else "${codex.world.size} world entries",
                        R.drawable.ic_map
                    )
                    Tag(
                        if (fa) "${persianNumber(codex.factory.size)} تأسیسات" else "${codex.factory.size} facilities",
                        R.drawable.ic_factory
                    )
                }
            }
        }
    }
    val sections = listOf(
        CodexHubSection("items", "package", codex.items.size),
        CodexHubSection("glossary", "book_open", codex.glossary.size),
        CodexHubSection("enemies", "target", codex.enemies.size),
        CodexHubSection("world", "map", codex.world.size),
        CodexHubSection("factory", "factory", codex.factory.size),
    )
    sections.forEach { section ->
        item("codex-section-${section.id}") {
            val fa = Fa.current
            val title = codexSectionTitle(section.id, fa)
            val subtitle = codexSectionSubtitle(section.id, fa)
            Panel(onClick = { onOpenSection(section.id) }) {
                Row(
                    Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        Modifier.size(46.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), CutSmall),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painterResource(academyIcon(section.icon)),
                            null,
                            Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                title,
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Tag(
                                if (fa) persianNumber(section.count) else section.count.toString(),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 19.sp
                        )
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
    }
    item("codex-tools-title") { SectionTitle(t("Companion tools", "ابزارهای همراه")) }
    item("codex-tools") {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickLinkCard(
                t("Material calculator", "ماشین‌حساب متریال"),
                t("Promotion totals", "مجموع ارتقا"),
                R.drawable.ic_layers,
                Modifier.weight(1f).fillMaxHeight()
            ) { onOpenRoute("calc") }
            QuickLinkCard(
                t("Weapons & gear", "سلاح‌ها و تجهیزات"),
                t("Stats & sets", "آمار و ست‌ها"),
                R.drawable.ic_weapons,
                Modifier.weight(1f).fillMaxHeight()
            ) { onOpenRoute("weapons") }
        }
    }
    item("codex-note") {
        val fa = Fa.current
        CodexMetaPanel(
            gameVersion = codex.meta.gameVersion,
            lastUpdated = codex.meta.lastUpdated,
            verificationStatus = "verified",
            contentVersion = codex.meta.contentVersion,
            disclaimer = codex.meta.disclaimer.t(fa),
        )
    }
}

@Composable
private fun CodexCountLine(shown: Int, total: Int) {
    val fa = Fa.current
    Text(
        if (fa) "${persianNumber(shown)} از ${persianNumber(total)} مدخل"
        else "$shown of $total entries",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

// ------------------------------------------------------------------ Item Codex

@Composable
fun CodexItemsScreen(
    codex: AcademyCodex,
    onOpenItem: (String) -> Unit,
) {
    val fa = Fa.current
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var rarity by rememberSaveable { mutableIntStateOf(0) }
    val results = remember(codex, query, category, rarity) {
        AcademyLogic.matchingItems(codex, query, category, rarity)
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 158.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            PageHeader(
                codexSectionKicker("items", fa),
                codexSectionTitle("items", fa),
                codexSectionSubtitle("items", fa)
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            SearchField(
                value = query,
                onChange = { query = it },
                label = t("Search items", "جست‌وجوی اقلام"),
                placeholder = t("Name, category or use", "نام، دسته یا کاربرد")
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Chip(t("All categories", "همهٔ دسته‌ها"), category.isEmpty(), { category = "" })
                }
                items(codex.itemCategories, key = { "cat-$it" }) { cat ->
                    Chip(locItemCategory(cat, fa), category == cat, { category = cat })
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Chip(t("All rarities", "همهٔ کمیابی‌ها"), rarity == 0, { rarity = 0 })
                }
                items(listOf(6, 5, 4, 3, 2, 1), key = { "rar-$it" }) { r ->
                    Chip(rarity == r, { rarity = r }) {
                        RarityLabel(r.toString())
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            CodexCountLine(results.size, codex.items.size)
        }
        if (results.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(
                    R.drawable.ic_package,
                    t("No items match these filters", "قلمی با این فیلترها پیدا نشد"),
                    t("Clear the search or pick another category or rarity.", "جست‌وجو را پاک کنید یا دسته یا کمیابی دیگری برگزینید.")
                )
            }
        } else {
            gridItems(results, key = { "item-${it.id}" }) { item ->
                CodexItemCard(item) { onOpenItem(item.id) }
            }
        }
    }
}

@Composable
private fun CodexItemCard(item: CodexItem, onClick: () -> Unit) {
    val fa = Fa.current
    val accent = rarityColor(item.rarity)
    val exists = assetExists(item.icon)
    Panel(onClick = onClick) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(1.25f)) {
                Art(
                    item.icon,
                    item.displayName(fa),
                    Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    shape = RectangleShape,
                    initials = item.name.take(2)
                )
                if (!exists) {
                    Surface(
                        Modifier.align(Alignment.TopStart).padding(6.dp),
                        shape = CutSmall,
                        color = Amber.copy(alpha = 0.88f)
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_image_off),
                            contentDescription = t("Placeholder image", "جانگهدار تصویر"),
                            modifier = Modifier.padding(5.dp).size(14.dp),
                            tint = Color(0xFF15191E)
                        )
                    }
                }
            }
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    item.displayName(fa),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        locItemCategory(item.category, fa),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    RarityStars(item.rarity, tint = accent, iconSize = 11.dp, spacing = 1.dp)
                }
            }
        }
    }
}

@Composable
fun CodexItemDetailScreen(
    item: CodexItem,
    content: AcademyContent,
    progress: AcademyProgress,
    onOpenLesson: (String) -> Unit,
) {
    val fa = Fa.current
    val codex = content.codex
    val accent = rarityColor(item.rarity)
    val related = item.relatedLessons.mapNotNull { content.lessonById[it] }
    Screen {
        item("item-hero-${item.id}") {
            Panel {
                Column {
                    Box(Modifier.fillMaxWidth().height(210.dp)) {
                        Art(
                            item.icon,
                            item.displayName(fa),
                            Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                            shape = RectangleShape,
                            initials = item.name.take(2)
                        )
                    }
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AcademyTagRow {
                            Tag(locItemCategory(item.category, fa), R.drawable.ic_package, tint = accent)
                            if (item.rarity > 0) {
                                Tag(
                                    if (fa) "${persianNumber(item.rarity)} ستاره" else "${item.rarity}-star",
                                    R.drawable.ic_rarity_star,
                                    tint = accent
                                )
                            }
                            VerificationTag(item.verificationStatus)
                            if (item.wikiType.isNotBlank()) {
                                Tag(item.wikiType, R.drawable.ic_book_open)
                            }
                        }
                        Text(
                            item.displayName(fa),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black
                        )
                        val altName = if (fa) item.name else item.nameFa
                        if (altName.isNotBlank() && altName != item.displayName(fa)) {
                            Text(
                                altName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (item.rarity > 0) {
                            RarityStars(item.rarity, tint = accent, iconSize = 16.dp, spacing = 2.dp)
                        }
                    }
                }
            }
        }
        if (!item.summary.isBlank) {
            item("item-summary-${item.id}") {
                Text(
                    item.summary.t(fa),
                    Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    lineHeight = 27.sp
                )
            }
        }
        if (!item.use.isBlank) {
            item("item-use-title-${item.id}") { SectionTitle(t("How it is used", "کاربرد")) }
            item("item-use-${item.id}") {
                Panel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BlockTitle(item.displayName(fa))
                        Text(item.use.t(fa), style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
                    }
                }
            }
        }
        if (related.isNotEmpty()) {
            item("item-related-title-${item.id}") { SectionTitle(t("Related lessons", "درس‌های مرتبط")) }
            items(related, key = { "item-related-${item.id}-${it.id}" }) { lesson ->
                AcademyLessonRow(
                    lesson = lesson,
                    content = content,
                    progress = progress,
                    modifier = Modifier.animateItem(),
                    showStage = true
                ) { onOpenLesson(lesson.id) }
            }
        }
        item("item-meta-title-${item.id}") { SectionTitle(t("Sources & metadata", "منابع و فراداده")) }
        item("item-meta-${item.id}") {
            CodexMetaPanel(
                gameVersion = item.gameVersion,
                lastUpdated = item.lastUpdated,
                verificationStatus = item.verificationStatus,
                sourcePage = item.sourcePage,
                sourceUrl = item.sourceUrl,
                disclaimer = codex.meta.disclaimer.t(fa),
                contentVersion = item.contentVersion,
                assetPath = item.icon,
                assetStatus = item.assetStatus,
            )
        }
    }
}

// ------------------------------------------------------------------ Glossary

@Composable
fun CodexGlossaryScreen(
    codex: AcademyCodex,
    onOpenTerm: (String) -> Unit,
) {
    val fa = Fa.current
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    val results = remember(codex, query, category) {
        AcademyLogic.matchingGlossary(codex, query, category)
    }
    Screen {
        item("glossary-header") {
            PageHeader(
                codexSectionKicker("glossary", fa),
                codexSectionTitle("glossary", fa),
                codexSectionSubtitle("glossary", fa)
            )
        }
        item("glossary-search") {
            SearchField(
                value = query,
                onChange = { query = it },
                label = t("Search glossary", "جست‌وجوی واژه‌نامه"),
                placeholder = t("Term or definition", "واژه یا تعریف")
            )
        }
        item("glossary-chips") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Chip(t("All", "همه"), category.isEmpty(), { category = "" })
                }
                items(codex.glossaryCategories, key = { "gcat-$it" }) { cat ->
                    Chip(locGlossaryCategory(cat, fa), category == cat, { category = cat })
                }
            }
        }
        item("glossary-count") { CodexCountLine(results.size, codex.glossary.size) }
        if (results.isEmpty()) {
            item("glossary-empty") {
                EmptyState(
                    R.drawable.ic_book_open,
                    t("No terms found", "واژه‌ای پیدا نشد"),
                    t("Try another keyword or category.", "کلیدواژه یا دستهٔ دیگری را امتحان کنید.")
                )
            }
        } else {
            items(results, key = { "term-${it.id}" }) { entry ->
                GlossaryRow(entry, Modifier.animateItem()) { onOpenTerm(entry.id) }
            }
        }
    }
}

@Composable
private fun GlossaryRow(entry: GlossaryEntry, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val fa = Fa.current
    Panel(modifier, onClick = onClick) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    entry.displayTerm(fa),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Tag(locGlossaryCategory(entry.category, fa), tint = MaterialTheme.colorScheme.primary)
            }
            val alt = if (fa) entry.term else entry.termFa
            if (alt.isNotBlank() && alt != entry.displayTerm(fa)) {
                Text(
                    alt,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                entry.definition.t(fa),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 20.sp
            )
        }
    }
}

@Composable
fun CodexGlossaryDetailScreen(
    term: GlossaryEntry,
    content: AcademyContent,
    progress: AcademyProgress,
    onOpenLesson: (String) -> Unit,
) {
    val fa = Fa.current
    val related = remember(content, term.id) { AcademyLogic.relatedLessonsForTerm(content, term.id) }
    val primary = term.definition.t(fa)
    val secondary = if (fa) term.definition.en else term.definition.fa
    Screen {
        item("term-hero-${term.id}") {
            Panel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AcademyTagRow {
                        Tag(locGlossaryCategory(term.category, fa), R.drawable.ic_book_open, tint = MaterialTheme.colorScheme.primary)
                        VerificationTag(term.verificationStatus)
                    }
                    Text(
                        term.displayTerm(fa),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black
                    )
                    val alt = if (fa) term.term else term.termFa
                    if (alt.isNotBlank() && alt != term.displayTerm(fa)) {
                        Text(alt, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(primary, style = MaterialTheme.typography.bodyLarge, lineHeight = 27.sp)
                }
            }
        }
        if (secondary.isNotBlank() && secondary != primary) {
            item("term-alt-${term.id}") {
                // Show the alternate-language definition in its own reading direction so
                // punctuation and alignment stay correct inside the opposite-direction UI.
                val altDirection = if (fa) LayoutDirection.Ltr else LayoutDirection.Rtl
                Panel {
                    CompositionLocalProvider(LocalLayoutDirection provides altDirection) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            BlockTitle(if (fa) "English" else "فارسی")
                            Text(
                                secondary,
                                Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Start,
                                lineHeight = 24.sp
                            )
                        }
                    }
                }
            }
        }
        if (related.isNotEmpty()) {
            item("term-related-title-${term.id}") { SectionTitle(t("Lessons using this term", "درس‌هایی که این واژه را دارند")) }
            items(related, key = { "term-related-${term.id}-${it.id}" }) { lesson ->
                AcademyLessonRow(
                    lesson = lesson,
                    content = content,
                    progress = progress,
                    modifier = Modifier.animateItem(),
                    showStage = true
                ) { onOpenLesson(lesson.id) }
            }
        }
        item("term-meta-title-${term.id}") { SectionTitle(t("Sources & metadata", "منابع و فراداده")) }
        item("term-meta-${term.id}") {
            CodexMetaPanel(
                gameVersion = term.gameVersion,
                lastUpdated = term.lastUpdated,
                verificationStatus = term.verificationStatus,
                disclaimer = content.codex.meta.disclaimer.t(fa),
            )
        }
    }
}
