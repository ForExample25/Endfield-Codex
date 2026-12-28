package com.fem.endfield_codex

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SkillStat(val label: String, val values: List<String>)
data class CombatSkill(val name: String, val type: String, val form: String, val desc: String, val stats: List<SkillStat>)
data class TalentTier(val cond: String, val desc: String)
data class Talent(val name: String, val tiers: List<TalentTier>)
data class BaseTier(val postfix: String, val cond: String, val desc: String)
data class BaseSkill(val name: String, val facility: String, val tiers: List<BaseTier>)
data class Potential(val level: Int, val name: String, val desc: String)
data class CostGroup(val key: String, val stages: List<String>)

data class OperatorDetail(
    val id: String,
    val page: String,
    val quote: String,
    val gender: String,
    val race: String,
    val birthdate: String,
    val faction: String,
    val tags: List<String>,
    val mainAttr: String,
    val subAttr: String,
    val profile: String,
    val statHeaders: List<String>,
    val hp: List<String>,
    val atk: List<String>,
    val str: List<String>,
    val agl: List<String>,
    val int: List<String>,
    val wil: List<String>,
    val critRate: String,
    val attackSpeed: String,
    val attackRange: String,
    val promotions: List<String>,
    val skills: List<CombatSkill>,
    val talents: List<Talent>,
    val baseSkills: List<BaseSkill>,
    val costs: List<CostGroup>,
    val costAttribute: String,
    val potentials: List<Potential>,
    val recSkillWeapons: List<String>,
    val recStatWeapons: List<String>,
    val sourceUrl: String,
    val quoteFa: String = "",
    val profileFa: String = "",
    val voiceEn: String = "",
    val voiceJp: String = "",
    val voiceCn: String = "",
    val voiceKr: String = "",
)

data class WeaponSkill(val name: String, val tag: String, val ranks: List<String>)

data class Weapon(
    val id: String,
    val name: String,
    val type: String,
    val rarity: Int,
    val source: String,
    val icon: String,
    val full: String,
    val summary: String,
    val description: String,
    val quote: String,
    val baseAtk: List<String>,
    val potential: String,
    val upgrade: List<String>,
    val skills: List<WeaponSkill>,
    val recommendedBy: List<String>,
    val sourceUrl: String,
)

data class GearStat(val stat: String, val values: List<String>)

data class GearSet(
    val id: String,
    val name: String,
    val icon: String,
    val level: String,
    val region: String,
    val manufacturer: String,
    val effect: String,
    val summary: String,
    val description: String,
    val lore: String,
    val pieces: List<String>,
    val sourceUrl: String,
)

data class GearItem(
    val id: String,
    val name: String,
    val type: String,
    val rarity: Int,
    val level: String,
    val artifice: Boolean,
    val region: String,
    val manufacturer: String,
    val source: String,
    val icon: String,
    val setId: String,
    val setName: String,
    val summary: String,
    val description: String,
    val recipe: String,
    val stats: List<GearStat>,
    val sourceUrl: String,
)

class Catalog(
    details: List<OperatorDetail>,
    weapons: List<Weapon>,
    sets: List<GearSet>,
    items: List<GearItem>,
) {
    val details: Map<String, OperatorDetail> = details.associateBy { it.id }
    val weapons: List<Weapon> = weapons
    val weaponById: Map<String, Weapon> = weapons.associateBy { it.id }
    val sets: List<GearSet> = sets
    val setById: Map<String, GearSet> = sets.associateBy { it.id }
    val items: List<GearItem> = items
    val itemById: Map<String, GearItem> = items.associateBy { it.id }

    companion object {
        private fun read(context: Context, name: String): String =
            context.assets.open("data/$name").bufferedReader().use { it.readText() }

        private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }
        private fun JSONArray.strings(): List<String> = List(length()) { optString(it, "") }
        private fun JSONObject.strings(key: String): List<String> = optJSONArray(key)?.strings() ?: emptyList()
        private fun JSONObject.objects(key: String): List<JSONObject> = optJSONArray(key)?.objects() ?: emptyList()

        private fun parseDetail(o: JSONObject): OperatorDetail {
            val stats = o.optJSONObject("stats") ?: JSONObject()
            val costs = o.optJSONObject("costs") ?: JSONObject()
            val groups = mutableListOf<CostGroup>()
            val talentCosts = costs.optJSONObject("talents")
            val baseCosts = costs.optJSONObject("baseSkills")
            fun addCost(key: String, arr: JSONArray?) {
                val stages = arr?.strings() ?: return
                if (stages.isNotEmpty() && stages.any { it.isNotBlank() && it != "-" }) groups.add(CostGroup(key, stages))
            }
            addCost("attr", talentCosts?.optJSONArray("acost"))
            addCost("talent1", talentCosts?.optJSONArray("tcost1"))
            addCost("talent2", talentCosts?.optJSONArray("tcost2"))
            addCost("outfitting", talentCosts?.optJSONArray("gcost"))
            addCost("base1", baseCosts?.optJSONArray("bscost1"))
            addCost("base2", baseCosts?.optJSONArray("bscost2"))
            val recommended = o.optJSONObject("recommended") ?: JSONObject()
            return OperatorDetail(
                id = o.optString("id"),
                page = o.optString("page"),
                quote = o.optString("quote"),
                gender = o.optString("gender"),
                race = o.optString("race"),
                birthdate = o.optString("birthdate"),
                faction = o.optString("faction"),
                tags = o.strings("tags"),
                mainAttr = o.optString("mainAttr"),
                subAttr = o.optString("subAttr"),
                profile = o.optString("profile"),
                statHeaders = stats.strings("headers"),
                hp = stats.strings("hp"),
                atk = stats.strings("atk"),
                str = stats.strings("str"),
                agl = stats.strings("agl"),
                int = stats.strings("int"),
                wil = stats.strings("wil"),
                critRate = stats.optString("critRate"),
                attackSpeed = stats.optString("attackSpeed"),
                attackRange = stats.optString("attackRange"),
                promotions = stats.strings("promotions"),
                skills = o.objects("skills").map { s ->
                    CombatSkill(
                        name = s.optString("name"),
                        type = s.optString("type"),
                        form = s.optString("form"),
                        desc = s.optString("desc"),
                        stats = s.objects("stats").map { st ->
                            SkillStat(st.optString("label"), st.strings("values"))
                        }
                    )
                },
                talents = o.objects("talents").map { t ->
                    Talent(
                        t.optString("name"),
                        t.objects("tiers").map { tr -> TalentTier(tr.optString("cond"), tr.optString("desc")) }
                    )
                },
                baseSkills = o.objects("baseSkills").map { b ->
                    BaseSkill(
                        b.optString("name"),
                        b.optString("facility"),
                        b.objects("tiers").map { tr ->
                            BaseTier(tr.optString("postfix"), tr.optString("cond"), tr.optString("desc"))
                        }
                    )
                },
                costs = groups,
                costAttribute = talentCosts?.optString("attribute") ?: "",
                potentials = o.objects("potentials").map { p ->
                    Potential(p.optInt("level"), p.optString("name"), p.optString("desc"))
                },
                recSkillWeapons = recommended.strings("skills"),
                recStatWeapons = recommended.strings("stats"),
                sourceUrl = o.optString("sourceUrl"),
                quoteFa = o.optString("quoteFa"),
                profileFa = o.optString("profileFa"),
                voiceEn = o.optString("voiceEn"),
                voiceJp = o.optString("voiceJp"),
                voiceCn = o.optString("voiceCn"),
                voiceKr = o.optString("voiceKr"),
            )
        }

        private fun parseWeapon(o: JSONObject): Weapon = Weapon(
            id = o.optString("id"),
            name = o.optString("name"),
            type = o.optString("type"),
            rarity = o.optInt("rarity"),
            source = o.optString("source"),
            icon = o.optString("icon"),
            full = o.optString("full"),
            summary = o.optString("summary"),
            description = o.optString("description"),
            quote = o.optString("quote"),
            baseAtk = o.strings("baseAtk"),
            potential = o.optString("potential"),
            upgrade = o.strings("upgrade"),
            skills = o.objects("skills").map { s ->
                WeaponSkill(
                    s.optString("name"),
                    s.optString("tag"),
                    s.objects("ranks").map { r -> r.optString("desc") }
                )
            },
            recommendedBy = o.strings("recommendedBy"),
            sourceUrl = o.optString("sourceUrl"),
        )

        private fun parseSet(o: JSONObject): GearSet = GearSet(
            id = o.optString("id"),
            name = o.optString("name"),
            icon = o.optString("icon"),
            level = o.optString("level"),
            region = o.optString("region"),
            manufacturer = o.optString("manufacturer"),
            effect = o.optString("effect"),
            summary = o.optString("summary"),
            description = o.optString("description"),
            lore = o.optString("lore"),
            pieces = o.strings("pieces"),
            sourceUrl = o.optString("sourceUrl"),
        )

        private fun parseItem(o: JSONObject): GearItem = GearItem(
            id = o.optString("id"),
            name = o.optString("name"),
            type = o.optString("type"),
            rarity = o.optInt("rarity"),
            level = o.optString("level"),
            artifice = o.optBoolean("artifice"),
            region = o.optString("region"),
            manufacturer = o.optString("manufacturer"),
            source = o.optString("source"),
            icon = o.optString("icon"),
            setId = o.optString("setId"),
            setName = o.optString("setName"),
            summary = o.optString("summary"),
            description = o.optString("description"),
            recipe = o.optString("recipe"),
            stats = o.objects("stats").map { st -> GearStat(st.optString("stat"), st.strings("values")) },
            sourceUrl = o.optString("sourceUrl"),
        )

        fun load(context: Context): Catalog {
            val detailsJson = JSONObject(read(context, "operator_details.json"))
            val details = detailsJson.keys().asSequence().map { k -> parseDetail(detailsJson.getJSONObject(k)) }.toList()
            val weapons = JSONArray(read(context, "weapons.json")).objects().map(::parseWeapon)
            val sets = JSONArray(read(context, "gear_sets.json")).objects().map(::parseSet)
            val items = JSONArray(read(context, "gear_items.json")).objects().map(::parseItem)
            return Catalog(details, weapons, sets, items)
        }
    }
}
