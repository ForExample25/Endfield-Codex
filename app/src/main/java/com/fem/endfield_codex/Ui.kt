package com.fem.endfield_codex

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import androidx.compose.animation.*
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.*
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.navigation.compose.*
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import java.io.File

internal val Context.prefs by preferencesDataStore("settings")
private val Light = booleanPreferencesKey("light")
private val Persian = booleanPreferencesKey("fa")
val Fa = compositionLocalOf { false }
@Composable fun t(en: String, fa: String) = if (Fa.current) fa else en

internal val DarkColors = darkColorScheme(
    primary = Amber,
    onPrimary = Color(0xFF1F1703),
    primaryContainer = Color(0xFF3A2C0D),
    onPrimaryContainer = Color(0xFFFFDF9F),
    secondary = Color(0xFFD2C4A3),
    background = Color(0xFF0F1114),
    onBackground = Color(0xFFECEEF1),
    surface = Color(0xFF171A1E),
    onSurface = Color(0xFFECEEF1),
    surfaceVariant = Color(0xFF23272E),
    onSurfaceVariant = Color(0xFFB8BEC8),
    outline = Color(0xFF565C66),
    outlineVariant = Color(0xFF30353C),
    surfaceContainerLowest = Color(0xFF0A0C0E),
    surfaceContainerLow = Color(0xFF121519),
    surfaceContainer = Color(0xFF171A1E),
    surfaceContainerHigh = Color(0xFF1D2126),
    surfaceContainerHighest = Color(0xFF242930)
)

internal val LightColors = lightColorScheme(
    primary = Color(0xFF8A5A00),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE2B0),
    onPrimaryContainer = Color(0xFF2B1B00),
    secondary = Color(0xFF6B5F48),
    background = Color(0xFFF4F2EC),
    onBackground = Color(0xFF1B1C1E),
    surface = Color(0xFFFFFDF7),
    onSurface = Color(0xFF1B1C1E),
    surfaceVariant = Color(0xFFE9E4D8),
    onSurfaceVariant = Color(0xFF4E4A41),
    outline = Color(0xFF7D776B),
    outlineVariant = Color(0xFFD3CCBD),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAF7F0),
    surfaceContainer = Color(0xFFF4F0E7),
    surfaceContainerHigh = Color(0xFFEDE8DD),
    surfaceContainerHighest = Color(0xFFE6E0D4)
)

// Localization helpers for structured data values stored in English.
/** Normalizes Persian/Arabic-Indic digits to Latin; numerals stay Latin in both languages. */
fun faDigits(s: String): String = buildString(s.length) {
    for (ch in s) append(
        when (ch) {
            in '۰'..'۹' -> '0' + (ch - '۰')
            in '٠'..'٩' -> '0' + (ch - '٠')
            else -> ch
        }
    )
}
fun persianNumber(n: Int) = n.toString()

fun locRole(v: String, fa: Boolean) = if (!fa) v else when (v) {
    "Guard" -> "گارد"
    "Caster" -> "کستر"
    "Striker" -> "مهاجم"
    "Defender" -> "مدافع"
    "Supporter", "Support" -> "حامی"
    "Vanguard" -> "پیشرو"
    "Specialist" -> "متخصص"
    else -> v
}

fun locElement(v: String, fa: Boolean) = if (!fa) v else when (v) {
    "Physical" -> "فیزیکی"
    "Electric" -> "الکتریکی"
    "Heat" -> "گرما"
    "Cryo" -> "سرما"
    "Nature" -> "طبیعت"
    else -> v
}

fun locWeapon(v: String, fa: Boolean) = if (!fa) when (v) {
    "Handcannon" -> "Hand Cannon"
    "Greatsword" -> "Great Sword"
    else -> v
} else when (v) {
    "Sword" -> "شمشیر"
    "Arts Unit" -> "یونیت آرتس"
    "Greatsword", "Great Sword" -> "شمشیر بزرگ"
    "Polearm" -> "نیزه"
    "Handgun", "Handcannon", "Hand Cannon" -> "تفنگ دستی"
    else -> v
}

fun locGender(v: String, fa: Boolean) = if (!fa) v else when (v) {
    "Male" -> "مرد"
    "Female" -> "زن"
    else -> v
}

fun locRace(v: String, fa: Boolean) = if (!fa) v else when (v) {
    "Anasa" -> "آناسا"
    "Anaty" -> "آناتی"
    "Caprinae" -> "کاپرینه"
    "Cautus" -> "کاوتوس"
    "Feline" -> "فلین"
    "Kuranta" -> "کورانتا"
    "Kylin" -> "کیلین"
    "Liberi" -> "لیبری"
    "Lung" -> "لانگ"
    "Lupo" -> "لوپو"
    "Perro" -> "پررو"
    "Phidia" -> "فیدیا"
    "Sankta" -> "سانکتا"
    "Sarkaz" -> "سارکاز"
    "Savra" -> "ساورا"
    "Undisclosed" -> "نامشخص"
    "Ursus" -> "اورسوس"
    "Vouivre" -> "ووویر"
    "Vulpo" -> "وولوپو"
    "■■" -> "نامشخص"
    else -> v
}

fun locFaction(v: String, fa: Boolean) = if (!fa) v else when (v) {
    "Cabal of Tranquility" -> "کابال آرامش"
    "Endfield Industries" -> "اندفیلد اینداستریز"
    "Hannabit Circuit" -> "مدار هانابیت"
    "Hongshan Academy of Sciences (HAS)" -> "آکادمی علوم هونگشان (HAS)"
    "Order of Steel Oath" -> "فرمان پیمان فولاد"
    "Rhodes Island" -> "رودس آیلند"
    "Seš'qa" -> "سشکا"
    "Talos-II General Chamber of Commerce (TGCC)" -> "اتاق بازرگانی عمومی تالوس-II (TGCC)"
    "United Workers' Syndicates of Talos II" -> "اتحادیه‌های کارگری متحد تالوس-II"
    else -> v
}

fun locAttr(v: String, fa: Boolean) = if (!fa) v else when (v) {
    "Agility" -> "چابکی"
    "Intellect" -> "هوش"
    "Strength" -> "قدرت"
    "Will" -> "اراده"
    else -> v
}

fun locBirthdate(v: String, fa: Boolean): String {
    if (!fa) return v
    if (v == "Same as the Endmin's") return "همانند Endmin"
    if (v == "■■") return "نامشخص"
    val months = mapOf(
        "January" to "ژانویه",
        "February" to "فوریه",
        "Feb." to "فوریه",
        "March" to "مارس",
        "April" to "آوریل",
        "May" to "مه",
        "June" to "ژوئن",
        "July" to "ژوئیه",
        "August" to "اوت",
        "September" to "سپتامبر",
        "October" to "اکتبر",
        "November" to "نوامبر",
        "December" to "دسامبر"
    )
    val parts = v.trim().split(" ", limit = 2)
    if (parts.size == 2) {
        val month = months[parts[0]]
        val day = parts[1].toIntOrNull()
        if (month != null && day != null) return "${faDigits(day.toString())} $month"
    }
    return v
}

fun locTag(v: String, fa: Boolean) = if (!fa) v else when (v) {
    "Amp" -> "تقویت"
    "Arts Burst" -> "انفجار آرتس"
    "Arts Susc." -> "آسیب‌پذیری آرتس"
    "Breach" -> "نفوذ"
    "Combust" -> "اشتعال"
    "Corrode" -> "خوردگی"
    "Crit" -> "کریتیکال"
    "Crowd Control" -> "کنترل جمعیت"
    "Crush" -> "خرد کردن"
    "Cryo Infliction" -> "اعمال سرما"
    "Damage Dealer" -> "دمیج‌دیلر"
    "Electric Infliction" -> "اعمال الکتریسیته"
    "Electrify" -> "برق‌گرفتگی"
    "HP Treatment" -> "درمان HP"
    "Heat Infliction" -> "اعمال گرما"
    "Knock Down" -> "زمین‌زدن"
    "Lift" -> "معلق کردن"
    "Link" -> "پیوند"
    "Nature Infliction" -> "اعمال طبیعت"
    "PHY Susc." -> "آسیب‌پذیری فیزیکی"
    "Protect" -> "محافظت"
    "SP Recovery" -> "بازیابی SP"
    "Shield" -> "سپر"
    "Solidify" -> "انجماد"
    "Stagger" -> "گیج‌کردن"
    "Susceptibility" -> "آسیب‌پذیری"
    "Vulnerable" -> "آسیب‌پذیر"
    "Weakness" -> "ضعف"
    else -> v
}

/** Project star icon (Lucide), repeated for the item's rarity. */
@Composable fun RarityStars(
    rarity: Int,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    iconSize: Dp = 14.dp,
    spacing: Dp = 2.dp
) {
    if (rarity <= 0) return
    val description = if (Fa.current) "${persianNumber(rarity)} ستاره" else "$rarity stars"
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(rarity) { i ->
            Icon(
                painterResource(R.drawable.ic_rarity_star),
                contentDescription = if (i == 0) description else null,
                modifier = Modifier.size(iconSize),
                tint = tint
            )
        }
    }
}

/** Number + project star icon, used in filter chips and menus. */
@Composable fun RarityLabel(value: String) {
    val rarity = value.toIntOrNull() ?: return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            if (Fa.current) persianNumber(rarity) else rarity.toString(),
            style = LocalTextStyle.current,
            color = LocalContentColor.current
        )
        RarityStars(rarity, tint = LocalContentColor.current, iconSize = 14.dp, spacing = 1.dp)
    }
}

/** Rarity accent colours (rarity palette). */
fun rarityColor(rarity: Int): Color = when {
    rarity >= 6 -> Color(0xFFE5483A) // 6★ red
    rarity == 5 -> Color(0xFFEAB338) // 5★ gold
    rarity == 4 -> Color(0xFF9A6BFF) // 4★ purple
    rarity == 3 -> Color(0xFF4E9BE8) // 3★ blue
    rarity == 2 -> Color(0xFF4CAF7A) // 2★ green
    else -> Color(0xFF8A94A6) // 1★ / unknown
}

/** Item card with rarity-tinted background strip, glow border and a minimal sheen sweep. */
@Composable fun RarityCard(
    rarity: Int,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val accent = rarityColor(rarity)
    val base = MaterialTheme.colorScheme.surfaceContainer
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val washStart = if (dark) 0.56f else 0.30f
    val washMid = if (dark) 0.16f else 0.08f
    val sheenAlpha = if (dark) 0.12f else 0.28f
    val border = BorderStroke(1.dp, accent.copy(alpha = if (dark) 0.62f else 0.50f))
    val sheen by rememberInfiniteTransition(label = "rarity-sheen").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sheen"
    )
    val body: @Composable () -> Unit = {
        Box(
            Modifier.fillMaxWidth().clip(Cut).drawBehind {
                val w = size.width
                val h = size.height
                val rtl = layoutDirection == LayoutDirection.Rtl
                val wash = if (rtl) Brush.horizontalGradient(
                    1f to accent.copy(alpha = washStart),
                    0.58f to accent.copy(alpha = washMid),
                    0.16f to Color.Transparent,
                    0f to Color.Transparent
                ) else Brush.horizontalGradient(
                    0f to accent.copy(alpha = washStart),
                    0.42f to accent.copy(alpha = washMid),
                    0.84f to Color.Transparent,
                    1f to Color.Transparent
                )
                drawRect(wash)
                val stripe = 4.dp.toPx()
                val x = if (rtl) w - stripe else 0f
                drawRect(accent, Offset(x, 0f), Size(stripe, h))
                val band = w * 0.16f
                val sweep = (w + band * 2f) * sheen
                val cx = if (rtl) w + band - sweep else -band + sweep
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = sheenAlpha), Color.Transparent),
                        start = Offset(cx - band, 0f),
                        end = Offset(cx + band, h * 0.85f)
                    )
                )
            }
        ) { content() }
    }
    if (onClick != null) {
        Card(
            onClick = onClick,
            shape = Cut,
            modifier = modifier,
            colors = CardDefaults.cardColors(containerColor = base),
            border = border
        ) { body() }
    } else {
        Card(
            shape = Cut,
            modifier = modifier,
            colors = CardDefaults.cardColors(containerColor = base),
            border = border
        ) { body() }
    }
}

// Official game category icons in full builds; Lucide-derived neutral placeholders in source-only builds.
fun roleIcon(role: String): Int? = when (role) {
    "Guard" -> R.drawable.ic_class_guard
    "Caster" -> R.drawable.ic_class_caster
    "Striker" -> R.drawable.ic_class_striker
    "Defender" -> R.drawable.ic_class_defender
    "Specialist" -> R.drawable.ic_class_specialist
    "Support", "Supporter" -> R.drawable.ic_class_support
    "Vanguard" -> R.drawable.ic_class_vanguard
    else -> null
}

fun elementIcon(element: String): Int? = when (element) {
    "Physical" -> R.drawable.ic_element_physical
    "Electric" -> R.drawable.ic_element_electric
    "Heat" -> R.drawable.ic_element_heat
    "Cryo" -> R.drawable.ic_element_cryo
    "Nature" -> R.drawable.ic_element_nature
    else -> null
}

/** Element accent colours used by the generic element placeholder icons and tags. */
fun elementColor(element: String): Color = when (element) {
    "Physical" -> Color(0xFFF2F4F7) // white
    "Electric" -> Color(0xFFF5C518) // yellow
    "Heat" -> Color(0xFFF25C36) // orange / red
    "Cryo" -> Color(0xFF2ED9E8) // light blue
    "Nature" -> Color(0xFFB4E63C) // green
    else -> Color(0xFFB8BEC8)
}

/** Theme-aware tint for element icons: accent colours in dark theme, slightly deepened for contrast on light surfaces. */
@Composable fun elementTint(element: String): Color {
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) return elementColor(element)
    return when (element) {
        "Physical" -> Color(0xFF3F464F)
        "Electric" -> Color(0xFFB07D00)
        "Heat" -> Color(0xFFD4451F)
        "Cryo" -> Color(0xFF0A8FA3)
        "Nature" -> Color(0xFF5C9413)
        else -> Color(0xFF4E5560)
    }
}

/** Class placeholder icons use a neutral tint (light grey on dark surfaces, dark grey on light). */
@Composable fun roleTint(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFFD9DCE1) else Color(0xFF3F464F)

fun weaponIcon(weapon: String): Int? = when (weapon) {
    "Sword" -> R.drawable.ic_weapon_sword
    "Arts Unit" -> R.drawable.ic_weapon_arts_unit
    "Greatsword", "Great Sword" -> R.drawable.ic_weapon_great_sword
    "Polearm" -> R.drawable.ic_weapon_polearm
    "Handgun", "Handcannon", "Hand Cannon" -> R.drawable.ic_weapon_handcannon
    else -> null
}

@Composable fun kindLabel(kind: String) = when (kind) {
    "weapon" -> t("WEAPON", "سلاح")
    "gear" -> t("GEAR", "تجهیزات")
    else -> t("GUIDE", "راهنما")
}

fun teamDisplayName(id: String) = id.split("_").filter { it.isNotBlank() }.joinToString(" ") { word ->
    word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        installSplashScreen()
        super.onCreate(s)
        enableEdgeToEdge()
        setContent {
            val p by prefs.data.collectAsStateWithLifecycle(null)
            val light = p?.get(Light) == true
            val fa = p?.get(Persian) == true
            var splashDone by rememberSaveable { mutableStateOf(false) }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = light && splashDone
                    isAppearanceLightNavigationBars = light && splashDone
                }
            }
            CompositionLocalProvider(
                Fa provides fa,
                LocalLayoutDirection provides if (fa) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                MaterialTheme(
                    colorScheme = endfieldColors(light),
                    typography = endfieldTypography(fa)
                ) {
                    Box(Modifier.fillMaxSize()) {
                        App(light, fa)
                        if (!splashDone) AppSplash { splashDone = true }
                    }
                }
            }
        }
    }
}

@Composable fun App(light: Boolean, fa: Boolean, vm: OperatorsViewModel = viewModel(), contentVm: ContentViewModel = viewModel()) {
    val ops by vm.operators.collectAsStateWithLifecycle()
    val entries by vm.entries.collectAsStateWithLifecycle()
    val catalog by vm.catalog.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val academyState = rememberAcademyState()
    val savedPrefs by context.prefs.data.collectAsStateWithLifecycle(null)
    val progress = remember(savedPrefs) { AcademyProgressCodec.fromPreferences(savedPrefs) }
    val nav = rememberNavController()
    val backEntry by nav.currentBackStackEntryAsState()
    val route = backEntry?.destination?.route
    val id = backEntry?.arguments?.getString("id")
    val fullscreenState = remember { mutableStateOf(false) }
    // Refresh online content (news/videos/gallery) in the background whenever the app returns to the foreground.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { contentVm.onAppForeground() }
    fun tab(r: String) = nav.navigate(r) {
        popUpTo(nav.graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
    val openOp: (String) -> Unit = { nav.navigate("op/$it") }
    val openEntry: (String) -> Unit = { nav.navigate("entry/$it") }
    val openWeapon: (String) -> Unit = { nav.navigate("weapon/$it") }
    val openSet: (String) -> Unit = { nav.navigate("set/$it") }
    val openPiece: (String) -> Unit = { nav.navigate("piece/$it") }
    val openNews: (String) -> Unit = { nav.navigate("news/$it") }
    val openVideo: (String) -> Unit = { nav.navigate("videos/$it") }
    val openGallery: (String) -> Unit = { nav.navigate("gallery/$it") }
    var newsTab by rememberSaveable { mutableIntStateOf(0) }
    val openAcademyLesson: (String) -> Unit = { nav.navigate("academy/lesson/$it") }
    val openAcademyStage: (String) -> Unit = { nav.navigate("academy/stage/$it") }
    val openCodexSection: (String) -> Unit = { nav.navigate("codex/$it") }
    val openCodexItem: (String) -> Unit = { nav.navigate("codex/item/$it") }
    val openTerm: (String) -> Unit = { nav.navigate("codex/glossary/$it") }
    val openEnemy: (String) -> Unit = { nav.navigate("codex/enemy/$it") }
    val openWorld: (String) -> Unit = { nav.navigate("codex/world/$it") }
    val openFactory: (String) -> Unit = { nav.navigate("codex/factory/$it") }
    val openRoute: (String) -> Unit = { r -> nav.navigate(r) }
    val markLessonComplete: (String) -> Unit = { lessonId ->
        scope.launch {
            context.prefs.edit { p ->
                p[AcademyDoneKey] = (p[AcademyDoneKey] ?: emptySet()) + lessonId
            }
        }
    }
    val recordQuizScore: (String, Int) -> Unit = { lessonId, score ->
        scope.launch {
            context.prefs.edit { p ->
                val current = AcademyProgressCodec.parseScores(p[AcademyScoresKey])
                val best = maxOf(current[lessonId] ?: 0, score)
                p[AcademyScoresKey] = AcademyProgressCodec.encodeScores(current + (lessonId to best))
            }
        }
    }
    val markLessonVisited: (String) -> Unit = { lessonId ->
        scope.launch {
            context.prefs.edit { p -> p[AcademyLastKey] = lessonId }
        }
    }
    val onLessonLink: (LessonLink) -> Unit = { link ->
        val readyCodex = (academyState as? AcademyLoadState.Ready)?.content?.codex
        val target: String? = when (link.kind) {
            "lesson" -> "academy/lesson/${link.id}"
            "op" -> "op/${link.id}"
            "entry" -> "entry/${link.id}"
            "weapon" -> "weapon/${link.id}"
            "codex" -> when (link.id) {
                "items", "glossary", "enemies", "world", "factory" -> "codex/${link.id}"
                else -> "codex/items"
            }
            "route" -> when (link.id) {
                "calc", "list", "weapons", "timeline", "settings/licenses" -> link.id
                else -> null
            }
            "materials", "currencies", "permits" -> "codex/items"
            "banners" -> "academy/lesson/banners_planning"
            "shops" -> "academy/lesson/shops_acquisition"
            "glossary" -> if (readyCodex?.glossaryById?.containsKey(link.id) == true) "codex/glossary/${link.id}" else "codex/glossary"
            "timeline" -> "timeline"
            else -> null
        }
        if (target != null) nav.navigate(target)
    }
    val academyTitle: String? = when (route) {
        "academy/stage/{id}" -> (academyState as? AcademyLoadState.Ready)?.content?.chapterById?.get(id)?.title?.t(fa)
        "academy/lesson/{id}" -> (academyState as? AcademyLoadState.Ready)?.content?.lessonById?.get(id)?.title?.t(fa)
        "codex/{section}" -> codexSectionTitle(id.orEmpty(), fa)
        "codex/item/{id}" -> (academyState as? AcademyLoadState.Ready)?.content?.codex?.itemById?.get(id)?.displayName(fa)
        "codex/glossary/{id}" -> (academyState as? AcademyLoadState.Ready)?.content?.codex?.glossaryById?.get(id)?.displayTerm(fa)
        "codex/enemy/{id}" -> (academyState as? AcademyLoadState.Ready)?.content?.codex?.enemyById?.get(id)?.displayName(fa)
        "codex/world/{id}" -> (academyState as? AcademyLoadState.Ready)?.content?.codex?.worldById?.get(id)?.name?.t(fa)
        "codex/factory/{id}" -> (academyState as? AcademyLoadState.Ready)?.content?.codex?.factoryById?.get(id)?.displayName(fa)
        else -> null
    }
    val tabs = listOf(
        Triple("home", t("Home", "خانه"), R.drawable.ic_home),
        Triple("guides", t("Guides", "راهنماها"), R.drawable.ic_guides),
        Triple("news", t("News", "اخبار"), R.drawable.ic_news),
        Triple("settings", t("Settings", "تنظیمات"), R.drawable.ic_settings)
    )
    val catalogTitle = when (route) {
        "weapon/{id}" -> catalog?.weaponById?.get(id)?.name
        "set/{id}" -> catalog?.setById?.get(id)?.name
        "piece/{id}" -> catalog?.itemById?.get(id)?.name
        else -> null
    }
    val title = tabs.find { it.first == route }?.second
        ?: mapOf(
            "timeline" to t("Timeline", "خط زمانی"), "calc" to t("Materials", "متریال‌ها"),
            "list" to t("Operators", "اپراتورها"), "weapons" to t("Weapons & gear", "سلاح‌ها و تجهیزات"),
            "news/{id}" to t("News Center", "مرکز اخبار"), "videos/{id}" to t("Video Center", "مرکز ویدیوها"),
            "gallery/{id}" to t("Media Gallery", "گالری تصاویر"),
            "settings/licenses" to t("Open Source Licenses", "مجوزهای متن‌باز")
        )[route]
        ?: academyTitle
        ?: ops.find { it.id == id }?.name
        ?: entries.find { it.id == id }?.let { t(it.title, it.titleFa) }
        ?: catalogTitle
        ?: ""
    val detail = route == "timeline" || route == "calc" || route == "list" || route == "weapons" ||
        route == "op/{id}" || route == "entry/{id}" || route == "weapon/{id}" || route == "set/{id}" ||
        route == "piece/{id}" || route == "news/{id}" || route == "videos/{id}" || route == "settings/licenses" ||
        route == "academy/stage/{id}" || route == "academy/lesson/{id}" || route == "codex/{section}" ||
        route == "codex/item/{id}" || route == "codex/glossary/{id}" || route == "codex/enemy/{id}" ||
        route == "codex/world/{id}" || route == "codex/factory/{id}"
    // Fullscreen video and the full-screen image viewer hide the app bars; the screen draws its own.
    val immersive = fullscreenState.value || route == "gallery/{id}"
    CompositionLocalProvider(LocalFullscreen provides fullscreenState) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = if (immersive) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
            topBar = { if (!immersive) TopBar(title, if (detail) ({ nav.popBackStack(); Unit }) else null) },
            bottomBar = { if (!immersive) BottomBar(tabs, route) { tab(it) } }
        ) { pad ->
            NavHost(
                nav, "home", Modifier.fillMaxSize().padding(pad),
                enterTransition = { slideIntoContainer(SlideDirection.Start, tween(220)) { it / 5 } + fadeIn(tween(220)) },
                exitTransition = { fadeOut(tween(160)) },
                popEnterTransition = { fadeIn(tween(220), initialAlpha = .6f) + scaleIn(tween(220), initialScale = .96f) },
                popExitTransition = { scaleOut(tween(220), targetScale = .9f) + slideOutOfContainer(SlideDirection.End, tween(220)) + fadeOut(tween(220)) }
            ) {
                composable("home") {
                    Home(ops, entries, catalog, contentVm, openOp, openEntry, openWeapon, openSet, openPiece, openNews, openVideo, openGallery) { r ->
                        when (r) {
                            "news" -> { newsTab = 0; tab("news") }
                            "videos" -> { newsTab = 1; tab("news") }
                            "gallery" -> { newsTab = 2; tab("news") }
                            // Tab destinations must switch tabs, not stack on top of Home.
                            else -> if (tabs.any { it.first == r }) tab(r) else nav.navigate(r)
                        }
                    }
                }
                composable("timeline") { Timeline() }
                composable("calc") { Calculator(ops) }
                composable("list") { OperatorList(ops, error, openOp) }
                composable("weapons") { WeaponsGearScreen(catalog, error, openWeapon, openSet, openPiece) }
                composable("guides") {
                    GuidesHub(
                        entries = entries,
                        academyState = academyState,
                        progress = progress,
                        onOpenLesson = openAcademyLesson,
                        onOpenStage = openAcademyStage,
                        onOpenEntry = openEntry,
                        onOpenTerm = openTerm,
                        onOpenCodexSection = openCodexSection,
                        onOpenRoute = openRoute,
                        onLessonLink = onLessonLink,
                    )
                }
                composable("academy/stage/{id}") { b ->
                    AcademyGate(academyState) { content ->
                        StageScreen(
                            chapterId = b.arguments?.getString("id").orEmpty(),
                            content = content,
                            progress = progress,
                            onOpenLesson = openAcademyLesson,
                        )
                    }
                }
                composable("academy/lesson/{id}") { b ->
                    AcademyGate(academyState) { content ->
                        LessonScreen(
                            lessonId = b.arguments?.getString("id").orEmpty(),
                            content = content,
                            progress = progress,
                            onOpenLesson = openAcademyLesson,
                            onOpenTerm = openTerm,
                            onLessonLink = onLessonLink,
                            onMarkComplete = markLessonComplete,
                            onRecordQuiz = recordQuizScore,
                            onVisited = markLessonVisited,
                        )
                    }
                }
                composable("codex/{section}") { b ->
                    AcademyGate(academyState) { content ->
                        when (b.arguments?.getString("section").orEmpty()) {
                            "items" -> CodexItemsScreen(content.codex, openCodexItem)
                            "glossary" -> CodexGlossaryScreen(content.codex, openTerm)
                            "enemies" -> CodexEnemiesScreen(content.codex, openEnemy)
                            "world" -> CodexWorldScreen(content.codex, openWorld)
                            "factory" -> CodexFactoryScreen(content.codex, openFactory)
                            else -> MissingEntryPane(R.drawable.ic_package)
                        }
                    }
                }
                composable("codex/item/{id}") { b ->
                    AcademyGate(academyState) { content ->
                        val item = content.codex.itemById[b.arguments?.getString("id").orEmpty()]
                        if (item != null) CodexItemDetailScreen(item, content, progress, openAcademyLesson)
                        else MissingEntryPane(R.drawable.ic_package)
                    }
                }
                composable("codex/glossary/{id}") { b ->
                    AcademyGate(academyState) { content ->
                        val term = content.codex.glossaryById[b.arguments?.getString("id").orEmpty()]
                        if (term != null) CodexGlossaryDetailScreen(term, content, progress, openAcademyLesson)
                        else MissingEntryPane(R.drawable.ic_book_open)
                    }
                }
                composable("codex/enemy/{id}") { b ->
                    AcademyGate(academyState) { content ->
                        val enemy = content.codex.enemyById[b.arguments?.getString("id").orEmpty()]
                        if (enemy != null) CodexEnemyDetailScreen(enemy, content, progress, openAcademyLesson)
                        else MissingEntryPane(R.drawable.ic_target)
                    }
                }
                composable("codex/world/{id}") { b ->
                    AcademyGate(academyState) { content ->
                        val entry = content.codex.worldById[b.arguments?.getString("id").orEmpty()]
                        if (entry != null) CodexWorldDetailScreen(entry, content, progress, openAcademyLesson)
                        else MissingEntryPane(R.drawable.ic_map)
                    }
                }
                composable("codex/factory/{id}") { b ->
                    AcademyGate(academyState) { content ->
                        val facility = content.codex.factoryById[b.arguments?.getString("id").orEmpty()]
                        if (facility != null) CodexFactoryDetailScreen(facility, content, progress, openAcademyLesson)
                        else MissingEntryPane(R.drawable.ic_factory)
                    }
                }
                composable("news") {
                    ContentHubScreen(contentVm, newsTab, { newsTab = it }, openNews, openVideo, openGallery)
                }
                composable("news/{id}") { b -> NewsDetailScreen(contentVm, b.arguments?.getString("id").orEmpty()) }
                composable("videos/{id}") { b -> VideoDetailScreen(contentVm, b.arguments?.getString("id").orEmpty(), openVideo) }
                composable("gallery/{id}") { b ->
                    GalleryViewerScreen(contentVm, b.arguments?.getString("id").orEmpty()) { nav.popBackStack(); Unit }
                }
                composable("settings") { Settings(light, fa, contentVm) { nav.navigate("settings/licenses") } }
                composable("settings/licenses") { LicensesScreen() }
                composable("op/{id}") { b ->
                    ops.find { it.id == b.arguments?.getString("id") }?.let {
                        Detail(it, ops, entries, catalog, openOp, openEntry, openWeapon, openSet, openPiece)
                    }
                }
                composable("entry/{id}") { b ->
                    entries.find { it.id == b.arguments?.getString("id") }?.let { Article(it, ops, openOp) }
                }
                composable("weapon/{id}") { b ->
                    val weapon = catalog?.weaponById?.get(b.arguments?.getString("id"))
                    if (weapon != null) WeaponDetail(weapon, ops, openOp)
                    else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(t("Loading…", "در حال بارگذاری…")) }
                }
                composable("set/{id}") { b ->
                    val set = catalog?.setById?.get(b.arguments?.getString("id"))
                    if (set != null && catalog != null) GearSetDetail(set, catalog!!, openPiece)
                    else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(t("Loading…", "در حال بارگذاری…")) }
                }
                composable("piece/{id}") { b ->
                    val item = catalog?.itemById?.get(b.arguments?.getString("id"))
                    if (item != null && catalog != null) GearPieceDetail(item, catalog!!, openSet)
                    else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(t("Loading…", "در حال بارگذاری…")) }
                }
            }
        }
    }
}

@Composable fun Home(
    ops: List<Operator>,
    entries: List<Entry>,
    catalog: Catalog?,
    contentVm: ContentViewModel,
    openOp: (String) -> Unit,
    openEntry: (String) -> Unit,
    openWeapon: (String) -> Unit,
    openSet: (String) -> Unit,
    openPiece: (String) -> Unit,
    openNews: (String) -> Unit,
    openVideo: (String) -> Unit,
    openGallery: (String) -> Unit,
    go: (String) -> Unit
) {
    val fa = Fa.current
    var q by rememberSaveable { mutableStateOf("") }
    val query = q.trim()
    val foundOps = remember(query, ops) { if (query.isBlank()) emptyList() else ops.filter { it.name.contains(query, true) } }
    val foundWeapons = remember(query, catalog) { if (query.isBlank()) emptyList() else catalog?.weapons?.filter {
        it.name.contains(query, true) || it.source.contains(query, true) || it.type.contains(query, true)
    } ?: emptyList() }
    val foundSets = remember(query, catalog) { if (query.isBlank()) emptyList() else catalog?.sets?.filter {
        it.name.contains(query, true) || it.manufacturer.contains(query, true) || it.effect.contains(query, true)
    } ?: emptyList() }
    val foundPieces = remember(query, catalog) { if (query.isBlank()) emptyList() else catalog?.items?.filter {
        it.name.contains(query, true) || it.setName.contains(query, true) || it.type.contains(query, true)
    } ?: emptyList() }
    val foundEntries = remember(query, entries) { if (query.isBlank()) emptyList() else entries.filter {
        it.title.contains(query, true) || searchKey(it.titleFa).contains(searchKey(query)) || it.category.contains(query, true)
    } }
    Screen {
        item {
            SearchField(
                value = q,
                onChange = { q = it },
                label = t("Search everything", "جستجو در همه"),
                placeholder = t("Operators, weapons, gear, guides", "اپراتورها، سلاح‌ها، تجهیزات، راهنماها")
            )
        }
        if (query.isNotBlank()) {
            item { SectionTitle(t("Results", "نتایج")) }
            if (foundOps.isEmpty() && foundWeapons.isEmpty() && foundSets.isEmpty() &&
                foundPieces.isEmpty() && foundEntries.isEmpty()
            ) {
                item {
                    EmptyState(
                        R.drawable.ic_search,
                        t("Nothing found", "چیزی پیدا نشد"),
                        t("Try another name or keyword.", "نام یا کلیدواژه دیگری را امتحان کنید.")
                    )
                }
            }
            items(foundOps, key = { "op-${it.id}" }) { o -> OperatorRow(o, Modifier.animateItem()) { openOp(o.id) } }
            items(foundWeapons, key = { "wp-${it.id}" }) { w -> WeaponRow(w, Modifier.animateItem()) { openWeapon(w.id) } }
            items(foundSets, key = { "gs-${it.id}" }) { s ->
                GearSetRow(s, s.pieces.count { id -> catalog?.itemById?.containsKey(id) == true }, Modifier.animateItem()) { openSet(s.id) }
            }
            items(foundPieces, key = { "gp-${it.id}" }) { g -> GearPieceRow(g, Modifier.animateItem()) { openPiece(g.id) } }
            items(foundEntries, key = { "en-${it.id}" }) { e -> EntryItem(e, openEntry, Modifier.animateItem()) }
        } else {
            item { HeroBanner() }
            item {
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickLinkCard(
                        t("Operators", "اپراتورها"),
                        if (fa) "${persianNumber(ops.size)} اپراتور" else "${ops.size} operators",
                        R.drawable.ic_operators, Modifier.weight(1f).fillMaxHeight()
                    ) { go("list") }
                    QuickLinkCard(
                        t("Weapons & gear", "سلاح و تجهیزات"),
                        if (fa) "${persianNumber(catalog?.weapons?.size ?: 0)} سلاح" else "${catalog?.weapons?.size ?: 0} weapons",
                        R.drawable.ic_weapons, Modifier.weight(1f).fillMaxHeight()
                    ) { go("weapons") }
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickLinkCard(t("Materials", "متریال‌ها"), t("Calculator", "محاسبه‌گر"), R.drawable.ic_package, Modifier.weight(1f).fillMaxHeight()) { go("calc") }
                    QuickLinkCard(t("Timeline", "خط زمانی"), t("Events", "رویدادها"), R.drawable.ic_clock, Modifier.weight(1f).fillMaxHeight()) { go("timeline") }
                }
            }
            val top = ops.filter { it.rarity == 6 }
            if (top.isNotEmpty()) {
                item { HomeSection(t("6★ operators", "اپراتورهای 6 ستاره")) { go("list") } }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(top, key = { it.id }) { o -> FeaturedOperatorCard(o) { openOp(o.id) } }
                    }
                }
            }
            item { LatestUpdatesSection(contentVm, openNews, openVideo, openGallery, go) }
            val guides = entries.filter { it.kind == "guide" }
            if (guides.isNotEmpty()) {
                item { HomeSection(t("Guides", "راهنماها")) { go("guides") } }
                items(guides.take(3), key = { it.id }) { EntryItem(it, openEntry, Modifier.animateItem()) }
            }
            // These entries have no other list screen, so none are truncated.
            val gear = entries.filter { it.kind != "guide" }
            if (gear.isNotEmpty()) {
                item { SectionTitle(t("Weapons and gear", "سلاح و تجهیزات")) }
                items(gear, key = { it.id }) { EntryItem(it, openEntry, Modifier.animateItem()) }
            }
        }
    }
}

@Composable private fun HomeSection(title: String, seeAll: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SectionTitle(title, Modifier.weight(1f))
        TextButton(onClick = seeAll) { Text(t("See all", "همه")) }
    }
}

@Composable fun Gear(entries: List<Entry>, open: (String) -> Unit) {
    var kind by rememberSaveable { mutableStateOf("weapon") }
    val shown = entries.filter { it.kind == kind }
    Screen {
        item {
            PageHeader(
                t("DATABASE", "پایگاه داده"),
                t("Weapons & gear", "سلاح‌ها و تجهیزات"),
                t("Stats and set effects from community sources.", "آمار و اثر ست‌ها از منابع جامعه بازیکنان.")
            )
        }
        item {
            Segmented(
                listOf(t("Weapons", "سلاح‌ها"), t("Gear", "تجهیزات")),
                if (kind == "weapon") 0 else 1
            ) { kind = if (it == 0) "weapon" else "gear" }
        }
        if (shown.isEmpty()) {
            item {
                EmptyState(
                    R.drawable.ic_weapons,
                    t("Nothing here yet", "هنوز موردی نیست"),
                    t("Entries appear after the data is updated.", "موارد پس از به‌روزرسانی داده‌ها نمایش داده می‌شوند.")
                )
            }
        }
        items(shown, key = { it.id }) { EntryItem(it, open, Modifier.animateItem()) }
    }
}

@Composable fun Guides(entries: List<Entry>, open: (String) -> Unit) {
    var cat by rememberSaveable { mutableStateOf("") }
    val cats = listOf(
        "" to t("All", "همه"),
        "Beginner" to t("Beginner", "مبتدی"),
        "Operator Builds" to t("Operator Builds", "بیلد اپراتور"),
        "Team Building" to t("Team Building", "تیم‌سازی"),
        "Combat" to t("Combat", "مبارزه"),
        "Boss" to t("Boss", "باس"),
        "Quest" to t("Quest", "ماموریت"),
        "Tips" to t("Tips", "نکته‌ها")
    )
    val shown = entries.filter { it.kind == "guide" && (cat == "" || it.category == cat) }
    Screen {
        item {
            PageHeader(
                t("LIBRARY", "کتابخانه"),
                t("Guides", "راهنماها"),
                t("Short, sourced notes for new Endministrators.", "یادداشت‌های کوتاه و مستند برای Endministratorهای تازه‌کار.")
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(cats) { (en, name) ->
                    Chip(name, cat == en, { cat = en })
                }
            }
        }
        if (shown.isEmpty()) {
            item {
                EmptyState(
                    R.drawable.ic_guides,
                    t("No guides in this category yet.", "هنوز راهنمایی در این دسته نیست."),
                    t("Try another category.", "دسته دیگری را امتحان کنید.")
                )
            }
        }
        items(shown, key = { it.id }) { EntryItem(it, open, Modifier.animateItem()) }
    }
}

@Composable fun Article(e: Entry, ops: List<Operator>, openOp: (String) -> Unit) {
    val fa = Fa.current
    val context = LocalContext.current
    val hasImage = remember(context, e.image) { assetExistsNow(context, e.image) }
    val title = if (fa) e.titleFa else e.title
    val category = if (fa) e.categoryFa else e.category
    val related = ops.filter { it.id in e.ops.split(",") }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                Modifier.fillMaxWidth().height(200.dp).clip(Cut)
                    .background(Brush.linearGradient(listOf(Color(0xFF2A3038), Color(0xFF15191E))))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Cut)
            ) {
                Canvas(Modifier.matchParentSize()) {
                    val line = Amber.copy(alpha = 0.10f)
                    val step = 22.dp.toPx()
                    var x = -size.height
                    while (x < size.width) {
                        drawLine(line, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 1.dp.toPx())
                        x += step
                    }
                }
                if (hasImage) {
                    AssetImage(e.image, title, Modifier.fillMaxSize().padding(14.dp), ContentScale.Fit)
                } else {
                    Text(
                        title.trim().take(2).uppercase(),
                        Modifier.align(Alignment.Center),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Black,
                        color = Amber.copy(alpha = 0.85f)
                    )
                }
            }
        }
        item { PageHeader(kindLabel(e.kind), title) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Tag(category)
                if (e.minutes > 0) {
                    Tag(if (fa) "${persianNumber(e.minutes)} دقیقه مطالعه" else "${e.minutes} min read")
                }
            }
        }
        item {
            val raw = if (fa) e.bodyFa else e.body
            if (e.kind == "weapon") {
                val rows = raw.split("\n").map { it.trim() }.filter { it.isNotBlank() }.map { line ->
                    val idx = line.indexOf(':')
                    if (idx > 0) line.substring(0, idx).trim() to line.substring(idx + 1).trim()
                    else t("Details", "جزئیات") to line
                }
                DataTable(rows)
            } else {
                Panel {
                    Text(raw, Modifier.padding(18.dp), style = MaterialTheme.typography.bodyLarge, lineHeight = 26.sp)
                }
            }
        }
        if (related.isNotEmpty()) {
            item { SectionTitle(t("Related operators", "اپراتورهای مرتبط")) }
            items(related, key = { it.id }) { o -> OperatorRow(o, Modifier.animateItem()) { openOp(o.id) } }
        }
    }
}

@Composable fun Settings(light: Boolean, fa: Boolean, contentVm: ContentViewModel = viewModel(), openLicenses: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Screen {
        item { PageHeader(t("PREFERENCES", "ترجیحات"), t("Settings", "تنظیمات")) }
        item {
            Group(
                t("Appearance", "ظاهر"),
                t("Choose the app theme.", "پوسته برنامه را انتخاب کنید.")
            ) {
                Segmented(
                    listOf(t("Dark", "تیره"), t("Light", "روشن")),
                    if (light) 1 else 0
                ) { i -> scope.launch { context.prefs.edit { it[Light] = i == 1 } } }
            }
        }
        item {
            Group(
                t("Language", "زبان"),
                t("Persian switches the layout to right-to-left.", "در فارسی چیدمان راست‌به‌چپ می‌شود.")
            ) {
                Segmented(listOf("English", "فارسی"), if (fa) 1 else 0) { i ->
                    scope.launch { context.prefs.edit { it[Persian] = i == 1 } }
                }
            }
        }
        item { UpdatePanel() }
        item { ServerPanel() }
        item { ContentSourcesPanel(contentVm) }
        item { AssetStoragePanel() }
        item { AboutCommunityPanel() }
        item { LicensesEntryCard(openLicenses) }
    }
}

@Composable private fun AboutCommunityPanel() {
    val context = LocalContext.current
    val fa = Fa.current
    var notice by remember { mutableStateOf("") }
    val channelUser = "StellarxLab"
    val channelUrl = "https://t.me/StellarxLab"
    val versionLine = if (fa) {
        "بتا 0.1.0 · نسخه ${faDigits(BuildConfig.VERSION_NAME)} (بیلد ${persianNumber(BuildConfig.VERSION_CODE)})"
    } else {
        "Beta 0.1.0 · Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})"
    }
    Surface(
        Modifier.fillMaxWidth(),
        shape = Cut,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                t("ABOUT & COMMUNITY", "درباره و انجمن"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Bold
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painterResource(R.drawable.ic_codex_logo),
                    contentDescription = "Endfield Codex logo",
                    modifier = Modifier.size(56.dp)
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Endfield Codex", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        versionLine,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        t("Unofficial fan app", "برنامه غیررسمی هواداران"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                if (BuildConfig.BUNDLED_ASSETS) t(
                    "News, videos and gallery images are fetched from the official Arknights: Endfield website, YouTube and X (when configured) and cached on the device; third-party guide sources, copyrights and licenses are credited under Open Source Licenses.\nOfficial game artwork, icons and guide images are bundled locally for offline fan use; showcase videos and HD splash art are optional downloads.\nGame names, logos and artwork © Gryphline / Hypergryph.",
                    "اخبار، ویدیوها و تصاویر گالری از وب‌سایت رسمی Arknights: Endfield، یوتیوب و ایکس (در صورت پیکربندی) دریافت و روی دستگاه ذخیره می‌شوند؛ منابع شخص ثالث، حق نشر و مجوزهای راهنما در بخش «مجوزهای متن‌باز» ذکر شده‌اند.\nتصاویر، آیکون‌ها و تصویرهای راهنمای رسمی بازی برای استفادهٔ آفلاین هواداران همراه برنامه بسته‌بندی شده‌اند؛ ویدیوهای معرفی و تصویرهای HD اپراتورها دانلودهای اختیاری هستند.\nنام، نشان‌ها و تصاویر بازی متعلق به Gryphline / Hypergryph است."
                ) else t(
                    "News, videos and gallery images are fetched from the official Arknights: Endfield website, YouTube and X (when configured) and cached on the device; third-party guide sources, copyrights and licenses are credited under Open Source Licenses.\nNo official game artwork, icons, textures, videos or animations are bundled in this source-only build; unavailable images show neutral placeholders.\nGame names, logos and artwork © Gryphline / Hypergryph.",
                    "اخبار، ویدیوها و تصاویر گالری از وب‌سایت رسمی Arknights: Endfield، یوتیوب و ایکس (در صورت پیکربندی) دریافت و روی دستگاه ذخیره می‌شوند؛ منابع شخص ثالث، حق نشر و مجوزهای راهنما در بخش «مجوزهای متن‌باز» ذکر شده‌اند.\nهیچ تصویر، آیکون، بافت، ویدیو یا انیمیشن رسمی بازی در این نسخهٔ منبع‌محور بسته‌بندی نشده است؛ تصاویر ناموجود جانگهدار خنثی نمایش می‌دهند.\nنام، نشان‌ها و تصاویر بازی متعلق به Gryphline / Hypergryph است."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 19.sp
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val telegramFailText = t(
                "Could not open Telegram or a browser for this link.",
                "باز کردن تلگرام یا مرورگر برای این لینک ممکن نشد."
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        notice = ""
                        if (!ContentActions.openTelegramChannel(context, "for_example_me", "https://t.me/for_example_me")) {
                            notice = telegramFailText
                        }
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        painterResource(R.drawable.ic_person),
                        contentDescription = t("Owner on Telegram", "مالک در تلگرام"),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    )
                }
                IconButton(
                    onClick = {
                        notice = ""
                        if (!ContentActions.openTelegramChannel(context, channelUser, channelUrl)) {
                            notice = telegramFailText
                        }
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        painterResource(R.drawable.ic_channel),
                        contentDescription = t("Telegram channel", "کانال تلگرام"),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    )
                }
            }
            if (notice.isNotBlank()) {
                Text(notice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable private fun LicensesEntryCard(openLicenses: () -> Unit) {
    Panel(onClick = openLicenses) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(painterResource(R.drawable.ic_license), null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    t("Open Source Licenses", "مجوزهای متن‌باز"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    t(
                        "Libraries, license texts, copyright and third-party asset notices — available offline.",
                        "کتابخانه‌ها، متن مجوزها، حق نشر و اطلاعیه‌های دارایی‌های شخص ثالث — به‌صورت آفلاین."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Single-line text that shrinks its font just enough to fit its width (never wraps, ellipsizes or clips). */
@Composable private fun AutoFitText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val minSize = 9f
    val baseSize = style.fontSize.value
    var fontSize by remember(text, baseSize) { mutableStateOf(style.fontSize) }
    Text(
        text,
        modifier = modifier,
        style = style.copy(fontSize = fontSize),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        onTextLayout = { result: TextLayoutResult ->
            val current: Float = fontSize.value
            if (result.hasVisualOverflow && current > minSize) {
                fontSize = (current - 0.5f).coerceAtLeast(minSize).sp
            }
        }
    )
}

@Composable fun InfoTile(caption: String, value: String, modifier: Modifier = Modifier, icon: Int? = null, tint: Color = MaterialTheme.colorScheme.primary) {
    Surface(
        modifier,
        shape = CutSmall,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            Modifier.fillMaxSize().heightIn(min = 68.dp).padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 9.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (icon != null) {
                    Icon(painterResource(icon), null, Modifier.size(15.dp), tint = tint)
                }
                Text(
                    caption,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.9.sp),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(3.dp))
            AutoFitText(
                value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable fun OperatorHero(op: Operator) {
    val context = LocalContext.current
    val mediaVm: MediaViewModel = viewModel()
    val saved by context.prefs.data.collectAsStateWithLifecycle(null)
    val quality = mediaQualityOf(saved)
    val portrait = "${op.imageDir}/portrait.webp"
    val hasPortrait = remember(context, portrait) { assetExistsNow(context, portrait) }
    val splashAsset = remember(mediaVm, op.id) { mediaVm.assetFor(op.id, "splash") }
    // Collect the cache/transfer flows so the hero updates live as soon as a download finishes
    // (or is removed) without needing to leave and reopen the screen.
    val available by mediaVm.available.collectAsStateWithLifecycle()
    val transfers by mediaVm.transfers.collectAsStateWithLifecycle()
    val splashKey = splashAsset?.let { mediaVm.resolve(it, quality).cacheKey }
    val cachedSplash = splashKey?.let { available[it] }
    val splashState = splashKey?.let { transfers[it] }
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.95f).clip(Cut)
                .background(Brush.verticalGradient(listOf(Color(0xFF3A2B0E), Color(0xFF1B2026), Color(0xFF0D1014))))
        ) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val glowCenter = Offset(w / 2f, h * 0.40f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Amber.copy(alpha = 0.30f), Color.Transparent),
                        center = glowCenter,
                        radius = w * 0.58f
                    ),
                    radius = w * 0.58f,
                    center = glowCenter
                )
                val ring = Amber.copy(alpha = 0.12f)
                drawCircle(ring, radius = w * 0.29f, center = glowCenter, style = Stroke(1.dp.toPx()))
                drawCircle(ring, radius = w * 0.41f, center = glowCenter, style = Stroke(1.dp.toPx()))
            }
            when {
                cachedSplash != null -> AsyncImage(
                    model = cachedSplash.file,
                    contentDescription = op.name,
                    modifier = Modifier.fillMaxSize().padding(bottom = 34.dp),
                    contentScale = ContentScale.Fit
                )
                hasPortrait -> Box(Modifier.fillMaxSize().padding(start = 70.dp, end = 70.dp, top = 18.dp, bottom = 96.dp)) {
                    AssetImage(portrait, op.name, Modifier.fillMaxSize().clip(CutSmall), ContentScale.Crop)
                }
                else -> Text(
                    op.name.take(2).uppercase(),
                    Modifier.align(Alignment.Center),
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Black,
                    color = Amber.copy(alpha = 0.7f)
                )
            }
            if (splashAsset != null) {
                SplashBadge(
                    cached = cachedSplash,
                    state = splashState,
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                    onDownload = { mediaVm.download(splashAsset, quality) },
                    onRemove = { mediaVm.removeAsset(splashAsset) }
                )
            }
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(160.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0D1014), Color(0xFF0D1014))))
            )
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                RarityStars(op.rarity, tint = Amber, iconSize = 18.dp, spacing = 2.dp)
                Text(
                    op.name,
                    color = Color.White,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Black,
                    lineHeight = if (Fa.current) 52.sp else 38.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (splashState is TransferState.Failed) {
            Text(
                downloadErrorMessage(splashState),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable private fun SplashBadge(
    cached: CachedAsset?,
    state: TransferState?,
    modifier: Modifier = Modifier,
    onDownload: () -> Unit,
    onRemove: () -> Unit
) {
    val base = modifier.clip(CutSmall).background(Color(0xCC0D1014))
        .border(1.dp, Amber.copy(alpha = 0.55f), CutSmall)
    when {
        cached != null -> Row(
            base.padding(start = 8.dp, end = 3.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(painterResource(R.drawable.ic_check), null, Modifier.size(13.dp), tint = Amber)
            Text(
                t("HD art", "تصویر HD"),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Box(
                Modifier.size(22.dp).clip(CutSmall).clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(R.drawable.ic_delete),
                    t("Remove HD art", "حذف تصویر HD"),
                    Modifier.size(13.dp),
                    tint = Color.White
                )
            }
        }
        state is TransferState.Downloading -> Row(
            base.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val p = state.progress
            if (p != null) {
                CircularProgressIndicator(
                    progress = { p },
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 2.dp,
                    color = Amber,
                    trackColor = Color.White.copy(alpha = 0.2f)
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 2.dp,
                    color = Amber,
                    trackColor = Color.White.copy(alpha = 0.2f)
                )
            }
            Text(
                if (p != null) "${t("HD art", "تصویر HD")} ${mediaPercent(p)}" else t("HD art", "تصویر HD"),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
        else -> Row(
            base.clickable(onClick = onDownload).padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(painterResource(R.drawable.ic_download), null, Modifier.size(13.dp), tint = Amber)
            Text(
                if (state is TransferState.Failed) t("Retry HD art", "تلاش دوباره HD")
                else t("Download HD art", "دانلود تصویر HD"),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable fun TeamRow(m: Operator, clickable: Boolean, open: () -> Unit) {
    val fa = Fa.current
    val body: @Composable () -> Unit = {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Art("${m.imageDir}/portrait.webp", m.name, Modifier.size(56.dp, 74.dp), shape = CutSmall)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(m.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "${locRole(m.role, fa)} · ${locElement(m.element, fa)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!clickable) {
                    Text(
                        t("Current operator", "اپراتور فعلی"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
    RarityCard(m.rarity, Modifier.fillMaxWidth(), onClick = if (clickable) open else null) { body() }
}

@Composable fun Detail(
    op: Operator,
    all: List<Operator>,
    entries: List<Entry>,
    catalog: Catalog?,
    openOp: (String) -> Unit,
    openEntry: (String) -> Unit,
    openWeapon: (String) -> Unit,
    openSet: (String) -> Unit,
    openPiece: (String) -> Unit
) {
    var tab by rememberSaveable(op.id) { mutableIntStateOf(0) }
    val fa = Fa.current
    val detail = catalog?.details?.get(op.id)
    val tabs = listOf(t("Overview", "معرفی"), t("Combat", "مبارزه"), t("Build", "بیلد"), t("Team", "تیم"))
    val overviewText = (if (fa) op.overviewFa.ifBlank { detail?.profileFa.orEmpty() } else op.overview).ifBlank { op.overview }
    val combatText = (if (fa) op.combatFa else op.combat).ifBlank { op.combat }
    val buildText = (if (fa) op.buildFa else op.build).ifBlank { op.build }
    val teamText = (if (fa) op.teamNoteFa else op.teamNote).ifBlank { op.teamNote }
    val relatedItems = entries.filter { it.kind != "guide" && op.id in it.ops.split(",") }
    val teamIds = op.team.split(",").filter { it.isNotBlank() }
    val mediaVm: MediaViewModel = viewModel()
    val showcase = remember(mediaVm, op.id) { mediaVm.assetFor(op.id, "video") }
    val animationTitle = when (showcase?.kind) {
        "entrance" -> t("Entrance animation", "انیمیشن ورود")
        "story" -> t("Operator story preview", "پیش‌نمایش داستان اپراتور")
        else -> t("Showcase animation", "انیمیشن معرفی")
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { OperatorHero(op) }
        item {
            Row(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InfoTile(t("CLASS", "کلاس"), locRole(op.role, fa), Modifier.weight(1f).fillMaxHeight(), roleIcon(op.role), tint = roleTint())
                InfoTile(t("ELEMENT", "عنصر"), locElement(op.element, fa), Modifier.weight(1f).fillMaxHeight(), elementIcon(op.element), tint = elementTint(op.element))
                InfoTile(t("WEAPON", "سلاح"), locWeapon(op.weapon, fa), Modifier.weight(1f).fillMaxHeight(), weaponIcon(op.weapon))
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle(animationTitle)
                AnimationSection(op)
            }
        }
        item { Box(Modifier.padding(horizontal = 16.dp)) { Segmented(tabs, tab) { tab = it } } }

        if (tab == 0) {
            if (detail != null) {
                item { Box(Modifier.padding(horizontal = 16.dp)) { OperatorProfileSection(detail) } }
            }
            if (overviewText.isNotBlank()) {
                item {
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Title(t("Story", "داستان"))
                        Panel {
                            Text(
                                overviewText,
                                Modifier.padding(18.dp),
                                style = MaterialTheme.typography.bodyLarge,
                                lineHeight = 26.sp
                            )
                        }
                    }
                }
            }
            if (detail != null) {
                item { Box(Modifier.padding(horizontal = 16.dp)) { OperatorStatsSection(detail) } }
                item { Box(Modifier.padding(horizontal = 16.dp)) { PotentialsSection(detail.potentials) } }
            } else {
                item { Box(Modifier.padding(16.dp)) { Potentials(op.id) } }
            }
        }

        if (tab == 1) {
            if (combatText.isNotBlank()) {
                item {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        Panel {
                            Text(
                                combatText,
                                Modifier.padding(18.dp),
                                style = MaterialTheme.typography.bodyLarge,
                                lineHeight = 26.sp
                            )
                        }
                    }
                }
            }
            if (detail != null) {
                if (detail.skills.isNotEmpty()) {
                    item {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            Title(t("Combat skills", "مهارت‌های رزمی"))
                        }
                    }
                    itemsIndexed(detail.skills, key = { i, _ -> "${op.id}-skill-$i" }) { _, skill ->
                        Box(Modifier.padding(horizontal = 16.dp)) { SkillCard(skill) }
                    }
                }
                if (detail.talents.isNotEmpty()) {
                    item {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            Title(t("Talents", "استعدادها"))
                        }
                    }
                    itemsIndexed(detail.talents, key = { i, t -> "${op.id}-talent-$i" }) { _, talent ->
                        Box(Modifier.padding(horizontal = 16.dp)) { TalentCard(talent) }
                    }
                }
            }
        }

        if (tab == 2) {
            if (buildText.isNotBlank()) {
                item {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        Panel {
                            Text(
                                buildText,
                                Modifier.padding(18.dp),
                                style = MaterialTheme.typography.bodyLarge,
                                lineHeight = 26.sp
                            )
                        }
                    }
                }
            }
            if (detail != null) {
                val recSkill = detail.recSkillWeapons.mapNotNull { catalog?.weaponById?.get(it) }
                val recStat = detail.recStatWeapons.mapNotNull { catalog?.weaponById?.get(it) }
                if (recSkill.isNotEmpty()) {
                    item {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            Title(t("Weapons · matching skills", "سلاح‌ها · مطابق مهارت‌ها"))
                        }
                    }
                    items(recSkill, key = { "skill-w-${it.id}" }) { w ->
                        Box(Modifier.padding(horizontal = 16.dp)) { WeaponRow(w) { openWeapon(w.id) } }
                    }
                }
                if (recStat.isNotEmpty()) {
                    item {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            Title(t("Weapons · matching stats", "سلاح‌ها · مطابق آمار"))
                        }
                    }
                    items(recStat, key = { "stat-w-${it.id}" }) { w ->
                        Box(Modifier.padding(horizontal = 16.dp)) { WeaponRow(w) { openWeapon(w.id) } }
                    }
                }
                if (detail.promotions.any { it.isNotBlank() } || detail.costs.isNotEmpty()) {
                    item {
                        Box(Modifier.padding(horizontal = 16.dp)) { OperatorCostsSection(detail) }
                    }
                }
                if (detail.baseSkills.isNotEmpty()) {
                    item {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            Title(t("Base skills", "مهارت‌های پایگاه"))
                        }
                    }
                    itemsIndexed(detail.baseSkills, key = { i, _ -> "${op.id}-base-$i" }) { _, base ->
                        Box(Modifier.padding(horizontal = 16.dp)) { BaseSkillCard(base) }
                    }
                }
            }
            if (relatedItems.isNotEmpty()) {
                item { Box(Modifier.padding(horizontal = 16.dp)) { SectionTitle(t("Recommended gear", "تجهیزات پیشنهادی")) } }
                items(relatedItems, key = { it.id }) { e ->
                    Box(Modifier.padding(horizontal = 16.dp)) { EntryItem(e, openEntry) }
                }
            }
        }

        if (tab == 3) {
            if (teamText.isNotBlank()) {
                item {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        Panel {
                            Text(
                                teamText,
                                Modifier.padding(18.dp),
                                style = MaterialTheme.typography.bodyLarge,
                                lineHeight = 26.sp
                            )
                        }
                    }
                }
            }
            item { Box(Modifier.padding(horizontal = 16.dp)) { SectionTitle(t("Team", "ترکیب تیم")) } }
            if (teamIds.isEmpty()) {
                item {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            t("No team suggestion recorded for this operator yet.", "هنوز پیشنهادی برای تیم این اپراتور ثبت نشده است."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            items(teamIds, key = { it }) { id ->
                val m = all.find { it.id == id }
                Box(Modifier.padding(horizontal = 16.dp)) {
                    if (m != null) {
                        TeamRow(m, clickable = m.id != op.id) { if (m.id != op.id) openOp(m.id) }
                    } else {
                        Item(
                            image = "operators/$id/portrait.webp",
                            title = teamDisplayName(id),
                            sub = t("No profile yet", "هنوز پروفایل ندارد"),
                            meta = t("UPCOMING", "به‌زودی"),
                            open = null
                        )
                    }
                }
            }
        }

    }
}

@Composable fun mediaBytes(bytes: Long): String = if (Fa.current) faDigits(formatBytes(bytes)) else formatBytes(bytes)

@Composable fun mediaPercent(fraction: Float): String {
    val pct = (fraction * 100f).toInt().coerceIn(0, 100)
    return if (Fa.current) "${faDigits(pct.toString())}%" else "$pct%"
}

@Composable fun countLabel(done: Int, total: Int): String =
    if (Fa.current) "${faDigits(done.toString())} / ${faDigits(total.toString())}"
    else "$done / $total"

@Composable fun downloadErrorMessage(state: TransferState.Failed): String {
    val fa = Fa.current
    val detail = state.detail
    return when (state.error) {
        DownloadError.WIFI_ONLY -> t(
            "Wi-Fi-only downloads are on. Connect to Wi-Fi or turn this off in Settings.",
            "دانلود فقط با وای‌فای فعال است. به وای‌فای وصل شوید یا این گزینه را در تنظیمات خاموش کنید."
        )
        DownloadError.NO_NETWORK -> t(
            "No network connection. Check your connection and try again.",
            "اتصال شبکه برقرار نیست. اتصال خود را بررسی کنید و دوباره تلاش کنید."
        )
        DownloadError.HTTP -> if (fa) {
            "سرور نتوانست این فایل را ارائه دهد" + (if (!detail.isNullOrBlank()) " (${faDigits(detail)})" else "") + "."
        } else {
            "The server could not deliver this file" + (if (!detail.isNullOrBlank()) " ($detail)." else ".")
        }
        DownloadError.CHECKSUM -> t(
            "The downloaded file failed size or checksum verification and was removed. Try again.",
            "فایل دانلودشده در بررسی اندازه یا چک‌سام تأیید نشد و پاک شد. دوباره تلاش کنید."
        )
        DownloadError.STORAGE -> t(
            "Not enough storage to save this file. Free some space and try again.",
            "فضای ذخیره‌سازی برای این فایل کافی نیست. کمی فضا آزاد کنید و دوباره تلاش کنید."
        )
        DownloadError.IO -> t(
            "Download failed. Check storage space and your connection, then try again.",
            "دانلود ناموفق بود. فضای ذخیره‌سازی و اتصال خود را بررسی کنید و دوباره تلاش کنید."
        )
    }
}

@Composable fun DownloadChip(label: String, onClick: () -> Unit) {
    Chip(true, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(painterResource(R.drawable.ic_download), null, Modifier.size(16.dp))
            Text(label)
        }
    }
}

/**
 * Operator entrance animation section. The showcase clip is optional media:
 * it is downloaded on demand into the local cache, verified, then played with
 * the existing Media3 player. Operators without a known clip show a fallback.
 */
@Composable fun AnimationSection(op: Operator) {
    val context = LocalContext.current
    val mediaVm: MediaViewModel = viewModel()
    val saved by context.prefs.data.collectAsStateWithLifecycle(null)
    val quality = mediaQualityOf(saved)
    val video = remember(mediaVm, op.id) { mediaVm.assetFor(op.id, "video") }
    // Observe the cache/transfer maps so progress, completion and removal refresh the section live.
    val available by mediaVm.available.collectAsStateWithLifecycle()
    val transfers by mediaVm.transfers.collectAsStateWithLifecycle()
    if (video == null) {
        ShowcaseFallback(
            title = t("Animation not available", "انیمیشن موجود نیست"),
            body = t(
                "No showcase animation has been published for this operator yet. Explore the Overview, Combat, Build and Team tabs below.",
                "هنوز انیمیشن معرفی برای این اپراتور منتشر نشده است. زبانه‌های معرفی، مبارزه، بیلد و تیم را در پایین ببینید."
            )
        )
        return
    }
    val resolved = mediaVm.resolve(video, quality)
    val cached = available[resolved.cacheKey]
    val state = transfers[resolved.cacheKey]
    var playbackFailed by remember(resolved.cacheKey) { mutableStateOf(false) }
    LaunchedEffect(cached?.file?.path) {
        if (cached != null) playbackFailed = false
    }
    val duration = formatDuration(resolved.durationMs)
    val facts = buildList {
        add(if (Fa.current) faDigits(resolved.resolution) else resolved.resolution)
        add(mediaBytes(resolved.expectedSize))
        if (duration != null) add(if (Fa.current) faDigits(duration) else duration)
    }.joinToString(" · ")
    when {
        cached != null && !playbackFailed -> {
            Text(
                facts + t(" · saved on device · loops", " · ذخیره‌شده روی دستگاه · حلقه‌ای"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Showcase(file = cached.file, sound = saved?.get(Sound) == true, onError = {
                playbackFailed = true
                mediaVm.removeAsset(video)
            })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { mediaVm.removeAsset(video) }) {
                    Icon(painterResource(R.drawable.ic_delete), null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(t("Remove download", "حذف دانلود"))
                }
            }
        }
        playbackFailed -> {
            ShowcaseFallback(
                title = t("Playback failed", "پخش ناموفق بود"),
                body = t(
                    "The downloaded file could not be played and was removed from the cache. Download it again to retry.",
                    "فایل دانلودشده قابل پخش نبود و از حافظه پاک شد. برای تلاش دوباره آن را دوباره دانلود کنید."
                ),
                action = { DownloadChip(t("Download animation", "دانلود انیمیشن")) { mediaVm.download(video, quality) } }
            )
        }
        state is TransferState.Downloading -> {
            val p = state.progress
            ShowcaseFallback(
                title = t("Downloading animation…", "در حال دانلود انیمیشن…"),
                body = if (p != null) "${mediaPercent(p)} · $facts" else facts,
                progress = p,
                showProgress = true,
                action = { Chip(t("Cancel", "لغو"), false, { mediaVm.cancelDownload(video, quality) }) }
            )
        }
        state is TransferState.Failed -> {
            ShowcaseFallback(
                title = t("Download failed", "دانلود ناموفق بود"),
                body = downloadErrorMessage(state),
                action = { DownloadChip(t("Retry download", "تلاش دوباره برای دانلود")) { mediaVm.download(video, quality) } }
            )
        }
        else -> {
            val qualityLabel = if (resolved.usingCdn) t("optimized file", "فایل بهینه")
            else t("verified source file", "فایل اصلی تأییدشده")
            val story = video.kind == "story"
            ShowcaseFallback(
                title = if (story) {
                    t("Operator story preview available to download", "پیش‌نمایش داستان اپراتور برای دانلود موجود است")
                } else {
                    t("Showcase animation available to download", "انیمیشن معرفی برای دانلود موجود است")
                },
                body = "$facts · $qualityLabel",
                action = { DownloadChip(t("Download animation", "دانلود انیمیشن")) { mediaVm.download(video, quality) } }
            )
        }
    }
}

@Composable fun Showcase(file: File, sound: Boolean, onError: () -> Unit) {
    val context = LocalContext.current
    var muted by rememberSaveable(file.path, sound) { mutableStateOf(!sound) }
    var playing by remember(file.path) { mutableStateOf(true) }
    var savedPlay by remember(file.path) { mutableStateOf(true) }
    val currentOnError by rememberUpdatedState(onError)
    val player = remember(file.path) {
        ExoPlayer.Builder(context.applicationContext).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            volume = if (muted) 0f else 1f
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(player, file.path) {
        val listener = object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                playing = playWhenReady
            }

            override fun onPlayerError(error: PlaybackException) {
                currentOnError()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(muted) { player.volume = if (muted) 0f else 1f }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        savedPlay = player.playWhenReady
        player.pause()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (savedPlay) player.play()
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(Cut).background(Color(0xFF0A0B0D))) {
            AndroidView(
                factory = { ctx -> LayoutInflater.from(ctx).inflate(R.layout.showcase_player, null) as PlayerView },
                update = { view -> view.player = player },
                onRelease = { view -> view.player = null },
                modifier = Modifier.fillMaxSize()
            )
            Box(Modifier.matchParentSize().border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), Cut))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { if (player.playWhenReady) player.pause() else player.play() }) {
                Icon(painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play), null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (playing) t("Pause", "توقف") else t("Play", "پخش"))
            }
            TextButton(onClick = { muted = !muted; player.volume = if (muted) 0f else 1f }) {
                Icon(painterResource(if (muted) R.drawable.ic_volume_off else R.drawable.ic_volume_on), null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (muted) t("Unmute", "صدا روشن") else t("Mute", "بی‌صدا"))
            }
            Spacer(Modifier.weight(1f))
            Text(
                t("LOOP", "حلقه"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.2.sp
            )
        }
    }
}

@Composable fun ShowcaseFallback(
    title: String,
    body: String? = null,
    progress: Float? = null,
    showProgress: Boolean = false,
    action: (@Composable () -> Unit)? = null
) {
    val line = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    Box(
        Modifier.fillMaxWidth().clip(Cut)
            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.surfaceContainerLow)))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), Cut)
    ) {
        Canvas(Modifier.matchParentSize()) {
            val step = 24.dp.toPx()
            var x = -size.height
            while (x < size.width) {
                drawLine(line, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 1.dp.toPx())
                x += step
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(painterResource(R.drawable.ic_film), null, Modifier.size(30.dp), tint = MaterialTheme.colorScheme.primary)
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            if (body != null) {
                Text(
                    body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
            }
            if (showProgress) {
                Spacer(Modifier.height(2.dp))
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
            if (action != null) {
                Spacer(Modifier.height(2.dp))
                action()
            }
        }
    }
}

@Composable fun AssetStoragePanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mediaVm: MediaViewModel = viewModel()
    val available by mediaVm.available.collectAsStateWithLifecycle()
    val saved by context.prefs.data.collectAsStateWithLifecycle(null)
    val wifiOnly = saved?.get(WifiOnly) == true
    val quality = mediaQualityOf(saved)
    val totalBytes = available.values.sumOf { it.bytes }
    val cachedVideos = available.values
        .filter { mediaVm.manifest.byId[it.assetId]?.type == "video" }
        .distinctBy { it.assetId }.size
    val cachedSplash = available.values
        .filter { mediaVm.manifest.byId[it.assetId]?.type == "splash" }
        .distinctBy { it.assetId }.size
    val totalVideos = remember(mediaVm) { mediaVm.manifest.assets.count { it.type == "video" } }
    val totalSplash = remember(mediaVm) { mediaVm.manifest.assets.count { it.type == "splash" } }
    var justCleared by remember { mutableStateOf(false) }
    Group(
        t("Asset & storage", "دارایی‌ها و حافظه"),
        if (BuildConfig.BUNDLED_ASSETS) t(
            "Showcase animations and HD operator art are optional downloads kept in the app's media cache. Bundled catalog text, icons and artwork work offline without them.",
            "انیمیشن‌های معرفی و تصویرهای HD اپراتورها دانلودهای اختیاری هستند و در حافظهٔ رسانهٔ برنامه نگه داشته می‌شوند. متن، آیکون‌ها و تصاویر همراه برنامه بدون آن‌ها هم آفلاین کار می‌کنند."
        ) else t(
            "Showcase animations and HD operator art are optional downloads kept in the app's media cache. Catalog text data works offline without them; this source-only build bundles no game artwork or media.",
            "انیمیشن‌های معرفی و تصویرهای HD اپراتورها دانلودهای اختیاری هستند و در حافظهٔ رسانهٔ برنامه نگه داشته می‌شوند. داده‌های متنی کاتالوگ بدون آن‌ها هم آفلاین کار می‌کنند؛ این نسخهٔ منبع‌محور هیچ تصویر یا رسانه‌ای از بازی را بسته‌بندی نمی‌کند."
        )
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DataTable(
                listOf(
                    t("Downloaded media size", "حجم رسانه‌های دانلودشده") to mediaBytes(totalBytes),
                    t("Downloaded animations", "انیمیشن‌های دانلودشده") to countLabel(cachedVideos, totalVideos),
                    t("Downloaded HD art", "تصویرهای HD دانلودشده") to countLabel(cachedSplash, totalSplash)
                )
            )
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    painterResource(R.drawable.ic_wifi),
                    null,
                    Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        t("Download on Wi-Fi only", "دانلود فقط با وای‌فای"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        t(
                            "Blocks downloads on metered mobile connections.",
                            "دانلود در اتصال‌های مصرفی همراه را مسدود می‌کند."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = wifiOnly,
                    onCheckedChange = { on ->
                        justCleared = false
                        scope.launch { context.prefs.edit { it[WifiOnly] = on } }
                    }
                )
            }
            Text(
                t("Media quality", "کیفیت رسانه"),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Segmented(
                listOf(t("Optimized", "بهینه"), t("Original", "اصلی")),
                if (quality == MediaQuality.ORIGINAL) 1 else 0
            ) { i ->
                justCleared = false
                scope.launch {
                    context.prefs.edit { it[MediaQualityPref] = if (i == 0) "optimized" else "original" }
                }
            }
            Text(
                if (mediaVm.manifest.cdnConfigured) t(
                    "Optimized downloads are served from the configured media CDN and verified by SHA-256.",
                    "دانلودهای بهینه از CDN رسانه پیکربندی‌شده ارائه و با SHA-256 تأیید می‌شوند."
                ) else t(
                    "No CDN is configured in media_manifest.json, so both options use the verified upstream source file when a media URL is configured. Set cdnBaseUrl to your own media host to serve smaller optimized files.",
                    "هیچ CDN در media_manifest.json پیکربندی نشده است، بنابراین هر دو گزینه در صورت پیکربندی نشانی رسانه از فایل اصلی تأییدشده استفاده می‌کنند. برای ارائهٔ فایل‌های بهینه‌تر، cdnBaseUrl را به میزبان رسانهٔ خودتان تنظیم کنید."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
            Chip(
                t("Clear media cache", "پاک‌سازی حافظه رسانه"),
                false,
                onClick = {
                    justCleared = true
                    mediaVm.clearCache()
                }
            )
            Text(
                if (justCleared && totalBytes == 0L) t(
                    "Media cache cleared. Downloaded videos and HD art were removed; catalog data, database and settings are untouched.",
                    "حافظه رسانه پاک شد. انیمیشن‌ها و تصویرهای HD حذف شدند؛ داده‌های کاتالوگ، پایگاه داده و تنظیمات دست‌نخورده ماندند."
                ) else t(
                    "Clear cache removes downloaded animations and HD art only. It never deletes catalog data, the Room database, or your preferences.",
                    "پاک‌سازی حافظه فقط انیمیشن‌ها و تصویرهای HD دانلودشده را حذف می‌کند و هرگز داده‌های کاتالوگ، پایگاه داده Room یا ترجیحات شما را پاک نمی‌کند."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
        }
    }
}
