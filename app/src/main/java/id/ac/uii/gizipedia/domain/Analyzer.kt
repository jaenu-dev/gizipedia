package id.ac.uii.gizipedia.domain

import kotlin.math.abs

/** Open Food Facts allergen tags mapped to our allergen group ids. */
val OFF_ALLERGENS = mapOf(
    "en:milk" to "susu", "en:eggs" to "telur", "en:peanuts" to "kacang_tanah", "en:nuts" to "kacang_pohon",
    "en:soybeans" to "kedelai", "en:gluten" to "gluten", "en:fish" to "ikan", "en:crustaceans" to "krustasea",
    "en:molluscs" to "moluska", "en:sesame-seeds" to "wijen", "en:sulphur-dioxide-and-sulphites" to "sulfit",
    "en:celery" to "seledri", "en:mustard" to "mustard", "en:lupin" to "lupin",
)

/**
 * Matches an ingredient text against the rule set. Pure Kotlin and deterministic:
 * the same input always gives the same [Analysis].
 */
class Analyzer(private val set: RuleSet) {

    private class Term(val text: String, val rule: Rule?, val group: AllergenGroup?)
    private class Hit(val start: Int, val end: Int, val rule: Rule?, val group: AllergenGroup?)

    private val ruleTerms: List<Term>
    private val ruleCodes: Map<String, Rule> = set.rules.flatMap { r -> r.eCodes.map { norm(it) to r } }.toMap()
    private val groupCodes: Map<String, AllergenGroup> = set.allergens.flatMap { g -> g.eCodes.map { norm(it) to g } }.toMap()
    private val baseGroupTerms: List<Term> =
        groupTerms(set.allergens) + set.allergenExceptions.map(::norm).filter { it.isNotEmpty() }.map { Term(it, null, null) }
    private val triggers = set.mayContainTriggers.map(::norm).filter { it.isNotEmpty() }

    init {
        val byText = LinkedHashMap<String, Term>()
        for (r in set.rules) for (s in r.synonyms + r.name) norm(s).takeIf { it.isNotEmpty() }?.let { byText[it] = Term(it, r, null) }
        // An exception ("gelatin ikan") claims its words without producing a finding, unless another rule names it.
        for (r in set.rules) for (s in r.exceptions) norm(s).takeIf { it.isNotEmpty() && it !in byText }?.let { byText[it] = Term(it, null, null) }
        ruleTerms = byText.values.sortedByDescending { it.text.length }
    }

    fun allergenLabel(id: String): String =
        if (id.startsWith(CUSTOM)) id.removePrefix(CUSTOM) else set.allergens.firstOrNull { it.id == id }?.label ?: id

    fun analyze(
        text: String,
        profile: Set<String>,
        custom: Set<String> = emptySet(),
        containsTags: List<String> = emptyList(),
        traceTags: List<String> = emptyList(),
    ): Analysis {
        val n = Normalized.of(text)
        val s = n.text
        val customGroups = custom.mapNotNull { kw ->
            norm(kw).takeIf { it.length >= 2 }?.let { AllergenGroup(CUSTOM + kw.trim(), kw.trim(), listOf(it)) }
        }
        val groupTerms = (baseGroupTerms + groupTerms(customGroups)).sortedByDescending { it.text.length }

        val ruleHits = mutableListOf<Hit>()
        BooleanArray(s.length).let { taken ->
            matchCodes(s, taken, ruleCodes) { a, b, r -> ruleHits += Hit(a, b, r, null) }
            matchTerms(s, ruleTerms, taken, ruleHits)
            matchFuzzy(s, ruleTerms, taken, ruleHits)
        }
        val groupHits = mutableListOf<Hit>()
        BooleanArray(s.length).let { taken ->
            matchCodes(s, taken, groupCodes) { a, b, g -> groupHits += Hit(a, b, null, g) }
            matchTerms(s, groupTerms, taken, groupHits)
            matchFuzzy(s, groupTerms, taken, groupHits)
        }

        val triggerAt = triggers.flatMap { t -> Regex(Regex.escape(t)).findAll(s).map { it.range.first }.toList() }
        fun mayContain(at: Int) = triggerAt.any { t -> t < at && s.substring(t, at).none { it == '.' } }

        val findings = mutableListOf<Finding>()
        var negatedEnd = -1 // end of the last negated hit, so "tanpa alkohol dan babi" covers both
        for (h in ruleHits.sortedBy { it.start }) {
            val r = h.rule ?: continue
            val negated = isNegated(s, h.start, h.end) || (negatedEnd >= 0 && LIST_GAP.matches(s.substring(negatedEnd, h.start)))
            negatedEnd = if (negated) h.end else -1
            // "tidak mengandung babi" still names pork: ask to check instead of dropping it or calling it haram.
            val downgrade = negated && r.category == Category.HARAM
            findings += Finding(r.id, r.allergen, r.name, text.substring(n.origStart(h.start), n.origEnd(h.end)),
                n.origStart(h.start), n.origEnd(h.end), if (downgrade) Category.SYUBHAT else r.category,
                mayContain(h.start), if (downgrade) NEGATED_REASON else r.reason)
        }
        for (h in groupHits.sortedBy { it.start }) {
            val g = h.group ?: continue
            val dup = ruleHits.any { it.rule?.allergen == g.id && it.start < h.end && h.start < it.end }
            if (dup) continue
            findings += Finding(null, g.id, g.label, text.substring(n.origStart(h.start), n.origEnd(h.end)),
                n.origStart(h.start), n.origEnd(h.end), Category.NONE, mayContain(h.start), "Termasuk kelompok alergen ${g.label}.")
        }
        fun fromTags(tags: List<String>, may: Boolean) = tags.mapNotNull { OFF_ALLERGENS[it] }.distinct().forEach { id ->
            if (findings.none { it.allergenId == id && it.mayContain == may }) {
                findings += Finding(null, id, allergenLabel(id), "", -1, -1, Category.NONE, may,
                    if (may) "Data produk menyebut kemungkinan jejak ${allergenLabel(id)}." else "Data produk menyebut ${allergenLabel(id)}.")
            }
        }
        fromTags(containsTags, false)
        fromTags(traceTags, true)

        val halal = when {
            findings.any { it.ruleId != null && it.category == Category.HARAM && !it.mayContain } -> HalalLevel.HARAM
            findings.any { it.ruleId != null && it.category != Category.NONE } -> HalalLevel.CHECK
            else -> HalalLevel.NONE
        }
        val sure = findings.filter { !it.mayContain }.mapNotNull { it.allergenId }.toSet()
        val maybe = findings.filter { it.mayContain }.mapNotNull { it.allergenId }.toSet() - sure
        val prof = profile + customGroups.map { it.id }
        val pc = prof.filter { it in sure }
        val pm = prof.filter { it in maybe }
        val level = when {
            prof.isEmpty() -> AllergenLevel.NO_PROFILE
            pc.isNotEmpty() -> AllergenLevel.CONTAINS
            pm.isNotEmpty() -> AllergenLevel.MAY_CONTAIN
            else -> AllergenLevel.NOT_DETECTED
        }
        return Analysis(text, findings, halal, level, pc, pm, (sure + maybe).filter { it !in prof })
    }

    private fun groupTerms(groups: List<AllergenGroup>): List<Term> =
        groups.flatMap { g -> g.keywords.mapNotNull { k -> norm(k).takeIf { it.isNotEmpty() }?.let { Term(it, null, g) } } }

    private fun matchTerms(s: String, terms: List<Term>, taken: BooleanArray, out: MutableList<Hit>) {
        for (t in terms) {
            var i = s.indexOf(t.text)
            while (i >= 0) {
                val e = i + t.text.length
                if (isBoundary(s, i, e) && (i until e).none { taken[it] }) {
                    for (k in i until e) taken[k] = true
                    out += Hit(i, e, t.rule, t.group)
                }
                i = s.indexOf(t.text, i + 1)
            }
        }
    }

    /** OCR slips one letter ("gelatln"); tolerate it only on words of six letters or more. */
    private fun matchFuzzy(s: String, terms: List<Term>, taken: BooleanArray, out: MutableList<Hit>) {
        val singles = terms.filter { (it.rule != null || it.group != null) && it.text.length >= 6 && it.text.all(Char::isLetter) }
        for (m in WORD.findAll(s)) {
            val a = m.range.first
            val b = m.range.last + 1
            if ((a until b).any { taken[it] }) continue
            val t = singles.firstOrNull { abs(it.text.length - m.value.length) <= 1 && withinOneEdit(it.text, m.value) } ?: continue
            for (k in a until b) taken[k] = true
            out += Hit(a, b, t.rule, t.group)
        }
    }

    private fun <T> matchCodes(s: String, taken: BooleanArray, codes: Map<String, T>, out: (Int, Int, T) -> Unit) {
        if (codes.isEmpty()) return
        fun emit(m: MatchResult) {
            val hit = codes["e" + m.groupValues[1] + m.groupValues[2]] ?: codes["e" + m.groupValues[1]] ?: return
            val a = m.range.first
            val b = m.range.last + 1
            if ((a until b).any { taken[it] }) return
            for (k in a until b) taken[k] = true
            out(a, b, hit)
        }
        CODE.findAll(s).forEach(::emit)
        BARE_CODE.findAll(s).filter { additiveContext(s, it.range.first) }.forEach(::emit)
    }

    companion object {
        private const val CUSTOM = "custom:"
        private val WORD = Regex("""\p{L}{6,}""")
        private val CODE = Regex("""(?<![\p{L}\p{N}])(?:e|ins)\s?-?\s?(\d{3,4})([a-z]?)(?![\p{L}\p{N}])""")
        private val BARE_CODE = Regex("""(?<![\p{L}\p{N}.,])(\d{3,4})([a-z]?)(?![\p{L}\p{N}.,%])""")
        private val ADDITIVE = listOf(
            "pengemulsi", "emulsifier", "pengental", "penstabil", "stabilizer", "stabiliser", "pewarna", "colour", "color",
            "pengawet", "preservative", "antioksidan", "antioxidant", "pengatur keasaman", "acidity regulator", "pengembang",
            "raising agent", "penguat rasa", "flavour enhancer", "pemanis", "sweetener", "btp", "bahan tambahan pangan",
            "thickener", "humektan", "pembentuk gel", "gelling agent",
        )

        /** A bare number like "471" counts as an additive code only right after an additive class. */
        private fun additiveContext(s: String, pos: Int): Boolean {
            val win = s.substring(maxOf(0, pos - 60), pos)
            if (ADDITIVE.any { win.trimEnd().endsWith(it) }) return true
            val open = win.lastIndexOf('(')
            return open >= 0 && win.indexOf(')', open) < 0 && ADDITIVE.any { it in win }
        }

        private const val NEGATED_REASON = "Teks menyebut produk bebas dari bahan ini. Pastikan lewat sertifikat halal."
        private val NEGATION_BEFORE = Regex(
            """(?<![\p{L}\p{N}])(?:(?:tidak mengandung|tanpa|bebas dari|bebas|no|free from|does not contain|contains no) (?:(?:unsur|bahan dari|bahan|turunan) )?|non[ -]?)$""",
        )
        private val NEGATION_AFTER = Regex("""^[ -]free(?![\p{L}\p{N}])""")
        private val LIST_GAP = Regex(""" (?:dan|atau|maupun|and|or|nor|&|/) """)

        private fun isNegated(s: String, start: Int, end: Int) =
            NEGATION_BEFORE.containsMatchIn(s.substring(0, start)) || NEGATION_AFTER.containsMatchIn(s.substring(end))

        private fun isWord(c: Char) = c.isLetterOrDigit()
        private fun isBoundary(s: String, a: Int, b: Int) = (a == 0 || !isWord(s[a - 1])) && (b == s.length || !isWord(s[b]))

        internal fun norm(s: String) = Normalized.of(s).text

        internal fun withinOneEdit(a: String, b: String): Boolean {
            if (a == b) return true
            val (short, long) = if (a.length <= b.length) a to b else b to a
            if (long.length - short.length > 1) return false
            var i = 0
            var j = 0
            var edits = 0
            while (i < short.length && j < long.length) {
                if (short[i] == long[j]) { i++; j++; continue }
                if (++edits > 1) return false
                if (short.length == long.length) i++
                j++
            }
            return edits + (long.length - j) + (short.length - i) <= 1
        }
    }
}

/** Lower-cased, single-spaced text with a map back to positions in the original. */
internal class Normalized private constructor(val text: String, private val map: IntArray) {
    fun origStart(i: Int) = map[i]
    fun origEnd(endExclusive: Int) = map[endExclusive - 1] + 1

    companion object {
        fun of(src: String): Normalized {
            val sb = StringBuilder(src.length)
            val idx = ArrayList<Int>(src.length)
            var i = 0
            while (i < src.length) {
                val c = src[i]
                if (c == '­') { i++; continue }
                if (c == '-') { // a hyphen before a line break joins the word: "gela-\ntin"
                    var j = i + 1
                    while (j < src.length && (src[j] == ' ' || src[j] == '\t' || src[j] == '\r')) j++
                    if (j < src.length && src[j] == '\n') {
                        j++
                        while (j < src.length && src[j].isWhitespace()) j++
                        i = j
                        continue
                    }
                }
                if (c.isWhitespace()) {
                    if (sb.isNotEmpty() && sb[sb.length - 1] != ' ') { sb.append(' '); idx.add(i) }
                    i++
                    continue
                }
                sb.append(
                    when (c) {
                        '–', '—', '‑' -> '-'
                        '’', '‘' -> '\''
                        else -> c.lowercaseChar()
                    }
                )
                idx.add(i)
                i++
            }
            if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') { sb.setLength(sb.length - 1); idx.removeAt(idx.size - 1) }
            return Normalized(sb.toString(), idx.toIntArray())
        }
    }
}
