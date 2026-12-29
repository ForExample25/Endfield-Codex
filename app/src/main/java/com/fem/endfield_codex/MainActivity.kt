package com.fem.endfield_codex

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

internal val Amber = Color(0xFFF2A900)
internal val Cut = CutCornerShape(topEnd = 18.dp, bottomStart = 10.dp)
internal val CutSmall = CutCornerShape(topEnd = 10.dp)

// Packaged assets never change at runtime, so each path is probed only once.
private val assetExistsCache = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

internal fun assetExistsNow(context: Context, path: String): Boolean =
    assetExistsCache.getOrPut(path) { runCatching { context.assets.open(path).close() }.isSuccess }

/** Persian-tolerant search key: Arabic yeh/kaf, half-space and spacing differences are ignored. */
internal fun searchKey(s: String): String =
    s.replace('\u064A', '\u06CC').replace('\u0643', '\u06A9')
        .filterNot { it == '\u200C' || it.isWhitespace() }.lowercase()

@Composable internal fun assetExists(path: String): Boolean {
    val context = LocalContext.current
    return remember(context, path) { assetExistsNow(context, path) }
}

@Composable internal fun AssetImage(
    path: String,
    label: String,
    modifier: Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center
) {
    AsyncImage(
        model = "file:///android_asset/$path",
        contentDescription = label,
        modifier = modifier,
        contentScale = contentScale,
        alignment = alignment
    )
}

/** Draws an optional packaged asset over a branded placeholder. Missing assets keep the placeholder visible. */
@Composable fun Art(
    path: String,
    label: String,
    modifier: Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    shape: Shape = Cut,
    alignment: Alignment = Alignment.Center,
    initials: String = label
) {
    val exists = assetExists(path)
    Box(
        modifier.clip(shape).background(Brush.linearGradient(listOf(Color(0xFF2A3038), Color(0xFF15191E)))),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.matchParentSize()) {
            val line = Amber.copy(alpha = 0.09f)
            val step = 18.dp.toPx()
            var x = -size.height
            while (x < size.width) {
                drawLine(line, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 1.dp.toPx())
                x += step
            }
        }
        if (exists) {
            AssetImage(path, label, Modifier.matchParentSize(), contentScale, alignment)
        } else {
            Text(
                initials.trim().take(2).uppercase(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = Amber.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable fun Screen(content: LazyListScope.() -> Unit) =
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content
    )

@Composable fun PageHeader(kicker: String, title: String, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            kicker,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 1.6.sp,
            fontWeight = FontWeight.Bold
        )
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, lineHeight = if (Fa.current) 44.sp else 34.sp)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.width(4.dp).height(18.dp).background(MaterialTheme.colorScheme.primary, CutSmall))
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable fun Tag(text: String, icon: Int? = null, tint: Color = MaterialTheme.colorScheme.primary) {
    Surface(shape = CutSmall, color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(painterResource(icon), null, Modifier.size(14.dp), tint = tint)
            }
            Text(
                text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable fun EmptyState(icon: Int, title: String, body: String? = null) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier.size(52.dp).background(MaterialTheme.colorScheme.surfaceVariant, CutSmall),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(icon), null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (body != null) {
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable fun chipColors() = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
    selectedLabelColor = MaterialTheme.colorScheme.primary
)

@Composable fun cardColors() = CardDefaults.cardColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    contentColor = MaterialTheme.colorScheme.onSurface
)

@Composable fun CodexLockup(modifier: Modifier = Modifier, tileSize: Dp = 62.dp) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painterResource(R.drawable.ic_codex_logo),
                contentDescription = "Endfield Codex logo",
                modifier = Modifier.size(tileSize)
            )
            Column {
                Text(
                    "ENDFIELD",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    letterSpacing = 1.2.sp,
                    lineHeight = 19.sp
                )
                Text(
                    "CODEX",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFFF5C518),
                    letterSpacing = 4.sp,
                    lineHeight = 19.sp
                )
            }
        }
    }
}

@Composable fun HeroBanner() {
    // Brand banner is always composed left-to-right so the lockup, decoration
    // rings and watermark stay aligned even when the app UI is in Persian (RTL).
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            Modifier.fillMaxWidth().height(96.dp).clip(Cut)
                .background(Brush.linearGradient(listOf(Color(0xFF33260E), Color(0xFF1B1E23), Color(0xFF111317))))
        ) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val line = Amber.copy(alpha = 0.14f)
                for (i in -2..11) {
                    drawLine(
                        line,
                        Offset(w * 0.46f + i * 34f, h),
                        Offset(w * 0.74f + i * 34f, 0f),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                val c = Offset(w - 89.dp.toPx(), h * 0.5f)
                drawCircle(Amber.copy(alpha = 0.12f), radius = 62.dp.toPx(), center = c, style = Stroke(width = 1.5.dp.toPx()))
                drawCircle(Amber.copy(alpha = 0.11f), radius = 80.dp.toPx(), center = c, style = Stroke(width = 1.dp.toPx()))
            }
            // Brand logo watermark centred inside the decorative rings.
            Image(
                painterResource(R.drawable.ic_codex_logo),
                contentDescription = null,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 45.dp).size(88.dp),
                alpha = 0.14f
            )
            CodexLockup(Modifier.align(Alignment.CenterStart).padding(start = 20.dp), tileSize = 56.dp)
        }
    }
}

@Composable fun SearchField(value: String, onChange: (String) -> Unit, label: String, placeholder: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = CutSmall,
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(painterResource(R.drawable.ic_close), t("Clear", "پاک کردن"))
                }
            }
        },
        label = { Text(label) },
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
            cursorColor = MaterialTheme.colorScheme.primary
        )
    )
}

@Composable fun Item(image: String, title: String, sub: String, meta: String? = null, modifier: Modifier = Modifier, open: (() -> Unit)? = null) {
    val body: @Composable () -> Unit = {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Art(image, title, Modifier.size(72.dp), shape = CutSmall)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (meta != null) {
                    Text(
                        meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
    if (open != null) {
        Card(
            onClick = open,
            shape = Cut,
            modifier = modifier.fillMaxWidth(),
            colors = cardColors(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) { body() }
    } else {
        Card(
            shape = Cut,
            modifier = modifier.fillMaxWidth(),
            colors = cardColors(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) { body() }
    }
}

@Composable fun EntryItem(e: Entry, open: (String) -> Unit, modifier: Modifier = Modifier) {
    val fa = Fa.current
    val category = if (fa) e.categoryFa else e.category
    val read = if (e.minutes > 0) {
        if (fa) " · ${persianNumber(e.minutes)} دقیقه مطالعه" else " · ${e.minutes} min read"
    } else ""
    Item(
        image = e.image,
        title = if (fa) e.titleFa else e.title,
        sub = category + read,
        meta = kindLabel(e.kind),
        modifier = modifier,
        open = { open(e.id) }
    )
}

@Composable fun OperatorRow(op: Operator, modifier: Modifier = Modifier, open: () -> Unit) {
    val fa = Fa.current
    RarityCard(op.rarity, modifier.fillMaxWidth(), onClick = open) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Art("${op.imageDir}/portrait.webp", op.name, Modifier.size(84.dp, 112.dp), shape = CutSmall)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        op.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    RarityStars(op.rarity, iconSize = 15.dp, spacing = 1.dp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tag(locRole(op.role, fa), roleIcon(op.role), roleTint())
                    Tag(locElement(op.element, fa), elementIcon(op.element), elementTint(op.element))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    val wi = weaponIcon(op.weapon)
                    if (wi != null) {
                        Icon(painterResource(wi), null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        locWeapon(op.weapon, fa),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable fun FeaturedOperatorCard(o: Operator, open: () -> Unit) {
    val fa = Fa.current
    RarityCard(o.rarity, Modifier.width(152.dp), onClick = open) {
        Column {
            Art("${o.imageDir}/portrait.webp", o.name, Modifier.fillMaxWidth().height(190.dp), shape = RectangleShape)
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(o.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                RarityStars(o.rarity, iconSize = 13.dp, spacing = 1.dp)
                Text(
                    "${locRole(o.role, fa)} · ${locElement(o.element, fa)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable fun OperatorList(ops: List<Operator>, error: String?, open: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var rarity by rememberSaveable { mutableStateOf("") }
    var role by rememberSaveable { mutableStateOf("") }
    var element by rememberSaveable { mutableStateOf("") }
    var weapon by rememberSaveable { mutableStateOf("") }
    val fa = Fa.current
    val shown = ops.filter {
        it.name.contains(query.trim(), true) && (rarity == "" || rarity == it.rarity.toString()) &&
            (role == "" || role == it.role) && (element == "" || element == it.element) && (weapon == "" || weapon == it.weapon)
    }
    Screen {
        item {
            PageHeader(
                t("ROSTER", "فهرست"),
                t("Operators", "اپراتورها"),
                t("Filter by class, element or weapon.", "بر اساس کلاس، عنصر یا سلاح فیلتر کنید.")
            )
        }
        item {
            SearchField(
                value = query,
                onChange = { query = it },
                label = t("Search by name", "جستجوی نام"),
                placeholder = t("Type an operator name", "نام اپراتور را بنویسید")
            )
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Filter(t("Rarity", "ستاره"), rarity, ops.map { it.rarity.toString() }, { RarityLabel(it) }) { rarity = it }
                Filter(t("Class", "کلاس"), role, ops.map { it.role }, { Text(locRole(it, fa)) }) { role = it }
                Filter(t("Element", "عنصر"), element, ops.map { it.element }, { Text(locElement(it, fa)) }) { element = it }
                Filter(t("Weapon", "سلاح"), weapon, ops.map { it.weapon }, { Text(locWeapon(it, fa)) }) { weapon = it }
            }
        }
        when {
            error != null -> item {
                EmptyState(
                    R.drawable.ic_image_off,
                    t("Could not load operator data", "بارگذاری داده اپراتورها ناموفق بود"),
                    error
                )
            }
            ops.isEmpty() -> item {
                EmptyState(
                    R.drawable.ic_operators,
                    t("Loading operators…", "در حال بارگذاری اپراتورها…")
                )
            }
            shown.isEmpty() -> item {
                EmptyState(
                    R.drawable.ic_search,
                    t("No operators to show", "اپراتوری برای نمایش نیست"),
                    t("Clear the search or filters.", "جستجو یا فیلترها را پاک کنید.")
                )
            }
            else -> items(shown, key = { it.id }) { op -> OperatorRow(op, Modifier.animateItem()) { open(op.id) } }
        }
    }
}

@Composable fun Filter(
    label: String,
    selected: String,
    options: List<String>,
    display: @Composable (String) -> Unit = { Text(it) },
    pick: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Chip(selected != "", { open = true }) {
            if (selected.isEmpty()) Text(label) else display(selected)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = Cut,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, Amber)
        ) {
            (listOf("") + options.filter { it.isNotBlank() }.distinct()).forEach { o ->
                DropdownMenuItem(
                    text = { if (o.isEmpty()) Text(t("All", "همه")) else display(o) },
                    onClick = { pick(o); open = false }
                )
            }
        }
    }
}
