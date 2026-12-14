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
        var destFile: File? = null
        try {
            val fileName = resolveFileName(uri) ?: "voter_list_${System.currentTimeMillis()}.pdf"
            val title = fileName.substringBeforeLast('.').ifBlank { fileName }

            val pdfDir = File(context.filesDir, "voter_pdfs").apply { mkdirs() }
            destFile = File(pdfDir, "${UUID.randomUUID()}.pdf")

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

            // Parse completely BEFORE inserting into Room so documentsFlow never emits 0-voter state
            // and ON DELETE CASCADE is never triggered by REPLACE.
            val extracted = PdfVoterExtractor.extractFromFile(
                context = context,
                pdfFile = destFile,
                documentId = 0L,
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

            val doc = VoterDocumentEntity(
                title = title,
                fileName = fileName,
                localFilePath = destFile.absolutePath,
                pageCount = extracted.pageCount,
                totalVoters = extracted.entries.size,
                isScannedImagePdf = extracted.isScannedImagePdf
            )

            val docId = dao.saveDocumentWithEntries(doc, extracted.entries)
            val boundEntries = extracted.entries.map { it.copy(documentId = docId) }

            synchronized(entryCache) {
                if (entryCache.size > 6) {
                    val firstKey = entryCache.keys.firstOrNull()
                    if (firstKey != null) entryCache.remove(firstKey)
                }
                entryCache[docId] = boundEntries
            }

            Result.success(doc.copy(id = docId))
        } catch (e: Exception) {
            runCatching { destFile?.delete() }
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
            val entries = DemoVoterGenerator.buildDemoEntries(0L)
            val docId = dao.saveDocumentWithEntries(doc, entries)
            val boundEntries = entries.map { it.copy(documentId = docId) }

            synchronized(entryCache) {
                entryCache[docId] = boundEntries
            }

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
        synchronized(entryCache) {
            entryCache.remove(document.id)
        }
        runCatching { File(document.localFilePath).delete() }
        Unit
    }

    private suspend fun getCachedOrLoadEntries(documentId: Long): List<VoterEntryEntity> {
        synchronized(entryCache) {
            val cached = entryCache[documentId]
            if (!cached.isNullOrEmpty()) return cached
        }
        val loaded = withContext(Dispatchers.IO) {
            dao.getEntriesForDocument(documentId)
        }
        synchronized(entryCache) {
            if (loaded.isNotEmpty()) {
                if (entryCache.size > 6) {
                    val firstKey = entryCache.keys.firstOrNull()
                    if (firstKey != null) entryCache.remove(firstKey)
                }
                entryCache[documentId] = loaded
            }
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
