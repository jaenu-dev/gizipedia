package id.ac.uii.gizipedia.domain

/*
 * Seams for the ML / TKPI work done by a teammate (see ML_HANDOFF.md).
 * The app shows "Foto Makanan" and "Estimasi Gizi" only when these are provided in AppContainer.
 */

/** Recognizes food in a photo (planned: Gemini via Firebase AI Logic). */
fun interface FoodPhotoRecognizer {
    /** [jpeg] is already compressed (longest side <= 1024 px). Throw on network or parse failure. */
    suspend fun recognize(jpeg: ByteArray): FoodGuess
}

data class FoodGuess(
    val isFood: Boolean,
    /** At most three guesses, most likely first. */
    val dishes: List<DishGuess>,
    /** One of the Tanya Penjual category ids in assets/tanya_penjual.json, or null. */
    val categoryId: String?,
    val components: List<ComponentGuess>,
)

data class DishGuess(val name: String, val confidence: Float)

data class ComponentGuess(
    val name: String,
    val grams: Int,
    val confidence: Float,
    /** Used only when [NutritionSource] has no match for this component. */
    val estimatePer100g: Nutrients? = null,
)

/** Nutrition per 100 g (planned: TKPI). */
interface NutritionSource {
    suspend fun search(query: String, limit: Int = 10): List<FoodItem>
}

data class FoodItem(val code: String, val name: String, val per100g: Nutrients)

data class Nutrients(val kcal: Double, val proteinG: Double, val fatG: Double, val carbG: Double) {
    operator fun plus(o: Nutrients) = Nutrients(kcal + o.kcal, proteinG + o.proteinG, fatG + o.fatG, carbG + o.carbG)
    fun forGrams(g: Int) = Nutrients(kcal * g / 100, proteinG * g / 100, fatG * g / 100, carbG * g / 100)

    companion object {
        val ZERO = Nutrients(0.0, 0.0, 0.0, 0.0)
    }
}
