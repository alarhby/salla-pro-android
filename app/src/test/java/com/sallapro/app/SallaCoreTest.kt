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
}
