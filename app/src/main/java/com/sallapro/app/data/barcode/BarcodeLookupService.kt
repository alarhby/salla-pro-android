package com.sallapro.app.data.barcode

import android.content.Context
import com.sallapro.app.data.catalog.GroceryCatalog
import com.sallapro.app.data.search.WebImageSearchService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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

/**
 * Reliable multi-source barcode lookup engine:
 * 1. Local Saudi/GCC instant catalog
 * 2. Open Food Facts + Open Products Facts v2 APIs
 * 3. UPCitemdb API (name, high-res images, and prices)
 * 4. Carrefour KSA WebView extractor (best-effort price & photo on device)
 * 5. Automatic Bing Image enrichment whenever a product name is found without a photo!
 */
object BarcodeLookupService {

    private const val APP_UA = "SallaPro-Android/1.2 (contact@sallapro.app)"

    private val localBarcodes = mapOf(
        "6281007000017" to ScannedProductResult(
            barcode = "6281007000017",
            name = "حليب المراعي طازج كامل الدسم",
            category = "الألبان والأجبان",
            emoji = "🥛",
            unit = "لتر",
            estimatedPrice = 7.5,
            notes = "المراعي • باركود: 6281007000017",
            source = "الكتالوج السعودي"
        ),
        "6281007040020" to ScannedProductResult(
            barcode = "6281007040020",
            name = "لبن المراعي طازج",
            category = "الألبان والأجبان",
            emoji = "🥛",
            unit = "لتر",
            estimatedPrice = 8.0,
            notes = "المراعي • باركود: 6281007040020",
            source = "الكتالوج السعودي"
        ),
        "6281034000011" to ScannedProductResult(
            barcode = "6281034000011",
            name = "حليب نادك طازج",
            category = "الألبان والأجبان",
            emoji = "🥛",
            unit = "لتر",
            estimatedPrice = 7.5,
            notes = "نادك • باركود: 6281034000011",
            source = "الكتالوج السعودي"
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

    suspend fun lookup(rawBarcode: String, context: Context? = null): ScannedProductResult = coroutineScope {
        val code = rawBarcode.trim()

        val carrefourDeferred = async {
            if (context != null) CarrefourWebExtractor.searchProduct(context, code) else null
        }
        val offDeferred = async { fetchOpenFacts(code, "world.openfoodfacts.org") }
        val opfDeferred = async { fetchOpenFacts(code, "world.openproductsfacts.org") }
        val upcDeferred = async { fetchUpcItemDb(code) }

        val localHit = localBarcodes[code]
        val offHit = offDeferred.await()
        val opfHit = opfDeferred.await()
        val upcHit = upcDeferred.await()
        val carrefourHit = carrefourDeferred.await()

        val base = localHit ?: offHit ?: opfHit ?: upcHit

        val resolvedName = listOfNotNull(
            carrefourHit?.name?.takeIf { it.isNotBlank() },
            base?.name?.takeIf { it.isNotBlank() }
        ).firstOrNull() ?: ""

        val resolvedPrice = listOfNotNull(
            carrefourHit?.price?.takeIf { it > 0.0 },
            base?.estimatedPrice?.takeIf { it > 0.0 },
            upcHit?.estimatedPrice?.takeIf { it > 0.0 }
        ).firstOrNull() ?: 0.0

        var resolvedPhoto = listOfNotNull(
            carrefourHit?.imageUrl?.takeIf { it.startsWith("http") },
            base?.photoUrl?.takeIf { it.startsWith("http") },
            upcHit?.photoUrl?.takeIf { it.startsWith("http") }
        ).firstOrNull()

        // If we have a product name (or barcode) but no photo yet, automatically fetch a crisp photo from Bing Images!
        if (resolvedPhoto == null && resolvedName.isNotBlank()) {
            resolvedPhoto = WebImageSearchService.searchBingImages(resolvedName, count = 4)
                .firstOrNull()?.thumbnailUrl
        }

        if (resolvedName.isNotBlank() || resolvedPhoto != null || resolvedPrice > 0.0) {
            val (category, emoji) = GroceryCatalog.detectCategoryAndEmoji(resolvedName)
            val sourceLabel = when {
                carrefourHit != null -> "كارفور السعودية"
                base != null -> base.source
                else -> "بحث الإنترنت"
            }
            val notes = buildList {
                if (sourceLabel.isNotBlank()) add(sourceLabel)
                if (resolvedPrice > 0.0) add("السعر: $resolvedPrice ر.س")
                add("باركود: $code")
            }.joinToString(" • ")

            ScannedProductResult(
                barcode = code,
                name = resolvedName,
                category = base?.category ?: category,
                emoji = base?.emoji ?: emoji,
                unit = base?.unit ?: "حبة",
                estimatedPrice = resolvedPrice,
                photoUrl = resolvedPhoto,
                notes = notes,
                source = sourceLabel,
                foundInDatabase = true
            )
        } else {
            ScannedProductResult(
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
    }

    private suspend fun fetchOpenFacts(code: String, host: String): ScannedProductResult? =
        withContext(Dispatchers.IO) {
            try {
                val url = URL("https://$host/api/v2/product/$code.json?fields=product_name_ar,product_name,brands,image_front_small_url,image_url,quantity")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4000
                    setRequestProperty("User-Agent", APP_UA)
                }
                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    parseOpenFoodFactsResponse(code, body)
                } else null
            } catch (_: Exception) {
                null
            }
        }

    private suspend fun fetchUpcItemDb(code: String): ScannedProductResult? =
        withContext(Dispatchers.IO) {
            try {
                val url = URL("https://api.upcitemdb.com/prod/trial/lookup?upc=$code")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4000
                    setRequestProperty("User-Agent", APP_UA)
                }
                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    parseUpcItemDbResponse(code, body)
                } else null
            } catch (_: Exception) {
                null
            }
        }

    internal fun parseUpcItemDbResponse(barcode: String, jsonText: String): ScannedProductResult? {
        return try {
            val root = JSONObject(jsonText)
            val items = root.optJSONArray("items") ?: return null
            if (items.length() == 0) return null
            val item = items.getJSONObject(0)
            val title = item.optString("title", "").trim()
            if (title.isBlank()) return null
            val brand = item.optString("brand", "").trim()
            val images = item.optJSONArray("images")
            val photo = if (images != null && images.length() > 0) images.optString(0, "").ifBlank { null } else null
            val price = item.optDouble("lowest_recorded_price", 0.0).takeIf { !it.isNaN() && it > 0.0 } ?: 0.0
            val (category, emoji) = GroceryCatalog.detectCategoryAndEmoji(title)
            ScannedProductResult(
                barcode = barcode,
                name = title,
                category = category,
                emoji = emoji,
                estimatedPrice = price,
                photoUrl = photo,
                notes = listOfNotNull(brand.ifBlank { null }, "باركود: $barcode").joinToString(" • "),
                source = "UPCitemdb",
                foundInDatabase = true
            )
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
