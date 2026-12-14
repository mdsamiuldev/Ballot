package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.VoterDao
import com.example.data.local.VoterDocumentEntity
import com.example.data.local.VoterEntryEntity
import com.example.data.pdf.DemoVoterGenerator
import com.example.data.pdf.PdfVoterExtractor
import com.example.domain.search.VoterSearchEngine
import com.example.domain.search.VoterSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ImportProgress(
    val fileName: String,
    val currentPage: Int,
    val totalPages: Int,
    val votersParsed: Int
)

class VoterRepository(
    private val context: Context,
    private val dao: VoterDao
) {
    private val entryCache = LinkedHashMap<Long, List<VoterEntryEntity>>()

    val documentsFlow: Flow<List<VoterDocumentEntity>> = dao.observeDocuments()

    suspend fun importPdf(
        uri: Uri,
        onProgress: (ImportProgress) -> Unit
    ): Result<VoterDocumentEntity> = withContext(Dispatchers.IO) {
        try {
            val fileName = resolveFileName(uri) ?: "voter_list_${System.currentTimeMillis()}.pdf"
            val title = fileName.substringBeforeLast('.').ifBlank { fileName }

            val pdfDir = File(context.filesDir, "voter_pdfs").apply { mkdirs() }
            val destFile = File(pdfDir, "${UUID.randomUUID()}.pdf")

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext Result.failure(IllegalStateException("পিডিএফ ফাইলটি পড়া যায়নি।"))

            if (destFile.length() == 0L) {
                destFile.delete()
                return@withContext Result.failure(IllegalStateException("পিডিএফ ফাইলটি খালি।"))
            }

            onProgress(ImportProgress(fileName = fileName, currentPage = 0, totalPages = 1, votersParsed = 0))

            // Insert preliminary document to obtain ID, then update with final counts
            val placeholderDoc = VoterDocumentEntity(
                title = title,
                fileName = fileName,
                localFilePath = destFile.absolutePath,
                pageCount = 0,
                totalVoters = 0
            )
            val docId = dao.insertDocument(placeholderDoc)

            val extracted = try {
                PdfVoterExtractor.extractFromFile(
                    context = context,
                    pdfFile = destFile,
                    documentId = docId,
                    onProgress = { page, total, found ->
                        onProgress(
                            ImportProgress(
                                fileName = fileName,
                                currentPage = page,
                                totalPages = total.coerceAtLeast(1),
                                votersParsed = found
                            )
                        )
                    }
                )
            } catch (e: Exception) {
                dao.deleteDocumentById(docId)
                destFile.delete()
                return@withContext Result.failure(e)
            }

            // Batch insert parsed voter entries for smooth SQLite performance on 4,000+ rows
            extracted.entries.chunked(500).forEach { batch ->
                dao.insertEntries(batch)
            }

            val finalDoc = placeholderDoc.copy(
                id = docId,
                pageCount = extracted.pageCount,
                totalVoters = extracted.entries.size,
                isScannedImagePdf = extracted.isScannedImagePdf
            )
            dao.insertDocument(finalDoc)
            entryCache[docId] = extracted.entries

            Result.success(finalDoc)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun loadDemoVoterDocument(): Result<VoterDocumentEntity> = withContext(Dispatchers.IO) {
        try {
            val pdfDir = File(context.filesDir, "voter_pdfs").apply { mkdirs() }
            val destFile = File(pdfDir, "demo_${UUID.randomUUID()}.pdf")
            DemoVoterGenerator.writeDemoPdfFile(destFile)

            val doc = VoterDocumentEntity(
                title = "ডেমো ভোটার তালিকা (টেস্ট)",
                fileName = "demo_voter_list.pdf",
                localFilePath = destFile.absolutePath,
                pageCount = DemoVoterGenerator.TOTAL_PAGES,
                totalVoters = DemoVoterGenerator.seeds.size,
                isScannedImagePdf = false
            )
            val docId = dao.insertDocument(doc)
            val entries = DemoVoterGenerator.buildDemoEntries(docId)
            dao.insertEntries(entries)
            entryCache[docId] = entries

            Result.success(doc.copy(id = docId))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchInDocument(
        documentId: Long,
        query: String,
        onlyStrongMatches: Boolean
    ): List<VoterSearchResult> = withContext(Dispatchers.Default) {
        val entries = getCachedOrLoadEntries(documentId)
        VoterSearchEngine.search(
            entries = entries,
            rawQuery = query,
            onlyStrongMatches = onlyStrongMatches
        )
    }

    suspend fun deleteDocument(document: VoterDocumentEntity) = withContext(Dispatchers.IO) {
        dao.deleteDocumentById(document.id)
        entryCache.remove(document.id)
        runCatching { File(document.localFilePath).delete() }
        Unit
    }

    private suspend fun getCachedOrLoadEntries(documentId: Long): List<VoterEntryEntity> {
        synchronized(entryCache) {
            entryCache[documentId]?.let { return it }
        }
        val loaded = withContext(Dispatchers.IO) {
            dao.getEntriesForDocument(documentId)
        }
        synchronized(entryCache) {
            if (entryCache.size > 4) {
                val firstKey = entryCache.keys.firstOrNull()
                if (firstKey != null) entryCache.remove(firstKey)
            }
            entryCache[documentId] = loaded
        }
        return loaded
    }

    private fun resolveFileName(uri: Uri): String? {
        return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx != -1 && cursor.moveToFirst()) cursor.getString(nameIdx) else null
        } ?: uri.lastPathSegment
    }
}
