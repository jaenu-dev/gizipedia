package id.ac.uii.gizipedia.data

import id.ac.uii.gizipedia.domain.Nutrition
import id.ac.uii.gizipedia.domain.Product
import id.ac.uii.gizipedia.domain.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/**
 * Open Food Facts product lookup (API v2). One request per scan; results are cached for 30 days,
 * well inside the 100 product reads/minute limit. Data is ODbL: the result screen credits it.
 */
class OffClient {

    /** Returns null when Open Food Facts has no such product. Throws [IOException] on network trouble. */
    suspend fun product(barcode: String): Product? = withContext(Dispatchers.IO) {
        require(barcode.all { it in '0'..'9' }) // validated upstream; never put raw input into the URL
        val conn = URL("https://world.openfoodfacts.org/api/v2/product/$barcode.json?fields=$FIELDS").openConnection() as HttpsURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Accept", "application/json")
            when (conn.responseCode) {
                HttpsURLConnection.HTTP_OK -> parse(conn.inputStream.use { it.readBytesLimited(MAX_BYTES) }.decodeToString(), barcode)
                HttpsURLConnection.HTTP_NOT_FOUND -> null
                else -> throw IOException("Open Food Facts HTTP ${conn.responseCode}")
            }
        } finally {
            conn.disconnect()
        }
    }

    internal fun parse(body: String, barcode: String): Product? {
        val root = runCatching { JSONObject(body) }.getOrElse { throw IOException("Jawaban server tidak valid") }
        if (root.optInt("status") != 1) return null
        val p = root.optJSONObject("product") ?: return null
        val n = p.optJSONObject("nutriments")
        val per100 = n?.let { nut ->
            NUTRIENTS.mapNotNull { k -> nut.optDouble("${k}_100g").takeIf { !it.isNaN() }?.let { k to it } }.toMap()
        }.orEmpty()
        return Product(
            barcode = barcode,
            name = Json.str(p, "product_name_id").ifEmpty { Json.str(p, "product_name") },
            brand = Json.str(p, "brands").substringBefore(','),
            ingredients = Json.str(p, "ingredients_text_id").ifEmpty { Json.str(p, "ingredients_text") },
            allergenTags = Json.strings(p, "allergens_tags"),
            traceTags = Json.strings(p, "traces_tags"),
            nutrition = per100.takeIf { it.isNotEmpty() }?.let { Nutrition(it, "100 g", Json.str(p, "serving_size").ifEmpty { null }) },
            imageUrl = Json.str(p, "image_front_small_url").takeIf { it.startsWith("https://") },
            source = Source.OFF,
        )
    }

    private fun java.io.InputStream.readBytesLimited(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        while (true) {
            val r = read(buf)
            if (r < 0) break
            out.write(buf, 0, r)
            if (out.size() > max) throw IOException("Jawaban server terlalu besar")
        }
        return out.toByteArray()
    }

    companion object {
        const val USER_AGENT = "GiziPedia/1.0 (Android; proyek mahasiswa Informatika UII)"
        private const val MAX_BYTES = 2 * 1024 * 1024
        val NUTRIENTS = listOf("energy-kcal", "fat", "saturated-fat", "carbohydrates", "sugars", "fiber", "proteins", "salt", "sodium")
        private val FIELDS = listOf(
            "product_name", "product_name_id", "brands", "ingredients_text", "ingredients_text_id",
            "allergens_tags", "traces_tags", "nutriments", "serving_size", "image_front_small_url",
        ).joinToString(",")
    }
}
