package com.nexo.family.data

import java.util.Locale

object FamilyWordGameRules {
    val defaultDictionary: Set<String> = setOf(
        "КОТ", "ТОК", "КИТ", "ТОРТ", "ТРАВА", "АРБУЗ", "ЗИМА", "АПТЕКА",
        "АВТОР", "РЫБА", "АНАНАС", "СОК", "КОШКА", "АКУЛА", "АВТОБУС",
        "САМОЛЕТ", "САМОЛЁТ", "ТЕЛЕФОН", "НОСОРОГ", "ГОРОД", "ДОМ", "МОРЕ", "ЕЖ", "ЁЖ", "ЁЖ",
        "ЖУК", "КРАБ", "БАНАН", "СОЛНЦЕ", "ЕЛЬ", "ЛУНА", "СЛОН",
        "НОГА", "ЗАЯЦ", "ЦИРК", "РАК", "КАРТА", "АИСТ", "ТУЧА",
        "АПЕЛЬСИН", "НОС", "СЫР", "РОЗА", "РУКА", "АЛМАЗ"
    )

    fun normalize(raw: String): String =
        raw.uppercase(Locale("ru")).filter { it in 'А'..'Я' || it == 'Ё' }

    fun effectiveLastLetter(raw: String): Char? =
        normalize(raw).trimEnd('Ь', 'Ъ', 'Ы').lastOrNull()

    fun isValidChainMove(
        raw: String,
        requiredFirstLetter: Char,
        usedWords: Set<String>,
        dictionary: Set<String> = defaultDictionary
    ): Boolean {
        val word = normalize(raw)
        if (word.length < 2 || word !in dictionary) return false
        if (word.first() != requiredFirstLetter.uppercaseChar()) return false
        if (word in usedWords.map(::normalize).toSet()) return false
        return effectiveLastLetter(word) != null
    }
}
