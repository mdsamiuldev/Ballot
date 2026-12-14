package com.example

import com.example.data.local.VoterEntryEntity
import com.example.data.pdf.DemoVoterGenerator
import com.example.data.pdf.PdfVoterExtractor
import com.example.domain.search.BengaliTextNormalizer
import com.example.domain.search.MatchQuality
import com.example.domain.search.VoterSearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoterSearchAndParserTest {

    private fun makeVoter(id: Long, serial: Int, serialStr: String, name: String): VoterEntryEntity {
        return VoterEntryEntity(
            id = id,
            documentId = 1L,
            serialNumber = serial,
            serialDisplay = serialStr,
            name = name,
            normalizedName = BengaliTextNormalizer.normalizeForSearch(name),
            phoneticName = BengaliTextNormalizer.phoneticFold(name)
        )
    }

    @Test
    fun partialSearchReturnsAllBashirsAndFullSearchAutoRanksTarget() {
        val voters = listOf(
            makeVoter(1, 102, "১০২", "বশির ইসলাম"),
            makeVoter(2, 845, "৮৪৫", "আবুল বশীর আহমেদ"),
            makeVoter(3, 2481, "২৪৮১", "মোহাম্মদ বশির হোসাইন"),
            makeVoter(4, 3110, "৩১১০", "মোঃ বশির উদ্দিন"),
            makeVoter(5, 3500, "৩৫০০", "করিম মিয়া")
        )

        val allBashirs = VoterSearchEngine.search(voters, "বশির")
        assertEquals(4, allBashirs.size)

        val exactTarget = VoterSearchEngine.search(voters, "মোঃ বশির হোসেন")
        assertTrue(exactTarget.isNotEmpty())
        assertEquals(2481, exactTarget.first().entry.serialNumber)
        assertEquals(MatchQuality.EXACT_FULL, exactTarget.first().matchQuality)
    }

    @Test
    fun parsesElectionCommissionLabeledLinesAndNumberedLines() {
        val ecLines = listOf(
            "০০০১",
            "নাম: বশির ইসলাম",
            "ভোটার নং: ২৬১২৩৪৫৬৭৮৯০১",
            "পিতা: আব্দুর রহিম",
            "মাতা: ফাতেমা বেগম",
            "২৪৮১",
            "নাম: মোহাম্মদ বশির হোসাইন",
            "ভোটার নং: ২৬৯৮৭৬৫৪৩২১০৯",
            "পিতা: আলতাফ হোসেন"
        )
        val parsedEc = PdfVoterExtractor.parseLinesToVoterEntries(ecLines, documentId = 1L, pageNumber = 42)
        assertEquals(2, parsedEc.size)
        assertEquals(1, parsedEc[0].serialNumber)
        assertEquals("বশির ইসলাম", parsedEc[0].name)
        assertEquals(2481, parsedEc[1].serialNumber)
        assertEquals("মোহাম্মদ বশির হোসাইন", parsedEc[1].name)

        val numberedLines = listOf(
            "123. মোঃ বশির হোসেন",
            "124. রফিকুল ইসলাম"
        )
        val parsedNumbered = PdfVoterExtractor.parseLinesToVoterEntries(numberedLines, documentId = 2L, pageNumber = 5)
        assertEquals(2, parsedNumbered.size)
        assertEquals(123, parsedNumbered[0].serialNumber)
        assertEquals("মোঃ বশির হোসেন", parsedNumbered[0].name)
    }

    @Test
    fun demoVoterDatasetSupportsBashirAndFullMatchSearch() {
        val demoEntries = DemoVoterGenerator.buildDemoEntries(99L)
        assertTrue(demoEntries.size >= 25)

        val bashirs = VoterSearchEngine.search(demoEntries, "বশির")
        assertTrue(bashirs.size >= 5)

        val autoTarget = VoterSearchEngine.search(demoEntries, "মোহাম্মদ বশির হোসাইন")
        assertTrue(autoTarget.isNotEmpty())
        assertEquals(2481, autoTarget.first().entry.serialNumber)
        assertEquals(2, autoTarget.first().entry.pageNumber)
    }

    @Test
    fun visualOrderBengaliMatchesLogicalQuery() {
        // Simulate scrambled PDF pre-base kar order (ব + ি + শ + র)
        val brokenPdfName = "মোহাম্মদ ব\u09BFশর হোসাইন"
        val entries = listOf(makeVoter(10, 55, "৫৫", brokenPdfName))
        val found = VoterSearchEngine.search(entries, "বশির")
        assertEquals(1, found.size)
        assertEquals(55, found.first().entry.serialNumber)
    }
}
