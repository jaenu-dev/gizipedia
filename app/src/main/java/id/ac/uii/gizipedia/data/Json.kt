package id.ac.uii.gizipedia.data

import id.ac.uii.gizipedia.domain.AllergenGroup
import id.ac.uii.gizipedia.domain.AllergenLevel
import id.ac.uii.gizipedia.domain.Category
import id.ac.uii.gizipedia.domain.FoodCategory
import id.ac.uii.gizipedia.domain.HalalLevel
import id.ac.uii.gizipedia.domain.HistoryItem
import id.ac.uii.gizipedia.domain.HistoryType
import id.ac.uii.gizipedia.domain.Nutrition
import id.ac.uii.gizipedia.domain.Product
import id.ac.uii.gizipedia.domain.Rule
import id.ac.uii.gizipedia.domain.RuleSet
import id.ac.uii.gizipedia.domain.Source
import org.json.JSONArray
import org.json.JSONObject

/** JSON mapping with the platform's org.json; every reader tolerates missing or null fields. */
internal object Json {

    fun str(o: JSONObject, key: String): String = if (o.isNull(key)) "" else o.optString(key).trim()

    fun strings(o: JSONObject, key: String): List<String> {
        val a = o.optJSONArray(key) ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optString(it).takeIf(String::isNotBlank) }
    }

    private fun array(items: List<String>) = JSONArray().apply { items.forEach { put(it) } }

    fun rule(o: JSONObject) = Rule(
        id = str(o, "id"),
        name = str(o, "name"),
        category = runCatching { Category.valueOf(str(o, "category")) }.getOrDefault(Category.SYUBHAT),
        synonyms = strings(o, "synonyms"),
        reason = str(o, "reason"),
        eCodes = strings(o, "eCodes"),
        allergen = str(o, "allergen").ifEmpty { null },
        exceptions = strings(o, "exceptions"),
    )

    fun ruleJson(r: Rule) = JSONObject()
        .put("id", r.id).put("name", r.name).put("category", r.category.name)
        .put("synonyms", array(r.synonyms)).put("reason", r.reason).put("eCodes", array(r.eCodes))
        .put("allergen", r.allergen ?: JSONObject.NULL).put("exceptions", array(r.exceptions))

    fun ruleSet(text: String): RuleSet {
        val o = JSONObject(text)
        val rules = o.optJSONArray("rules") ?: JSONArray()
        val groups = o.optJSONArray("allergens") ?: JSONArray()
        return RuleSet(
            version = o.optInt("version", 0),
            rules = (0 until rules.length()).map { rule(rules.getJSONObject(it)) }.filter { it.id.isNotEmpty() },
            allergens = (0 until groups.length()).map { i ->
                val g = groups.getJSONObject(i)
                AllergenGroup(str(g, "id"), str(g, "label"), strings(g, "keywords"), strings(g, "eCodes"))
            },
            mayContainTriggers = strings(o, "mayContainTriggers"),
            allergenExceptions = strings(o, "allergenExceptions"),
        )
    }

    fun categories(text: String): List<FoodCategory> {
        val a = JSONObject(text).optJSONArray("categories") ?: return emptyList()
        return (0 until a.length()).map { i ->
            val c = a.getJSONObject(i)
            FoodCategory(str(c, "id"), str(c, "name"), strings(c, "critical"), strings(c, "allergens"), strings(c, "questions"))
        }
    }

    fun product(o: JSONObject): Product {
        val n = o.optJSONObject("nutrition")
        return Product(
            barcode = str(o, "barcode"),
            name = str(o, "name"),
            brand = str(o, "brand"),
            ingredients = str(o, "ingredients"),
            allergenTags = strings(o, "allergenTags"),
            traceTags = strings(o, "traceTags"),
            nutrition = n?.let { nut ->
                val per = nut.optJSONObject("per100") ?: JSONObject()
                Nutrition(per.keys().asSequence().associateWith { per.optDouble(it) }, str(nut, "perUnit"), str(nut, "serving").ifEmpty { null })
            },
            imageUrl = str(o, "imageUrl").ifEmpty { null },
            source = runCatching { Source.valueOf(str(o, "source")) }.getOrDefault(Source.OFF),
        )
    }

    fun productJson(p: Product): JSONObject = JSONObject()
        .put("barcode", p.barcode).put("name", p.name).put("brand", p.brand).put("ingredients", p.ingredients)
        .put("allergenTags", array(p.allergenTags)).put("traceTags", array(p.traceTags))
        .put("imageUrl", p.imageUrl ?: JSONObject.NULL).put("source", p.source.name)
        .put("nutrition", p.nutrition?.let { n ->
            JSONObject().put("per100", JSONObject(n.per100)).put("perUnit", n.perUnit).put("serving", n.serving ?: JSONObject.NULL)
        } ?: JSONObject.NULL)

    fun history(text: String?): List<HistoryItem> {
        if (text.isNullOrEmpty()) return emptyList()
        val a = runCatching { JSONArray(text) }.getOrNull() ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            HistoryItem(
                id = o.optLong("id"),
                type = runCatching { HistoryType.valueOf(str(o, "type")) }.getOrNull() ?: return@mapNotNull null,
                title = str(o, "title"),
                ref = str(o, "ref"),
                halal = runCatching { HalalLevel.valueOf(str(o, "halal")) }.getOrNull(),
                allergen = runCatching { AllergenLevel.valueOf(str(o, "allergen")) }.getOrNull(),
                imageUrl = str(o, "imageUrl").takeIf { it.startsWith("https://") },
            )
        }
    }

    fun historyJson(items: List<HistoryItem>): String = JSONArray().apply {
        items.forEach {
            put(JSONObject().put("id", it.id).put("type", it.type.name).put("title", it.title).put("ref", it.ref)
                .put("halal", it.halal?.name ?: JSONObject.NULL).put("allergen", it.allergen?.name ?: JSONObject.NULL)
                .put("imageUrl", it.imageUrl ?: JSONObject.NULL))
        }
    }.toString()
}
