package com.fem.endfield_codex

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

// ------------------------------------------------------------------ registry model

data class LicenseDependency(
    val group: String,
    val artifact: String,
    val version: String,
    val name: String,
    val license: String,
    val licenseName: String,
    val licenseUrl: String,
    val url: String,
    val scm: String,
    val copyright: String
) {
    val key: String get() = "dep:$group:$artifact:$version"
    val coordinates: String get() = "$group:$artifact:$version"
}

data class LicenseAsset(
    val id: String,
    val title: String,
    val category: String,
    val license: String,
    val copyright: String,
    val homepage: String,
    val text: String
) {
    val key: String get() = "asset:$id"
}

data class LicenseAppInfo(
    val name: String,
    val version: String,
    val versionCode: Int,
    val packageName: String,
    val license: String,
    val copyright: String
)

data class LicenseRegistry(
    val generatedAt: String,
    val app: LicenseAppInfo,
    val licenseTexts: List<Pair<String, String>>,
    val dependencies: List<LicenseDependency>,
    val assets: List<LicenseAsset>
)

/** Reads the offline license registry generated at build time (assets/licenses/licenses.json). */
object LicenseRegistryLoader {
    fun load(context: Context): LicenseRegistry? = runCatching {
        val text = context.assets.open("licenses/licenses.json").bufferedReader().use { it.readText() }
        val root = JSONObject(text)
        val appObj = root.optJSONObject("app") ?: JSONObject()
        val app = LicenseAppInfo(
            name = appObj.optString("name", "Endfield Codex"),
            version = appObj.optString("version"),
            versionCode = appObj.optInt("versionCode"),
            packageName = appObj.optString("package"),
            license = appObj.optString("license"),
            copyright = appObj.optString("copyright")
        )
        val textsObj = root.optJSONObject("licenseTexts") ?: JSONObject()
        val licenseTexts = textsObj.keys().asSequence().map { it to textsObj.optString(it) }.toList()
        val depsArray = root.optJSONArray("dependencies") ?: JSONArray()
        val dependencies = ArrayList<LicenseDependency>(depsArray.length())
        for (i in 0 until depsArray.length()) {
            val o = depsArray.getJSONObject(i)
            dependencies += LicenseDependency(
                group = o.optString("group"),
                artifact = o.optString("artifact"),
                version = o.optString("version"),
                name = o.optString("name"),
                license = o.optString("license"),
                licenseName = o.optString("licenseName"),
                licenseUrl = o.optString("licenseUrl"),
                url = o.optString("url"),
                scm = o.optString("scm"),
                copyright = o.optString("copyright")
            )
        }
        val assetsArray = root.optJSONArray("assets") ?: JSONArray()
        val assets = ArrayList<LicenseAsset>(assetsArray.length())
        for (i in 0 until assetsArray.length()) {
            val o = assetsArray.getJSONObject(i)
            assets += LicenseAsset(
                id = o.optString("id"),
                title = o.optString("title"),
                category = o.optString("category"),
                license = o.optString("license"),
                copyright = o.optString("copyright"),
                homepage = o.optString("homepage"),
                text = o.optString("text")
            )
        }
        LicenseRegistry(
            generatedAt = root.optString("generatedAt"),
            app = app,
            licenseTexts = licenseTexts,
            dependencies = dependencies,
            assets = assets
        )
    }.getOrNull()
}

// ------------------------------------------------------------------ screen

private fun String.isWebUrl(): Boolean = startsWith("https://") || startsWith("http://")

private fun matchesQuery(query: String, vararg fields: String): Boolean {
    if (query.isEmpty()) return true
    return fields.any { it.lowercase(Locale.ROOT).contains(query) }
}

/**
 * Settings → Open Source Licenses.
 *
 * Entirely offline: every string comes from the generated assets/licenses/licenses.json
 * (real release dependency graph + bundled third-party asset notices).
 */
@Composable
fun LicensesScreen() {
    val context = LocalContext.current
    val registry = remember { LicenseRegistryLoader.load(context) }
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(0) }
    var expandedKey by rememberSaveable { mutableStateOf<String?>(null) }
    val q = query.trim().lowercase(Locale.ROOT)

    val licenseTexts = remember(registry) { registry?.licenseTexts?.toMap() ?: emptyMap() }
    val filteredDeps = remember(registry, q) {
        val list = registry?.dependencies ?: emptyList()
        (if (q.isEmpty()) list else list.filter {
            matchesQuery(q, it.name, it.coordinates, it.license, it.licenseName, it.copyright)
        }).sortedWith(compareBy({ it.name.lowercase(Locale.ROOT) }, { it.coordinates }))
    }
    val filteredAssets = remember(registry, q) {
        val list = registry?.assets ?: emptyList()
        if (q.isEmpty()) list else list.filter {
            matchesQuery(q, it.title, it.category, it.license, it.copyright, it.homepage)
        }
    }

    Screen {
        item {
            PageHeader(
                t("LEGAL", "حقوقی"),
                t("Open Source Licenses", "مجوزهای متن‌باز"),
                t(
                    "Bundled offline with the app — no network connection is needed to read this page.",
                    "همراه برنامه و به‌صورت آفلاین ارائه می‌شود — برای مطالعه این صفحه به اینترنت نیازی نیست."
                )
            )
        }
        if (registry == null) {
            item {
                EmptyState(
                    R.drawable.ic_license,
                    t("License information is unavailable", "اطلاعات مجوز در دسترس نیست"),
                    t("The bundled license registry could not be read.", "فایل مجوزهای همراه برنامه خوانده نشد.")
                )
            }
            return@Screen
        }

        item { LicenseSummaryPanel(registry) }

        item {
            Segmented(
                listOf(
                    t("Libraries · ${registry.dependencies.size}", "کتابخانه‌ها · ${persianNumber(registry.dependencies.size)}"),
                    t("Assets · ${registry.assets.size}", "دارایی‌ها · ${persianNumber(registry.assets.size)}"),
                    t("Texts · ${registry.licenseTexts.size}", "متن‌ها · ${persianNumber(registry.licenseTexts.size)}")
                ),
                tab
            ) { picked ->
                if (picked != tab) expandedKey = null
                tab = picked
            }
        }

        if (tab != 2) {
            item {
                SearchField(
                    value = query,
                    onChange = { query = it },
                    label = t("Search", "جستجو"),
                    placeholder = if (tab == 0) {
                        t("Library, license, copyright…", "کتابخانه، مجوز، حق نشر…")
                    } else {
                        t("Asset, category, license…", "دارایی، دسته، مجوز…")
                    }
                )
            }
        }

        when (tab) {
            0 -> {
                if (filteredDeps.isEmpty()) {
                    item {
                        EmptyState(
                            R.drawable.ic_search,
                            t("No libraries match your search", "کتابخانه‌ای مطابق جستجو نیست"),
                            t("Clear the search field to see all ${registry.dependencies.size} runtime libraries.", "برای دیدن همه ${persianNumber(registry.dependencies.size)} کتابخانه، جستجو را پاک کنید.")
                        )
                    }
                }
                items(filteredDeps, key = { it.key }) { dep ->
                    val key = dep.key
                    DependencyCard(
                        dep = dep,
                        licenseText = licenseTexts[dep.license].orEmpty(),
                        expanded = expandedKey == key,
                        onToggle = { expandedKey = if (expandedKey == key) null else key }
                    )
                }
            }
            1 -> {
                if (filteredAssets.isEmpty()) {
                    item {
                        EmptyState(
                            R.drawable.ic_search,
                            t("No asset notices match your search", "اطلاعیه‌ای مطابق جستجو نیست"),
                            t("Clear the search field to see all ${registry.assets.size} asset notices.", "برای دیدن همه ${persianNumber(registry.assets.size)} اطلاعیه، جستجو را پاک کنید.")
                        )
                    }
                }
                items(filteredAssets, key = { it.key }) { asset ->
                    val key = asset.key
                    AssetNoticeCard(
                        asset = asset,
                        expanded = expandedKey == key,
                        onToggle = { expandedKey = if (expandedKey == key) null else key }
                    )
                }
            }
            else -> {
                if (registry.licenseTexts.isEmpty()) {
                    item {
                        EmptyState(
                            R.drawable.ic_license,
                            t("No license texts bundled", "متنی همراه برنامه نیست")
                        )
                    }
                }
                items(registry.licenseTexts, key = { "text:${it.first}" }) { (name, body) ->
                    LicenseTextCard(name, body)
                }
            }
        }
    }
}

@Composable
private fun LicenseSummaryPanel(registry: LicenseRegistry) {
    Panel {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painterResource(R.drawable.ic_codex_logo),
                    contentDescription = "Endfield Codex logo",
                    modifier = Modifier.size(46.dp)
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(registry.app.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${registry.app.version} (${registry.app.versionCode}) · ${registry.app.packageName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                t(
                    "${registry.app.license} License · ${registry.app.copyright}",
                    "مجوز ${registry.app.license} · ${registry.app.copyright}"
                ),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                t(
                    "This list is generated at build time from the actual release dependency graph (direct and transitive runtime libraries). Each entry shows its name, version, license, copyright/attribution, source link and the full license text. Third-party fonts, icons, emblems and content notices are listed under Assets.",
                    "این فهرست در زمان ساخت از گراف واقعی وابستگی‌های انتشار (کتابخانه‌های زمان اجرای مستقیم و غیرمستقیم) تولید می‌شود. هر مورد نام، نسخه، مجوز، حق نشر، پیوند منبع و متن کامل مجوز را نشان می‌دهد. اطلاعیه‌های فونت‌ها، آیکون‌ها، نشان‌ها و محتوای شخص ثالث در بخش «دارایی‌ها» آمده است."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
            Text(
                t(
                    "${registry.dependencies.size} runtime libraries · ${registry.assets.size} asset notices · ${registry.licenseTexts.size} license texts",
                    "${persianNumber(registry.dependencies.size)} کتابخانه زمان اجرا · ${persianNumber(registry.assets.size)} اطلاعیه دارایی · ${persianNumber(registry.licenseTexts.size)} متن مجوز"
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                t(
                    "Registry generated: ${registry.generatedAt}",
                    "زمان تولید فهرست: ${registry.generatedAt}"
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        SelectionContainer {
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun ExternalLinkRow(label: String, url: String) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth()
            .clip(CutSmall)
            .clickable { ContentActions.openExternal(context, url) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            painterResource(R.drawable.ic_open_external),
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Box(Modifier.weight(1f)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    "$label · $url",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LicenseTextExpander(expanded: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(CutSmall)
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            painterResource(R.drawable.ic_license),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(
            if (expanded) t("Hide full license text", "بستن متن کامل مجوز") else t("Show full license text", "نمایش متن کامل مجوز"),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun LicenseTextBlock(text: String) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = CutSmall,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            SelectionContainer {
                Text(
                    text,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun DependencyCard(
    dep: LicenseDependency,
    licenseText: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = Cut,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        dep.name.ifBlank { dep.artifact },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        SelectionContainer {
                            Text(
                                dep.coordinates,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Tag(dep.version.ifBlank { "—" })
            }
            InfoLine(
                t("License", "مجوز"),
                buildString {
                    append(dep.licenseName.ifBlank { dep.license })
                    if (dep.license.isNotBlank() && dep.license != dep.licenseName) append(" (${dep.license})")
                }
            )
            if (dep.copyright.isNotBlank()) InfoLine(t("Copyright / attribution", "حق نشر / انتساب"), dep.copyright)
            if (dep.url.isWebUrl()) ExternalLinkRow(t("Website", "وب‌سایت"), dep.url)
            if (dep.scm.isWebUrl() && dep.scm != dep.url) ExternalLinkRow(t("Source / repository", "منبع / مخزن"), dep.scm)
            LicenseTextExpander(expanded, onToggle)
            if (expanded) {
                LicenseTextBlock(
                    licenseText.ifBlank {
                        t("No license text was bundled for this license.", "متنی برای این مجوز همراه برنامه نیست.")
                    }
                )
            }
        }
    }
}

@Composable
private fun AssetNoticeCard(asset: LicenseAsset, expanded: Boolean, onToggle: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = Cut,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(
                asset.category,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                asset.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            InfoLine(t("License", "مجوز"), asset.license)
            if (asset.copyright.isNotBlank()) InfoLine(t("Copyright / attribution", "حق نشر / انتساب"), asset.copyright)
            if (asset.homepage.isWebUrl()) ExternalLinkRow(t("Source / license", "منبع / مجوز"), asset.homepage)
            if (asset.text.isNotBlank()) {
                LicenseTextExpander(expanded, onToggle)
                if (expanded) LicenseTextBlock(asset.text)
            }
        }
    }
}

@Composable
private fun LicenseTextCard(name: String, body: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = Cut,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            LicenseTextBlock(body)
        }
    }
}
