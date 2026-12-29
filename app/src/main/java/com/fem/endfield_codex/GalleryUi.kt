package com.fem.endfield_codex

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

private const val GALLERY_PAGE = 24

@Composable
private fun GalleryTile(g: GalleryEntity, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val fa = Fa.current
    Card(
        onClick = onOpen,
        shape = Cut,
        modifier = modifier,
        colors = cardColors(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            Box {
                RemoteImage(
                    g.thumbUrl.ifBlank { g.imageUrl }, g.title,
                    Modifier.fillMaxWidth().aspectRatio(1f),
                    shape = RectangleShape,
                    maxPx = 480
                )
                Box(
                    Modifier.align(Alignment.BottomStart).padding(6.dp).clip(CutSmall)
                        .background(Color(0xCC0D1014)).padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        galleryCatLabel(g.category, fa),
                        style = MaterialTheme.typography.labelSmall,
                        color = Amber,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(g.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    contentSourceShortName(g.sourceId) + if (g.publishedAt > 0) " · " + formatContentDate(g.publishedAt, fa) else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun GalleryScreen(vm: ContentViewModel, openImage: (String) -> Unit) {
    val fa = Fa.current
    val all by vm.gallery.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var source by rememberSaveable { mutableStateOf("") }
    var visible by rememberSaveable { mutableIntStateOf(GALLERY_PAGE) }
    LaunchedEffect(query, category, source) { visible = GALLERY_PAGE }
    val filtered = remember(all, query, category, source) {
        val q = query.trim().lowercase()
        all.filter { g ->
            (category.isBlank() || g.category == category) &&
                (source.isBlank() || g.sourceId == source) &&
                (q.isBlank() || g.title.lowercase().contains(q) || g.credit.lowercase().contains(q))
        }
    }
    val shown = filtered.take(visible)
    val sources = remember(all) { all.map { it.sourceId }.distinct() }
    val allLabel = t("All", "همه")
    val categories = remember(fa) { listOf("" to allLabel) + GalleryCat.all.map { it to galleryCatLabel(it, fa) } }
    val gridState = rememberLazyGridState()

    // Progressive loading: reveal the next page as the user nears the end of the grid.
    val nearEnd by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 8
        }
    }
    LaunchedEffect(nearEnd, visible, filtered.size) {
        if (nearEnd && visible < filtered.size) visible = (visible + GALLERY_PAGE).coerceAtMost(filtered.size)
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 152.dp),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            PageHeader(
                t("ARCHIVE", "آرشیو"),
                t("Media Gallery", "گالری تصاویر"),
                t("Official artwork, character art and images published in official news, notices and events.", "آرت‌ورک‌های رسمی، تصاویر شخصیت‌ها و تصاویر منتشرشده در اخبار، اطلاعیه‌ها و رویدادهای رسمی.")
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) { SyncBar(vm) }
        item(span = { GridItemSpan(maxLineSpan) }) {
            SearchField(
                value = query,
                onChange = { query = it },
                label = t("Search images", "جستجوی تصاویر"),
                placeholder = t("Title or credit", "عنوان یا توضیح تصویر")
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            CategoryChips(categories, category) { category = it }
        }
        if (sources.size > 1) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Filter(t("Source", "منبع"), source, sources, display = { Text(contentSourceShortName(it)) }) { source = it }
                }
            }
        }
        if (all.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    if (fa) "${persianNumber(filtered.size)} تصویر از ${persianNumber(all.size)} تصویر ذخیره‌شده"
                    else "${filtered.size} of ${all.size} saved images",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        when {
            all.isEmpty() && syncing -> item(span = { GridItemSpan(maxLineSpan) }) {
                LoadingPanel(t("Loading official artwork and bulletin images…", "در حال دریافت آرت‌ورک‌ها و تصاویر رسمی…"))
            }
            all.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EmptyState(
                        R.drawable.ic_gallery,
                        t("No images yet", "هنوز تصویری نیست"),
                        if (online) t("Tap refresh to load official artwork, character art and bulletin images.", "برای دریافت آرت‌ورک‌ها، تصاویر شخصیت‌ها و تصاویر اطلاعیه‌های رسمی دکمه به‌روزرسانی را بزنید.")
                        else t("You're offline. Saved images will appear here after the first sync.", "آفلاین هستید. پس از اولین همگام‌سازی، تصاویر ذخیره‌شده اینجا نمایش داده می‌شوند.")
                    )
                    ActionChip(t("Refresh now", "به‌روزرسانی"), R.drawable.ic_refresh, onClick = { vm.refresh() }, modifier = Modifier.fillMaxWidth())
                }
            }
            filtered.isEmpty() && (category == GalleryCat.WALLPAPERS || category == GalleryCat.ENVIRONMENT) -> item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(
                    R.drawable.ic_gallery,
                    t("No images in this category yet", "هنوز تصویری در این دسته نیست"),
                    t(
                        "The configured official sources do not publish images in this category right now. New official images appear here automatically once they are published.",
                        "منابع رسمی پیکربندی‌شده در حال حاضر تصویری در این دسته منتشر نکرده‌اند. تصاویر رسمی جدید به‌محض انتشار به‌صورت خودکار اینجا نمایش داده می‌شوند."
                    )
                )
            }
            filtered.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(
                    R.drawable.ic_search,
                    t("No images match", "تصویری مطابق فیلترها نیست"),
                    t("Clear the search or pick another category or source.", "جستجو را پاک کنید یا دسته و منبع دیگری انتخاب کنید.")
                )
            }
            else -> {
                items(shown, key = { it.id }) { g ->
                    GalleryTile(g, { openImage(g.id) }, Modifier.animateItem())
                }
                if (shown.size < filtered.size) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                            Text(
                                if (fa) "نمایش ${persianNumber(shown.size)} از ${persianNumber(filtered.size)} تصویر"
                                else "Showing ${shown.size} of ${filtered.size} images",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ full-screen image viewer

@Composable
fun GalleryViewerScreen(vm: ContentViewModel, id: String, onClose: () -> Unit) {
    val fa = Fa.current
    val context = LocalContext.current
    val all by vm.gallery.collectAsStateWithLifecycle()
    val current by vm.observeGallery(id).collectAsStateWithLifecycle(initialValue = null)
    val items = all
    val startIndex = remember(id, items.size) { items.indexOfFirst { it.id == id }.coerceAtLeast(0) }
    if (items.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) }
        return
    }
    val pagerState = rememberPagerState(initialPage = startIndex.coerceIn(0, items.lastIndex)) { items.size }
    val scope = rememberCoroutineScope()
    var zoomed by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveMessage by remember { mutableStateOf<String?>(null) }
    var pendingSave by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage) { zoomed = false }

    val permissionDeniedText = t("Storage permission is required to save images on Android 8–9.", "برای ذخیره تصویر در اندروید 8 و 9 دسترسی حافظه لازم است.")
    val saveFailedPrefix = t("Save failed: ", "ذخیره ناموفق بود: ")
    val savedText = t("Saved to Pictures/Endfield Codex", "در Pictures/Endfield Codex ذخیره شد")

    fun startSave(target: GalleryEntity) {
        scope.launch {
            saving = true
            saveMessage = null
            val result = ContentActions.saveImage(context, target.imageUrl, target.id)
            saving = false
            saveMessage = result.fold(
                onSuccess = { savedText },
                onFailure = { saveFailedPrefix + (it.message ?: "unknown error") }
            )
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val target = current
        if (granted && target != null) {
            startSave(target)
        } else if (granted) {
            pendingSave = true
        } else {
            saveMessage = permissionDeniedText
        }
    }
    LaunchedEffect(pendingSave, current?.id) {
        if (pendingSave) {
            current?.let { g -> pendingSave = false; startSave(g) }
        }
    }

    val page = pagerState.currentPage.coerceIn(0, items.lastIndex)
    val g = current ?: items[page]

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = !zoomed,
            key = { items[it].id }
        ) { pageIndex ->
            val item = items[pageIndex]
            ZoomableRemoteImage(
                url = item.imageUrl,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize().padding(top = 48.dp, bottom = 196.dp),
                maxPx = 2560,
                onZoomChanged = { isZoomed -> if (pagerState.currentPage == pageIndex) zoomed = isZoomed }
            )
        }

        // Top gradient + category + counter + close
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xD9000000), Color.Transparent)))
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
                Icon(painterResource(R.drawable.ic_chevron_left), t("Back", "بازگشت"), tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    galleryCatLabel(g.category, fa),
                    style = MaterialTheme.typography.labelSmall,
                    color = Amber,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (fa) "${persianNumber(page + 1)} از ${persianNumber(items.size)}"
                    else "${page + 1} of ${items.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
            if (zoomed) {
                Text(t("Zoomed · drag to pan", "بزرگ‌نمایی · برای جابه‌جایی بکشید"), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
            }
        }

        // Previous / next arrows (hidden while zoomed so panning doesn't trigger them)
        if (!zoomed) {
            if (page > 0) {
                Box(
                    Modifier.align(Alignment.CenterStart).padding(start = 8.dp).size(42.dp)
                        .clip(RoundedCornerShape(50)).background(Color(0x990D1014)).clickable {
                            scope.launch { pagerState.animateScrollToPage(page - 1) }
                        },
                    contentAlignment = Alignment.Center
                ) { Icon(painterResource(R.drawable.ic_chevron_left), t("Previous image", "تصویر قبلی"), tint = Color.White) }
            }
            if (page < items.lastIndex) {
                Box(
                    Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).size(42.dp)
                        .clip(RoundedCornerShape(50)).background(Color(0x990D1014)).clickable {
                            scope.launch { pagerState.animateScrollToPage(page + 1) }
                        },
                    contentAlignment = Alignment.Center
                ) { Icon(painterResource(R.drawable.ic_chevron_right), t("Next image", "تصویر بعدی"), tint = Color.White) }
            }
        }

        // Bottom info + actions
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0x00000000), Color(0xF20A0C0E), Color(0xFF0A0C0E))))
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 26.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(g.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                buildString {
                    append(galleryCatLabel(g.category, fa)).append(" · ").append(contentSourceShortName(g.sourceId))
                    if (g.width > 0 && g.height > 0) append(" · ${g.width}×${g.height}")
                    if (g.publishedAt > 0) append(" · ").append(formatContentDate(g.publishedAt, fa))
                },
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFD9D3C3),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (g.credit.isNotBlank()) {
                Text(g.credit, style = MaterialTheme.typography.labelSmall, color = Color(0xFFA9A291), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (g.saveAllowed) {
                    ActionChip(
                        if (saving) t("Saving…", "در حال ذخیره…") else t("Save image", "ذخیره تصویر"),
                        R.drawable.ic_download,
                        selected = false
                    ) {
                        if (saving) return@ActionChip
                        saveMessage = null
                        if (ContentActions.needsLegacyStoragePermission(context)) {
                            permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        } else {
                            startSave(g)
                        }
                    }
                }
                val viaLabel = t("via Endfield Codex", "از Endfield Codex")
                ActionChip(t("Share link", "اشتراک‌گذاری لینک"), R.drawable.ic_share) {
                    ContentActions.shareText(context, "${g.title}\n${g.imageUrl}\n— $viaLabel", g.title)
                }
                if (g.pageUrl.isNotBlank()) {
                    ActionChip(t("Source page", "صفحه منبع"), R.drawable.ic_open_external) {
                        ContentActions.openExternal(context, g.pageUrl)
                    }
                }
                ActionChip(t("Original image", "تصویر اصلی"), R.drawable.ic_image) {
                    ContentActions.openExternal(context, g.imageUrl)
                }
            }
            if (!g.saveAllowed) {
                Text(
                    t("Saving is not permitted for this image by its source.", "ذخیره این تصویر توسط منبع آن مجاز نیست."),
                    style = MaterialTheme.typography.labelSmall, color = Color(0xFFA9A291)
                )
            }
            saveMessage?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = if (it.startsWith(saveFailedPrefix) || it == permissionDeniedText) Color(0xFFFF8A80) else Amber, fontWeight = FontWeight.Bold)
            }
            Text(
                t("Pinch or double-tap to zoom · swipe for previous/next. Official artwork © Gryphline / Hypergryph.", "برای بزرگ‌نمایی دو انگشت یا دوبار لمس کنید · برای تصویر قبلی/بعدی بکشید. آثار رسمی © Gryphline / Hypergryph."),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF8D8778),
                lineHeight = 16.sp,
                textAlign = TextAlign.Start
            )
        }
    }
}
