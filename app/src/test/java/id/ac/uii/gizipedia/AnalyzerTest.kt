package id.ac.uii.gizipedia

import id.ac.uii.gizipedia.domain.AllergenGroup
import id.ac.uii.gizipedia.domain.AllergenLevel
import id.ac.uii.gizipedia.domain.Analyzer
import id.ac.uii.gizipedia.domain.Barcode
import id.ac.uii.gizipedia.domain.Category
import id.ac.uii.gizipedia.domain.HalalLevel
import id.ac.uii.gizipedia.domain.Rule
import id.ac.uii.gizipedia.domain.RuleSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Covers TC-ANL-01..05 and the DS-3 traps from the test plan. Rules mirror assets/rules.json. */
class AnalyzerTest {

    private val analyzer = Analyzer(
        RuleSet(
            version = 1,
            rules = listOf(
                Rule("babi", "Babi", Category.HARAM, listOf("babi", "lemak babi", "lard", "pork"), "Bersumber dari babi."),
                Rule("khamr", "Minuman keras", Category.HARAM, listOf("rum", "angciu", "wine", "beer", "bir"), "Khamr.",
                    exceptions = listOf("perisa rum")),
                Rule("cuka_anggur", "Cuka anggur", Category.SYUBHAT, listOf("wine vinegar", "cuka wine"), "Cek."),
                Rule("nama_bir", "Minuman bernama bir", Category.SYUBHAT, listOf("root beer", "bir pletok"), "Cek."),
                Rule("perisa_rum", "Perisa rum", Category.SYUBHAT, listOf("perisa rum"), "Cek."),
                Rule("gelatin", "Gelatin", Category.SYUBHAT, listOf("gelatin", "gelatine"), "Cek sumber.",
                    eCodes = listOf("e441"), exceptions = listOf("gelatin ikan")),
                Rule("e471", "Mono- dan digliserida asam lemak", Category.SYUBHAT, listOf("monogliserida"), "Cek.",
                    eCodes = listOf("e471")),
                Rule("perisa", "Perisa", Category.SYUBHAT, listOf("perisa", "flavour"), "Cek."),
                Rule("lemak_hewani", "Lemak hewani", Category.SYUBHAT, listOf("lemak hewani"), "Cek."),
                Rule("whey", "Whey", Category.SYUBHAT, listOf("whey", "bubuk whey"), "Cek.", allergen = "susu"),
            ),
            allergens = listOf(
                AllergenGroup("susu", "Susu", listOf("susu", "whey", "mentega", "butter")),
                AllergenGroup("kedelai", "Kedelai", listOf("kedelai", "kecap", "lesitin kedelai")),
                AllergenGroup("ikan", "Ikan", listOf("ikan", "kecap ikan", "gelatin ikan")),
                AllergenGroup("kacang_tanah", "Kacang tanah", listOf("kacang tanah", "peanut butter")),
                AllergenGroup("sulfit", "Sulfit", listOf("sulfit"), eCodes = listOf("e220", "e223")),
            ),
            mayContainTriggers = listOf("mungkin mengandung", "may contain"),
        )
    )

    private fun run(text: String, profile: Set<String> = emptySet()) = analyzer.analyze(text, profile)

    @Test fun haramIngredientIsFound() { // TC-ANL-01
        val a = run("Tepung terigu, gula, lemak babi, garam")
        assertEquals(HalalLevel.HARAM, a.halal)
        assertEquals(listOf("lemak babi"), a.critical.map { it.matched })
        assertEquals("tepung terigu, gula, lemak babi, garam".indexOf("lemak babi"), a.critical.single().start)
    }

    @Test fun additivesNeedChecking() { // TC-ANL-02
        val a = run("Pengemulsi (E471), perisa")
        assertEquals(HalalLevel.CHECK, a.halal)
        assertEquals(setOf("e471", "perisa"), a.critical.map { it.ruleId }.toSet())
    }

    @Test fun plainTextHasNoFindings() { // TC-ANL-03
        val a = run("Gula, garam, air")
        assertEquals(HalalLevel.NONE, a.halal)
        assertTrue(a.findings.isEmpty())
    }

    @Test fun profileAllergenIsReported() { // TC-ANL-04
        val a = run("Bubuk whey, gula", setOf("susu"))
        assertEquals(AllergenLevel.CONTAINS, a.allergen)
        assertEquals(listOf("susu"), a.profileContains)
        assertEquals(1, a.findings.count { it.allergenId == "susu" }) // whey is not reported twice
    }

    @Test fun mayContainIsSeparated() { // TC-ANL-05
        val a = run("Gula, coklat. Mungkin mengandung kacang tanah", setOf("kacang_tanah"))
        assertEquals(AllergenLevel.MAY_CONTAIN, a.allergen)
        assertEquals(listOf("kacang_tanah"), a.profileMayContain)
    }

    @Test fun fishGelatinIsNotFlagged() {
        val a = run("Gula, gelatin ikan")
        assertEquals(HalalLevel.NONE, a.halal)
        assertTrue(a.findings.any { it.allergenId == "ikan" })
    }

    @Test fun fishSauceIsFishNotSoy() {
        val a = run("Air, kecap ikan, gula", setOf("kedelai", "ikan"))
        assertEquals(listOf("ikan"), a.profileContains)
    }

    @Test fun vegetableFatIsNotAnimalFat() {
        assertEquals(HalalLevel.NONE, run("Lemak nabati, gula").halal)
    }

    @Test fun eCodeSpellingsAreCaught() {
        listOf("E 471", "INS 471", "e-471", "pengemulsi nabati (lesitin kedelai, 471)").forEach {
            assertEquals(it, HalalLevel.CHECK, run(it).halal)
        }
        assertEquals(HalalLevel.NONE, run("energi 471 kkal").halal)
    }

    @Test fun ocrTypoIsTolerated() {
        assertEquals(HalalLevel.CHECK, run("Gula, gelatln, air").halal)
    }

    @Test fun hyphenatedLineBreakIsJoined() {
        val text = "Gula, gela-\ntin, air"
        val f = run(text).critical.single()
        assertEquals("gela-\ntin", f.matched)
        assertEquals(text.indexOf("gela"), f.start)
    }

    @Test fun rumFlavourIsNotLiquor() {
        val a = run("Tepung, perisa rum")
        assertEquals(listOf("perisa_rum"), a.critical.map { it.ruleId })
        assertEquals(HalalLevel.CHECK, a.halal)
        assertEquals(HalalLevel.HARAM, run("Kue, rum").halal)
    }

    @Test fun peanutButterIsNotMilk() {
        val a = run("Peanut butter, gula", setOf("susu"))
        assertEquals(AllergenLevel.NOT_DETECTED, a.allergen)
        assertEquals(listOf("kacang_tanah"), a.otherAllergens)
    }

    @Test fun sulfiteCodeIsAnAllergen() {
        assertEquals(listOf("sulfit"), run("Pengawet natrium metabisulfit (E223)", setOf("sulfit")).profileContains)
    }

    @Test fun customKeywordWorks() {
        val a = analyzer.analyze("Gula, stroberi kering", emptySet(), setOf("Stroberi"))
        assertEquals(AllergenLevel.CONTAINS, a.allergen)
        assertEquals("Stroberi", analyzer.allergenLabel(a.profileContains.single()))
    }

    @Test fun offTagsAddAllergens() {
        val a = analyzer.analyze("", setOf("susu", "kedelai"), containsTags = listOf("en:milk"), traceTags = listOf("en:soybeans"))
        assertEquals(listOf("susu"), a.profileContains)
        assertEquals(listOf("kedelai"), a.profileMayContain)
    }

    @Test fun emptyProfileSaysSo() {
        assertEquals(AllergenLevel.NO_PROFILE, run("Susu").allergen)
    }

    @Test fun sameInputSameOutput() {
        val t = "Gula, lemak babi, E471, susu. May contain peanut butter"
        assertEquals(run(t, setOf("susu")), run(t, setOf("susu")))
    }

    @Test fun negatedPorkNeedsCheckingNotHaram() {
        listOf(
            "Tidak mengandung babi", "Tanpa lard", "Pork free", "Non-babi", "Bebas dari unsur babi",
            "Tanpa rum dan babi", "No pork, no lard",
        ).forEach { assertEquals(it, HalalLevel.CHECK, run(it).halal) }
    }

    @Test fun negationDoesNotReachOtherIngredients() {
        listOf(
            "Tanpa pengawet, lemak babi", "Tidak mengandung babi. Komposisi: lemak babi", "Tanpa babi, rum",
        ).forEach { assertEquals(it, HalalLevel.HARAM, run(it).halal) }
    }

    @Test fun vinegarAndBeerNamedDrinksNeedChecking() {
        listOf("White wine vinegar", "Cuka wine", "Root beer", "Bir pletok").forEach {
            assertEquals(it, HalalLevel.CHECK, run(it).halal)
        }
        assertEquals(HalalLevel.HARAM, run("Gula, beer").halal)
    }

    @Test fun barcodeChecksum() {
        assertTrue(Barcode.normalize("8992761136062") != null) // EAN-13
        assertTrue(Barcode.normalize("96385074") != null) // EAN-8
        assertTrue(Barcode.normalize("036000291452") != null) // UPC-A
        assertEquals("042100005264", Barcode.normalize("04252614")) // UPC-E expands to UPC-A
        assertFalse(Barcode.normalize("8992761136063") != null)
        assertFalse(Barcode.normalize("12ab") != null)
    }
}
