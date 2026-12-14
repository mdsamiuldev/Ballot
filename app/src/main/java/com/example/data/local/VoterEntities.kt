package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "voter_documents")
data class VoterDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val fileName: String,
    val localFilePath: String,
    val pageCount: Int,
    val totalVoters: Int,
    val isScannedImagePdf: Boolean = false,
    val importedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "voter_entries",
    foreignKeys = [
        ForeignKey(
            entity = VoterDocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["documentId"]),
        Index(value = ["documentId", "serialNumber"])
    ]
)
data class VoterEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val serialNumber: Int?,
    val serialDisplay: String,
    val voterNumber: String = "",
    val name: String,
    val fatherOrHusbandName: String = "",
    val motherName: String = "",
    val extraInfo: String = "",
    val pageNumber: Int = 1,
    val normalizedName: String,
    val phoneticName: String,
    val rawSnippet: String = ""
)
