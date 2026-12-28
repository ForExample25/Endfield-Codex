package com.fem.endfield_codex

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

fun endfieldColors(light: Boolean) = if (light) LightColors else DarkColors

@Composable fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .97f else 1f, tween(100), label = "press")
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier.fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(Cut)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Cut)
            .drawBehind {
                val x = if (layoutDirection == LayoutDirection.Rtl) size.width - 3.dp.toPx() else 0f
                drawRect(accent, Offset(x, 0f), Size(3.dp.toPx(), size.height))
            }
            .then(if (onClick != null) Modifier.clickable(source, LocalIndication.current, onClick = onClick) else Modifier)
    ) { content() }
}

@Composable fun TopBar(title: String, onBack: (() -> Unit)?) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) Chip(t("Back", "بازگشت"), false, onBack)
            else Box(Modifier.size(8.dp, 24.dp).background(Amber))
            Spacer(Modifier.width(12.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable fun BottomBar(items: List<Triple<String, String, Int>>, route: String?, onTab: (String) -> Unit) {
    val selected = items.indexOfFirst { it.first == route }
    BoxWithConstraints(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).navigationBarsPadding()) {
        val w = maxWidth / items.size
        val x by animateDpAsState(w * selected.coerceAtLeast(0), tween(220), label = "tab")
        if (selected >= 0) Box(Modifier.offset(x = x).width(w).height(3.dp).background(Amber))
        Row(Modifier.fillMaxWidth()) {
            items.forEachIndexed { i, (r, label, icon) ->
                val color = if (i == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                Column(
                    Modifier.weight(1f).clickable { onTab(r) }.padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(painterResource(icon), null, Modifier.size(24.dp), tint = color)
                    Text(
                        label,
                        color = color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Chip(selected, onClick, modifier) {
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable fun Chip(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val bg by animateColorAsState(if (selected) Amber else MaterialTheme.colorScheme.surfaceVariant, tween(180), label = "chip")
    val fg = if (selected) Color.Black else MaterialTheme.colorScheme.onSurface
    Box(
        modifier.clip(Cut).background(bg).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(
            LocalContentColor provides fg,
            LocalTextStyle provides MaterialTheme.typography.labelLarge
        ) { content() }
    }
}

@Composable fun Segmented(options: List<String>, selected: Int, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEachIndexed { i, o -> Chip(o, i == selected, { onPick(i) }, Modifier.weight(1f)) }
    }
}

@Composable fun DataTable(rows: List<Pair<String, String>>, header: (@Composable () -> Unit)? = null) = Panel {
    Column(Modifier.fillMaxWidth()) {
        header?.invoke()
        rows.forEachIndexed { i, (k, v) ->
            Row(
                Modifier.fillMaxWidth()
                    .background(if (i % 2 == 0) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(k, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
                Text(v, Modifier.weight(1.6f), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable fun Title(text: String) = Column {
    Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
    Box(Modifier.padding(top = 4.dp).size(40.dp, 3.dp).background(Amber))
}

@Composable fun Group(title: String, note: String, body: @Composable () -> Unit) = Panel {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title(title)
        Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        body()
    }
}
