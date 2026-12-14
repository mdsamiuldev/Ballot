package com.example.data.pdf

/**
 * Heuristic detector & converter for legacy Bijoy (SutonnyMJ) ANSI-encoded Bengali PDFs.
 * Only activates if the extracted text clearly uses Bijoy encoding and lacks Unicode Bengali.
 */
object BijoyToUnicode {

    private val unicodeBengaliRegex = Regex("[\\u0980-\\u09FF]")

    // Common Bijoy markers for Bengali voter PDFs: bvg (নাম), wcZv (পিতা), gvZv (মাতা), †fvUvi (ভোটার)
    private val bijoySignatureRegex = Regex("(bvg|wcZv|gvZv|†fvUvi|¯^vgx|Avwg|‡gv|mv‡j|wVKvbv)")

    private val preKarSet = setOf('ি', 'ে', 'ৈ')

    private val bijoyMap = linkedMapOf(
        "Av" to "আ",
        "A" to "অ",
        "B" to "ই",
        "C" to "ঈ",
        "D" to "উ",
        "E" to "ঊ",
        "F" to "ঋ",
        "G" to "এ",
        "H" to "ঐ",
        "I" to "ও",
        "J" to "ঔ",
        "K" to "ক",
        "L" to "খ",
        "M" to "গ",
        "N" to "ঘ",
        "O" to "ঙ",
        "P" to "চ",
        "Q" to "ছ",
        "R" to "জ",
        "S" to "ঝ",
        "T" to "ঞ",
        "U" to "ট",
        "V" to "ঠ",
        "W" to "ড",
        "X" to "ঢ",
        "Y" to "ণ",
        "Z" to "ত",
        "_" to "থ",
        "`" to "দ",
        "a" to "ধ",
        "b" to "ন",
        "c" to "প",
        "d" to "ফ",
        "e" to "ব",
        "f" to "ভ",
        "g" to "ম",
        "h" to "য",
        "i" to "র",
        "j" to "ল",
        "k" to "শ",
        "l" to "ষ",
        "m" to "স",
        "n" to "হ",
        "o" to "ড়",
        "p" to "ঢ়",
        "q" to "য়",
        "r" to "ৎ",
        "s" to "ং",
        "t" to "ঃ",
        "u" to "ঁ",
        "v" to "া",
        "w" to "ি",
        "x" to "ী",
        "y" to "ু",
        "z" to "ূ",
        "~" to "ৃ",
        "‡" to "ে",
        "†" to "ে",
        "‰" to "ৈ",
        "Š" to "ৌ",
        "•" to "ৌ",
        "&" to "্",
        "ª" to "্র",
        "¨" to "্য",
        "©" to "র্",
        "|" to "।",
        "0" to "০",
        "1" to "১",
        "2" to "২",
        "3" to "৩",
        "4" to "৪",
        "5" to "৫",
        "6" to "৬",
        "7" to "৭",
        "8" to "৮",
        "9" to "৯"
    )

    fun maybeConvert(rawText: String): String {
        if (rawText.isBlank()) return rawText
        val hasUnicodeBengali = unicodeBengaliRegex.containsMatchIn(rawText)
        if (hasUnicodeBengali) return rawText
        if (!bijoySignatureRegex.containsMatchIn(rawText)) return rawText
        return convert(rawText)
    }

    fun convert(input: String): String {
        val mapped = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            if (i + 1 < input.length && input[i] == 'A' && input[i + 1] == 'v') {
                mapped.append("আ")
                i += 2
                continue
            }
            val single = input[i].toString()
            mapped.append(bijoyMap[single] ?: single)
            i++
        }
        // Reorder pre-base vowel signs (ি, ে, ৈ) after their following consonant
        val chars = mapped.toString().toCharArray()
        var idx = 0
        while (idx < chars.size - 1) {
            if (chars[idx] in preKarSet && chars[idx + 1] in '\u0995'..'\u09B9') {
                val tmp = chars[idx]
                chars[idx] = chars[idx + 1]
                chars[idx + 1] = tmp
                idx += 2
            } else {
                idx++
            }
        }
        return String(chars)
    }
}
