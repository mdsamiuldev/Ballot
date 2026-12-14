package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VoterDao {

    @Query("SELECT * FROM voter_documents ORDER BY importedAt DESC")
    fun observeDocuments(): Flow<List<VoterDocumentEntity>>

    @Query("SELECT * FROM voter_documents WHERE id = :documentId LIMIT 1")
    suspend fun getDocumentById(documentId: Long): VoterDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDocument(document: VoterDocumentEntity): Long

    @Update
    suspend fun updateDocument(document: VoterDocumentEntity)

    @Query("DELETE FROM voter_documents WHERE id = :documentId")
    suspend fun deleteDocumentById(documentId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(entries: List<VoterEntryEntity>)

    @Transaction
    suspend fun saveDocumentWithEntries(
        document: VoterDocumentEntity,
        entries: List<VoterEntryEntity>
    ): Long {
        val docId = insertDocument(document)
        if (entries.isNotEmpty()) {
            val boundEntries = entries.map { it.copy(documentId = docId) }
            boundEntries.chunked(500).forEach { batch ->
                insertEntries(batch)
            }
        }
        return docId
    }

    @Query("SELECT * FROM voter_entries WHERE documentId = :documentId ORDER BY COALESCE(serialNumber, 9999999) ASC, id ASC")
    suspend fun getEntriesForDocument(documentId: Long): List<VoterEntryEntity>
}
