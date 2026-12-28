package com.fem.endfield_codex

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ------------------------------------------------------------------ shared labels

fun locGearType(v: String, fa: Boolean) = if (!fa) v else when (v) {
    "Armor" -> "زره"
    "Gloves" -> "دستکش"
    "Kit" -> "کیت"
    else -> v
}

fun locSkillType(v: String, fa: Boolean) = if (!fa) v else when (v) {
    "Basic Attack" -> "حمله پایه"
    "Battle Skill" -> "مهارت نبرد"
    "Combo Skill" -> "مهارت ترکیبی"
    "Ultimate" -> "اولتیمیت"
    else -> v
}

fun locStatHeader(v: String, fa: Boolean): String =
    if (!fa) v else faDigits(v.replace("Base", "پایه").replace("Lv", "سطح"))

@Composable fun localized(en: String, fa: String): String = if (Fa.current) fa else en

@Composable fun faNumber(n: Int): String = if (Fa.current) persianNumber(n) else n.toString()

@Composable private fun BodyText(text: String, modifier: Modifier = Modifier) {
    Panel(modifier) {
        Text(
            text,
            Modifier.padding(18.dp),
            style = MaterialTheme.typography.bodyLarge,
            lineHeight = 26.sp
        )
    }
}

@Composable private fun sectionBox(content: @Composable () -> Unit) {
    Box(Modifier.padding(horizontal = 16.dp)) { content() }
}

// ------------------------------------------------------------------ generic tables

@Composable
fun StatTable(headers: List<String>, rows: List<Pair<String, List<String>>>) {
    if (rows.isEmpty()) return
    Panel {
        Column(Modifier.horizontalScroll(rememberScrollState())) {
            Row(Modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
                TableCell("", 104.dp, header = true)
                headers.forEach { TableCell(it, 78.dp, header = true) }
            }
            rows.forEachIndexed { idx, (label, values) ->
                Row(Modifier.background(if (idx % 2 == 0) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant)) {
                    TableCell(label, 104.dp, bold = true)
                    headers.indices.forEach { j -> TableCell(values.getOrNull(j) ?: "—", 78.dp) }
                }
            }
        }
    }
}

@Composable
private fun TableCell(text: String, width: Dp, header: Boolean = false, bold: Boolean = false) {
    Text(
        text,
        Modifier.width(width).padding(horizontal = 8.dp, vertical = 10.dp),
        style = if (header) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
        fontWeight = if (header || bold) FontWeight.Bold else FontWeight.Normal,
        color = if (header) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun RankTable(skill: CombatSkill) {
    val fa = Fa.current
    val maxRanks = skill.stats.maxOfOrNull { it.values.size } ?: 0
    if (maxRanks == 0) return
    Column(Modifier.horizontalScroll(rememberScrollState())) {
        Row(Modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
            TableCell(t("Stat", "آمار"), 156.dp, header = true)
            for (r in 1..maxRanks) TableCell(if (fa) faDigits("R$r") else "R$r", 62.dp, header = true)
        }
        skill.stats.forEachIndexed { idx, st ->
            Row(Modifier.background(if (idx % 2 == 0) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant)) {
                TableCell(st.label, 156.dp, bold = true)
                for (r in 0 until maxRanks) TableCell(st.values.getOrNull(r) ?: "—", 62.dp)
            }
        }
    }
}

// ------------------------------------------------------------------ operators: detail sections

@Composable
fun OperatorProfileSection(detail: OperatorDetail) {
    val fa = Fa.current
    fun text(faValue: String, enValue: String): String = if (fa && faValue.isNotBlank()) faValue else enValue
    val rows = buildList {
        if (detail.faction.isNotBlank()) add(t("Faction", "جناح") to locFaction(detail.faction, fa))
        if (detail.race.isNotBlank()) add(t("Race", "نژاد") to locRace(detail.race, fa))
        if (detail.gender.isNotBlank()) add(t("Gender", "جنسیت") to locGender(detail.gender, fa))
        if (detail.birthdate.isNotBlank()) add(t("Birthday", "زادروز") to locBirthdate(detail.birthdate, fa))
        if (detail.mainAttr.isNotBlank()) add(t("Main attribute", "ویژگی اصلی") to locAttr(detail.mainAttr, fa))
        if (detail.subAttr.isNotBlank()) add(t("Sub attribute", "ویژگی فرعی") to locAttr(detail.subAttr, fa))
        if (detail.tags.isNotEmpty()) add(t("Tags", "برچسب‌ها") to detail.tags.joinToString(" · ") { locTag(it, fa) })
        if (detail.voiceEn.isNotBlank()) add(t("Voice actor (EN)", "صداپیشه (انگلیسی)") to detail.voiceEn)
        if (detail.voiceJp.isNotBlank()) add(t("Voice actor (JP)", "صداپیشه (ژاپنی)") to detail.voiceJp)
        if (detail.voiceCn.isNotBlank()) add(t("Voice actor (CN)", "صداپیشه (چینی)") to detail.voiceCn)
        if (detail.voiceKr.isNotBlank()) add(t("Voice actor (KR)", "صداپیشه (کره‌ای)") to detail.voiceKr)
        if (detail.quote.isNotBlank() || detail.quoteFa.isNotBlank()) {
            add(t("Quote", "نقل قول") to text(detail.quoteFa, detail.quote))
        }
    }
    if (rows.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Title(t("Profile", "مشخصات"))
            DataTable(rows)
        }
    }
}

@Composable
fun OperatorStatsSection(detail: OperatorDetail) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Title(t("Attributes", "ویژگی‌ها"))
        val headers = detail.statHeaders.map { locStatHeader(it, Fa.current) }
        val rows = listOf(
            "HP" to detail.hp,
            "ATK" to detail.atk,
            "STR" to detail.str,
            "AGL" to detail.agl,
            "INT" to detail.int,
            "WIL" to detail.wil
        ).filter { it.second.isNotEmpty() }
        StatTable(headers, rows)
        val extraRows = buildList {
            if (detail.critRate.isNotBlank()) add(t("Critical Rate", "نرخ بحرانی") to detail.critRate)
            if (detail.attackSpeed.isNotBlank()) add(t("Attack Speed", "سرعت حمله") to detail.attackSpeed)
            if (detail.attackRange.isNotBlank()) add(t("Attack Range", "برد حمله") to detail.attackRange)
        }
        if (extraRows.isNotEmpty()) DataTable(extraRows)
    }
}

@Composable
fun PotentialsSection(potentials: List<Potential>) {
    if (potentials.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Title(t("Potentials", "پتانسیل‌ها"))
        DataTable(potentials.map { p ->
            val name = if (p.name.isBlank()) "P${p.level}" else "P${faNumber(p.level)} · ${p.name}"
            name to p.desc
        })
    }
}

@Composable
fun SkillCard(skill: CombatSkill) {
    val fa = Fa.current
    Panel {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    skill.name.ifBlank { locSkillType(skill.type, fa) },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Tag(locSkillType(skill.type, fa))
            }
            if (skill.form.isNotBlank()) {
                Tag(skill.form)
            }
            if (skill.desc.isNotBlank()) {
                Text(skill.desc, style = MaterialTheme.typography.bodyMedium, lineHeight = 22.sp)
            }
            if (skill.stats.isNotEmpty()) {
                Text(
                    t("Rank values (R1–R12) · scroll sideways", "مقادیر رتبه (R1 تا R12) · کنار بکشید"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                RankTable(skill)
            }
        }
    }
}

@Composable
fun TalentCard(talent: Talent) {
    Panel {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(talent.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            talent.tiers.forEach { tier ->
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    if (tier.cond.isNotBlank()) {
                        Text(
                            tier.cond,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(tier.desc, style = MaterialTheme.typography.bodySmall, lineHeight = 20.sp)
                }
            }
        }
    }
}

@Composable
fun BaseSkillCard(base: BaseSkill) {
    Panel {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    base.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (base.facility.isNotBlank()) Tag(base.facility)
            }
            base.tiers.forEach { tier ->
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    val cond = listOf(tier.cond, tier.postfix).filter { it.isNotBlank() }.joinToString(" · ")
                    if (cond.isNotBlank()) {
                        Text(
                            cond,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(tier.desc, style = MaterialTheme.typography.bodySmall, lineHeight = 20.sp)
                }
            }
        }
    }
}

@Composable
private fun costTitle(key: String, attribute: String): String {
    val fa = Fa.current
    val attrSuffix = if (attribute.isNotBlank()) " ($attribute)" else ""
    return when (key) {
        "attr" -> if (fa) "ارتقای ویژگی$attrSuffix" else "Attribute upgrades$attrSuffix"
        "talent1" -> t("Talent 1 upgrades", "ارتقای تلنت 1")
        "talent2" -> t("Talent 2 upgrades", "ارتقای تلنت 2")
        "outfitting" -> t("Outfitting", "تجهیز کردن")
        "base1" -> t("Base skill 1 upgrades", "ارتقای مهارت پایگاه 1")
        "base2" -> t("Base skill 2 upgrades", "ارتقای مهارت پایگاه 2")
        else -> key
    }
}

@Composable
fun OperatorCostsSection(detail: OperatorDetail) {
    val fa = Fa.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (detail.promotions.any { it.isNotBlank() }) {
            Title(t("Promotion costs", "هزینه‌های ارتقا"))
            DataTable(detail.promotions.mapIndexed { i, s ->
                val n = if (fa) persianNumber(i + 1) else "${i + 1}"
                t("Elite", "ارتقا") + " $n" to s.ifBlank { "—" }
            })
        }
        if (detail.costs.isNotEmpty()) {
            Title(t("Upgrade costs", "هزینه‌های ارتقای مهارت‌ها"))
            detail.costs.forEach { group ->
                val stageRows = group.stages.mapIndexedNotNull { i, stage ->
                    if (stage.isBlank() || stage.trim() == "-") null
                    else (t("Stage", "مرحله") + " ${faNumber(i + 1)}") to stage
                }
                if (stageRows.isNotEmpty()) {
                    Text(
                        costTitle(group.key, detail.costAttribute),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    DataTable(stageRows)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ catalog list rows

@Composable
fun WeaponRow(w: Weapon, modifier: Modifier = Modifier, open: () -> Unit) {
    val fa = Fa.current
    RarityCard(w.rarity, modifier.fillMaxWidth(), onClick = open) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Art(w.icon, w.name, Modifier.size(64.dp), shape = CutSmall, contentScale = ContentScale.Fit)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    w.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RarityStars(w.rarity, iconSize = 13.dp, spacing = 1.dp)
                    Tag(locWeapon(w.type, fa), weaponIcon(w.type))
                }
                if (w.source.isNotBlank()) {
                    Text(
                        w.source,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun GearSetRow(s: GearSet, pieceCount: Int, modifier: Modifier = Modifier, open: () -> Unit) {
    val fa = Fa.current
    Card(
        onClick = open,
        shape = Cut,
        modifier = modifier.fillMaxWidth(),
        colors = cardColors(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Art(s.icon, s.name, Modifier.size(78.dp, 54.dp), shape = CutSmall, contentScale = ContentScale.Fit)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(s.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val meta = listOf(s.manufacturer, t("Lv", "سطح") + " " + s.level, s.region).filter { it.isNotBlank() }.joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    if (fa) "${persianNumber(pieceCount)} تکه" else "$pieceCount pieces",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun GearPieceRow(item: GearItem, modifier: Modifier = Modifier, open: () -> Unit) {
    val fa = Fa.current
    RarityCard(item.rarity, modifier.fillMaxWidth(), onClick = open) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Art(item.icon, item.name, Modifier.size(64.dp), shape = CutSmall, contentScale = ContentScale.Fit)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RarityStars(item.rarity, iconSize = 13.dp, spacing = 1.dp)
                    Tag(locGearType(item.type, fa))
                    Text(
                        t("Lv", "سطح") + " " + item.level,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    item.setName.ifBlank { t("No set", "بدون ست") },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.setName.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// ------------------------------------------------------------------ weapons & gear screen

@Composable
private fun CatalogHeader(segment: Int, onSegment: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PageHeader(
            t("DATABASE", "پایگاه داده"),
            t("Weapons & gear", "سلاح‌ها و تجهیزات"),
            if (BuildConfig.BUNDLED_ASSETS) t(
                "All weapons, gear sets and gear pieces with offline text data and bundled artwork for offline viewing.",
                "همهٔ سلاح‌ها، ست‌ها و تکه‌های تجهیزات با داده‌های متنی و تصاویر همراه برنامه برای نمایش آفلاین."
            ) else t(
                "All weapons, gear sets and gear pieces with offline text data; artwork shows neutral placeholders in this source-only build.",
                "همهٔ سلاح‌ها، ست‌ها و تکه‌های تجهیزات با داده‌های متنی آفلاین؛ تصاویر در این نسخهٔ منبع‌محور جانگهدار خنثی نمایش داده می‌شوند."
            )
        )
        Segmented(
            listOf(t("Weapons", "سلاح‌ها"), t("Sets", "ست‌ها"), t("Pieces", "تکه‌ها")),
            segment,
            onSegment
        )
    }
}

@Composable
fun WeaponsGearScreen(
    catalog: Catalog?,
    error: String?,
    openWeapon: (String) -> Unit,
    openSet: (String) -> Unit,
    openPiece: (String) -> Unit
) {
    var segment by rememberSaveable { mutableIntStateOf(0) }
    if (catalog == null) {
        Screen {
            item { CatalogHeader(segment) { segment = it } }
            item {
                if (error != null) {
                    EmptyState(
                        R.drawable.ic_image_off,
                        t("Could not load the database", "بارگذاری پایگاه داده ناموفق بود"),
                        error
                    )
                } else {
                    EmptyState(
                        R.drawable.ic_weapons,
                        t("Loading database…", "در حال بارگذاری پایگاه داده…")
                    )
                }
            }
        }
        return
    }
    when (segment) {
        0 -> WeaponsTab(catalog, { segment = it }, openWeapon)
        1 -> SetsTab(catalog, { segment = it }, openSet)
        else -> PiecesTab(catalog, { segment = it }, openPiece)
    }
}

@Composable
private fun WeaponsTab(catalog: Catalog, onSegment: (Int) -> Unit, open: (String) -> Unit) {
    val fa = Fa.current
    var query by rememberSaveable { mutableStateOf("") }
    var rarity by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("") }
    val shown = catalog.weapons.filter { w ->
        (query.isBlank() || w.name.contains(query.trim(), true) || w.source.contains(query.trim(), true)) &&
            (rarity == "" || rarity == "${w.rarity}") &&
            (type == "" || type == w.type)
    }
    Screen {
        item { CatalogHeader(0, onSegment) }
        item {
            SearchField(
                value = query,
                onChange = { query = it },
                label = t("Search weapons", "جستجوی سلاح"),
                placeholder = t("Type a weapon name", "نام سلاح را بنویسید")
            )
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Filter(t("Rarity", "ستاره"), rarity, catalog.weapons.map { it.rarity.toString() }, { RarityLabel(it) }) { rarity = it }
                Filter(t("Type", "نوع"), type, catalog.weapons.map { it.type }, { Text(locWeapon(it, fa)) }) { type = it }
            }
        }
        item {
            Text(
                if (fa) "${persianNumber(shown.size)} از ${persianNumber(catalog.weapons.size)} سلاح"
                else "${shown.size} of ${catalog.weapons.size} weapons",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (shown.isEmpty()) {
            item {
                EmptyState(
                    R.drawable.ic_search,
                    t("No weapons found", "سلاحی پیدا نشد"),
                    t("Clear the search or filters.", "جستجو یا فیلترها را پاک کنید.")
                )
            }
        } else {
            items(shown, key = { it.id }) { w -> WeaponRow(w, Modifier.animateItem()) { open(w.id) } }
        }
    }
}

@Composable
private fun SetsTab(catalog: Catalog, onSegment: (Int) -> Unit, open: (String) -> Unit) {
    val fa = Fa.current
    var query by rememberSaveable { mutableStateOf("") }
    var region by rememberSaveable { mutableStateOf("") }
    val shown = catalog.sets.filter { s ->
        val q = query.trim()
        (q.isBlank() || s.name.contains(q, true) || s.manufacturer.contains(q, true) || s.effect.contains(q, true)) &&
            (region == "" || region == s.region)
    }
    Screen {
        item { CatalogHeader(1, onSegment) }
        item {
            SearchField(
                value = query,
                onChange = { query = it },
                label = t("Search gear sets", "جستجوی ست تجهیزات"),
                placeholder = t("Name, maker or set effect", "نام، سازنده یا اثر ست")
            )
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Filter(t("Region", "منطقه"), region, catalog.sets.map { it.region }, { Text(it) }) { region = it }
            }
        }
        item {
            Text(
                if (fa) "${persianNumber(shown.size)} از ${persianNumber(catalog.sets.size)} ست"
                else "${shown.size} of ${catalog.sets.size} sets",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (shown.isEmpty()) {
            item {
                EmptyState(
                    R.drawable.ic_search,
                    t("No gear sets found", "ست تجهیزاتی پیدا نشد"),
                    t("Clear the search or filters.", "جستجو یا فیلترها را پاک کنید.")
                )
            }
        } else {
            items(shown, key = { it.id }) { s -> GearSetRow(s, s.pieces.count { id -> catalog.itemById.containsKey(id) }) { open(s.id) } }
        }
    }
}

@Composable
private fun PiecesTab(catalog: Catalog, onSegment: (Int) -> Unit, open: (String) -> Unit) {
    val fa = Fa.current
    var query by rememberSaveable { mutableStateOf("") }
    var rarity by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("") }
    var setFilter by rememberSaveable { mutableStateOf("") }
    val shown = catalog.items.filter { g ->
        val q = query.trim()
        (q.isBlank() || g.name.contains(q, true) || g.setName.contains(q, true) || g.type.contains(q, true)) &&
            (rarity == "" || rarity == "${g.rarity}") &&
            (type == "" || type == g.type) &&
            (setFilter == "" ||
                (setFilter == "__none__" && g.setId.isBlank()) ||
                (setFilter != "__none__" && g.setName == setFilter))
    }
    val setOptions = catalog.sets.map { it.name } + "__none__"
    val noSetLabel = t("No set", "بدون ست")
    Screen {
        item { CatalogHeader(2, onSegment) }
        item {
            SearchField(
                value = query,
                onChange = { query = it },
                label = t("Search gear pieces", "جستجوی تکه تجهیزات"),
                placeholder = t("Name, type or gear set", "نام، نوع یا ست تجهیزات")
            )
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Filter(t("Rarity", "ستاره"), rarity, catalog.items.map { it.rarity.toString() }, { RarityLabel(it) }) { rarity = it }
                Filter(t("Type", "نوع"), type, catalog.items.map { it.type }, { Text(locGearType(it, fa)) }) { type = it }
                Filter(t("Set", "ست"), setFilter, setOptions, { Text(if (it == "__none__") noSetLabel else it) }) { setFilter = it }
            }
        }
        item {
            Text(
                if (fa) "${persianNumber(shown.size)} از ${persianNumber(catalog.items.size)} تکه"
                else "${shown.size} of ${catalog.items.size} pieces",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (shown.isEmpty()) {
            item {
                EmptyState(
                    R.drawable.ic_search,
                    t("No gear pieces found", "تکه تجهیزاتی پیدا نشد"),
                    t("Clear the search or filters.", "جستجو یا فیلترها را پاک کنید.")
                )
            }
        } else {
            items(shown, key = { it.id }) { g -> GearPieceRow(g, Modifier.animateItem()) { open(g.id) } }
        }
    }
}

// ------------------------------------------------------------------ weapon detail

@Composable
private fun WeaponHero(w: Weapon) {
    val context = LocalContext.current
    val hasFull = remember(context, w.full) { w.full.isNotBlank() && assetExistsNow(context, w.full) }
    val hasIcon = remember(context, w.icon) { w.icon.isNotBlank() && assetExistsNow(context, w.icon) }
    Box(
        Modifier.fillMaxWidth().height(330.dp).clip(Cut).background(
            Brush.linearGradient(listOf(Color(0xFF2A3038), Color(0xFF15191E), Color(0xFF0D1014)))
        )
    ) {
        if (hasFull) {
            AssetImage(w.full, w.name, Modifier.fillMaxSize().padding(18.dp), ContentScale.Fit)
        } else if (hasIcon) {
            AssetImage(w.icon, w.name, Modifier.fillMaxSize().padding(64.dp), ContentScale.Fit)
        } else {
            Icon(
                painterResource(R.drawable.ic_weapons),
                contentDescription = w.name,
                modifier = Modifier.align(Alignment.Center).size(76.dp),
                tint = Color.White.copy(alpha = 0.18f)
            )
        }
        Box(
            Modifier.align(Alignment.BottomStart).padding(12.dp).size(64.dp).clip(CutSmall)
                .background(Color(0xCC0D1014))
        ) {
            Art(w.icon, w.name, Modifier.fillMaxSize(), shape = CutSmall, contentScale = ContentScale.Fit)
        }
    }
}

@Composable
private fun WeaponSkillCard(skill: WeaponSkill) {
    val fa = Fa.current
    Panel {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    skill.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (skill.tag.isNotBlank()) Tag(skill.tag)
            }
            skill.ranks.forEachIndexed { i, desc ->
                Row(
                    Modifier.fillMaxWidth()
                        .background(if (i % 2 == 0) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        if (fa) faDigits("R${i + 1}") else "R${i + 1}",
                        Modifier.width(32.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(desc, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, lineHeight = 19.sp)
                }
            }
        }
    }
}

@Composable
fun WeaponDetail(weapon: Weapon, ops: List<Operator>, openOp: (String) -> Unit) {
    val fa = Fa.current
    val recommendedOps = weapon.recommendedBy.mapNotNull { id -> ops.find { it.id == id } }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { WeaponHero(weapon) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RarityStars(weapon.rarity, iconSize = 18.dp, spacing = 2.dp)
                Tag(locWeapon(weapon.type, fa), weaponIcon(weapon.type))
            }
        }
        item {
            val rows = buildList {
                if (weapon.type.isNotBlank()) add(t("Type", "نوع") to locWeapon(weapon.type, fa))
                if (weapon.rarity > 0) add(t("Rarity", "ستاره") to (if (fa) "${persianNumber(weapon.rarity)} ستاره" else "${weapon.rarity} stars"))
                if (weapon.source.isNotBlank()) add(t("Source", "منبع") to weapon.source)
            }
            if (rows.isNotEmpty()) DataTable(rows)
        }
        if (weapon.description.isNotBlank() || weapon.summary.isNotBlank()) {
            item {
                Panel {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (weapon.description.isNotBlank()) {
                            Text(weapon.description, style = MaterialTheme.typography.bodyLarge, lineHeight = 26.sp)
                        }
                        if (weapon.summary.isNotBlank()) {
                            Text(weapon.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp)
                        }
                    }
                }
            }
        }
        if (weapon.baseAtk.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Title(t("Base ATK", "حمله پایه"))
                    val headers = listOf("Lv 1", "Lv 20", "Lv 40", "Lv 60", "Lv 80", "Lv 90").map { locStatHeader(it, fa) }
                    StatTable(headers, listOf(t("Base ATK", "حمله پایه") to weapon.baseAtk))
                }
            }
        }
        if (weapon.potential.isNotBlank()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Title(t("Potential", "پتانسیل"))
                    BodyText(weapon.potential)
                }
            }
        }
        if (weapon.skills.isNotEmpty()) {
            item { Title(t("Weapon skills", "مهارت‌های سلاح")) }
            items(weapon.skills, key = { it.name + it.tag }) { sk -> WeaponSkillCard(sk) }
        }
        if (weapon.upgrade.any { it.isNotBlank() }) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Title(t("Tuning", "تیونینگ"))
                    DataTable(weapon.upgrade.mapIndexed { i, s ->
                        t("Stage", "مرحله") + " ${faNumber(i + 1)}" to s.ifBlank { "—" }
                    })
                }
            }
        }
        if (recommendedOps.isNotEmpty()) {
            item { Title(t("Recommended operators", "اپراتورهای پیشنهادی")) }
            items(recommendedOps, key = { it.id }) { op -> OperatorRow(op) { openOp(op.id) } }
        }
        if (weapon.quote.isNotBlank()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Title(t("Lore", "داستان"))
                    BodyText(weapon.quote)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ gear set detail

@Composable
fun GearSetDetail(set: GearSet, catalog: Catalog, openPiece: (String) -> Unit) {
    val fa = Fa.current
    val pieces = set.pieces.mapNotNull { catalog.itemById[it] }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                Modifier.fillMaxWidth().height(150.dp).clip(Cut).background(
                    Brush.linearGradient(listOf(Color(0xFF2A3038), Color(0xFF15191E)))
                )
            ) {
                Art(set.icon, set.name, Modifier.fillMaxSize().padding(18.dp), shape = RectangleShape, contentScale = ContentScale.Fit)
            }
        }
        item {
            PageHeader(t("GEAR SET", "ست تجهیزات"), set.name)
        }
        item {
            val rows = buildList {
                if (set.manufacturer.isNotBlank()) add(t("Manufacturer", "سازنده") to set.manufacturer)
                if (set.level.isNotBlank()) add(t("Level", "سطح") to set.level)
                if (set.region.isNotBlank()) add(t("Region", "منطقه") to set.region)
                add(t("Pieces", "تکه‌ها") to if (fa) persianNumber(pieces.size) else pieces.size.toString())
            }
            DataTable(rows)
        }
        if (set.effect.isNotBlank()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Title(t("Set effect", "اثر ست"))
                    BodyText(set.effect)
                }
            }
        }
        if (set.description.isNotBlank() || set.summary.isNotBlank()) {
            item {
                Panel {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (set.description.isNotBlank()) {
                            Text(set.description, style = MaterialTheme.typography.bodyLarge, lineHeight = 26.sp)
                        }
                        if (set.summary.isNotBlank()) {
                            Text(set.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp)
                        }
                    }
                }
            }
        }
        if (set.lore.isNotBlank()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Title(t("Description", "توضیحات"))
                    BodyText(set.lore)
                }
            }
        }
        item {
            Title(t("Gear pieces in this set", "تکه‌های تجهیزات این ست"))
        }
        if (pieces.isEmpty()) {
            item {
                EmptyState(
                    R.drawable.ic_weapons,
                    t("No pieces listed for this set", "تکه‌ای برای این ست ثبت نشده است"),
                    t("The source wiki lists no set items for this set.", "ویکی منبع برای این ست موردی فهرست نکرده است.")
                )
            }
        } else {
            items(pieces, key = { it.id }) { item -> GearPieceRow(item) { openPiece(item.id) } }
        }
    }
}

// ------------------------------------------------------------------ gear piece detail

@Composable
fun GearPieceDetail(item: GearItem, catalog: Catalog, openSet: (String) -> Unit) {
    val fa = Fa.current
    val set = item.setId.takeIf { it.isNotBlank() }?.let { catalog.setById[it] }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                Modifier.fillMaxWidth().height(220.dp).clip(Cut).background(
                    Brush.linearGradient(listOf(Color(0xFF2A3038), Color(0xFF15191E)))
                )
            ) {
                Art(item.icon, item.name, Modifier.fillMaxSize().padding(24.dp), shape = RectangleShape, contentScale = ContentScale.Fit)
            }
        }
        item {
            PageHeader(t("GEAR PIECE", "تکه تجهیزات"), item.name)
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RarityStars(item.rarity, iconSize = 18.dp, spacing = 2.dp)
                Tag(locGearType(item.type, fa))
                Tag(t("Lv", "سطح") + " " + item.level)
            }
        }
        item {
            val rows = buildList {
                if (item.type.isNotBlank()) add(t("Type", "نوع") to locGearType(item.type, fa))
                if (item.level.isNotBlank()) add(t("Level", "سطح") to item.level)
                if (item.region.isNotBlank()) add(t("Region", "منطقه") to item.region)
                if (item.manufacturer.isNotBlank()) add(t("Manufacturer", "سازنده") to item.manufacturer)
                if (item.source.isNotBlank()) add(t("Source", "منبع") to item.source.replace("\n", " · "))
            }
            if (rows.isNotEmpty()) DataTable(rows)
        }
        if (item.stats.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Title(t("Stats", "آمار"))
                    DataTable(item.stats.map { st -> st.stat to st.values.joinToString(" / ") })
                    val maxTiers = item.stats.maxOfOrNull { it.values.size } ?: 1
                    if (maxTiers > 1) {
                        Text(
                            t("Values are listed per tier (T1–T4).", "مقادیر به‌ترتیب برای هر تیر (T1 تا T4) آمده است."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        if (set != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Title(t("Gear set", "ست تجهیزات"))
                    Item(
                        image = set.icon,
                        title = set.name,
                        sub = set.effect,
                        meta = t("GEAR SET", "ست تجهیزات"),
                        open = { openSet(set.id) }
                    )
                }
            }
        }
        if (item.description.isNotBlank() || item.summary.isNotBlank()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Title(t("Description", "توضیحات"))
                    Panel {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (item.description.isNotBlank()) {
                                Text(item.description, style = MaterialTheme.typography.bodyLarge, lineHeight = 26.sp)
                            }
                            if (item.summary.isNotBlank()) {
                                Text(item.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp)
                            }
                        }
                    }
                }
            }
        }
        if (item.recipe.isNotBlank()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Title(t("Crafting recipe", "دستور ساخت"))
                    BodyText(item.recipe)
                }
            }
        }
    }
}
