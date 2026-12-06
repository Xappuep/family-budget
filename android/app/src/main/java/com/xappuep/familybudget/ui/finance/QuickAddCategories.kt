package com.xappuep.familybudget.ui.finance

/** PWA `QUICK_ADD_CATEGORIES` — hint chips only, not a Category entity. */
object QuickAddCategories {
    val expense =
        listOf(
            "Продукты",
            "Жильё",
            "Коммунальные услуги",
            "Транспорт",
            "Здоровье",
            "Образование",
            "Дети",
            "Одежда",
            "Развлечения",
            "Путешествия",
            "Кредиты",
            "Другое",
        )

    val income =
        listOf(
            "Зарплата",
            "Подработка",
            "Продажи",
            "Подарки",
            "Другое",
        )

    fun forType(type: String): List<String> =
        if (type == "income") income else expense
}
