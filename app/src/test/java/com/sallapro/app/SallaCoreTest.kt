package com.sallapro.app

import com.sallapro.app.data.catalog.GroceryCatalog
import com.sallapro.app.data.repository.PasswordHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SallaCoreTest {

    @Test
    fun emailValidation_acceptsValidAndRejectsInvalid() {
        assertTrue(PasswordHasher.isValidEmail("ahmed@example.com"))
        assertTrue(PasswordHasher.isValidEmail("user.name+1@domain.sa"))
        assertFalse(PasswordHasher.isValidEmail("not-an-email"))
        assertFalse(PasswordHasher.isValidEmail("missing@tld"))
        assertFalse(PasswordHasher.isValidEmail(""))
    }

    @Test
    fun passwordHashing_verifiesCorrectAndRejectsWrong() {
        val hash1 = PasswordHasher.hashPassword("Secret123!")
        val hash2 = PasswordHasher.hashPassword("Secret123!")

        assertNotEquals("Salted hashes must differ", hash1, hash2)
        assertTrue(PasswordHasher.verifyPassword("Secret123!", hash1))
        assertTrue(PasswordHasher.verifyPassword("Secret123!", hash2))
        assertFalse(PasswordHasher.verifyPassword("WrongPass", hash1))
    }

    @Test
    fun inviteCode_hasExpectedLengthAndAllowedChars() {
        val code = PasswordHasher.generateInviteCode(6)
        assertEquals(6, code.length)
        assertTrue(code.all { it in "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" })
    }

    @Test
    fun catalogAutoDetection_categorizesArabicAndEnglishItems() {
        assertEquals("الألبان والأجبان", GroceryCatalog.detectCategoryAndEmoji("حليب طازج").first)
        assertEquals("الخضار والفواكه", GroceryCatalog.detectCategoryAndEmoji("طماطم").first)
        assertEquals("المخبوزات", GroceryCatalog.detectCategoryAndEmoji("خبز توست").first)
        assertEquals("الألبان والأجبان", GroceryCatalog.detectCategoryAndEmoji("Fresh Milk").first)
        assertEquals("أخرى", GroceryCatalog.detectCategoryAndEmoji("منتج غير معروف 123").first)
    }

    @Test
    fun barcodeParser_extractsArabicNamePhotoAndCategory() {
        val sampleJson = """
            {
              "status": 1,
              "product": {
                "product_name_ar": "حليب المراعي طازج",
                "product_name": "Almarai Fresh Milk",
                "brands": "المراعي",
                "quantity": "1L",
                "image_front_small_url": "https://images.openfoodfacts.org/sample.jpg"
              }
            }
        """.trimIndent()

        val parsed = com.sallapro.app.data.barcode.BarcodeLookupService
            .parseOpenFoodFactsResponse("6281007000017", sampleJson)

        assertEquals("حليب المراعي طازج", parsed?.name)
        assertEquals("الألبان والأجبان", parsed?.category)
        assertEquals("https://images.openfoodfacts.org/sample.jpg", parsed?.photoUrl)
        assertTrue(parsed?.notes?.contains("المراعي") == true)
    }

    @Test
    fun carrefourExtractor_parsesPriceImageAndName() {
        val rawJs = "\"{\\\"name\\\":\\\"Almarai Fresh Milk 2L\\\",\\\"image\\\":\\\"https://cdn.mafrservices.com/sys-master-root/h12/milk.jpg\\\",\\\"price\\\":13.95}\""
        val hit = com.sallapro.app.data.barcode.CarrefourWebExtractor.parseJsResult(rawJs)
        assertEquals("Almarai Fresh Milk 2L", hit?.name)
        assertEquals("https://cdn.mafrservices.com/sys-master-root/h12/milk.jpg", hit?.imageUrl)
        assertEquals(13.95, hit?.price ?: 0.0, 0.001)
    }

    @Test
    fun webImageSearch_parsesOpenFoodFactsAndWikipediaHits() {
        val offJson = """
            {
              "hits": [
                {"product_name_ar": "حليب طازج", "image_front_small_url": "https://images.openfoodfacts.org/1.jpg"},
                {"product_name": "Milk", "image_front_small_url": ""}
              ]
            }
        """.trimIndent()
        val offResults = com.sallapro.app.data.search.WebImageSearchService.parseOpenFoodFactsSearchJson(offJson)
        assertEquals(1, offResults.size)
        assertEquals("https://images.openfoodfacts.org/1.jpg", offResults.first().imageUrl)

        val wikiJson = """
            {
              "query": {
                "pages": {
                  "1": {"title": "Milk", "thumbnail": {"source": "https://upload.wikimedia.org/milk.jpg"}},
                  "2": {"title": "Icon", "thumbnail": {"source": "https://upload.wikimedia.org/icon.svg"}}
                }
              }
            }
        """.trimIndent()
        val wikiResults = com.sallapro.app.data.search.WebImageSearchService.parseWikipediaImagesJson(wikiJson)
        assertEquals(1, wikiResults.size)
        assertEquals("https://upload.wikimedia.org/milk.jpg", wikiResults.first().imageUrl)
    }

    @Test
    fun bingImageParser_extractsCarrefourAndCdnUrls() {
        val sampleHtml = """<a class="iusc" m="{&quot;murl&quot;:&quot;https://cdn.mafrservices.com/11530.jpg?im=Resize=(60,60)&quot;,&quot;turl&quot;:&quot;https://ts2.mm.bing.net/th?id=OIP.abc&quot;,&quot;t&quot;:&quot;حليب المراعي&quot;}"></a>"""
        val results = com.sallapro.app.data.search.WebImageSearchService.parseBingImagesHtml(sampleHtml)
        assertEquals(1, results.size)
        assertEquals("https://cdn.mafrservices.com/11530.jpg", results.first().imageUrl)
        assertEquals("https://ts2.mm.bing.net/th?id=OIP.abc", results.first().thumbnailUrl)
        assertEquals("حليب المراعي", results.first().title)
    }

    @Test
    fun upcItemDbParser_extractsTitleImageAndPrice() {
        val sampleJson = """
            {
              "code": "OK",
              "items": [
                {
                  "title": "Almarai Fresh Milk",
                  "brand": "Almarai",
                  "lowest_recorded_price": 8.5,
                  "images": ["https://example.com/milk.jpg"]
                }
              ]
            }
        """.trimIndent()
        val parsed = com.sallapro.app.data.barcode.BarcodeLookupService
            .parseUpcItemDbResponse("6281007000017", sampleJson)
        assertEquals("Almarai Fresh Milk", parsed?.name)
        assertEquals("https://example.com/milk.jpg", parsed?.photoUrl)
        assertEquals(8.5, parsed?.estimatedPrice ?: 0.0, 0.001)
    }
}
