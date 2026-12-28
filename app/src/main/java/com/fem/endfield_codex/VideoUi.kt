package com.fem.endfield_codex

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private const val VIDEOS_PAGE = 10

@Composable
private fun ContentTypeTag(type: String) {
    val fa = Fa.current
    val label = when (type) {
        "short" -> if (fa) "کوتاه" else "Short"
        "stream" -> if (fa) "پخش زنده" else "Live"
        else -> return
    }
    Tag(label)
}

@Composable
fun VideoCard(v: VideoEntity, onOpen: () -> Unit, onFavorite: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val fa = Fa.current
    val duration = v.durationSeconds?.takeIf { it > 0 }?.let { formatVideoDuration(it) }
    Card(
        onClick = onOpen,
        shape = Cut,
        modifier = modifier.fillMaxWidth(),
        colors = cardColors(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            Box {
                RemoteImage(v.thumbnailUrl, v.title, Modifier.fillMaxWidth().aspectRatio(16f / 9f), shape = RectangleShape, maxPx = 720)
                Box(
                    Modifier.align(Alignment.Center).size(46.dp).clip(CutSmall).background(Color(0xCC0D1014)),
                    contentAlignment = Alignment.Center
                ) { Icon(painterResource(R.drawable.ic_play), null, Modifier.size(24.dp), tint = Amber) }
                if (v.isNew) NewBadge(Modifier.align(Alignment.TopStart).padding(10.dp))
                Box(
                    Modifier.align(Alignment.BottomStart).padding(10.dp).clip(CutSmall)
                        .background(Color(0xCC0D1014)).padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(videoCatLabel(v.category, fa), style = MaterialTheme.typography.labelSmall, color = Amber, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                if (duration != null) {
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(10.dp).clip(CutSmall)
                            .background(Color(0xCC0D1014)).padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(faDigits(duration), style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
            Column(Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f).padding(end = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(v.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            v.channelName + " · " + formatContentDate(v.publishedAt, fa),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { onFavorite(!v.favorite) }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            painterResource(if (v.favorite) R.drawable.ic_star_filled else R.drawable.ic_star),
                            t("Favorite", "علاقه‌مندی"),
                            Modifier.size(21.dp),
                            tint = if (v.favorite) Amber else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ContentTypeTag(v.contentType)
                    if (v.viewCount != null && v.viewCount!! > 0) Tag(formatViewCount(v.viewCount!!, fa))
                    Text(
                        contentSourceShortName(v.sourceId),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun VideosScreen(vm: ContentViewModel, openVideo: (String) -> Unit) {
    val fa = Fa.current
    val all by vm.videos.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val videosHasMore by vm.videosHasMore.collectAsStateWithLifecycle()
    val loadingMore by vm.loadingMoreVideos.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var source by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var visible by rememberSaveable { mutableIntStateOf(VIDEOS_PAGE) }
    LaunchedEffect(query, category, source, favoritesOnly) { visible = VIDEOS_PAGE }
    val filtered = remember(all, query, category, source, favoritesOnly) {
        val q = query.trim().lowercase()
        all.filter { v ->
            (category.isBlank() || v.category == category) &&
                (source.isBlank() || v.sourceId == source) &&
                (!favoritesOnly || v.favorite) &&
                (q.isBlank() || v.title.lowercase().contains(q) || v.description.lowercase().contains(q) ||
                    v.channelName.lowercase().contains(q))
        }
    }
    val shown = filtered.take(visible)
    val sources = remember(all) { all.map { it.sourceId }.distinct() }
    val allLabel = t("All", "همه")
    val categories = remember(fa) { listOf("" to allLabel) + VideoCat.all.map { it to videoCatLabel(it, fa) } }

    Screen {
        item {
            PageHeader(
                t("WATCH", "تماشا"),
                t("Video Center", "مرکز ویدیوها"),
                t("Official trailers, gameplay, character stories and livestreams — playable inside the app.", "تریلرها، گیم‌پلی، داستان شخصیت‌ها و پخش‌های زنده رسمی — قابل پخش در داخل برنامه.")
            )
        }
        item { SyncBar(vm) }
        item {
            SearchField(
                value = query,
                onChange = { query = it },
                label = t("Search videos", "جستجوی ویدیو"),
                placeholder = t("Title, channel or description", "عنوان، کانال یا توضیحات")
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
                Chip(t("Favorites", "موردعلاقه‌ها"), favoritesOnly, { favoritesOnly = !favoritesOnly })
            }
        }
        if (all.isNotEmpty()) {
            item {
                Text(
                    if (fa) "${persianNumber(filtered.size)} ویدیو از ${persianNumber(sources.size)} منبع"
                    else "${filtered.size} videos from ${sources.size} sources",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        when {
            all.isEmpty() && syncing -> item { LoadingPanel(t("Loading official videos…", "در حال دریافت ویدیوهای رسمی…")) }
            all.isEmpty() -> item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EmptyState(
                        R.drawable.ic_film,
                        t("No videos yet", "هنوز ویدیویی نیست"),
                        if (online) t("Tap refresh to load official trailers and videos from the website and YouTube channels.", "برای دریافت تریلرها و ویدیوهای رسمی از سایت و کانال‌های یوتیوب دکمه به‌روزرسانی را بزنید.")
                        else t("You're offline. Saved videos will appear here after the first sync.", "آفلاین هستید. پس از اولین همگام‌سازی، ویدیوهای ذخیره‌شده اینجا نمایش داده می‌شوند.")
                    )
                    ActionChip(t("Refresh now", "به‌روزرسانی"), R.drawable.ic_refresh, onClick = { vm.refresh() }, modifier = Modifier.fillMaxWidth())
                }
            }
            filtered.isEmpty() -> item {
                EmptyState(
                    R.drawable.ic_search,
                    t("No videos match", "ویدیویی مطابق فیلترها نیست"),
                    t("Clear the search or pick another category or source.", "جستجو را پاک کنید یا دسته و منبع دیگری انتخاب کنید.")
                )
            }
            else -> {
                items(shown, key = { it.id }) { v ->
                    VideoCard(v, { openVideo(v.id) }, { vm.toggleVideoFavorite(v.id, it) }, Modifier.animateItem())
                }
                if (shown.size < filtered.size) {
                    item {
                        LoadMoreButton(
                            if (fa) "نمایش بیشتر (${persianNumber(filtered.size - shown.size)} مورد)"
                            else "Load more (${filtered.size - shown.size} remaining)"
                        ) { visible += VIDEOS_PAGE }
                    }
                } else if (videosHasMore) {
                    item {
                        if (loadingMore) LoadingPanel(t("Loading more videos from YouTube…", "در حال دریافت ویدیوهای بیشتر از یوتیوب…"))
                        else LoadMoreButton(t("Load more from YouTube Data API", "دریافت بیشتر از YouTube Data API")) { vm.loadMoreVideos() }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Video detail + in-app player

private fun playerErrorText(code: Int, fa: Boolean): String = when (code) {
    2 -> if (fa) "شناسه ویدیو نامعتبر است." else "This video id is invalid."
    5 -> if (fa) "پخش‌کننده HTML5 این ویدیو با خطا مواجه شد." else "The HTML5 player could not play this video."
    100 -> if (fa) "این ویدیو حذف شده یا خصوصی است." else "This video is no longer available (removed or private)."
    101, 150 -> if (fa) "مالک ویدیو اجازه پخش جاسازی‌شده را نداده است." else "The owner does not allow this video to be played in embedded players."
    -2 -> if (fa) "صفحه پخش‌کننده بارگذاری نشد. اتصال اینترنت را بررسی کنید." else "The player page could not be loaded. Check your internet connection."
    -3 -> if (fa) "اسکریپت رسمی پخش‌کننده یوتیوب بارگذاری نشد." else "YouTube's official player script could not be loaded."
    else -> if (fa) "پخش این ویدیو در برنامه ممکن نشد." else "This video could not be played inside the app."
}

private fun clockText(seconds: Float, fa: Boolean): String {
    val s = seconds.coerceAtLeast(0f).toInt()
    val text = formatVideoDuration(s).ifBlank { "0:00" }
    return if (fa) faDigits(text) else text
}

@Composable
fun VideoDetailScreen(vm: ContentViewModel, id: String, openVideo: (String) -> Unit) {
    val fa = Fa.current
    val context = LocalContext.current
    val entity by vm.observeVideo(id).collectAsStateWithLifecycle(initialValue = null)
    val allVideos by vm.videos.collectAsStateWithLifecycle()
    val fullscreenState = LocalFullscreen.current
    var fullscreen by remember(id) { mutableStateOf(false) }
    val playerController = remember(id) { YouTubePlayerController() }
    var reloadNonce by remember(id) { mutableIntStateOf(0) }
    var playerReady by remember(id) { mutableStateOf(false) }
    var playerState by remember(id) { mutableIntStateOf(YtState.UNSTARTED) }
    var currentSec by remember(id) { mutableFloatStateOf(0f) }
    var durationSec by remember(id) { mutableFloatStateOf(0f) }
    var bufferedFraction by remember(id) { mutableFloatStateOf(0f) }
    var playerError by remember(id) { mutableIntStateOf(0) }
    var muted by remember(id) { mutableStateOf(false) }
    var volume by remember(id) { mutableFloatStateOf(1f) }
    var scrubFraction by remember(id) { mutableStateOf<Float?>(null) }
    var descriptionExpanded by remember(id) { mutableStateOf(false) }
    var notice by remember(id) { mutableStateOf<String?>(null) }

    val v = entity
    LaunchedEffect(id) {
        vm.markVideoSeen(id)
    }

    // Fullscreen: hide app bars (via LocalFullscreen) and system bars, restore afterwards.
    DisposableEffect(fullscreen) {
        fullscreenState.value = fullscreen
        val window = (context as? Activity)?.window
        val insets = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (fullscreen) {
            insets?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insets?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            insets?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (fullscreen) insets?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(Unit) {
        onDispose { fullscreenState.value = false }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (playerState == YtState.PLAYING || playerState == YtState.BUFFERING) playerController.pause()
    }

    if (v == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    val validVideo = ParseHelpers.isValidYoutubeId(v.videoId)
    val youtubeUrl = if (validVideo) ContentActions.youtubeWatchUrl(v.videoId) else v.url
    val shareText = "${v.title}\n$youtubeUrl\n— ${t("via Endfield Codex", "از Endfield Codex")}"
    val openErrorText = t("No browser or YouTube app available to open this link.", "مرورگر یا برنامه یوتیوب برای بازکردن این لینک موجود نیست.")
    val shareErrorText = t("No app available to share with.", "برنامه‌ای برای اشتراک‌گذاری موجود نیست.")
    val related = remember(allVideos, v.id, v.category) {
        (allVideos.filter { it.id != v.id && it.category == v.category } + allVideos.filter { it.id != v.id && it.category != v.category }).distinctBy { it.id }.take(6)
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val playerHeight = (maxWidth - 32.dp) * 9f / 16f
        val playerShape = if (fullscreen) RectangleShape else Cut

        // ---- Player layer: always the first child in the same composition slot so fullscreen never reloads the WebView.
        Box(
            Modifier
                .then(
                    if (fullscreen) Modifier.fillMaxSize().zIndex(4f)
                    else Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth().height(playerHeight)
                )
                .background(Color.Black)
                .clip(playerShape)
                .then(if (fullscreen) Modifier else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, Cut))
        ) {
            val showError = !validVideo || playerError != 0
            if (!showError) {
                YouTubePlayerView(
                    videoId = v.videoId,
                    controller = playerController,
                    reloadKey = reloadNonce,
                    modifier = Modifier.fillMaxSize(),
                    onReady = { d ->
                        playerReady = true
                        if (d > 0f) durationSec = d
                    },
                    onState = { s ->
                        playerState = s
                        if (s == YtState.PLAYING) playerError = 0
                    },
                    onTime = { t, d ->
                        currentSec = t
                        if (d > 0f) durationSec = d
                    },
                    onBuffer = { f -> bufferedFraction = f },
                    onError = { code -> playerError = if (code == 0) -1 else code }
                )

                // Big center play / replay overlay before playback starts or while paused.
                val showBigPlay = scrubFraction == null &&
                    (playerState == YtState.UNSTARTED || playerState == YtState.CUED || playerState == YtState.PAUSED || playerState == YtState.ENDED)
                if (showBigPlay) {
                    Box(
                        Modifier.align(Alignment.Center).size(68.dp).clip(Cut)
                            .background(Color(0xCC0D1014)).border(1.dp, Amber.copy(alpha = 0.7f), Cut)
                            .clickable {
                                if (playerState == YtState.ENDED) {
                                    playerController.seekTo(0f)
                                }
                                playerController.play()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painterResource(if (playerState == YtState.ENDED) R.drawable.ic_refresh else R.drawable.ic_play),
                            t("Play", "پخش"), Modifier.size(32.dp), tint = Amber
                        )
                    }
                }
                if (playerState == YtState.BUFFERING) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center), color = Amber, strokeWidth = 2.dp)
                }

                // Top scrim with title (mainly for fullscreen) + exit-fullscreen button
                Row(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color(0xB3000000), Color.Transparent)))
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        v.title,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (fullscreen) {
                        IconButton(onClick = { fullscreen = false }, modifier = Modifier.size(40.dp)) {
                            Icon(painterResource(R.drawable.ic_fullscreen_exit), t("Exit fullscreen", "خروج از تمام‌صفحه"), tint = Color.White)
                        }
                    }
                }

                // Bottom controls: seek bar, play/pause, mute, volume, fullscreen, open on YouTube.
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    val fraction = when {
                        scrubFraction != null -> scrubFraction!!
                        durationSec > 0f -> (currentSec / durationSec).coerceIn(0f, 1f)
                        else -> 0f
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(clockText(scrubFraction?.let { it * durationSec } ?: currentSec, fa), style = MaterialTheme.typography.labelSmall, color = Color.White)
                        Slider(
                            value = fraction,
                            onValueChange = { if (durationSec > 0f) scrubFraction = it },
                            onValueChangeFinished = {
                                val target = scrubFraction
                                if (target != null && durationSec > 0f) {
                                    playerController.seekTo(target * durationSec)
                                    currentSec = target * durationSec
                                }
                                scrubFraction = null
                            },
                            enabled = durationSec > 0f,
                            modifier = Modifier.weight(1f).height(30.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = Amber,
                                activeTrackColor = Amber,
                                inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                                disabledThumbColor = Amber.copy(alpha = 0.5f),
                                disabledActiveTrackColor = Amber.copy(alpha = 0.4f),
                                disabledInactiveTrackColor = Color.White.copy(alpha = 0.18f)
                            )
                        )
                        Text(clockText(durationSec, fa), style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val playing = playerState == YtState.PLAYING || playerState == YtState.BUFFERING
                        IconButton(
                            onClick = {
                                if (playerState == YtState.ENDED) playerController.seekTo(0f)
                                if (playing) playerController.pause() else playerController.play()
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play),
                                if (playing) t("Pause", "توقف") else t("Play", "پخش"),
                                Modifier.size(22.dp), tint = Amber
                            )
                        }
                        IconButton(
                            onClick = {
                                muted = !muted
                                if (muted) playerController.mute() else {
                                    playerController.setVolume(if (volume <= 0.01f) 1f else volume)
                                    if (volume <= 0.01f) volume = 1f
                                }
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                painterResource(if (muted || volume <= 0.01f) R.drawable.ic_volume_off else R.drawable.ic_volume_on),
                                t("Mute", "بی‌صدا"),
                                Modifier.size(21.dp), tint = Color.White
                            )
                        }
                        Slider(
                            value = if (muted) 0f else volume,
                            onValueChange = { nv ->
                                volume = nv
                                muted = nv <= 0.01f
                                playerController.setVolume(nv)
                            },
                            modifier = Modifier.weight(1f).height(28.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Amber,
                                inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                            )
                        )
                        IconButton(onClick = { fullscreen = !fullscreen }, modifier = Modifier.size(40.dp)) {
                            Icon(
                                painterResource(if (fullscreen) R.drawable.ic_fullscreen_exit else R.drawable.ic_fullscreen),
                                if (fullscreen) t("Exit fullscreen", "خروج از تمام‌صفحه") else t("Fullscreen", "تمام‌صفحه"),
                                Modifier.size(21.dp), tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = { if (!ContentActions.openExternal(context, youtubeUrl)) notice = openErrorText },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(painterResource(R.drawable.ic_open_external), t("Open on YouTube", "بازکردن در یوتیوب"), Modifier.size(20.dp), tint = Color.White)
                        }
                    }
                }
            } else {
                // Graceful fallback: thumbnail + reason + open on YouTube / retry
                RemoteImage(v.thumbnailUrl, v.title, Modifier.fillMaxSize(), shape = RectangleShape, maxPx = 1080, contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Color(0xCC0A0C0E)))
                Column(
                    Modifier.align(Alignment.Center).padding(horizontal = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(painterResource(R.drawable.ic_alert), null, Modifier.size(26.dp), tint = Amber)
                    Text(
                        if (!validVideo) t("Video link unavailable", "لینک ویدیو در دسترس نیست") else t("Playback unavailable in app", "پخش در برنامه ممکن نیست"),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center
                    )
                    if (validVideo) {
                        Text(playerErrorText(playerError, fa), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.82f), textAlign = TextAlign.Center)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ActionChip(t("Open on YouTube", "بازکردن در یوتیوب"), R.drawable.ic_open_external) {
                            if (!ContentActions.openExternal(context, youtubeUrl)) notice = openErrorText
                        }
                        if (validVideo) {
                            ActionChip(t("Retry", "تلاش دوباره"), R.drawable.ic_refresh) {
                                playerError = 0
                                playerReady = false
                                playerState = YtState.UNSTARTED
                                playerController.release()
                                reloadNonce++
                            }
                        }
                    }
                }
            }
        }

        // ---- Page content below the player (hidden while fullscreen)
        if (!fullscreen) {
            LazyColumn(
                Modifier.fillMaxSize().padding(top = playerHeight + 24.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    PageHeader(
                        videoCatLabel(v.category, fa).uppercase() + " · " + v.channelName.uppercase(),
                        v.title
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Tag(videoCatLabel(v.category, fa))
                            ContentTypeTag(v.contentType)
                            Tag(formatContentDate(v.publishedAt, fa, withTime = true))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            v.durationSeconds?.takeIf { it > 0 }?.let { Tag(faDigits(formatVideoDuration(it))) }
                            v.viewCount?.takeIf { it > 0 }?.let { Tag(formatViewCount(it, fa)) }
                            Text(
                                v.channelName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActionChip(
                                if (v.favorite) t("Favorited", "در موردعلاقه‌ها") else t("Favorite", "علاقه‌مندی"),
                                if (v.favorite) R.drawable.ic_star_filled else R.drawable.ic_star,
                                selected = v.favorite
                            ) { vm.toggleVideoFavorite(v.id, !v.favorite) }
                            ActionChip(t("Share", "اشتراک‌گذاری"), R.drawable.ic_share) {
                                if (!ContentActions.shareText(context, shareText, v.title)) notice = shareErrorText
                            }
                            ActionChip(t("Open on YouTube", "بازکردن در یوتیوب"), R.drawable.ic_open_external) {
                                if (!ContentActions.openExternal(context, youtubeUrl)) notice = openErrorText
                            }
                        }
                        notice?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    }
                }
                item {
                    Panel {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                t("ABOUT THIS VIDEO", "درباره این ویدیو"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                letterSpacing = 1.3.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (v.description.isNotBlank()) {
                                SelectionContainer {
                                    Text(
                                        v.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        lineHeight = 24.sp,
                                        maxLines = if (descriptionExpanded) Int.MAX_VALUE else 5,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (v.description.length > 220 || v.description.lines().size > 5) {
                                    Text(
                                        if (descriptionExpanded) t("Show less", "نمایش کمتر") else t("Show more", "نمایش بیشتر"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable { descriptionExpanded = !descriptionExpanded }.padding(vertical = 4.dp)
                                    )
                                }
                            } else {
                                Text(
                                    t("No description was published in the source feed. Open on YouTube to see the full description.", "توضیحی در خوراک منبع منتشر نشده است. برای دیدن توضیحات کامل، ویدیو را در یوتیوب باز کنید."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                item {
                    Panel {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                t("SOURCE & PLAYBACK", "منبع و پخش"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                letterSpacing = 1.3.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(v.channelName + " · " + contentSourceShortName(v.sourceId), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            SelectionContainer { Text(youtubeUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            Text(
                                t("Playback uses the official YouTube embedded player inside the app. Nothing is downloaded or extracted.", "پخش با پخش‌کننده رسمی جاسازی‌شده یوتیوب در داخل برنامه انجام می‌شود و هیچ ویدیویی دانلود یا استخراج نمی‌شود."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
                if (related.isNotEmpty()) {
                    item { SectionTitle(t("More videos", "ویدیوهای بیشتر")) }
                    items(related, key = { "rel-${it.id}" }) { r ->
                        VideoCard(r, { openVideo(r.id) }, { vm.toggleVideoFavorite(r.id, it) })
                    }
                }
            }
        }
    }
}
