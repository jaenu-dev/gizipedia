package id.ac.uii.gizipedia

import android.app.Application
import android.content.Context
import id.ac.uii.gizipedia.data.AssetNutritionSource
import id.ac.uii.gizipedia.data.Cloud
import id.ac.uii.gizipedia.data.GeminiFoodRecognizer
import id.ac.uii.gizipedia.data.OffClient
import id.ac.uii.gizipedia.data.Prefs
import id.ac.uii.gizipedia.data.ProductRepository
import id.ac.uii.gizipedia.data.RuleRepository
import id.ac.uii.gizipedia.domain.FoodPhotoRecognizer
import id.ac.uii.gizipedia.domain.NutritionSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Manual dependency container: one instance of each service for the whole app. */
class AppContainer(context: Context) {
    val prefs = Prefs(context)
    val cloud = Cloud(context)
    val products = ProductRepository(prefs, cloud, OffClient())
    val rules = RuleRepository(context, prefs, cloud)

    /** ML teammate: plug the Gemini recognizer in here (ML_HANDOFF.md). Null hides "Foto Makanan". */
    val foodPhoto: FoodPhotoRecognizer? =
        if (cloud.enabled) GeminiFoodRecognizer(prefs) else null

    /** ML teammate: plug the TKPI source in here. Null hides "Estimasi Gizi". */
    val nutrition: NutritionSource? = AssetNutritionSource(context.applicationContext)

    /** Ingredient text read on the label screen, prefilled into the contribution form. */
    var draftIngredients: String? = null
}

class GiziPediaApp : Application() {
    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob())

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch { container.rules.load() }
    }
}

val Context.container: AppContainer get() = (applicationContext as GiziPediaApp).container
