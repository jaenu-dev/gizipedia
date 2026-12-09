package id.ac.uii.gizipedia.data

import android.content.Context
import id.ac.uii.gizipedia.domain.Analyzer
import id.ac.uii.gizipedia.domain.FoodCategory
import id.ac.uii.gizipedia.domain.Product
import id.ac.uii.gizipedia.domain.RuleSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed interface Lookup {
    data class Found(val product: Product) : Lookup
    data object NotFound : Lookup
    data object Offline : Lookup
    data class Failed(val message: String) : Lookup
}

/** Cache first, then GiziPedia's verified products, then Open Food Facts. */
class ProductRepository(private val prefs: Prefs, private val cloud: Cloud, private val off: OffClient) {

    suspend fun lookup(barcode: String, fresh: Boolean = false): Lookup {
        if (!fresh) prefs.cachedProduct(barcode)?.let { return Lookup.Found(it) }
        runCatching { cloud.verifiedProduct(barcode) }.getOrNull()?.let {
            prefs.cacheProduct(it)
            return Lookup.Found(it)
        }
        return try {
            off.product(barcode)?.let { prefs.cacheProduct(it); Lookup.Found(it) } ?: Lookup.NotFound
        } catch (e: IOException) {
            if (e is UnknownHostException || e is SocketTimeoutException || e is java.net.ConnectException) Lookup.Offline
            else Lookup.Failed(e.message ?: "Gagal mengambil data")
        }
    }
}

/** Ingredient rules: bundled assets/rules.json, replaced by newer rules from Firestore when available. */
class RuleRepository(private val context: Context, private val prefs: Prefs, private val cloud: Cloud) {
    private val bundled: RuleSet by lazy { Json.ruleSet(asset("rules.json")) }
    private val _analyzer = MutableStateFlow(Analyzer(bundled))
    val analyzer: StateFlow<Analyzer> = _analyzer
    private val _ruleSet = MutableStateFlow(bundled)
    val ruleSet: StateFlow<RuleSet> = _ruleSet
    private val _ready = MutableStateFlow(false)
    /** True once the rules on this phone are in use; the network check keeps running after. */
    val ready: StateFlow<Boolean> = _ready

    val categories: List<FoodCategory> by lazy { Json.categories(asset("tanya_penjual.json")) }

    /** Never throws: bundled rules always work, so a failed refresh only means older rules. */
    suspend fun load() = withContext(Dispatchers.Default) {
        try {
            runCatching { prefs.remoteRules() }.getOrNull()?.let { adopt(it) }
        } finally {
            _ready.value = true
        }
        runCatching { cloud.newerRules(_ruleSet.value.version) }.getOrNull()?.let {
            if (adopt(it)) runCatching { prefs.setRemoteRules(it) }
        }
    }

    /** Remote rules replace the bundled rule list; allergen groups stay from the bundled file. */
    private fun adopt(json: String): Boolean {
        val remote = runCatching { Json.ruleSet(json) }.getOrNull() ?: return false
        if (remote.version <= _ruleSet.value.version || remote.rules.isEmpty()) return false
        val merged = bundled.copy(version = remote.version, rules = remote.rules)
        _ruleSet.value = merged
        _analyzer.value = Analyzer(merged)
        return true
    }

    private fun asset(name: String) = context.assets.open(name).use { it.readBytes().decodeToString() }
}
