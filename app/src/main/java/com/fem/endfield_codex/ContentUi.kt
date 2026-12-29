package com.fem.endfield_codex

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import kotlinx.coroutines.launch

/** Fullscreen toggle shared with the app shell so the top/bottom bars can hide while a video is fullscreen. */
val LocalFullscreen = compositionLocalOf<MutableState<Boolean>> { mutableStateOf(false) }

private val PlaceholderBrush = Brush.linearGradient(listOf(Color(0xFF2A3038), Color(0xFF15191E)))

/** Friendly short source labels used in lists and filters. */
fun contentSourceShortName(sourceId: String): String = when (sourceId) {
    SourceCatalog.NEWS_SITE, SourceCatalog.VIDEOS_SITE, SourceCatalog.MEDIA_OFFICIAL -> "Official Website"
    SourceCatalog.NEWS_X -> if (SourceCatalog.X_HANDLE.isBlank()) "X" else "X · @${SourceCatalog.X_HANDLE}"
    SourceCatalog.VIDEOS_YT_EN -> "YouTube · Official (EN)"
    SourceCatalog.VIDEOS_YT_HYPERGRYPH -> "YouTube · Publisher"
    SourceCatalog.VIDEOS_YT_JP -> "YouTube · Official (JP)"
    SourceCatalog.VIDEOS_YT_DATA -> "YouTube Data API"
    else -> SourceCatalog.name(sourceId)
}

// ------------------------------------------------------------------ remote image

/** Network image with a branded hatch placeholder and an error glyph; Coil downsamples to the view size. */
@Composable
fun RemoteImage(
    url: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    shape: Shape = Cut,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    maxPx: Int = 1080
) {
    val context = LocalContext.current
    Box(modifier.clip(shape).background(PlaceholderBrush), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val line = Amber.copy(alpha = 0.08f)
            val step = 20.dp.toPx()
            var x = -size.height
            while (x < size.width) {
                drawLine(line, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 1.dp.toPx())
                x += step
            }
        }
        if (url.isNotBlank()) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context).data(url).crossfade(180).size(maxPx).build(),
                contentDescription = contentDescription,
                modifier = Modifier.matchParentSize(),
                contentScale = contentScale,
                alignment = alignment
            ) {
                when (painter.state) {
                    is AsyncImagePainter.State.Error -> Icon(
                        painterResource(R.drawable.ic_image_off), null,
                        Modifier.size(28.dp).align(Alignment.Center), tint = Amber.copy(alpha = 0.55f)
                    )
                    else -> SubcomposeAsyncImageContent()
                }
            }
        } else {
            Icon(painterResource(R.drawable.ic_image_off), null, Modifier.size(28.dp), tint = Amber.copy(alpha = 0.55f))
        }
    }
}

// ------------------------------------------------------------------ shared small widgets

@Composable fun LoadingPanel(text: String, modifier: Modifier = Modifier) {
    Panel(modifier) {
        Row(
            Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable fun ActionChip(text: String, icon: Int? = null, selected: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Chip(selected, onClick, modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (icon != null) Icon(painterResource(icon), null, Modifier.size(16.dp), tint = LocalContentColor.current)
            Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable fun LoadMoreButton(text: String, onClick: () -> Unit) {
    ActionChip(text, R.drawable.ic_refresh, selected = false, onClick = onClick, modifier = Modifier.fillMaxWidth())
}

@Composable fun CategoryChips(entries: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        entries.forEach { (key, label) -> Chip(label, key == selected, { onPick(key) }) }
    }
}

/** Online/offline state, last sync time and manual refresh — shown at the top of all three content screens. */
@Composable fun SyncBar(vm: ContentViewModel) {
    val online by vm.online.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val lastSyncAt by vm.lastSyncAt.collectAsStateWithLifecycle()
    val fa = Fa.current
    Panel {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painterResource(if (online) R.drawable.ic_check else R.drawable.ic_cloud_off), null,
                Modifier.size(16.dp),
                tint = if (online) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    if (online) t("Online", "آنلاین") else t("Offline — showing saved content", "آفلاین — نمایش محتوای ذخیره‌شده"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (online) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    when {
                        syncing -> t("Syncing with official sources…", "در حال همگام‌سازی با منابع رسمی…")
                        lastSyncAt > 0L -> t("Updated ", "به‌روزرسانی ") + formatRelativeTime(lastSyncAt, fa)
                        else -> t("Not synced yet — tap refresh", "هنوز همگام نشده — به‌روزرسانی را بزنید")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (syncing) {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                }
            } else {
                IconButton(onClick = { vm.refresh() }, modifier = Modifier.size(40.dp)) {
                    Icon(painterResource(R.drawable.ic_refresh), t("Refresh", "به‌روزرسانی"), Modifier.size(21.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable fun NewBadge(modifier: Modifier = Modifier) {
    Box(
        modifier.clip(CutSmall).background(Amber).padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            t("NEW", "جدید"),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            color = Color(0xFF1A1200),
            letterSpacing = 0.8.sp
        )
    }
}

// ------------------------------------------------------------------ zoomable image

/**
 * Pinch-to-zoom / pan image used by the gallery viewer and the full-screen article
 * image dialog. Single-finger drags are only consumed while zoomed, so a parent
 * pager can still swipe between images at 1x.
 */
@Composable
fun ZoomableRemoteImage(
    url: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    maxPx: Int = 2560,
    onZoomChanged: (Boolean) -> Unit = {},
    onTap: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var scale by remember(url) { mutableFloatStateOf(1f) }
    var offset by remember(url) { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val zoomed = scale > 1.02f
    LaunchedEffect(zoomed) { onZoomChanged(zoomed) }
    LaunchedEffect(url) { onZoomChanged(false) }

    fun clamp(o: Offset, s: Float): Offset {
        if (size.width == 0 || size.height == 0) return Offset.Zero
        val maxX = (size.width * (s - 1f)) / 2f
        val maxY = (size.height * (s - 1f)) / 2f
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }

    Box(
        modifier
            .clipToBounds()
            .background(Color.Black)
            .onSizeChanged { size = it }
            .pointerInput(url) {
                detectTapGestures(
                    onTap = { onTap?.invoke() },
                    onDoubleTap = {
                        if (scale > 1.02f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                            offset = Offset.Zero
                        }
                    }
                )
            }
            .pointerInput(url) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        val multi = pressed > 1
                        if (scale > 1.01f || multi) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val newScale = (scale * zoomChange).coerceIn(1f, 6f)
                            if (newScale > 1.001f) {
                                scale = newScale
                                offset = clamp(offset + panChange, newScale)
                                event.changes.forEach { it.consume() }
                            } else {
                                scale = 1f
                                offset = Offset.Zero
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context).data(url).crossfade(150).size(maxPx).build(),
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            },
            contentScale = ContentScale.Fit
        ) {
            when (painter.state) {
                is AsyncImagePainter.State.Error -> Column(
                    Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(painterResource(R.drawable.ic_image_off), null, Modifier.size(40.dp), tint = Amber)
                    Text(t("Image could not be loaded", "تصویر بارگذاری نشد"), color = Color.White, style = MaterialTheme.typography.bodyMedium)
                }
                is AsyncImagePainter.State.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = Amber, strokeWidth = 2.dp)
                else -> SubcomposeAsyncImageContent()
            }
        }
    }
}

@Composable
fun FullScreenImageDialog(url: String, title: String, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            ZoomableRemoteImage(
                url = url,
                contentDescription = title,
                modifier = Modifier.fillMaxSize().padding(top = 52.dp, bottom = 64.dp),
                maxPx = 2048
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)
            ) {
                Icon(painterResource(R.drawable.ic_close), t("Close", "بستن"), tint = Color.White)
            }
            Text(
                title,
                modifier = Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(16.dp),
                color = Color.White,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ------------------------------------------------------------------ News Center

@Composable
fun NewsCard(
    e: NewsEntity,
    onOpen: () -> Unit,
    onFavorite: (Boolean) -> Unit,
    onReadLater: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val fa = Fa.current
    Card(
        onClick = onOpen,
        shape = Cut,
        modifier = modifier.fillMaxWidth(),
        colors = cardColors(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            Box {
                RemoteImage(e.imageUrl, e.title, Modifier.fillMaxWidth().aspectRatio(16f / 9f), shape = RectangleShape, maxPx = 720)
                if (e.isNew) NewBadge(Modifier.align(Alignment.TopStart).padding(10.dp))
                Box(
                    Modifier.align(Alignment.BottomStart).padding(10.dp).clip(CutSmall)
                        .background(Color(0xCC0D1014)).padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        newsCatLabel(e.category, fa),
                        style = MaterialTheme.typography.labelSmall,
                        color = Amber,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
            Column(Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            e.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (e.summary.isNotBlank()) {
                            Text(
                                e.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(onClick = { onFavorite(!e.favorite) }, modifier = Modifier.size(38.dp)) {
                            Icon(
                                painterResource(if (e.favorite) R.drawable.ic_star_filled else R.drawable.ic_star),
                                t("Favorite", "علاقه‌مندی"),
                                Modifier.size(20.dp),
                                tint = if (e.favorite) Amber else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onReadLater(!e.readLater) }, modifier = Modifier.size(38.dp)) {
                            Icon(
                                painterResource(if (e.readLater) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark),
                                t("Read later", "بعداً بخوانم"),
                                Modifier.size(19.dp),
                                tint = if (e.readLater) Amber else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        contentSourceShortName(e.sourceId),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text("·", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        formatContentDate(e.publishedAt, fa),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    if (e.read) {
                        Text("·", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(t("Read", "خوانده‌شده"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private const val NEWS_PAGE = 12

@Composable
fun NewsScreen(vm: ContentViewModel, openNews: (String) -> Unit) {
    val fa = Fa.current
    val all by vm.news.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val newsHasMore by vm.newsHasMore.collectAsStateWithLifecycle()
    val loadingMore by vm.loadingMoreNews.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var source by rememberSaveable { mutableStateOf("") }
    var special by rememberSaveable { mutableIntStateOf(0) }
    var visible by rememberSaveable { mutableIntStateOf(NEWS_PAGE) }
    LaunchedEffect(query, category, source, special) { visible = NEWS_PAGE }
    val filtered = remember(all, query, category, source, special) {
        val q = query.trim().lowercase()
        all.filter { e ->
            (category.isBlank() || e.category == category) &&
                (source.isBlank() || e.sourceId == source) &&
                (special == 0 || (special == 1 && e.favorite) || (special == 2 && e.readLater)) &&
                (q.isBlank() || e.title.lowercase().contains(q) || e.summary.lowercase().contains(q) || e.sourceName.lowercase().contains(q))
        }
    }
    val shown = filtered.take(visible)
    val sources = remember(all) { all.map { it.sourceId }.distinct() }
    val allLabel = t("All", "همه")
    val categories = remember(fa) { listOf("" to allLabel) + NewsCat.all.map { it to newsCatLabel(it, fa) } }

    Screen {
        item {
            PageHeader(
                t("LIVE FEED", "خوراک زنده"),
                t("News Center", "مرکز اخبار"),
                t("Official Arknights: Endfield news, notices and events — newest first.", "اخبار، اطلاعیه‌ها و رویدادهای رسمی Arknights: Endfield — از جدیدترین.")
            )
        }
        item { SyncBar(vm) }
        item {
            SearchField(
                value = query,
                onChange = { query = it },
                label = t("Search news", "جستجوی اخبار"),
                placeholder = t("Title, summary or source", "عنوان، خلاصه یا منبع")
            )
        }
        item { CategoryChips(categories, category) { category = it } }
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Filter(t("Source", "منبع"), source, sources, display = { Text(contentSourceShortName(it)) }) { source = it }
                Chip(t("Favorites", "موردعلاقه‌ها"), special == 1, { special = if (special == 1) 0 else 1 })
                Chip(t("Read later", "بعداً بخوانم"), special == 2, { special = if (special == 2) 0 else 2 })
            }
        }
        if (all.isNotEmpty()) {
            item {
                Text(
                    if (fa) "${persianNumber(filtered.size)} خبر از ${persianNumber(sources.size)} منبع"
                    else "${filtered.size} stories from ${sources.size} sources",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        when {
            all.isEmpty() && syncing -> item { LoadingPanel(t("Loading the latest news…", "در حال دریافت آخرین اخبار…")) }
            all.isEmpty() -> item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EmptyState(
                        R.drawable.ic_news,
                        t("No news yet", "هنوز خبری نیست"),
                        if (online) t("Tap refresh to load the latest official news, notices and events.", "برای دریافت آخرین اخبار، اطلاعیه‌ها و رویدادهای رسمی دکمه به‌روزرسانی را بزنید.")
                        else t("You're offline. Saved news will appear here after the first sync.", "آفلاین هستید. پس از اولین همگام‌سازی، اخبار ذخیره‌شده اینجا نمایش داده می‌شوند.")
                    )
                    ActionChip(t("Refresh now", "به‌روزرسانی"), R.drawable.ic_refresh, onClick = { vm.refresh() }, modifier = Modifier.fillMaxWidth())
                }
            }
            filtered.isEmpty() -> item {
                EmptyState(
                    R.drawable.ic_search,
                    t("No stories match", "خبری مطابق فیلترها نیست"),
                    t("Clear the search or pick another category or source.", "جستجو را پاک کنید یا دسته و منبع دیگری انتخاب کنید.")
                )
            }
            else -> {
                items(shown, key = { it.id }) { e ->
                    NewsCard(e, { openNews(e.id) }, { vm.toggleNewsFavorite(e.id, it) }, { vm.toggleNewsReadLater(e.id, it) }, Modifier.animateItem())
                }
                if (shown.size < filtered.size) {
                    item {
                        LoadMoreButton(
                            if (fa) "نمایش بیشتر (${persianNumber(filtered.size - shown.size)} مورد)"
                            else "Load more (${filtered.size - shown.size} remaining)"
                        ) { visible += NEWS_PAGE }
                    }
                } else if (newsHasMore) {
                    item {
                        if (loadingMore) LoadingPanel(t("Loading older official bulletins…", "در حال دریافت اطلاعیه‌های قدیمی‌تر…"))
                        else LoadMoreButton(t("Load older bulletins from the official site", "دریافت اطلاعیه‌های قدیمی‌تر از سایت رسمی")) { vm.loadMoreNews() }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Content hub (News / Videos / Gallery)

/**
 * Single content hub opened from the News bottom-navigation tab. The former
 * standalone Videos and Gallery tabs now live as sub-tabs inside this section.
 */
@Composable
fun ContentHubScreen(
    vm: ContentViewModel,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    openNews: (String) -> Unit,
    openVideo: (String) -> Unit,
    openGallery: (String) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        val stateHolder = rememberSaveableStateHolder()
        Box(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Segmented(
                options = listOf(
                    t("News", "اخبار"),
                    t("Videos", "ویدیوها"),
                    t("Gallery", "گالری")
                ),
                selected = selectedTab.coerceIn(0, 2),
                onPick = onSelectTab
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(Modifier.fillMaxWidth().weight(1f)) {
            stateHolder.SaveableStateProvider(selectedTab.coerceIn(0, 2)) {
                when (selectedTab) {
                    1 -> VideosScreen(vm, openVideo)
                    2 -> GalleryScreen(vm, openGallery)
                    else -> NewsScreen(vm, openNews)
                }
            }
        }
    }
}

@Composable
private fun ArticleTextBlock(block: BodyBlock.Text) {
    if (block.heading) {
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.width(3.dp).height(20.dp).background(MaterialTheme.colorScheme.primary, CutSmall))
            Text(block.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, lineHeight = 26.sp)
        }
    } else {
        Text(
            block.text,
            Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            style = MaterialTheme.typography.bodyLarge,
            lineHeight = 28.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun NewsDetailScreen(vm: ContentViewModel, id: String, openGalleryImage: ((String) -> Unit)? = null) {
    val fa = Fa.current
    val context = LocalContext.current
    val entity by vm.observeNews(id).collectAsStateWithLifecycle(initialValue = null)
    var loading by remember(id) { mutableStateOf(false) }
    var error by remember(id) { mutableStateOf<String?>(null) }
    var lightboxUrl by remember(id) { mutableStateOf<String?>(null) }
    var notice by remember(id) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(id) {
        vm.markNewsRead(id)
        loading = true
        error = vm.ensureNewsDetail(id)
        loading = false
    }

    val e = entity
    if (e == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) }
        return
    }
    val blocks = remember(e.bodyBlocks) { BodyBlocks.fromJson(e.bodyBlocks) }
    val shareText = "${e.title}\n${e.url}\n— ${t("via Endfield Codex", "از Endfield Codex")}"
    val shareErrorText = t("No app available to share with.", "برنامه‌ای برای اشتراک‌گذاری موجود نیست.")
    val openErrorText = t("No browser available to open the source link.", "مرورگری برای بازکردن لینک منبع موجود نیست.")

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box {
                RemoteImage(
                    e.imageUrl, e.title,
                    Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                    shape = Cut, maxPx = 1080
                )
                if (e.isNew) NewBadge(Modifier.align(Alignment.TopStart).padding(10.dp))
            }
        }
        item { PageHeader(contentSourceShortName(e.sourceId).uppercase(), e.title) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tag(newsCatLabel(e.category, fa))
                    Tag(formatContentDate(e.publishedAt, fa, withTime = true))
                }
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActionChip(
                        if (e.favorite) t("Favorited", "در موردعلاقه‌ها") else t("Favorite", "علاقه‌مندی"),
                        if (e.favorite) R.drawable.ic_star_filled else R.drawable.ic_star,
                        selected = e.favorite
                    ) { vm.toggleNewsFavorite(e.id, !e.favorite) }
                    ActionChip(
                        if (e.readLater) t("Saved to read later", "ذخیره برای بعد") else t("Read later", "بعداً بخوانم"),
                        if (e.readLater) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
                        selected = e.readLater
                    ) { vm.toggleNewsReadLater(e.id, !e.readLater) }
                    ActionChip(t("Share", "اشتراک‌گذاری"), R.drawable.ic_share) {
                        if (!ContentActions.shareText(context, shareText, e.title)) notice = shareErrorText
                    }
                    ActionChip(t("Open source", "منبع اصلی"), R.drawable.ic_open_external) {
                        if (!ContentActions.openExternal(context, e.url)) notice = openErrorText
                    }
                }
                notice?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        }
        if (e.summary.isNotBlank() && blocks.none { it is BodyBlock.Text }) {
            item {
                Panel {
                    Text(e.summary, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge, lineHeight = 28.sp)
                }
            }
        }
        if (blocks.isNotEmpty()) {
            items(blocks.size, key = { "block-$it" }) { idx ->
                when (val b = blocks[idx]) {
                    is BodyBlock.Text -> ArticleTextBlock(b)
                    is BodyBlock.Image -> {
                        val ratio = if (b.width > 0 && b.height > 0) b.width.toFloat() / b.height.toFloat() else 16f / 9f
                        val tall = (b.height > 0 && b.width > 0) && (b.height.toFloat() / b.width > 3.2f || b.height > 3200)
                        if (tall) {
                            Panel(onClick = { lightboxUrl = b.url }) {
                                Row(
                                    Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(painterResource(R.drawable.ic_gallery), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(t("Large infographic image", "تصویر اینفوگرافیک بزرگ"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            if (b.width > 0 && b.height > 0) t("Tap to open in the in-app viewer", "برای نمایش در نمایشگر داخلی لمس کنید") + " · ${b.width}×${b.height}"
                                            else t("Tap to open in the in-app viewer", "برای نمایش در نمایشگر داخلی لمس کنید"),
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(painterResource(R.drawable.ic_open_external), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        } else {
                            RemoteImage(
                                b.url, b.caption.ifBlank { e.title },
                                Modifier.fillMaxWidth().aspectRatio(ratio.coerceIn(0.4f, 3.5f)).clickable { lightboxUrl = b.url },
                                shape = Cut,
                                contentScale = ContentScale.Fit,
                                maxPx = 1440
                            )
                        }
                    }
                }
            }
        }
        if (blocks.isEmpty()) {
            item {
                when {
                    loading -> LoadingPanel(t("Loading the full article…", "در حال دریافت متن کامل خبر…"))
                    error != null -> Panel {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(painterResource(R.drawable.ic_alert), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                Text(t("Full text isn't available in the app right now", "متن کامل خبر در حال حاضر در برنامه موجود نیست"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                (if (e.summary.isNotBlank()) e.summary + "\n\n" else "") + error.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 24.sp
                            )
                            ActionChip(t("Retry loading full text", "تلاش دوباره برای دریافت متن کامل"), R.drawable.ic_refresh) {
                                scope.launch { loading = true; error = vm.ensureNewsDetail(e.id); loading = false }
                            }
                        }
                    }
                    e.summary.isNotBlank() -> Panel { Text(e.summary, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge, lineHeight = 28.sp) }
                    else -> Text(t("No summary was published for this item. Open the original source to read it.", "خلاصه‌ای برای این مورد منتشر نشده است. برای مطالعه آن منبع اصلی را باز کنید."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (blocks.isNotEmpty() && error != null) {
            item {
                Text(
                    t("Some content could not be refreshed (showing the saved copy): ", "برخی محتواها به‌روزرسانی نشدند (نسخه ذخیره‌شده نمایش داده می‌شود): ") + error.orEmpty(),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error
                )
            }
        }
        item {
            Panel {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        t("ORIGINAL SOURCE", "منبع اصلی"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 1.3.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(e.sourceName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    SelectionContainer { Text(e.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    ActionChip(t("Open original source in browser", "بازکردن منبع اصلی در مرورگر"), R.drawable.ic_open_external) {
                        if (!ContentActions.openExternal(context, e.url)) notice = openErrorText
                    }
                }
            }
        }
    }

    lightboxUrl?.let { url ->
        FullScreenImageDialog(url, e.title, onDismiss = { lightboxUrl = null })
    }
}

// ------------------------------------------------------------------ Home: Latest Updates

@Composable
private fun CompactNewsCard(e: NewsEntity, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val fa = Fa.current
    Card(
        onClick = onOpen,
        shape = Cut,
        modifier = modifier,
        colors = cardColors(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            RemoteImage(e.imageUrl, e.title, Modifier.size(84.dp, 64.dp), shape = CutSmall, maxPx = 360)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    newsCatLabel(e.category, fa),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, maxLines = 1
                )
                Text(e.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    contentSourceShortName(e.sourceId) + " · " + formatContentDate(e.publishedAt, fa),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun UpdateVideoCard(label: String, v: VideoEntity, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onOpen,
        shape = Cut,
        modifier = modifier,
        colors = cardColors(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            Box {
                RemoteImage(v.thumbnailUrl, v.title, Modifier.fillMaxWidth().aspectRatio(16f / 9f), shape = RectangleShape, maxPx = 640)
                Box(
                    Modifier.align(Alignment.Center).size(42.dp).clip(CutSmall).background(Color(0xCC0D1014)),
                    contentAlignment = Alignment.Center
                ) { Icon(painterResource(R.drawable.ic_play), null, Modifier.size(22.dp), tint = Amber) }
                if (v.durationSeconds != null && v.durationSeconds!! > 0) {
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(CutSmall).background(Color(0xCC0D1014)).padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(faDigits(formatVideoDuration(v.durationSeconds!!)), style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(v.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    formatContentDate(v.publishedAt, Fa.current),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                )
            }
        }
    }
}

/**
 * Latest Updates block on Home: newest news, newest video, newest official trailer
 * and newest gallery images, all from the locally synced Room cache.
 */
@Composable
fun LatestUpdatesSection(
    vm: ContentViewModel,
    openNews: (String) -> Unit,
    openVideo: (String) -> Unit,
    openGallery: (String) -> Unit,
    go: (String) -> Unit
) {
    val fa = Fa.current
    val news by vm.news.collectAsStateWithLifecycle()
    val videos by vm.videos.collectAsStateWithLifecycle()
    val gallery by vm.gallery.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val lastSyncAt by vm.lastSyncAt.collectAsStateWithLifecycle()
    val latestNews = news.firstOrNull()
    val latestVideo = videos.firstOrNull()
    val latestTrailer = videos.firstOrNull { it.category == VideoCat.TRAILERS && it.id != latestVideo?.id }
        ?: videos.firstOrNull { it.category == VideoCat.TRAILERS }
    val newImages = gallery.filter { it.imageUrl.isNotBlank() && it.category != GalleryCat.CHARACTER }.take(8)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(t("Latest Updates", "آخرین به‌روزرسانی‌ها"), Modifier.weight(1f))
            if (lastSyncAt > 0L) {
                Text(
                    formatRelativeTime(lastSyncAt, fa),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (latestNews == null && latestVideo == null && newImages.isEmpty()) {
            Panel {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (syncing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                        else Icon(painterResource(if (online) R.drawable.ic_news else R.drawable.ic_cloud_off), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            when {
                                syncing -> t("Fetching the latest official news, videos and images…", "در حال دریافت آخرین اخبار، ویدیوها و تصاویر رسمی…")
                                !online -> t("You're offline. Connect once to load news, videos and the gallery.", "آفلاین هستید. برای دریافت اخبار، ویدیوها و گالری یک‌بار به اینترنت وصل شوید.")
                                else -> t("No updates yet. Open the News Center and tap refresh to sync.", "هنوز محتوایی نیست. مرکز اخبار را باز کنید و به‌روزرسانی را بزنید.")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionChip(t("News Center", "مرکز اخبار"), R.drawable.ic_news) { go("news") }
                        ActionChip(t("Videos", "ویدیوها"), R.drawable.ic_film) { go("videos") }
                        ActionChip(t("Gallery", "گالری"), R.drawable.ic_gallery) { go("gallery") }
                    }
                }
            }
            return@Column
        }
        if (latestNews != null) {
            LatestNewsHeroCard(latestNews) { openNews(latestNews.id) }
            val nextNews = news.drop(1).take(2)
            if (nextNews.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    nextNews.forEach { e -> CompactNewsCard(e, { openNews(e.id) }, Modifier.fillMaxWidth()) }
                }
            }
        }
        if (latestVideo != null) {
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                UpdateVideoCard(
                    t("LATEST VIDEO", "آخرین ویدیو"),
                    latestVideo,
                    { openVideo(latestVideo.id) },
                    Modifier.weight(1f).fillMaxHeight()
                )
                if (latestTrailer != null) {
                    UpdateVideoCard(
                        t("LATEST TRAILER", "آخرین تریلر"),
                        latestTrailer,
                        { openVideo(latestTrailer.id) },
                        Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
        }
        if (newImages.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        t("Newest images", "جدیدترین تصاویر"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        t("Open gallery →", "بازکردن گالری ←"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { go("gallery") }.padding(6.dp)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(newImages, key = { it.id }) { g -> LatestImageTile(g) { openGallery(g.id) } }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionChip(t("All news", "همه اخبار"), R.drawable.ic_news) { go("news") }
            ActionChip(t("All videos", "همه ویدیوها"), R.drawable.ic_film) { go("videos") }
            ActionChip(t("Gallery", "گالری"), R.drawable.ic_gallery) { go("gallery") }
        }
    }
}

@Composable
private fun LatestNewsHeroCard(e: NewsEntity, onOpen: () -> Unit) {
    val fa = Fa.current
    Card(
        onClick = onOpen,
        shape = Cut,
        modifier = Modifier.fillMaxWidth(),
        colors = cardColors(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            Box {
                RemoteImage(e.imageUrl, e.title, Modifier.fillMaxWidth().aspectRatio(16f / 9f), shape = RectangleShape, maxPx = 960)
                Box(
                    Modifier.align(Alignment.TopStart).padding(10.dp).clip(CutSmall).background(Amber).padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(t("LATEST NEWS", "آخرین خبر"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, color = Color(0xFF1A1200), letterSpacing = 0.8.sp)
                }
            }
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(e.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (e.summary.isNotBlank()) {
                    Text(e.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    newsCatLabel(e.category, fa) + " · " + contentSourceShortName(e.sourceId) + " · " + formatContentDate(e.publishedAt, fa),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LatestImageTile(g: GalleryEntity, onOpen: () -> Unit) {
    Column(Modifier.width(128.dp).clickable(onClick = onOpen), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        RemoteImage(g.thumbUrl.ifBlank { g.imageUrl }, g.title, Modifier.size(128.dp, 92.dp), shape = CutSmall, maxPx = 360)
        Text(
            galleryCatLabel(g.category, Fa.current),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(g.title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Compact quick-access card used on Home (Operators / Weapons & gear). */
@Composable
fun QuickLinkCard(title: String, subtitle: String, icon: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Panel(modifier, onClick = onClick) {
        Row(
            Modifier.fillMaxWidth().fillMaxHeight().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(painterResource(icon), null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
