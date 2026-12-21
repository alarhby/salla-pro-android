package com.sallapro.app.data.barcode

import android.content.Context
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
    val estimatedPrice: Double = 0.0,
    val photoUrl: String? = null,
    val notes: String = "",
    val source: String = "",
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
            estimatedPrice = 7.5,
            notes = "المراعي • باركود: 6281007000017",
            source = "الكتالوج المحلي"
        ),
        "6281007040020" to ScannedProductResult(
            barcode = "6281007040020",
            name = "لبن المراعي طازج",
            category = "الألبان والأجبان",
            emoji = "🥛",
            unit = "لتر",
            estimatedPrice = 8.0,
            notes = "المراعي • باركود: 6281007040020",
            source = "الكتالوج المحلي"
        ),
        "6281034000011" to ScannedProductResult(
            barcode = "6281034000011",
            name = "حليب نادك طازج",
            category = "الألبان والأجبان",
            emoji = "🥛",
            unit = "لتر",
            estimatedPrice = 7.5,
            notes = "نادك • باركود: 6281034000011",
            source = "الكتالوج المحلي"
        ),
        "3017620422003" to ScannedProductResult(
            barcode = "3017620422003",
            name = "نوتيلا كريمة البندق والكاكاو",
            category = "المعلبات والحبوب",
            emoji = "🍫",
            unit = "عبوة",
            estimatedPrice = 24.95,
            notes = "Nutella • باركود: 3017620422003",
            source = "الكتالوج المحلي"
        ),
        "5449000000996" to ScannedProductResult(
            barcode = "5449000000996",
            name = "كوكاكولا",
            category = "المشروبات",
            emoji = "🥤",
            unit = "عبوة",
            estimatedPrice = 3.0,
            notes = "Coca-Cola • باركود: 5449000000996",
            source = "الكتالوج المحلي"
        )
    )

    suspend fun lookup(rawBarcode: String, context: Context? = null): ScannedProductResult {
        val code = rawBarcode.trim()

        // 1. Primary source: Carrefour KSA (extracts live photo & SAR price)
        val carrefourHit = if (context != null) {
            CarrefourWebExtractor.searchProduct(context, code)
        } else {
            null
        } ?: fetchCarrefourHttpFallback(code)

        // 2. Secondary enrichment / fallback: Local catalog or Open Food Facts
        val secondary = localBarcodes[code] ?: fetchOpenFoodFacts(code)

        if (carrefourHit != null) {
            val resolvedName = carrefourHit.name.ifBlank { secondary?.name ?: "" }
            val resolvedPhoto = carrefourHit.imageUrl ?: secondary?.photoUrl
            val resolvedPrice = if (carrefourHit.price > 0.0) carrefourHit.price else (secondary?.estimatedPrice ?: 0.0)
            val (category, emoji) = GroceryCatalog.detectCategoryAndEmoji(resolvedName)
            val notes = buildList {
                add("كارفور السعودية")
                if (resolvedPrice > 0.0) add("السعر: $resolvedPrice ر.س")
                add("باركود: $code")
            }.joinToString(" • ")

            return ScannedProductResult(
                barcode = code,
                name = resolvedName,
                category = secondary?.category ?: category,
                emoji = secondary?.emoji ?: emoji,
                unit = secondary?.unit ?: "حبة",
                estimatedPrice = resolvedPrice,
                photoUrl = resolvedPhoto,
                notes = notes,
                source = "كارفور السعودية",
                foundInDatabase = true
            )
        }

        if (secondary != null) {
            return secondary
        }

        return ScannedProductResult(
            barcode = code,
            name = "",
            category = "أخرى",
            emoji = "🛍️",
            estimatedPrice = 0.0,
            notes = "باركود: $code",
            source = "",
            foundInDatabase = false
        )
    }

    private suspend fun fetchCarrefourHttpFallback(code: String): CarrefourProductHit? =
        withContext(Dispatchers.IO) {
            try {
                val url = URL(CarrefourWebExtractor.buildSearchUrl(code))
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4000
                    setRequestProperty(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                    )
                    setRequestProperty("Accept-Language", "ar-SA,ar;q=0.9,en;q=0.8")
                }
                if (conn.responseCode == 200) {
                    val html = conn.inputStream.bufferedReader().use { it.readText() }
                    parseCarrefourHtmlPayload(html)
                } else null
            } catch (_: Exception) {
                null
            }
        }

    internal fun parseCarrefourHtmlPayload(html: String): CarrefourProductHit? {
        if (html.length < 150) return null
        val imgRegex = Regex("""https?:\\?/\\?/[^"\\]+(?:carrefour|maf|cdn)[^"\\]+\.(?:jpg|jpeg|png|webp)""", RegexOption.IGNORE_CASE)
        val priceRegex = Regex(""""(?:formattedValue|price|value|discountPrice)"\s*:\s*"?(?:SAR\s*)?(\d+(?:\.\d{1,2})?)"?""", RegexOption.IGNORE_CASE)
        val nameRegex = Regex(""""(?:productName|name|title)"\s*:\s*"([^"]{3,120})"""")

        val img = imgRegex.find(html)?.value?.replace("\\/", "/")
        val price = priceRegex.find(html)?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 0.0
        val name = nameRegex.find(html)?.groupValues?.getOrNull(1)?.trim() ?: ""

        return if (img != null || price > 0.0) {
            CarrefourProductHit(name = name, imageUrl = img, price = price)
        } else null
    }

    private suspend fun fetchOpenFoodFacts(code: String): ScannedProductResult? =
        withContext(Dispatchers.IO) {
            try {
                val url = URL("https://world.openfoodfacts.org/api/v2/product/$code.json?fields=product_name_ar,product_name,brands,image_front_small_url,image_url,quantity")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4500
                    readTimeout = 4500
                    setRequestProperty("User-Agent", "SallaPro-Android/1.0 (contact@sallapro.app)")
                }
                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    parseOpenFoodFactsResponse(code, body)
                } else null
            } catch (_: Exception) {
                null
            }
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
                source = "Open Food Facts",
                foundInDatabase = true
            )
        } catch (_: Exception) {
            null
        }
    }
}
