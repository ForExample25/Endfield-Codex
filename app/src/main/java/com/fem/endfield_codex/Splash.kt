package com.fem.endfield_codex

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val SplashDisplay = FontFamily(
    Font(R.font.chakra_petch_bold, FontWeight.Bold),
    Font(R.font.chakra_petch_semibold, FontWeight.SemiBold)
)

private val SplashBody = FontFamily(
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_bold, FontWeight.Bold)
)

/**
 * Launch screen modelled on the official Endfield site loader: charcoal textured
 * backdrop, centred Endfield Codex wordmark with version underneath, and the
 * signature bottom-left loading bar with live percentage.
 */
@Composable
fun AppSplash(onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 1500, easing = FastOutSlowInEasing))
        kotlinx.coroutines.delay(160)
        visible = false
        kotlinx.coroutines.delay(360)
        onFinished()
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + scaleIn(tween(420), initialScale = 0.985f),
        exit = fadeOut(tween(360))
    ) {
        SplashContent(progress.value)
    }
}

@Composable
private fun SplashContent(progress: Float) {
    val fa = Fa.current
    val version = BuildConfig.VERSION_NAME
    val versionLabel = if (fa) "نسخه ${faDigits(version)}" else "Version $version"
    val loadingLabel = if (fa) "در حال بارگذاری آرشیو…" else "Loading archive…"
    val microLabel = "ENDFIELD CODEX // FAN ARCHIVE SYSTEM"

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1E1F21), Color(0xFF18191B), Color(0xFF121314))
                )
            )
        ) {
            // Subtle diagonal grid + horizontal hairlines, echoing the official loader backdrop.
            Canvas(Modifier.matchParentSize()) {
                val step = 34.dp.toPx()
                val grid = Color.White.copy(alpha = 0.032f)
                var x = -size.height
                while (x < size.width + size.height) {
                    drawLine(grid, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 1.dp.toPx())
                    x += step
                }
                var y = 46.dp.toPx()
                while (y < size.height) {
                    drawLine(Color.White.copy(alpha = 0.018f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    y += 92.dp.toPx()
                }
                // Soft yellow ambience behind the wordmark.
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFF5C518).copy(alpha = 0.07f), Color.Transparent),
                        center = Offset(size.width / 2f, size.height * 0.45f),
                        radius = size.width * 0.55f
                    ),
                    radius = size.width * 0.55f,
                    center = Offset(size.width / 2f, size.height * 0.45f)
                )
            }

            // Centred logo + app name + version.
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Image(
                    painterResource(R.drawable.ic_codex_logo),
                    contentDescription = "Endfield Codex logo",
                    modifier = Modifier.size(92.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    "ARKNIGHTS FAN COMPANION",
                    color = Color(0xFF9CA1A9),
                    fontFamily = SplashBody,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.sp,
                    letterSpacing = 2.4.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "ENDFIELD",
                    color = Color.White,
                    fontFamily = SplashDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 46.sp,
                    letterSpacing = 1.5.sp,
                    lineHeight = 48.sp
                )
                Text(
                    "CODEX",
                    color = Color(0xFFF5C518),
                    fontFamily = SplashDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    letterSpacing = 12.sp,
                    lineHeight = 34.sp,
                    modifier = Modifier.offset(x = 6.dp)
                )
                Spacer(Modifier.height(14.dp))
                Box(Modifier.width(44.dp).height(2.dp).background(Color(0xFFF5C518).copy(alpha = 0.85f)))
                Spacer(Modifier.height(12.dp))
                Text(
                    versionLabel,
                    color = Color(0xFFC6CAD0),
                    fontFamily = SplashBody,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    letterSpacing = 1.6.sp
                )
            }

            // Bottom-left loading readout, like the official site loader.
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 34.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.padding(bottom = 6.dp).weight(1f).height(10.dp)
                            .background(Color(0xFF2E3135), RoundedCornerShape(1.dp))
                    ) {
                        Box(
                            Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f))
                                .background(Color(0xFFF7EF6A), RoundedCornerShape(1.dp))
                        )
                    }
                    Text(
                        "${(progress.coerceIn(0f, 1f) * 100f).roundToInt()}%",
                        color = Color(0xFFF7EF6A),
                        fontFamily = SplashDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        lineHeight = 28.sp
                    )
                }
                Text(
                    loadingLabel,
                    color = Color(0xFF9BA0A8),
                    fontFamily = SplashBody,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    letterSpacing = 0.6.sp
                )
                Text(
                    microLabel,
                    color = Color(0xFF666B73),
                    fontFamily = SplashBody,
                    fontWeight = FontWeight.Normal,
                    fontSize = 8.sp,
                    letterSpacing = 1.5.sp
                )
            }

            // Thin edge frame details.
            Row(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp)) {
                Text(
                    "REC // 00:00:00",
                    color = Color(0xFF70757D),
                    fontFamily = SplashBody,
                    fontWeight = FontWeight.Medium,
                    fontSize = 9.sp,
                    letterSpacing = 1.4.sp
                )
                Spacer(Modifier.weight(1f))
                Box(Modifier.padding(top = 3.dp).size(6.dp).background(Color(0xFFF5C518), RoundedCornerShape(50)))
            }
        }
    }
}
