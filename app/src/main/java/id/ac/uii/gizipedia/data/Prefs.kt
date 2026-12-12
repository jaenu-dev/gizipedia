package id.ac.uii.gizipedia.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import id.ac.uii.gizipedia.domain.HistoryItem
import id.ac.uii.gizipedia.domain.Product
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

// A corrupt file (e.g. power loss mid-write) resets local data instead of crashing every launch.
private val Context.store by preferencesDataStore("gizipedia", corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() })

/** Everything kept on the phone. Allergy profile and history never leave it (privacy principle). */
class Prefs(context: Context) {
    private val ds = context.applicationContext.store

    val onboarded: Flow<Boolean> = ds.data.map { it[ONBOARDED] ?: false }
    val allergens: Flow<Set<String>> = ds.data.map { it[ALLERGENS] ?: emptySet() }
    val customAllergens: Flow<Set<String>> = ds.data.map { it[CUSTOM] ?: emptySet() }
    val history: Flow<List<HistoryItem>> = ds.data.map { Json.history(it[HISTORY]) }

    suspend fun setOnboarded(value: Boolean) = ds.edit { it[ONBOARDED] = value }
    suspend fun setAllergens(value: Set<String>) = ds.edit { it[ALLERGENS] = value }
    suspend fun setCustomAllergens(value: Set<String>) = ds.edit { it[CUSTOM] = value }

    /** Newest first; the same thing checked again moves to the top instead of repeating. */
    suspend fun addHistory(item: HistoryItem) = ds.edit { p ->
        val rest = Json.history(p[HISTORY]).filterNot { it.type == item.type && it.ref == item.ref }
        p[HISTORY] = Json.historyJson((listOf(item) + rest).take(MAX_HISTORY))
    }

    suspend fun removeHistory(id: Long) = ds.edit { p ->
        p[HISTORY] = Json.historyJson(Json.history(p[HISTORY]).filterNot { it.id == id })
    }

    suspend fun restoreHistory(item: HistoryItem) = ds.edit { p ->
        p[HISTORY] = Json.historyJson((Json.history(p[HISTORY]) + item).sortedByDescending { it.id }.take(MAX_HISTORY))
    }

    suspend fun clearHistory() = ds.edit { it.remove(HISTORY) }

    suspend fun historyItem(id: Long): HistoryItem? = history.first().firstOrNull { it.id == id }

    suspend fun cachedProduct(barcode: String): Product? {
        val all = cache(ds.data.first())
        val o = all.optJSONObject(barcode) ?: return null
        if (System.currentTimeMillis() - o.optLong("t") > CACHE_TTL_MS) return null
        return runCatching { Json.product(o.getJSONObject("p")) }.getOrNull()
    }

    suspend fun cacheProduct(p: Product) = ds.edit { prefs ->
        val all = cache(prefs)
        all.put(p.barcode, JSONObject().put("t", System.currentTimeMillis()).put("p", Json.productJson(p)))
        if (all.length() > MAX_CACHE) {
            all.keys().asSequence().toList().sortedBy { all.optJSONObject(it)?.optLong("t") ?: 0 }
                .take(all.length() - MAX_CACHE).forEach { all.remove(it) }
        }
        prefs[CACHE] = all.toString()
    }

    /** Counts one food photo for [today]; false once the daily limit is used up. */
    suspend fun takePhotoQuota(today: String, max: Int = 20): Boolean {
        var allowed = false
        ds.edit { p ->
            val used = if (p[PHOTO_DAY] == today) p[PHOTO_COUNT] ?: 0 else 0
            if (used < max) {
                p[PHOTO_DAY] = today
                p[PHOTO_COUNT] = used + 1
                allowed = true
            }
        }
        return allowed
    }

    suspend fun remoteRules(): String? = ds.data.first()[REMOTE_RULES]
    suspend fun setRemoteRules(json: String) = ds.edit { it[REMOTE_RULES] = json }

    /** Wipes local data but keeps the onboarding consent. */
    suspend fun clearLocalData() = ds.edit { p ->
        p.remove(ALLERGENS)
        p.remove(CUSTOM)
        p.remove(HISTORY)
        p.remove(CACHE)
    }

    private fun cache(p: Preferences) = p[CACHE]?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()

    private companion object {
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val ALLERGENS = stringSetPreferencesKey("allergens")
        val CUSTOM = stringSetPreferencesKey("custom_allergens")
        val HISTORY = stringPreferencesKey("history")
        val CACHE = stringPreferencesKey("product_cache")
        val REMOTE_RULES = stringPreferencesKey("remote_rules")
        val PHOTO_DAY = stringPreferencesKey("photo_day")
        val PHOTO_COUNT = intPreferencesKey("photo_count")
        const val MAX_HISTORY = 100
        const val MAX_CACHE = 200
        const val CACHE_TTL_MS = 30L * 24 * 60 * 60 * 1000
    }
}
