package id.ac.uii.gizipedia.domain

enum class Category { HARAM, SYUBHAT, NONE }

data class Rule(
    val id: String,
    val name: String,
    val category: Category,
    val synonyms: List<String>,
    val reason: String,
    val eCodes: List<String> = emptyList(),
    val allergen: String? = null,
    val exceptions: List<String> = emptyList(),
)

data class AllergenGroup(
    val id: String,
    val label: String,
    val keywords: List<String>,
    val eCodes: List<String> = emptyList(),
)

data class RuleSet(
    val version: Int,
    val rules: List<Rule>,
    val allergens: List<AllergenGroup>,
    val mayContainTriggers: List<String>,
    /** Words that look like an allergen keyword but are not ("mentega kakao" is cocoa butter, not milk). */
    val allergenExceptions: List<String> = emptyList(),
)

/** Halal indication. Never a verdict: NONE means nothing critical was found in the text read. */
enum class HalalLevel { HARAM, CHECK, NONE }

enum class AllergenLevel { CONTAINS, MAY_CONTAIN, NOT_DETECTED, NO_PROFILE }

/**
 * One thing found in the ingredients. [start]/[end] index the original text (end exclusive);
 * both are -1 when the finding came from product data rather than the text.
 */
data class Finding(
    val ruleId: String?,
    val allergenId: String?,
    val label: String,
    val matched: String,
    val start: Int,
    val end: Int,
    val category: Category,
    val mayContain: Boolean,
    val reason: String,
)

data class Analysis(
    val text: String,
    val findings: List<Finding>,
    val halal: HalalLevel,
    val allergen: AllergenLevel,
    /** Allergen group ids from the user's profile, split by certainty. */
    val profileContains: List<String>,
    val profileMayContain: List<String>,
    /** Allergens found that are not in the profile. */
    val otherAllergens: List<String>,
) {
    val critical: List<Finding> get() = findings.filter { it.ruleId != null && it.category != Category.NONE }
}

data class Nutrition(val per100: Map<String, Double>, val perUnit: String, val serving: String?)

enum class Source { OFF, GIZIPEDIA }

data class Product(
    val barcode: String,
    val name: String,
    val brand: String,
    val ingredients: String,
    val allergenTags: List<String>,
    val traceTags: List<String>,
    val nutrition: Nutrition?,
    val imageUrl: String?,
    val source: Source,
)

enum class HistoryType { BARCODE, LABEL, UNLABELED }

data class HistoryItem(
    val id: Long,
    val type: HistoryType,
    val title: String,
    /** Barcode, label text, or food category id, depending on [type]. */
    val ref: String,
    val halal: HalalLevel?,
    val allergen: AllergenLevel?,
    val imageUrl: String? = null,
)

data class FoodCategory(
    val id: String,
    val name: String,
    val critical: List<String>,
    val allergens: List<String>,
    val questions: List<String>,
)
