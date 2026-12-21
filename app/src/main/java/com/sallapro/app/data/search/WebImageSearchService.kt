package com.sallapro.app.data.search

import com.sallapro.app.data.catalog.GroceryCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class WebImageResult(
    val title: String,
    val imageUrl: String,
    val source: String
)

/**
 * Searches the internet for grocery product photos by Arabic or English product name,
 * combining Open Food Facts product catalog search and Wikipedia PageImages API.
 */
object WebImageSearchService {

    private const val USER_AGENT = "SallaPro-Android/1.0 (contact@sallapro.app)"

    suspend fun searchImages(query: String): List<WebImageResult> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) return@withContext emptyList()

        // If the user typed an Arabic catalog item, also get its English equivalent for richer photo hits
        val matchedCatalog = GroceryCatalog.products.firstOrNull {
            cleanQuery.contains(it.nameAr, ignoreCase = true) || it.nameAr.contains(cleanQuery, ignoreCase = true)
        }
        val altQuery = matchedCatalog?.nameEn

        coroutineScope {
            val offPrimary = async { searchOpenFoodFacts(cleanQuery) }
            val offAlt = async { if (altQuery != null) searchOpenFoodFacts(altQuery) else emptyList() }
            val wikiAr = async { searchWikipediaImages(cleanQuery, "ar") }
            val wikiEn = async { searchWikipediaImages(altQuery ?: cleanQuery, "en") }

            val combined = buildList {
                addAll(offPrimary.await())
                addAll(offAlt.await())
                addAll(wikiAr.await())
                addAll(wikiEn.await())
            }
            combined.distinctBy { it.imageUrl }.take(12)
        }
    }

    private fun searchOpenFoodFacts(query: String): List<WebImageResult> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = URL("https://search.openfoodfacts.org/search?q=$encoded&page_size=8&fields=product_name,product_name_ar,image_front_small_url,image_url")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4500
                readTimeout = 4500
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (conn.responseCode != 200) return emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parseOpenFoodFactsSearchJson(body)
        } catch (_: Exception) {
            emptyList()
        }
    }

    internal fun parseOpenFoodFactsSearchJson(jsonText: String): List<WebImageResult> {
        return try {
            val root = JSONObject(jsonText)
            val hits = root.optJSONArray("hits") ?: return emptyList()
            val results = mutableListOf<WebImageResult>()
            for (i in 0 until hits.length()) {
                val item = hits.optJSONObject(i) ?: continue
                val img = item.optString("image_front_small_url", "").trim()
                    .ifBlank { item.optString("image_url", "").trim() }
                if (img.startsWith("http")) {
                    val title = item.optString("product_name_ar", "").trim()
                        .ifBlank { item.optString("product_name", "").trim() }
                        .ifBlank { "منتج" }
                    results.add(WebImageResult(title = title, imageUrl = img, source = "OpenFoodFacts"))
                }
            }
            results
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun searchWikipediaImages(query: String, lang: String): List<WebImageResult> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = URL(
                "https://$lang.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=$encoded&gsrlimit=6&prop=pageimages&piprop=thumbnail&pithumbsize=320&format=json"
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4500
                readTimeout = 4500
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (conn.responseCode != 200) return emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parseWikipediaImagesJson(body)
        } catch (_: Exception) {
            emptyList()
        }
    }

    internal fun parseWikipediaImagesJson(jsonText: String): List<WebImageResult> {
        return try {
            val root = JSONObject(jsonText)
            val pages = root.optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
            val results = mutableListOf<WebImageResult>()
            val keys = pages.keys()
            while (keys.hasNext()) {
                val page = pages.optJSONObject(keys.next()) ?: continue
                val thumb = page.optJSONObject("thumbnail")?.optString("source", "")?.trim() ?: continue
                if (thumb.startsWith("http") && !thumb.endsWith(".svg", ignoreCase = true)) {
                    val title = page.optString("title", "صورة")
                    results.add(WebImageResult(title = title, imageUrl = thumb, source = "Web"))
                }
            }
            results
        } catch (_: Exception) {
            emptyList()
        }
    }
}
