package com.mpcs.audit.core.model.bilingual

import kotlinx.serialization.Serializable
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

enum class AppLanguage(val tag: String) {
    TA("ta"),
    EN("en"),
    BILINGUAL("ta-u-en");

    companion object {
        fun fromTagOrDefault(tag: String?): AppLanguage =
            entries.firstOrNull { it.tag == tag } ?: EN
    }
}

/**
 * Bilingual string carrying normalized English and Tamil variants (NFC normalized).
 */
@Serializable
data class BilingualText(
    val en: String,
    val ta: String,
) {
    val isTranslationMissing: Boolean
        get() = en.isBlank() || ta.isBlank()

    fun normalized(): BilingualText = BilingualText(
        en = normalizeNfc(en).trim(),
        ta = normalizeNfc(ta).trim(),
    )

    fun primary(language: AppLanguage): String = when (language) {
        AppLanguage.TA -> ta.ifBlank { en }
        AppLanguage.EN -> en.ifBlank { ta }
        AppLanguage.BILINGUAL -> ta.ifBlank { en }
    }

    fun secondary(language: AppLanguage): String? = when (language) {
        AppLanguage.BILINGUAL -> if (en.isNotBlank() && ta.isNotBlank()) en else null
        else -> null
    }

    companion object {
        fun normalizeNfc(text: String): String =
            if (Normalizer.isNormalized(text, Normalizer.Form.NFC)) text
            else Normalizer.normalize(text, Normalizer.Form.NFC)
    }
}

/**
 * Normalizes keys across Tamil, English, and phonetic Tanglish search queries.
 */
object HeadSearchMatcher {
    private val nonAlnumTamil = Regex("""[^\p{L}\p{N}\u0B80-\u0BFF]+""")

    private val tamilToPhoneticMap: Map<Char, String> = mapOf(
        'அ' to "a", 'ஆ' to "aa", 'இ' to "i", 'ஈ' to "ee", 'உ' to "u", 'ஊ' to "oo",
        'எ' to "e", 'ஏ' to "ae", 'ஐ' to "ai", 'ஒ' to "o", 'ஓ' to "oo", 'ஔ' to "au",
        'க' to "ka", 'ங' to "nga", 'ச' to "sa", 'ஜ' to "ja", 'ஞ' to "nya",
        'ட' to "ta", 'ண' to "na", 'த' to "tha", 'ந' to "na", 'ன' to "na",
        'ப' to "pa", 'ம' to "ma", 'ய' to "ya", 'ர' to "ra", 'ற' to "ra",
        'ல' to "la", 'ள' to "la", 'ழ' to "zha", 'வ' to "va", 'ஷ' to "sha",
        'ஸ' to "sa", 'ஹ' to "ha",
        'ா' to "a", 'ி' to "i", 'ீ' to "ee", 'ு' to "u", 'ூ' to "oo",
        'ெ' to "e", 'ே' to "ae", 'ை' to "ai", 'ொ' to "o", 'ோ' to "oo",
        'ௌ' to "au", '்' to "", 'ஃ' to "h",
    )

    fun normalizeMatchKey(text: String): String =
        BilingualText.normalizeNfc(text)
            .lowercase(Locale.ROOT)
            .replace(nonAlnumTamil, " ")
            .trim()
            .replace(Regex("""\s+"""), " ")

    fun buildCombinedMatchKey(nameEn: String, nameTa: String): String {
        val enKey = normalizeMatchKey(nameEn)
        val taKey = normalizeMatchKey(nameTa)
        return listOf(enKey, taKey).filter { it.isNotEmpty() }.joinToString("|")
    }

    /**
     * Converts Tamil Unicode script into an approximate Tanglish key so typing "kaapu"
     * matches "காப்புநிதி" in dropdown search (Section 3A.3).
     */
    fun toPhoneticTanglish(tamil: String): String {
        val nfc = BilingualText.normalizeNfc(tamil)
        val sb = StringBuilder(nfc.length * 2)
        val chars = nfc.toCharArray()
        var i = 0
        while (i < chars.size) {
            val ch = chars[i]
            val next = chars.getOrNull(i + 1)
            val mapped = tamilToPhoneticMap[ch]
            if (mapped != null) {
                if (next == '்' && mapped.endsWith("a") && mapped.length >= 2) {
                    sb.append(mapped.dropLast(1))
                    i += 2
                    continue
                }
                if (next != null && next in listOf('ா', 'ி', 'ீ', 'ு', 'ூ', 'ெ', 'ே', 'ை', 'ொ', 'ோ', 'ௌ') &&
                    mapped.endsWith("a") && mapped.length >= 2
                ) {
                    sb.append(mapped.dropLast(1))
                    i++
                    continue
                }
                sb.append(mapped)
            } else {
                sb.append(ch.lowercaseChar())
            }
            i++
        }
        return sb.toString().replace(Regex("""([a-z])\1+"""), "$1")
    }

    fun matchesQuery(
        query: String,
        nameEn: String,
        nameTa: String,
        aliases: List<String> = emptyList(),
    ): Boolean {
        val q = normalizeMatchKey(query)
        if (q.isEmpty()) return true
        val phoneticQuery = q.replace(Regex("""([a-z])\1+"""), "$1")
        val enNorm = normalizeMatchKey(nameEn)
        val taNorm = normalizeMatchKey(nameTa)
        val phoneticTa = toPhoneticTanglish(nameTa)
        return enNorm.contains(q) ||
            taNorm.contains(q) ||
            phoneticTa.contains(phoneticQuery) ||
            aliases.any { normalizeMatchKey(it).contains(q) || toPhoneticTanglish(it).contains(phoneticQuery) }
    }

    fun collatorFor(language: AppLanguage): Collator = when (language) {
        AppLanguage.TA, AppLanguage.BILINGUAL -> Collator.getInstance(Locale.forLanguageTag("ta-IN"))
        AppLanguage.EN -> Collator.getInstance(Locale.ENGLISH)
    }.apply { strength = Collator.PRIMARY }
}

