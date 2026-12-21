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
    val thumbnailUrl: String = imageUrl,
    val source: String
)

/**
 * Multi-engine internet product photo search for Arabic & English grocery items:
 * 1. Bing Images async endpoint (primary — returns crisp Saudi supermarket photos including Carrefour/Zid/Panda)
 * 2. Open Food Facts v2 Search API (packaged food photos)
 * 3. Wikipedia PageImages API (fresh produce & generic ingredients)
 */
object WebImageSearchService {

    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    private const val APP_UA = "SallaPro-Android/1.2 (contact@sallapro.app)"

    suspend fun searchImages(query: String): List<WebImageResult> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) return@withContext emptyList()

        val matchedCatalog = GroceryCatalog.products.firstOrNull {
            cleanQuery.contains(it.nameAr, ignoreCase = true) || it.nameAr.contains(cleanQuery, ignoreCase = true)
        }
        val altQuery = matchedCatalog?.nameEn

        coroutineScope {
            val bingPrimary = async { searchBingImages(cleanQuery) }
            val offPrimary = async { searchOpenFoodFacts(cleanQuery) }
            val offAlt = async { if (altQuery != null) searchOpenFoodFacts(altQuery) else emptyList() }
            val wikiFallback = async { searchWikipediaImages(altQuery ?: cleanQuery, if (altQuery != null) "en" else "ar") }

            val combined = buildList {
                addAll(bingPrimary.await())
                addAll(offPrimary.await())
                addAll(offAlt.await())
                addAll(wikiFallback.await())
            }
            combined.distinctBy { it.imageUrl }.take(15)
        }
    }

    suspend fun searchBingImages(query: String, count: Int = 10): List<WebImageResult> =
        withContext(Dispatchers.IO) {
            try {
                val encoded = URLEncoder.encode(query.trim(), "UTF-8")
                val url = URL("https://www.bing.com/images/async?q=$encoded&first=0&count=$count&mmasync=1")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("User-Agent", BROWSER_UA)
                    setRequestProperty("Accept-Language", "ar-SA,ar;q=0.9,en;q=0.8")
                }
                if (conn.responseCode != 200) return@withContext emptyList()
                val html = conn.inputStream.bufferedReader().use { it.readText() }
                parseBingImagesHtml(html)
            } catch (_: Exception) {
                emptyList()
            }
        }

    internal fun parseBingImagesHtml(html: String): List<WebImageResult> {
        val results = mutableListOf<WebImageResult>()
        // Bing embeds metadata JSON inside m="{...}" attributes with HTML-escaped &quot;
        val mBlockRegex = Regex("""m="(\{[^"]*murl[^"]*\})"""")
        for (match in mBlockRegex.findAll(html)) {
            val unescaped = match.groupValues[1]
                .replace("&quot;", "\"")
                .replace("&amp;", "&")
            try {
                val obj = JSONObject(unescaped)
                val rawMurl = obj.optString("murl", "").trim()
                val rawTurl = obj.optString("turl", "").trim()
                val title = obj.optString("t", "صورة منتج").trim().ifBlank { "صورة منتج" }

                // Clean double Resize query params often seen on Carrefour CDN thumbnails
                val cleanMurl = rawMurl.replace(Regex("""\?im=Resize=\(60,60\)"""), "")
                val displayUrl = when {
                    rawTurl.startsWith("http") -> rawTurl
                    cleanMurl.startsWith("http") -> cleanMurl
                    else -> ""
                }
                val finalUrl = if (cleanMurl.startsWith("http")) cleanMurl else displayUrl

                if (finalUrl.startsWith("http") && !finalUrl.endsWith(".svg", ignoreCase = true)) {
                    results.add(
                        WebImageResult(
                            title = title,
                            imageUrl = finalUrl,
                            thumbnailUrl = displayUrl.ifBlank { finalUrl },
                            source = "بحث الإنترنت"
                        )
                    )
                }
            } catch (_: Exception) {
                // Fallback regex if single block fails JSON decode
            }
        }

        // Fallback simple regex if m="..." blocks weren't matched
        if (results.isEmpty()) {
            val urlRegex = Regex("""murl&quot;:&quot;(https?://[^&"]+)""")
            for (m in urlRegex.findAll(html)) {
                val u = m.groupValues[1].replace("&amp;", "&").replace(Regex("""\?im=Resize=\(60,60\)"""), "")
                if (u.startsWith("http") && !u.endsWith(".svg", ignoreCase = true)) {
                    results.add(WebImageResult(title = "صورة منتج", imageUrl = u, thumbnailUrl = u, source = "بحث الإنترنت"))
                }
            }
        }
        return results.distinctBy { it.imageUrl }.take(12)
    }

    private fun searchOpenFoodFacts(query: String): List<WebImageResult> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = URL("https://search.openfoodfacts.org/search?q=$encoded&page_size=6&fields=product_name,product_name_ar,image_front_small_url,image_url")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4500
                readTimeout = 4500
                setRequestProperty("User-Agent", APP_UA)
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
                    results.add(WebImageResult(title = title, imageUrl = img, thumbnailUrl = img, source = "OpenFoodFacts"))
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
                "https://$lang.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=$encoded&gsrlimit=4&prop=pageimages&piprop=thumbnail&pithumbsize=320&format=json"
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
                setRequestProperty("User-Agent", APP_UA)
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
                    results.add(WebImageResult(title = title, imageUrl = thumb, thumbnailUrl = thumb, source = "Web"))
                }
            }
            results
        } catch (_: Exception) {
            emptyList()
        }
    }
}
