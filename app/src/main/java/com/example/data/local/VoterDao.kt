package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VoterDao {

    @Query("SELECT * FROM voter_documents ORDER BY importedAt DESC")
    fun observeDocuments(): Flow<List<VoterDocumentEntity>>

    @Query("SELECT * FROM voter_documents WHERE id = :documentId LIMIT 1")
    suspend fun getDocumentById(documentId: Long): VoterDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: VoterDocumentEntity): Long

    @Query("DELETE FROM voter_documents WHERE id = :documentId")
    suspend fun deleteDocumentById(documentId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(entries: List<VoterEntryEntity>)

    @Query("SELECT * FROM voter_entries WHERE documentId = :documentId ORDER BY COALESCE(serialNumber, 9999999) ASC, id ASC")
    suspend fun getEntriesForDocument(documentId: Long): List<VoterEntryEntity>
}
