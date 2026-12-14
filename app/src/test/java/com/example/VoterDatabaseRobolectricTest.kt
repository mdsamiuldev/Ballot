package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.VoterDatabase
import com.example.data.local.VoterDocumentEntity
import com.example.data.local.VoterEntryEntity
import com.example.data.pdf.PdfVoterExtractor
import com.example.domain.search.BengaliTextNormalizer
import com.example.domain.search.MatchQuality
import com.example.domain.search.VoterSearchEngine
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoterDatabaseRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: VoterDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, VoterDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun saveDocumentWithEntriesPersistsAllImportedVotersInRoom() = runBlocking {
        val dao = db.voterDao()
        val doc = VoterDocumentEntity(
            title = "ওয়ার্ড ০৪ ভোটার তালিকা",
            fileName = "ward04.pdf",
            localFilePath = "/tmp/ward04.pdf",
            pageCount = 12,
            totalVoters = 3
        )
        val entries = listOf(
            VoterEntryEntity(
                documentId = 0L,
                serialNumber = 1,
                serialDisplay = "১",
                name = "বশির ইসলাম",
                normalizedName = BengaliTextNormalizer.normalizeForSearch("বশির ইসলাম"),
                phoneticName = BengaliTextNormalizer.phoneticFold("বশির ইসলাম")
            ),
            VoterEntryEntity(
                documentId = 0L,
                serialNumber = 2481,
                serialDisplay = "২৪৮১",
                name = "মোহাম্মদ বশির হোসাইন",
                normalizedName = BengaliTextNormalizer.normalizeForSearch("মোহাম্মদ বশির হোসাইন"),
                phoneticName = BengaliTextNormalizer.phoneticFold("মোহাম্মদ বশির হোসাইন")
            ),
            VoterEntryEntity(
                documentId = 0L,
                serialNumber = 2482,
                serialDisplay = "২৪৮২",
                name = "করিম মিয়া",
                normalizedName = BengaliTextNormalizer.normalizeForSearch("করিম মিয়া"),
                phoneticName = BengaliTextNormalizer.phoneticFold("করিম মিয়া")
            )
        )

        val savedId = dao.saveDocumentWithEntries(doc, entries)
        val loaded = dao.getEntriesForDocument(savedId)
        assertEquals(3, loaded.size)
        assertEquals(3, loaded.map { it.id }.distinct().size)
        assertTrue(loaded.all { it.id > 0L })
        assertEquals("মোহাম্মদ বশির হোসাইন", loaded[1].name)
    }

    @Test
    fun realPdfImportAssignsUniqueRoomIdsAndSearchesCleanly() = runBlocking {
        PDFBoxResourceLoader.init(context)
        val tempPdf = File(context.cacheDir, "test_import.pdf")
        try {
            PDDocument().use { doc ->
                val page1 = PDPage()
                doc.addPage(page1)
                PDPageContentStream(doc, page1).use { cs ->
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA, 12f)
                    cs.newLineAtOffset(50f, 740f)
                    cs.showText("101. Abdul Karim Mia")
                    cs.newLineAtOffset(0f, -20f)
                    cs.showText("102. Bashir Islam")
                    cs.newLineAtOffset(0f, -20f)
                    cs.showText("2481. Mohammad Bashir Hossain")
                    cs.endText()
                }
                val page2 = PDPage()
                doc.addPage(page2)
                PDPageContentStream(doc, page2).use { cs ->
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA, 12f)
                    cs.newLineAtOffset(50f, 740f)
                    cs.showText("2482. Md Bashir Uddin")
                    cs.newLineAtOffset(0f, -20f)
                    cs.showText("2483. Rahim Mia")
                    cs.endText()
                }
                doc.save(tempPdf)
            }

            val extracted = PdfVoterExtractor.extractFromFile(
                context = context,
                pdfFile = tempPdf,
                documentId = 0L,
                onProgress = { _, _, _ -> }
            )
            assertEquals(2, extracted.pageCount)
            assertEquals(5, extracted.entries.size)

            val dao = db.voterDao()
            val docId = dao.saveDocumentWithEntries(
                VoterDocumentEntity(
                    title = "টেস্ট পিডিএফ",
                    fileName = "test_import.pdf",
                    localFilePath = tempPdf.absolutePath,
                    pageCount = extracted.pageCount,
                    totalVoters = extracted.entries.size
                ),
                extracted.entries
            )
            val persisted = dao.getEntriesForDocument(docId)
            assertEquals(5, persisted.size)
            assertEquals(persisted.size, persisted.map { it.id }.distinct().size)
            assertTrue(persisted.all { it.id > 0L })

            val bashirResults = VoterSearchEngine.search(persisted, "বশির")
            assertEquals(3, bashirResults.size)

            val exactResults = VoterSearchEngine.search(persisted, "মোঃ বশির হোসাইন")
            assertTrue(exactResults.isNotEmpty())
            assertEquals(2481, exactResults.first().entry.serialNumber)
            assertEquals(MatchQuality.EXACT_FULL, exactResults.first().matchQuality)
        } finally {
            tempPdf.delete()
        }
    }
}
