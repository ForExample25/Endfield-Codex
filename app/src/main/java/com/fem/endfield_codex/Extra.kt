package com.fem.endfield_codex

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val Sound = booleanPreferencesKey("sound")
private val Asia = booleanPreferencesKey("asia")

@Composable fun extra(): JSONObject {
    val c = LocalContext.current
    return remember { JSONObject(c.assets.open("data/extra.json").bufferedReader().use { it.readText() }) }
}

private fun JSONArray.objects() = List(length()) { getJSONObject(it) }
@Composable private fun JSONObject.title() = t(getString("t"), getString("fa"))

@Composable fun NewsSlider() {
    val news = extra().getJSONArray("news").objects()
    if (news.isEmpty()) return
    val pager = rememberPagerState { news.size }
    LaunchedEffect(pager.settledPage) {
        delay(4500)
        pager.animateScrollToPage((pager.settledPage + 1) % news.size)
    }
    val fa = Fa.current
    Column {
        HorizontalPager(pager, pageSpacing = 8.dp) { i ->
            val item = news[i]
            val date = item.getString("date")
            Panel {
                Column {
                    Art("news/${item.getString("id")}.webp", "EF", Modifier.fillMaxWidth().aspectRatio(16f / 9f), shape = RectangleShape)
                    Text(
                        "${if (fa) faDigits(date) else date}\n${item.title()}",
                        Modifier.padding(12.dp),
                        minLines = 3
                    )
                }
            }
        }
        Row(
            Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(news.size) { Box(Modifier.size(if (it == pager.currentPage) 20.dp else 8.dp, 4.dp).background(Amber)) }
        }
    }
}

@Composable fun Timeline() {
    val list = extra().getJSONArray("timeline").objects()
    Screen {
        items(list, key = { it.getString("id") }) { e ->
            val upcoming = LocalDate.parse(e.getString("date")) > LocalDate.now()
            DataTable(
                listOf(
                    e.getString("date") to (e.title() + if (upcoming) t(" (upcoming)", " (پیش رو)") else "")
                )
            )
        }
    }
}

@Composable fun Potentials(id: String) {
    val arr = extra().optJSONObject("potentials")?.optJSONArray(id) ?: return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Title(t("Potentials", "پتانسیل‌ها"))
        DataTable(List(arr.length()) { "P${it + 1}" to arr.getString(it) })
    }
}

@Composable private fun PickRow(names: List<String>, selected: Int, pick: (Int) -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        names.forEachIndexed { i, s -> Chip(s, i == selected, { pick(i) }) }
    }

@Composable fun Calculator(ops: List<Operator>) {
    val all = extra().getJSONArray("tracks").objects()
    var opId by rememberSaveable { mutableStateOf("perlica") }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val tracks = all.filter { it.getString("op") in listOf("", opId) }
    val safeIndex = index.coerceAtMost(tracks.lastIndex)
    val track = tracks[safeIndex]
    val steps = track.getJSONArray("steps")
    var from by rememberSaveable(opId, safeIndex) { mutableIntStateOf(0) }
    var to by rememberSaveable(opId, safeIndex) { mutableIntStateOf(steps.length()) }
    val labels = listOf(if (track.getString("name") == "Level" || track.getString("name") == "Skill") "1" else "0") +
        List(steps.length()) { steps.getJSONArray(it).getString(0) }
    val total = mutableMapOf<String, Int>()
    for (i in from until to) {
        steps.getJSONArray(i).getString(1).split(",").forEach {
            val (name, n) = it.split(":")
            total[name] = (total[name] ?: 0) + n.toInt()
        }
    }
    val fa = Fa.current
    val rows = if (total.isEmpty()) {
        listOf(t("Selection", "انتخاب") to t("No materials needed", "متریالی لازم نیست"))
    } else {
        total.map { (key, value) ->
            val formatted = "%,d".format(Locale.US, value)
            key to (if (fa) faDigits(formatted) else formatted)
        }
    }
    Screen {
        item { PickRow(ops.map { it.name }, ops.indexOfFirst { it.id == opId }) { opId = ops[it].id; index = 0 } }
        item { PickRow(tracks.map { t(it.getString("name"), it.getString("fa")) }, safeIndex) { index = it } }
        item { Title(t("Current", "فعلی")) }
        item { PickRow(labels, from) { from = it; if (to < it) to = it } }
        item { Title(t("Target", "هدف")) }
        item { PickRow(labels, to) { to = it; if (from > it) from = it } }
        item { DataTable(rows) }
        item {
            Text(
                t(
                    "Partial data: skills stop at rank 3, promotion at III, and unlisted talents are unverified.",
                    "داده‌ها کامل نیست: مهارت تا رتبه 3، ارتقا تا III و تلنت‌های ثبت‌نشده تأیید نشده‌اند."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable fun ServerPanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val p by context.prefs.data.collectAsStateWithLifecycle(null)
    val asia = p?.get(Asia) == true
    val zone = ZoneOffset.ofHours(if (asia) 8 else -5)
    var now by remember(zone) { mutableStateOf(OffsetDateTime.now(zone)) }
    LaunchedEffect(zone) {
        while (true) {
            now = OffsetDateTime.now(zone)
            delay(1000)
        }
    }
    var reset = now.toLocalDate().atTime(4, 0).atOffset(zone)
    if (!reset.isAfter(now)) reset = reset.plusDays(1)
    val left = Duration.between(now, reset)
    val fa = Fa.current
    val serverTime = now.format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
    val leftText = if (fa) {
        "${faDigits(left.toHours().toString())}س ${faDigits((left.toMinutes() % 60).toString())}د"
    } else {
        "${left.toHours()}h ${left.toMinutes() % 60}m"
    }
    val nextReset = reset.atZoneSameInstant(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("EEE HH:mm O", Locale.US))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title(t("Game server", "سرور بازی"))
        Segmented(listOf("US/EU UTC-5", "Asia UTC+8"), if (asia) 1 else 0) { i ->
            scope.launch { context.prefs.edit { it[Asia] = i == 1 } }
        }
        DataTable(
            listOf(
                t("Server time", "ساعت سرور") to (if (fa) faDigits(serverTime) else serverTime),
                t("Daily reset", "ریست روزانه") to "04:00 ($leftText)",
                t("Next reset (local)", "ریست بعدی (محلی)") to (if (fa) faDigits(nextReset) else nextReset)
            )
        )
        Title(t("Audio", "صدا"))
        val on = p?.get(Sound) == true
        Chip(
            (if (on) "✓ " else "") + t("Play animation sound", "پخش صدای انیمیشن"),
            on,
            { scope.launch { context.prefs.edit { it[Sound] = !on } } }
        )
    }
}
