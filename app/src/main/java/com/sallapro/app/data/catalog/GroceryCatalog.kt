package com.sallapro.app.data.catalog

data class CatalogProduct(
    val nameAr: String,
    val nameEn: String,
    val category: String,
    val emoji: String,
    val defaultUnit: String,
    val suggestedPrice: Double
)

data class StorePreset(
    val nameAr: String,
    val nameEn: String,
    val emoji: String,
    val colorHex: Long
)

object GroceryCatalog {

    val categories = listOf(
        "الخضار والفواكه",
        "الألبان والأجبان",
        "اللحوم والدواجن",
        "المخبوزات",
        "المشروبات",
        "المعلبات والحبوب",
        "المنظفات والمنزل",
        "العناية الشخصية",
        "المجمدات والوجبات",
        "أخرى"
    )

    val units = listOf("حبة", "كيلو", "لتر", "علبة", "كرتون", "كيس", "عبوة", "ربطة")

    val storePresets = listOf(
        StorePreset("بنده", "Panda", "🐼", 0xFF0F766E),
        StorePreset("الدانوب", "Danube", "🏪", 0xFF1D4ED8),
        StorePreset("أسواق التميمي", "Tamimi Markets", "🛒", 0xFFB91C1C),
        StorePreset("كارفور", "Carrefour", "🛍️", 0xFF0369A1),
        StorePreset("سوق الخضار", "Produce Market", "🥬", 0xFF15803D),
        StorePreset("صيدلية النهدي", "Nahdi Pharmacy", "💊", 0xFF7E22CE),
        StorePreset("المخبز", "Bakery", "🥖", 0xFFB45309),
        StorePreset("البقالة", "Corner Store", "🏠", 0xFF334155)
    )

    val products = listOf(
        // الخضار والفواكه
        CatalogProduct("طماطم", "Tomatoes", "الخضار والفواكه", "🍅", "كيلو", 7.0),
        CatalogProduct("خيار", "Cucumber", "الخضار والفواكه", "🥒", "كيلو", 6.0),
        CatalogProduct("بطاطس", "Potatoes", "الخضار والفواكه", "🥔", "كيلو", 5.5),
        CatalogProduct("بصل", "Onions", "الخضار والفواكه", "🧅", "كيلو", 5.0),
        CatalogProduct("تفاح أحمر", "Red Apples", "الخضار والفواكه", "🍎", "كيلو", 11.0),
        CatalogProduct("موز", "Bananas", "الخضار والفواكه", "🍌", "كيلو", 7.5),
        CatalogProduct("برتقال", "Oranges", "الخضار والفواكه", "🍊", "كيلو", 8.0),
        CatalogProduct("خس", "Lettuce", "الخضار والفواكه", "🥬", "حبة", 5.0),
        CatalogProduct("جزر", "Carrots", "الخضار والفواكه", "🥕", "كيلو", 6.0),
        CatalogProduct("ليمون", "Lemons", "الخضار والفواكه", "🍋", "كيلو", 9.0),
        CatalogProduct("فراولة", "Strawberries", "الخضار والفواكه", "🍓", "علبة", 14.0),
        CatalogProduct("أفوكادو", "Avocado", "الخضار والفواكه", "🥑", "حبة", 6.0),

        // الألبان والأجبان
        CatalogProduct("حليب طازج", "Fresh Milk", "الألبان والأجبان", "🥛", "لتر", 7.5),
        CatalogProduct("لبن طازج", "Laban", "الألبان والأجبان", "🥛", "لتر", 8.0),
        CatalogProduct("جبن شيدر", "Cheddar Cheese", "الألبان والأجبان", "🧀", "علبة", 18.0),
        CatalogProduct("جبن كريمي", "Cream Cheese", "الألبان والأجبان", "🧀", "علبة", 16.0),
        CatalogProduct("زبادي", "Yogurt", "الألبان والأجبان", "🥣", "علبة", 3.0),
        CatalogProduct("زبدة غير مملحة", "Unsalted Butter", "الألبان والأجبان", "🧈", "عبوة", 12.0),
        CatalogProduct("بيض بلدي", "Eggs", "الألبان والأجبان", "🥚", "كرتون", 22.0),

        // اللحوم والدواجن
        CatalogProduct("صدور دجاج", "Chicken Breast", "اللحوم والدواجن", "🍗", "كيلو", 34.0),
        CatalogProduct("لحم مفروم", "Ground Beef", "اللحوم والدواجن", "🥩", "كيلو", 48.0),
        CatalogProduct("سمك سلمون", "Salmon Fillet", "اللحوم والدواجن", "🐟", "كيلو", 68.0),
        CatalogProduct("دجاج كامل طازج", "Whole Chicken", "اللحوم والدواجن", "🍗", "حبة", 21.0),

        // المخبوزات
        CatalogProduct("خبز توست بر", "Whole Wheat Toast", "المخبوزات", "🍞", "كيس", 6.5),
        CatalogProduct("خبز عربي", "Arabic Bread", "المخبوزات", "🫓", "ربطة", 3.0),
        CatalogProduct("كرواسون", "Croissant", "المخبوزات", "🥐", "علبة", 14.0),
        CatalogProduct("صامولي", "Sandwich Rolls", "المخبوزات", "🥖", "كيس", 4.0),

        // المشروبات
        CatalogProduct("ماء شرب", "Drinking Water", "المشروبات", "💧", "كرتون", 18.0),
        CatalogProduct("عصير برتقال طازج", "Orange Juice", "المشروبات", "🧃", "لتر", 12.0),
        CatalogProduct("قهوة عربية", "Arabic Coffee", "المشروبات", "☕", "كيس", 35.0),
        CatalogProduct("شاي أحمر", "Black Tea", "المشروبات", "🫖", "علبة", 19.0),

        // المعلبات والحبوب
        CatalogProduct("أرز بسمتي", "Basmati Rice", "المعلبات والحبوب", "🍚", "كيس", 42.0),
        CatalogProduct("مكرونة", "Pasta", "المعلبات والحبوب", "🍝", "كيس", 6.5),
        CatalogProduct("زيت زيتون بكر", "Extra Virgin Olive Oil", "المعلبات والحبوب", "🫒", "عبوة", 38.0),
        CatalogProduct("تونة", "Canned Tuna", "المعلبات والحبوب", "🥫", "علبة", 7.5),
        CatalogProduct("عسل طبيعي", "Natural Honey", "المعلبات والحبوب", "🍯", "عبوة", 45.0),
        CatalogProduct("شوفان", "Oats", "المعلبات والحبوب", "🥣", "علبة", 14.0),
        CatalogProduct("سكر أبيض", "White Sugar", "المعلبات والحبوب", "🧂", "كيس", 12.0),

        // المنظفات والمنزل
        CatalogProduct("مسحوق غسيل", "Laundry Detergent", "المنظفات والمنزل", "🧺", "عبوة", 49.0),
        CatalogProduct("سائل غسيل الصحون", "Dish Soap", "المنظفات والمنزل", "🫧", "عبوة", 15.0),
        CatalogProduct("مناديل ورقية", "Facial Tissues", "المنظفات والمنزل", "🧻", "كرتون", 24.0),
        CatalogProduct("أكياس نفايات", "Trash Bags", "المنظفات والمنزل", "🗑️", "ربطة", 11.0),

        // العناية الشخصية
        CatalogProduct("شامبو", "Shampoo", "العناية الشخصية", "🧴", "عبوة", 24.0),
        CatalogProduct("معجون أسنان", "Toothpaste", "العناية الشخصية", "🪥", "عبوة", 14.0),
        CatalogProduct("صابون يدين", "Hand Wash", "العناية الشخصية", "🧼", "عبوة", 16.0)
    )

    fun detectCategoryAndEmoji(itemName: String): Pair<String, String> {
        val lower = itemName.trim().lowercase()
        val exactOrMatch = products.firstOrNull {
            lower.contains(it.nameAr.lowercase()) ||
                it.nameAr.lowercase().contains(lower) && lower.length >= 2 ||
                lower.contains(it.nameEn.lowercase())
        }
        if (exactOrMatch != null) {
            return exactOrMatch.category to exactOrMatch.emoji
        }
        return when {
            listOf("طماطم", "خيار", "بطاط", "بصل", "ثوم", "تفاح", "موز", "برتقال", "خضار", "فاكه", "فواك", "tomato", "apple", "banana", "fruit", "veg").any { lower.contains(it) } ->
                "الخضار والفواكه" to "🥬"
            listOf("حليب", "لبن", "جبن", "زبادي", "زبد", "بيض", "قشط", "milk", "cheese", "butter", "egg", "yogurt").any { lower.contains(it) } ->
                "الألبان والأجبان" to "🥛"
            listOf("دجاج", "لحم", "سمك", "تونة", "ستيك", "chicken", "beef", "meat", "fish").any { lower.contains(it) } ->
                "اللحوم والدواجن" to "🍗"
            listOf("خبز", "توست", "كرواسون", "صامولي", "كيك", "bread", "toast", "bakery").any { lower.contains(it) } ->
                "المخبوزات" to "🥖"
            listOf("ماء", "موية", "عصير", "قهو", "شاي", "بيبسي", "كولا", "water", "juice", "coffee", "tea").any { lower.contains(it) } ->
                "المشروبات" to "🧃"
            listOf("رز", "أرز", "مكرون", "زيت", "سكر", "ملح", "دقيق", "طحين", "عدس", "فول", "rice", "pasta", "oil", "sugar").any { lower.contains(it) } ->
                "المعلبات والحبوب" to "🍚"
            listOf("صابون", "غسيل", "مناديل", "كلور", "منظف", "أكياس", "detergent", "tissue", "soap", "clean").any { lower.contains(it) } ->
                "المنظفات والمنزل" to "🫧"
            listOf("شامبو", "معجون", "فرشاة", "كريم", "عطر", "shampoo", "toothpaste", "lotion").any { lower.contains(it) } ->
                "العناية الشخصية" to "🧴"
            else -> "أخرى" to "🛍️"
        }
    }
}
