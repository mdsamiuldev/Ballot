package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.VoterDatabase
import com.example.data.local.VoterDocumentEntity
import com.example.data.local.VoterEntryEntity
import com.example.domain.search.BengaliTextNormalizer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoterDatabaseRobolectricTest {

    private lateinit var db: VoterDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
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
        assertEquals("মোহাম্মদ বশির হোসাইন", loaded[1].name)
    }
}
