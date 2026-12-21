package com.sallapro.app.data.barcode

import com.sallapro.app.data.catalog.GroceryCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ScannedProductResult(
    val barcode: String,
    val name: String,
    val category: String,
    val emoji: String,
    val unit: String = "حبة",
    val photoUrl: String? = null,
    val notes: String = "",
    val foundInDatabase: Boolean = true
)

object BarcodeLookupService {

    // Instant offline lookup for popular Saudi/GCC & global products
    private val localBarcodes = mapOf(
        "6281007000017" to ScannedProductResult(
            barcode = "6281007000017",
            name = "حليب المراعي طازج كامل الدسم",
            category = "الألبان والأجبان",
            emoji = "🥛",
            unit = "لتر",
            notes = "المراعي • باركود: 6281007000017"
        ),
        "6281007040020" to ScannedProductResult(
            barcode = "6281007040020",
            name = "لبن المراعي طازج",
            category = "الألبان والأجبان",
            emoji = "🥛",
            unit = "لتر",
            notes = "المراعي • باركود: 6281007040020"
        ),
        "6281034000011" to ScannedProductResult(
            barcode = "6281034000011",
            name = "حليب نادك طازج",
            category = "الألبان والأجبان",
            emoji = "🥛",
            unit = "لتر",
            notes = "نادك • باركود: 6281034000011"
        ),
        "3017620422003" to ScannedProductResult(
            barcode = "3017620422003",
            name = "نوتيلا كريمة البندق والكاكاو",
            category = "المعلبات والحبوب",
            emoji = "🍫",
            unit = "عبوة",
            notes = "Nutella • باركود: 3017620422003"
        ),
        "5449000000996" to ScannedProductResult(
            barcode = "5449000000996",
            name = "كوكاكولا",
            category = "المشروبات",
            emoji = "🥤",
            unit = "عبوة",
            notes = "Coca-Cola • باركود: 5449000000996"
        )
    )

    suspend fun lookup(rawBarcode: String): ScannedProductResult = withContext(Dispatchers.IO) {
        val code = rawBarcode.trim()
        localBarcodes[code]?.let { return@withContext it }

        try {
            val url = URL("https://world.openfoodfacts.org/api/v2/product/$code.json?fields=product_name_ar,product_name,brands,image_front_small_url,image_url,quantity")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4500
                readTimeout = 4500
                setRequestProperty("User-Agent", "SallaPro-Android/1.0")
            }
            if (conn.responseCode == 200) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                parseOpenFoodFactsResponse(code, body)?.let { return@withContext it }
            }
        } catch (_: Exception) {
            // Gracefully fall back when offline or unreachable
        }

        ScannedProductResult(
            barcode = code,
            name = "",
            category = "أخرى",
            emoji = "🛍️",
            notes = "باركود: $code",
            foundInDatabase = false
        )
    }

    internal fun parseOpenFoodFactsResponse(barcode: String, jsonText: String): ScannedProductResult? {
        return try {
            val root = JSONObject(jsonText)
            if (root.optInt("status", 0) != 1) return null
            val product = root.optJSONObject("product") ?: return null
            val nameAr = product.optString("product_name_ar", "").trim()
            val nameDefault = product.optString("product_name", "").trim()
            val name = nameAr.ifBlank { nameDefault }
            if (name.isBlank()) return null

            val brand = product.optString("brands", "").trim()
            val qty = product.optString("quantity", "").trim()
            val photo = product.optString("image_front_small_url", "").trim()
                .ifBlank { product.optString("image_url", "").trim() }
                .ifBlank { null }

            val (category, emoji) = GroceryCatalog.detectCategoryAndEmoji(name)
            val noteParts = buildList {
                if (brand.isNotBlank()) add(brand)
                if (qty.isNotBlank()) add(qty)
                add("باركود: $barcode")
            }
            ScannedProductResult(
                barcode = barcode,
                name = name,
                category = category,
                emoji = emoji,
                photoUrl = photo,
                notes = noteParts.joinToString(" • "),
                foundInDatabase = true
            )
        } catch (_: Exception) {
            null
        }
    }
}
