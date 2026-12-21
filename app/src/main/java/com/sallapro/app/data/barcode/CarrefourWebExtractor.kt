package com.sallapro.app.data.barcode

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.URLEncoder
import kotlin.coroutines.resume

data class CarrefourProductHit(
    val name: String,
    val imageUrl: String?,
    val price: Double
)

/**
 * Uses an offscreen Android WebView to load Carrefour KSA's JS-rendered search page:
 * https://www.carrefourksa.com/mafsau/en/search?keyword=<BARCODE>
 * and extracts the first matching product's name, photo URL, and price in SAR.
 */
object CarrefourWebExtractor {

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    fun buildSearchUrl(keyword: String): String {
        val encoded = URLEncoder.encode(keyword.trim(), "UTF-8")
        return "https://www.carrefourksa.com/mafsau/en/search?keyword=$encoded"
    }

    suspend fun searchProduct(context: Context, keyword: String): CarrefourProductHit? {
        return withTimeoutOrNull(8500L) {
            suspendCancellableCoroutine { cont ->
                val url = buildSearchUrl(keyword)
                mainHandler.post {
                    var finished = false
                    val webView = try {
                        WebView(context.applicationContext)
                    } catch (_: Throwable) {
                        if (cont.isActive) cont.resume(null)
                        return@post
                    }

                    fun finish(result: CarrefourProductHit?) {
                        if (finished) return
                        finished = true
                        mainHandler.post {
                            try {
                                webView.stopLoading()
                                webView.destroy()
                            } catch (_: Throwable) {
                            }
                        }
                        if (cont.isActive) cont.resume(result)
                    }

                    @SuppressLint("SetJavaScriptEnabled")
                    with(webView.settings) {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        loadsImagesAutomatically = false
                        blockNetworkImage = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        userAgentString =
                            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                    }

                    var attempts = 0
                    fun pollDom() {
                        if (finished) return
                        attempts++
                        webView.evaluateJavascript(EXTRACTION_JS) { raw ->
                            val parsed = parseJsResult(raw)
                            if (parsed != null && (parsed.imageUrl != null || parsed.price > 0.0 || parsed.name.isNotBlank())) {
                                finish(parsed)
                            } else if (attempts < 10) {
                                mainHandler.postDelayed({ pollDom() }, 650L)
                            } else {
                                finish(null)
                            }
                        }
                    }

                    webView.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                            super.onPageFinished(view, loadedUrl)
                            mainHandler.postDelayed({ pollDom() }, 900L)
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                finish(null)
                            }
                        }
                    }

                    cont.invokeOnCancellation {
                        finish(null)
                    }

                    webView.loadUrl(url)
                }
            }
        }
    }

    internal fun parseJsResult(raw: String?): CarrefourProductHit? {
        if (raw.isNullOrBlank() || raw == "null") return null
        return try {
            // evaluateJavascript returns a JSON-encoded string literal
            val unescaped = if (raw.startsWith("\"") && raw.endsWith("\"")) {
                JSONObject("{\"v\":$raw}").getString("v")
            } else {
                raw
            }
            if (unescaped.isBlank() || unescaped == "null") return null
            val obj = JSONObject(unescaped)
            val name = obj.optString("name", "").trim()
            val imageUrl = obj.optString("image", "").trim().ifBlank { null }
            val price = obj.optDouble("price", 0.0).takeIf { !it.isNaN() && it > 0.0 } ?: 0.0
            if (name.isBlank() && imageUrl == null && price <= 0.0) null
            else CarrefourProductHit(name = name, imageUrl = imageUrl, price = price)
        } catch (_: Exception) {
            null
        }
    }

    private const val EXTRACTION_JS = """
        (function() {
          try {
            // 1. Try Next.js __NEXT_DATA__ first (most accurate structured data)
            var nextEl = document.getElementById('__NEXT_DATA__');
            if (nextEl && nextEl.textContent) {
              var txt = nextEl.textContent;
              var imgMatch = txt.match(/https?:\\?\/\\?\/[^"\\]+(?:carrefour|maf|cdn)[^"\\]+\.(?:jpg|jpeg|png|webp)/i);
              var priceMatch = txt.match(/"(?:formattedValue|price|value|discountPrice)"\s*:\s*"?(?:SAR\s*)?(\d+(?:\.\d{1,2})?)"?/i);
              var nameMatch = txt.match(/"(?:name|title|productName)"\s*:\s*"([^"]{3,120})"/);
              if (imgMatch || priceMatch) {
                return JSON.stringify({
                  name: nameMatch ? nameMatch[1] : '',
                  image: imgMatch ? imgMatch[0].replace(/\\\//g, '/') : '',
                  price: priceMatch ? parseFloat(priceMatch[1]) : 0
                });
              }
            }

            // 2. Try JSON-LD structured product data
            var lds = document.querySelectorAll('script[type="application/ld+json"]');
            for (var i = 0; i < lds.length; i++) {
              try {
                var data = JSON.parse(lds[i].textContent || '{}');
                var item = Array.isArray(data) ? data[0] : (data.itemListElement ? data.itemListElement[0].item : data);
                if (item && (item.name || item.image)) {
                  var p = item.offers ? (Array.isArray(item.offers) ? item.offers[0].price : item.offers.price) : 0;
                  var img = Array.isArray(item.image) ? item.image[0] : item.image;
                  return JSON.stringify({
                    name: item.name || '',
                    image: img || '',
                    price: parseFloat(p) || 0
                  });
                }
              } catch (e) {}
            }

            // 3. Fallback: inspect rendered product cards in DOM
            var card = document.querySelector('[data-testid*="product"], [class*="product-card"], [class*="ProductCard"], a[href*="/p/"]');
            if (card) {
              var container = card.closest('article, li, div') || card;
              var imgEl = container.querySelector('img');
              var imgSrc = imgEl ? (imgEl.getAttribute('src') || imgEl.getAttribute('data-src') || '') : '';
              var titleEl = container.querySelector('a[title], h2, h3, [data-testid*="title"], [class*="name"]');
              var title = titleEl ? (titleEl.getAttribute('title') || titleEl.textContent || '').trim() : (imgEl ? (imgEl.getAttribute('alt') || '') : '');
              var text = container.innerText || '';
              var pm = text.match(/(?:SAR|ر\.س)?\s*(\d+(?:\.\d{1,2})?)\s*(?:SAR|ر\.س)/i) || text.match(/(?:SAR|ر\.س)\s*(\d+(?:\.\d{1,2})?)/i);
              var price = pm ? parseFloat(pm[1]) : 0;
              if (title || imgSrc || price > 0) {
                return JSON.stringify({ name: title, image: imgSrc, price: price });
              }
            }
          } catch (e) {}
          return null;
        })();
    """
}
