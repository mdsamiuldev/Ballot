package com.example.domain.search

object BengaliTextNormalizer {

    private val bengaliToAsciiDigitMap = mapOf(
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9'
    )

    private val asciiToBengaliDigitMap = mapOf(
        '0' to '০', '1' to '১', '2' to '২', '3' to '৩', '4' to '৪',
        '5' to '৫', '6' to '৬', '7' to '৭', '8' to '৮', '9' to '৯'
    )

    private val canonicalTokenMap = mapOf(
        // Mohammad variants
        "মোঃ" to "মোহাম্মদ",
        "মো" to "মোহাম্মদ",
        "মোহাম্মদ" to "মোহাম্মদ",
        "মোহাম্মাদ" to "মোহাম্মদ",
        "মুহাম্মদ" to "মোহাম্মদ",
        "মুহাম্মাদ" to "মোহাম্মদ",
        "মহাম্মদ" to "মোহাম্মদ",
        "md" to "মোহাম্মদ",
        "mohammad" to "মোহাম্মদ",
        "muhammad" to "মোহাম্মদ",
        "mohammed" to "মোহাম্মদ",
        "muhammed" to "মোহাম্মদ",
        // Hossain / Hosen variants
        "হোসাইন" to "হোসেন",
        "হোসেন" to "হোসেন",
        "হুসাইন" to "হোসেন",
        "হুসেন" to "হোসেন",
        "হোছাইন" to "হোসেন",
        "হোছেন" to "হোসেন",
        "হুছাইন" to "হোসেন",
        "hossain" to "হোসেন",
        "hosen" to "হোসেন",
        "husain" to "হোসেন",
        "hussain" to "হোসেন",
        "hosain" to "হোসেন",
        // Bashir variants
        "বশির" to "বশির",
        "বশীর" to "বশির",
        "বসির" to "বশির",
        "বসীর" to "বশির",
        "bashir" to "বশির",
        "basir" to "বশির",
        // Islam variants
        "ইসলাম" to "ইসলাম",
        "ইছলাম" to "ইসলাম",
        "islam" to "ইসলাম",
        // Ahmed variants
        "আহমেদ" to "আহমেদ",
        "আহমদ" to "আহমেদ",
        "আহম্মদ" to "আহমেদ",
        "আহম্মেদ" to "আহমেদ",
        "ahmed" to "আহমেদ",
        "ahmad" to "আহমেদ",
        // Rahman variants
        "রহমান" to "রহমান",
        "রহ্মান" to "রহমান",
        "rahman" to "রহমান",
        // Uddin variants
        "উদ্দিন" to "উদ্দিন",
        "উদ্দীন" to "উদ্দিন",
        "uddin" to "উদ্দিন",
        // Ali variants
        "আলী" to "আলী",
        "আলি" to "আলী",
        "ali" to "আলী",
        // Mia / Miah variants
        "মিয়া" to "মিয়া",
        "মিঞা" to "মিয়া",
        "মিয়া" to "মিয়া",
        "mia" to "মিয়া",
        "miah" to "মিয়া",
        // Begum / Khatun / Akter
        "বেগম" to "বেগম",
        "begum" to "বেগম",
        "খাতুন" to "খাতুন",
        "খাতূন" to "খাতুন",
        "khatun" to "খাতুন",
        "আক্তার" to "আক্তার",
        "আকতার" to "আক্তার",
        "আখতার" to "আক্তার",
        "akter" to "আক্তার",
        "akhtar" to "আক্তার",
        // Sheikh / Chowdhury
        "শেখ" to "শেখ",
        "সেখ" to "শেখ",
        "sheikh" to "শেখ",
        "চৌধুরী" to "চৌধুরী",
        "চৌধুরি" to "চৌধুরী",
        "chowdhury" to "চৌধুরী",
        // Karim / Rahim
        "করিম" to "করিম",
        "করীম" to "করিম",
        "karim" to "করিম",
        "রহিম" to "রহিম",
        "রহীম" to "রহিম",
        "rahim" to "রহিম"
    )

    private val punctuationRegex = Regex("[\\p{Punct}।॥‘’“”•·\\u200B\\u200C\\u200D\\uFEFF]+")
    private val whitespaceRegex = Regex("\\s+")
    private val preBaseVowelSigns = setOf('ি', 'ে', 'ৈ')
    private val bengaliMatras = setOf('া', 'ি', 'ী', 'ু', 'ূ', 'ৃ', 'ে', 'ৈ', 'ো', 'ৌ', '্', 'ঁ', 'ং', 'ঃ')

    fun bengaliDigitsToAscii(input: String): String {
        if (input.isEmpty()) return input
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(bengaliToAsciiDigitMap[ch] ?: ch)
        }
        return sb.toString()
    }

    fun asciiDigitsToBengali(input: String): String {
        if (input.isEmpty()) return input
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(asciiToBengaliDigitMap[ch] ?: ch)
        }
        return sb.toString()
    }

    /**
     * Repairs common visual-order Bengali PDF extraction artifacts where pre-base vowel signs
     * (ি, ে, ৈ) appear before a consonant at word start or after whitespace.
     */
    fun fixVisualOrderBengali(input: String): String {
        if (input.isEmpty()) return input
        val decomposed = input
            .replace("\u09AF\u09BC", "\u09DF")
            .replace("\u09A1\u09BC", "\u09DC")
            .replace("\u09A2\u09BC", "\u09DD")

        val tokens = decomposed.split(whitespaceRegex)
        return tokens.joinToString(" ") { word ->
            if (word.length >= 2 && word[0] in preBaseVowelSigns && isBengaliConsonant(word[1])) {
                val chars = word.toCharArray()
                var i = 0
                while (i < chars.size - 1) {
                    if (chars[i] in preBaseVowelSigns && isBengaliConsonant(chars[i + 1])) {
                        val v = chars[i]
                        chars[i] = chars[i + 1]
                        chars[i + 1] = v
                        i += 2
                    } else {
                        i++
                    }
                }
                String(chars)
            } else {
                word
            }
        }
    }

    private fun isBengaliConsonant(ch: Char): Boolean {
        return ch in '\u0995'..'\u09B9' || ch == '\u09DC' || ch == '\u09DD' || ch == '\u09DF'
    }

    fun normalizeTokens(input: String): List<String> {
        val repaired = fixVisualOrderBengali(input)
        val cleaned = bengaliDigitsToAscii(repaired)
            .lowercase()
            .replace(punctuationRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()
        if (cleaned.isEmpty()) return emptyList()

        return cleaned.split(' ')
            .filter { it.isNotBlank() }
            .map { token -> canonicalTokenMap[token] ?: token }
    }

    fun normalizeForSearch(input: String): String {
        return normalizeTokens(input).joinToString(" ")
    }

    fun phoneticFold(input: String): String {
        val base = normalizeForSearch(input)
        if (base.isEmpty()) return ""
        val sb = StringBuilder(base.length)
        for (ch in base) {
            when (ch) {
                'ী' -> sb.append('ি')
                'ূ' -> sb.append('ু')
                'য' -> sb.append('জ')
                'য়' -> sb.append('য')
                'শ', 'ষ' -> sb.append('স')
                'ণ' -> sb.append('ন')
                'ড়', 'ঢ়' -> sb.append('র')
                'ৎ' -> sb.append('ত')
                'ং' -> sb.append('ঙ')
                'ছ' -> sb.append('স')
                'খ' -> sb.append('ক')
                'ভ' -> sb.append('ব')
                'ফ' -> sb.append('প')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Strips Bengali vowel matras after phonetic folding so even scrambled PDF vowel ordering
     * (e.g., বিশর vs বশির) maps to the exact same consonant skeleton (বসর).
     */
    fun consonantSkeleton(input: String): String {
        val folded = phoneticFold(input)
        if (folded.isEmpty()) return ""
        val sb = StringBuilder(folded.length)
        for (ch in folded) {
            if (ch !in bengaliMatras) {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun isMostlyNumeric(query: String): Boolean {
        val ascii = bengaliDigitsToAscii(query).trim()
        if (ascii.isEmpty()) return false
        val digits = ascii.count { it.isDigit() }
        return digits > 0 && digits >= (ascii.length * 0.6)
    }
}
