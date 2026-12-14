package com.example.domain.search

import com.example.data.local.VoterEntryEntity
import kotlin.math.abs
import kotlin.math.min

enum class MatchQuality {
    EXACT_FULL,
    STRONG_ALL_TOKENS,
    PARTIAL_MATCH,
    SERIAL_OR_ID_MATCH
}

data class VoterSearchResult(
    val entry: VoterEntryEntity,
    val score: Int,
    val matchQuality: MatchQuality,
    val matchedTokenCount: Int,
    val totalQueryTokens: Int
)

object VoterSearchEngine {

    fun search(
        entries: List<VoterEntryEntity>,
        rawQuery: String,
        onlyStrongMatches: Boolean = false
    ): List<VoterSearchResult> {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            return entries.take(250).map {
                VoterSearchResult(
                    entry = it,
                    score = 0,
                    matchQuality = MatchQuality.PARTIAL_MATCH,
                    matchedTokenCount = 0,
                    totalQueryTokens = 0
                )
            }
        }

        val asciiDigitsQuery = BengaliTextNormalizer.bengaliDigitsToAscii(trimmed)
            .filter { it.isDigit() }

        if (BengaliTextNormalizer.isMostlyNumeric(trimmed) && asciiDigitsQuery.isNotEmpty()) {
            return searchNumeric(entries, asciiDigitsQuery)
        }

        val queryTokens = BengaliTextNormalizer.normalizeTokens(trimmed)
        if (queryTokens.isEmpty()) return emptyList()

        val queryNormalizedFull = queryTokens.joinToString(" ")
        val queryPhoneticTokens = queryTokens.map { BengaliTextNormalizer.phoneticFold(it) }
        val queryPhoneticFull = queryPhoneticTokens.joinToString(" ")

        val results = ArrayList<VoterSearchResult>(min(entries.size, 200))

        for (entry in entries) {
            val nameNorm = entry.normalizedName
            val nameTokens = if (nameNorm.isEmpty()) emptyList() else nameNorm.split(' ')
            val phoneticTokens = if (entry.phoneticName.isEmpty()) emptyList() else entry.phoneticName.split(' ')

            // Check exact full match
            if (nameNorm == queryNormalizedFull) {
                results.add(
                    VoterSearchResult(
                        entry = entry,
                        score = 10_000,
                        matchQuality = MatchQuality.EXACT_FULL,
                        matchedTokenCount = queryTokens.size,
                        totalQueryTokens = queryTokens.size
                    )
                )
                continue
            }

            if (entry.phoneticName == queryPhoneticFull && queryPhoneticFull.isNotEmpty()) {
                results.add(
                    VoterSearchResult(
                        entry = entry,
                        score = 9_600,
                        matchQuality = MatchQuality.EXACT_FULL,
                        matchedTokenCount = queryTokens.size,
                        totalQueryTokens = queryTokens.size
                    )
                )
                continue
            }

            // Token-by-token scoring
            var matchedCount = 0
            var tokenScore = 0
            var exactTokenHits = 0
            var phoneticHits = 0

            for (idx in queryTokens.indices) {
                val qTok = queryTokens[idx]
                val qPhon = queryPhoneticTokens[idx]

                var bestTokScore = 0
                for (nIdx in nameTokens.indices) {
                    val nTok = nameTokens[nIdx]
                    val nPhon = phoneticTokens.getOrNull(nIdx) ?: ""

                    val s = when {
                        nTok == qTok -> {
                            exactTokenHits++
                            120
                        }
                        nPhon == qPhon && qPhon.isNotEmpty() -> {
                            phoneticHits++
                            105
                        }
                        nTok.startsWith(qTok) || qTok.startsWith(nTok) -> 85
                        nPhon.startsWith(qPhon) && qPhon.length >= 2 -> 75
                        nTok.contains(qTok) && qTok.length >= 2 -> 60
                        qPhon.length >= 3 && nPhon.length >= 3 && levenshtein(qPhon, nPhon) <= 1 -> 65
                        else -> 0
                    }
                    if (s > bestTokScore) bestTokScore = s
                }

                if (bestTokScore > 0) {
                    matchedCount++
                    tokenScore += bestTokScore
                }
            }

            // Also check voter number / father name / raw snippet if name had 0 hits or as fallback
            if (matchedCount == 0 && asciiDigitsQuery.isNotEmpty()) {
                val voterDigits = BengaliTextNormalizer.bengaliDigitsToAscii(entry.voterNumber)
                if (voterDigits.contains(asciiDigitsQuery)) {
                    results.add(
                        VoterSearchResult(
                            entry = entry,
                            score = 4_000,
                            matchQuality = MatchQuality.SERIAL_OR_ID_MATCH,
                            matchedTokenCount = 1,
                            totalQueryTokens = queryTokens.size
                        )
                    )
                }
                continue
            }

            if (matchedCount == 0) {
                // Secondary check in father/husband/mother name
                val familyNorm = BengaliTextNormalizer.normalizeForSearch(
                    "${entry.fatherOrHusbandName} ${entry.motherName}"
                )
                if (queryTokens.all { familyNorm.contains(it) }) {
                    results.add(
                        VoterSearchResult(
                            entry = entry,
                            score = 1_500,
                            matchQuality = MatchQuality.PARTIAL_MATCH,
                            matchedTokenCount = queryTokens.size,
                            totalQueryTokens = queryTokens.size
                        )
                    )
                }
                continue
            }

            val allTokensMatched = matchedCount == queryTokens.size
            if (onlyStrongMatches && !allTokensMatched) continue

            val quality = when {
                allTokensMatched && nameTokens.size == queryTokens.size -> MatchQuality.EXACT_FULL
                allTokensMatched -> MatchQuality.STRONG_ALL_TOKENS
                else -> MatchQuality.PARTIAL_MATCH
            }

            // Bonus for matching all tokens and having similar token count (avoids extra unrelated middle names outranking exact fit)
            val lengthPenalty = abs(nameTokens.size - queryTokens.size) * 15
            val orderedBonus = if (allTokensMatched && nameNorm.contains(queryNormalizedFull)) 500 else 0
            val baseTier = when (quality) {
                MatchQuality.EXACT_FULL -> 9_000
                MatchQuality.STRONG_ALL_TOKENS -> 7_000
                MatchQuality.PARTIAL_MATCH -> 2_000 + (matchedCount * 500)
                MatchQuality.SERIAL_OR_ID_MATCH -> 4_000
            }

            val finalScore = baseTier + tokenScore + orderedBonus - lengthPenalty
            results.add(
                VoterSearchResult(
                    entry = entry,
                    score = finalScore,
                    matchQuality = quality,
                    matchedTokenCount = matchedCount,
                    totalQueryTokens = queryTokens.size
                )
            )
        }

        results.sortWith(
            compareByDescending<VoterSearchResult> { it.score }
                .thenBy { it.entry.serialNumber ?: Int.MAX_VALUE }
                .thenBy { it.entry.id }
        )
        return results
    }

    private fun searchNumeric(
        entries: List<VoterEntryEntity>,
        digitsQuery: String
    ): List<VoterSearchResult> {
        val targetInt = digitsQuery.toIntOrNull()
        val matches = ArrayList<VoterSearchResult>()

        for (entry in entries) {
            val serialAscii = entry.serialNumber?.toString()
                ?: BengaliTextNormalizer.bengaliDigitsToAscii(entry.serialDisplay).filter { it.isDigit() }
            val voterAscii = BengaliTextNormalizer.bengaliDigitsToAscii(entry.voterNumber)

            val score = when {
                targetInt != null && entry.serialNumber == targetInt -> 10_000
                serialAscii == digitsQuery -> 9_800
                serialAscii.startsWith(digitsQuery) -> 7_500
                voterAscii == digitsQuery -> 7_000
                voterAscii.contains(digitsQuery) -> 5_000
                serialAscii.contains(digitsQuery) -> 4_000
                else -> 0
            }

            if (score > 0) {
                matches.add(
                    VoterSearchResult(
                        entry = entry,
                        score = score,
                        matchQuality = MatchQuality.SERIAL_OR_ID_MATCH,
                        matchedTokenCount = 1,
                        totalQueryTokens = 1
                    )
                )
            }
        }

        matches.sortWith(
            compareByDescending<VoterSearchResult> { it.score }
                .thenBy { it.entry.serialNumber ?: Int.MAX_VALUE }
        )
        return matches
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length

        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)

        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
