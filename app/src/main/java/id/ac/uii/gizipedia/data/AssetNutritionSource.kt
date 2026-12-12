package id.ac.uii.gizipedia.data

import android.content.Context
import id.ac.uii.gizipedia.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

class AssetNutritionSource(private val context: Context) : NutritionSource {
    private val items: List<Pair<FoodItem, List<String>>> by lazy {
        val a = JSONArray(context.assets.open("tkpi.json")
            .use { it.readBytes().decodeToString() })
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            val al = o.getJSONArray("aliases")
            val item = FoodItem(o.getString("code"), o.getString("name"), Nutrients(
                o.getDouble("kcal"), o.getDouble("protein"),
                o.getDouble("fat"), o.getDouble("carb")))
            item to (listOf(item.name) + (0 until al.length()).map(al::getString))
        }
    }

    private fun words(s: String) =
        s.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

    private fun rank(name: String, q: List<String>): Int? {
        val w = words(name)
        val joined = w.joinToString(" ")
        val phrase = q.joinToString(" ")
        return when {
            joined == phrase -> 0
            joined.startsWith("$phrase ") -> 1
            q.all { x -> w.any { it.startsWith(x) } } -> 2
            else -> null
        }
    }

    override suspend fun search(query: String, limit: Int): List<FoodItem> =
        withContext(Dispatchers.Default) {
            val q = words(query)
            if (q.isEmpty()) return@withContext emptyList()
            items.mapNotNull { (item, names) ->
                names.mapNotNull { rank(it, q) }.minOrNull()?.let { it to item }
            }
                // limit 1 = pencocokan otomatis foto: hanya nama atau alias yang persis
                .filter { limit > 1 || it.first == 0 }
                .sortedWith(compareBy({ it.first }, { it.second.name.length }))
                .take(limit).map { it.second }
        }
}