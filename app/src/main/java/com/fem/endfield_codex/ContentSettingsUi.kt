package com.fem.endfield_codex

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private fun sourceKindLabel(kind: SourceKind, fa: Boolean): String = when (kind) {
    SourceKind.NEWS -> if (fa) "اخبار" else "NEWS"
    SourceKind.VIDEOS -> if (fa) "ویدیوها" else "VIDEOS"
    SourceKind.GALLERY -> if (fa) "گالری" else "GALLERY"
}

@Composable
private fun SourceCard(info: SourceInfo, testing: Boolean, onToggle: (Boolean) -> Unit, onTest: () -> Unit) {
    val fa = Fa.current
    val def = info.def
    val stateColor: Color = when (info.state) {
        SourceState.OK, SourceState.EMPTY -> MaterialTheme.colorScheme.primary
        SourceState.ERROR, SourceState.OFFLINE -> MaterialTheme.colorScheme.error
        SourceState.NEEDS_CONFIG -> Amber
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = CutSmall,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(sourceKindLabel(def.kind, fa), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(def.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Switch(checked = info.enabled, onCheckedChange = onToggle)
            }
            Text(def.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).border(4.dp, stateColor, CutSmall))
                Text(
                    sourceStateLabel(info.state),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = stateColor,
                    maxLines = 1
                )
                if (info.itemCount > 0) {
                    Text(
                        (if (fa) "· ${persianNumber(info.itemCount)} مورد" else "· ${info.itemCount} items"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                if (info.lastSyncAt > 0L) {
                    Text(
                        "· " + formatRelativeTime(info.lastSyncAt, fa),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (info.enabled) {
                Text(
                    info.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (info.state == SourceState.ERROR || info.state == SourceState.OFFLINE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
                if (info.state == SourceState.NEEDS_CONFIG && def.requiresKey) {
                    Text(
                        t(
                            "No API key is stored in the app. Configure the key on your secure proxy, save the proxy URL below, then run Test connection.",
                            "هیچ کلید API در برنامه ذخیره نمی‌شود. کلید را روی پروکسی امن خود قرار دهید، آدرس پروکسی را در پایین ذخیره کنید و سپس «آزمایش اتصال» را بزنید."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionChip(
                        if (testing) t("Testing…", "در حال آزمایش…") else t("Test connection", "آزمایش اتصال"),
                        R.drawable.ic_refresh
                    ) { if (!testing) onTest() }
                    if (info.def.homepage.isNotBlank()) {
                        Text(
                            info.def.homepage.removePrefix("https://").removePrefix("http://").trimEnd('/'),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Text(
                    t("Disabled — saved content from this source is still shown in the app.", "غیرفعال — محتوای ذخیره‌شده این منبع همچنان در برنامه نمایش داده می‌شود."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Settings → Content Sources: enabled toggles, per-provider status, connection
 * tests, automatic update interval and secure proxy configuration.
 */
@Composable
fun ContentSourcesPanel(vm: ContentViewModel) {
    val fa = Fa.current
    val infos by vm.sourceInfos.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val lastSyncAt by vm.lastSyncAt.collectAsStateWithLifecycle()
    val lastSummary by vm.lastSummary.collectAsStateWithLifecycle()
    val refreshHours by vm.refreshHours.collectAsStateWithLifecycle()
    val proxyUrl by vm.proxyUrl.collectAsStateWithLifecycle()
    val proxyProblem by vm.proxyProblem.collectAsStateWithLifecycle()
    val testing by vm.testingSource.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    var proxyField by remember(proxyUrl) { mutableStateOf(proxyUrl) }
    var proxyNote by remember { mutableStateOf<String?>(null) }
    val savedNote = t("Proxy URL saved. Run Test connection or Sync now to use it.", "آدرس پروکسی ذخیره شد. برای استفاده، «آزمایش اتصال» یا «همگام‌سازی» را اجرا کنید.")
    val clearedNote = t("Proxy URL cleared.", "آدرس پروکسی پاک شد.")
    val intervalLabels = listOf(
        0 to t("Manual only", "فقط دستی"),
        1 to if (fa) "هر 1 ساعت" else "Every hour",
        3 to if (fa) "هر 3 ساعت" else "Every 3 hours",
        6 to if (fa) "هر 6 ساعت" else "Every 6 hours",
        12 to if (fa) "هر 12 ساعت" else "Every 12 hours",
        24 to if (fa) "هر 24 ساعت" else "Every 24 hours"
    )

    Group(
        t("Content Sources", "منابع محتوا"),
        t(
            "News, videos and the gallery are pulled from official Arknights: Endfield sources. Each source runs independently: one failing or disabled source never stops the others.",
            "اخبار، ویدیوها و گالری از منابع رسمی Arknights: Endfield دریافت می‌شوند. هر منبع مستقل عمل می‌کند: خطا یا غیرفعال‌بودن یک منبع، بقیه را متوقف نمی‌کند."
        )
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DataTable(
                listOf(
                    t("Last successful sync", "آخرین همگام‌سازی موفق") to if (lastSyncAt > 0L) formatContentDate(lastSyncAt / 1000, fa, withTime = true) else t("Never", "هرگز"),
                    t("Connection", "اتصال") to if (online) t("Online", "آنلاین") else t("Offline", "آفلاین")
                )
            )
            lastSummary?.let { s ->
                Text(
                    if (fa) {
                        "آخرین تلاش: ${persianNumber(s.succeeded)} موفق، ${persianNumber(s.failed)} ناموفق، ${persianNumber(s.needsConfig)} نیازمند کلید API" +
                            if (s.newItems > 0) " · ${persianNumber(s.newItems)} مورد جدید" else ""
                    } else {
                        "Last run: ${s.succeeded} succeeded, ${s.failed} failed, ${s.needsConfig} needing an API key" +
                            if (s.newItems > 0) " · ${s.newItems} new items" else ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            }
            ActionChip(
                if (syncing) t("Syncing with sources…", "در حال همگام‌سازی با منابع…") else t("Sync all sources now", "همگام‌سازی همه منابع"),
                R.drawable.ic_refresh,
                selected = false
            ) { if (!syncing) vm.refresh() }

            Text(t("Automatic updates", "به‌روزرسانی خودکار"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            CategoryChips(intervalLabels.map { it.first.toString() to it.second }, refreshHours.toString()) { key ->
                vm.setRefreshHours(key.toIntOrNull() ?: 6)
            }
            Text(
                if (refreshHours <= 0) t(
                    "Manual only: nothing is fetched automatically. Use the refresh button in News, Videos or Gallery whenever you want new content. Saved content stays available offline.",
                    "فقط دستی: هیچ محتوایی به‌صورت خودکار دریافت نمی‌شود. هر زمان محتوای جدید می‌خواهید از دکمه به‌روزرسانی در اخبار، ویدیوها یا گالری استفاده کنید. محتوای ذخیره‌شده به‌صورت آفلاین در دسترس است."
                ) else t(
                    "Background sync uses Android WorkManager (Wi-Fi or mobile data, skipped when offline). The app also checks for updates when opened if the last sync is older than an hour. Saved content is shown instantly.",
                    "همگام‌سازی پس‌زمینه با WorkManager اندروید انجام می‌شود (وای‌فای یا داده همراه، و در حالت آفلاین اجرا نمی‌شود). هنگام بازشدن برنامه هم اگر بیش از یک ساعت از آخرین همگام‌سازی گذشته باشد، به‌روزرسانی بررسی می‌شود. محتوای ذخیره‌شده فوراً نمایش داده می‌شود."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )

            Text(t("Secure proxy (API keys)", "پروکسی امن (کلیدهای API)"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                t(
                    "YouTube Data API v3 (durations, view counts, extra videos) and X/Twitter need API keys. Keys are never embedded in the app or the APK: put them on your own secure proxy and enter its HTTPS base URL here. Without a proxy, these two sources clearly report “Needs API key” and all key-free official sources keep working.",
                    "YouTube Data API v3 (مدت‌زمان، تعداد بازدید و ویدیوهای بیشتر) و X/Twitter به کلید API نیاز دارند. کلیدها هرگز در برنامه یا APK قرار نمی‌گیرند: آن‌ها را روی پروکسی امن خود قرار دهید و آدرس HTTPS آن را اینجا وارد کنید. بدون پروکسی، این دو منبع وضعیت «نیاز به کلید API» را نشان می‌دهند و سایر منابع رسمی بدون کلید به کار خود ادامه می‌دهند."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
            OutlinedTextField(
                value = proxyField,
                onValueChange = { proxyField = it; proxyNote = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = CutSmall,
                label = { Text(t("Content proxy base URL", "آدرس پایه پروکسی محتوا")) },
                placeholder = { Text("https://content-proxy.example.com", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                trailingIcon = {
                    if (proxyField.isNotEmpty()) {
                        IconButton(onClick = { proxyField = "" }) {
                            Icon(painterResource(R.drawable.ic_close), t("Clear", "پاک کردن"))
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    cursorColor = MaterialTheme.colorScheme.primary
                )
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionChip(t("Save proxy URL", "ذخیره آدرس پروکسی"), R.drawable.ic_check, selected = true) {
                    vm.setProxyUrl(proxyField)
                    proxyNote = savedNote
                }
                if (proxyUrl.isNotBlank()) {
                    ActionChip(t("Clear", "پاک کردن"), R.drawable.ic_close) {
                        proxyField = ""
                        vm.setProxyUrl("")
                        proxyNote = clearedNote
                    }
                }
            }
            if (proxyProblem.isNotBlank()) {
                Text(proxyProblem, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Text(
                when {
                    proxyUrl.isBlank() -> t("Not configured — sources that need a key report “Needs API key”.", "پیکربندی نشده — منابع نیازمند کلید، وضعیت «نیاز به کلید API» را نشان می‌دهند.")
                    else -> t("Configured: ", "پیکربندی‌شده: ") + proxyUrl
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            proxyNote?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }

            Text(t("Sources", "منابع"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            infos.forEach { info ->
                SourceCard(
                    info = info,
                    testing = testing == info.def.id,
                    onToggle = { on -> vm.setSourceEnabled(info.def.id, on) },
                    onTest = { vm.testSource(info.def.id) }
                )
            }
            Text(
                t(
                    "Extensible by design: every source is an independent provider module. New official sources can be registered in future releases without changing this screen; existing ones can be paused or re-tested at any time.",
                    "قابل توسعه: هر منبع یک ماژول ارائه‌دهنده مستقل است. منابع رسمی جدید در نسخه‌های بعدی بدون تغییر این صفحه اضافه می‌شوند؛ منابع فعلی را همیشه می‌توانید متوقف یا دوباره آزمایش کنید."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
        }
    }
}
