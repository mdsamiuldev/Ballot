package com.example.data.pdf

import android.content.Context
import com.example.data.local.VoterEntryEntity
import com.example.domain.search.BengaliTextNormalizer
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.File
import kotlin.math.abs

data class ExtractedPdfResult(
    val pageCount: Int,
    val isScannedImagePdf: Boolean,
    val entries: List<VoterEntryEntity>
)

private data class TextChunk(
    val xStart: Float,
    val xEnd: Float,
    val y: Float,
    val text: String
)

private class ColumnAwareStripper : PDFTextStripper() {
    val chunks = mutableListOf<TextChunk>()

    init {
        sortByPosition = true
    }

    override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
        super.writeString(text, textPositions)
        if (text.isNullOrBlank() || textPositions.isNullOrEmpty()) return
        val first = textPositions.first()
        val last = textPositions.last()
        val xStart = first.xDirAdj
        val xEnd = last.xDirAdj + last.widthDirAdj
        val y = first.yDirAdj
        chunks.add(TextChunk(xStart = xStart, xEnd = xEnd, y = y, text = text.trim()))
    }
}

object PdfVoterExtractor {

    @Volatile
    private var initialized = false

    fun ensureInit(context: Context) {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    initialized = true
                }
            }
        }
    }

    fun extractFromFile(
        context: Context,
        pdfFile: File,
        documentId: Long,
        onProgress: (currentPage: Int, totalPages: Int, foundSoFar: Int) -> Unit
    ): ExtractedPdfResult {
        ensureInit(context)

        val scratchDir = File(context.cacheDir, "pdfbox_scratch").apply { mkdirs() }
        val memorySetting = MemoryUsageSetting.setupMixed(8L * 1024L * 1024L).setTempDir(scratchDir)

        try {
            PDDocument.load(pdfFile, memorySetting).use { document ->
                if (document.isEncrypted) {
                    // Attempt empty-password decryption for owner-locked printable PDFs
                    runCatching { document.setAllSecurityToBeRemoved(true) }
                }
                val totalPages = document.numberOfPages
                val allEntries = ArrayList<VoterEntryEntity>(totalPages * 20)
                var totalExtractedChars = 0
                var lastReportedPage = 0

                val stripper = ColumnAwareStripper()

                for (pageIndex in 1..totalPages) {
                    stripper.chunks.clear()
                    stripper.startPage = pageIndex
                    stripper.endPage = pageIndex
                    val superText = runCatching { stripper.getText(document) }.getOrNull().orEmpty()

                    val pageWidth = runCatching {
                        document.getPage(pageIndex - 1)?.mediaBox?.width
                    }.getOrNull()?.takeIf { it > 0f } ?: 595f

                    val orderedLines = reconstructColumnOrderedLines(stripper.chunks, pageWidth)
                    val joinedText = if (orderedLines.isNotEmpty()) {
                        orderedLines.joinToString("\n")
                    } else {
                        superText
                    }
                    totalExtractedChars += joinedText.trim().length

                    val unicodeLines = BijoyToUnicode.maybeConvert(joinedText)
                        .lines()
                        .map { BengaliTextNormalizer.fixVisualOrderBengali(it.trim()) }
                        .filter { it.isNotEmpty() }

                    val pageEntries = parseLinesToVoterEntries(
                        lines = unicodeLines,
                        documentId = documentId,
                        pageNumber = pageIndex
                    )
                    allEntries.addAll(pageEntries)

                    if (pageIndex == 1 || pageIndex == totalPages || pageIndex - lastReportedPage >= 2) {
                        lastReportedPage = pageIndex
                        onProgress(pageIndex, totalPages, allEntries.size)
                    }
                }

                val isScanned = totalPages > 0 && totalExtractedChars < 40 && allEntries.isEmpty()
                return ExtractedPdfResult(
                    pageCount = totalPages,
                    isScannedImagePdf = isScanned,
                    entries = allEntries
                )
            }
        } catch (ipe: com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException) {
            throw IllegalStateException("এই পিডিএফ ফাইলটি পাসওয়ার্ড লক করা — খোলা যায়নি।", ipe)
        } finally {
            runCatching { scratchDir.listFiles()?.forEach { it.delete() } }
        }
    }

    private fun reconstructColumnOrderedLines(
        chunks: List<TextChunk>,
        pageWidth: Float
    ): List<String> {
        if (chunks.isEmpty()) return emptyList()

        val mid = pageWidth * 0.50f
        val leftCount = chunks.count { it.xEnd < mid * 0.97f }
        val rightCount = chunks.count { it.xStart > mid * 1.03f }
        val crossingMid = chunks.count { it.xStart < mid * 0.95f && it.xEnd > mid * 1.05f }

        val third1 = pageWidth * 0.34f
        val third2 = pageWidth * 0.67f
        val col3Left = chunks.count { it.xEnd < third1 }
        val col3Mid = chunks.count { it.xStart >= third1 * 0.95f && it.xEnd <= third2 * 1.05f }
        val col3Right = chunks.count { it.xStart > third2 }
        val crossingThirds = chunks.count {
            (it.xStart < third1 * 0.9f && it.xEnd > third1 * 1.1f) ||
                (it.xStart < third2 * 0.9f && it.xEnd > third2 * 1.1f)
        }

        val columnBuckets: List<List<TextChunk>> = when {
            col3Left >= 8 && col3Mid >= 8 && col3Right >= 8 && crossingThirds < chunks.size * 0.10 -> {
                listOf(
                    chunks.filter { it.xEnd < third1 * 1.02f },
                    chunks.filter { it.xStart >= third1 * 0.95f && it.xEnd <= third2 * 1.02f },
                    chunks.filter { it.xStart > third2 * 0.95f }
                )
            }
            leftCount >= 6 && rightCount >= 6 && crossingMid < chunks.size * 0.12 -> {
                listOf(
                    chunks.filter { (it.xStart + it.xEnd) * 0.5f < mid },
                    chunks.filter { (it.xStart + it.xEnd) * 0.5f >= mid }
                )
            }
            else -> listOf(chunks)
        }

        val outputLines = ArrayList<String>()
        for (bucket in columnBuckets) {
            if (bucket.isEmpty()) continue
            val sortedByY = bucket.sortedWith(compareBy<TextChunk> { it.y }.thenBy { it.xStart })
            var currentY = sortedByY.first().y
            val currentRow = ArrayList<TextChunk>()

            for (chunk in sortedByY) {
                if (abs(chunk.y - currentY) <= 5.5f) {
                    currentRow.add(chunk)
                } else {
                    outputLines.add(
                        currentRow.sortedBy { it.xStart }.joinToString(" ") { it.text }
                    )
                    currentRow.clear()
                    currentRow.add(chunk)
                    currentY = chunk.y
                }
            }
            if (currentRow.isNotEmpty()) {
                outputLines.add(
                    currentRow.sortedBy { it.xStart }.joinToString(" ") { it.text }
                )
            }
        }
        return outputLines
    }

    private val standaloneSerialRegex = Regex("^[#\\(\\[]?([০-৯0-9]{1,5})[\\)\\]\\.]?[\\.\\)।:\\-\\s]*$")
    private val leadingSerialWithNameRegex = Regex("^[#\\(\\[]?([০-৯0-9]{1,5})[\\)\\]]?[\\.\\)।:\\-\\s]+(.+)$")
    private val labelNameRegex = Regex("(?:ভোটারের\\s*)?(?:নাম|Name)\\s*[:ঃ\\-]\\s*(.+)", RegexOption.IGNORE_CASE)
    private val emptyNameLabelRegex = Regex("^(?:ভোটারের\\s*)?(?:নাম|Name)\\s*[:ঃ\\-]?\\s*$", RegexOption.IGNORE_CASE)
    private val labelSerialRegex = Regex("(?:ক্রমিক(?:\\s*নং)?|সিরিয়াল(?:\\s*নং)?|সিরিয়াল(?:\\s*নং)?|Sl\\.?\\s*No\\.?|Serial)\\s*[:ঃ\\-]?\\s*([০-৯0-9]{1,6})", RegexOption.IGNORE_CASE)
    private val labelVoterNoRegex = Regex("(?:ভোটার\\s*নং|আইডি|NID|Voter\\s*No\\.?)\\s*[:ঃ\\-]?\\s*([০-৯0-9]{4,20})", RegexOption.IGNORE_CASE)
    private val labelFatherRegex = Regex("(?:পিতা|স্বামী|Father(?:'s)?(?:\\s*Name)?|Husband)\\s*[:ঃ\\-]\\s*(.+)", RegexOption.IGNORE_CASE)
    private val labelMotherRegex = Regex("(?:মাতা|Mother(?:'s)?(?:\\s*Name)?)\\s*[:ঃ\\-]\\s*(.+)", RegexOption.IGNORE_CASE)
    private val labelExtraRegex = Regex("(?:ঠিকানা|পেশা|জন্ম\\s*তারিখ|Address|DOB)\\s*[:ঃ\\-]\\s*(.+)", RegexOption.IGNORE_CASE)
    private val headerOnlyRegex = Regex("^(?:ভোটার\\s*তালিকা|জেলা|উপজেলা|ইউনিয়ন|ইউনিয়ন|পৃষ্ঠা|Page\\s*\\d+|ভোট\\s*কেন্দ্র)\\s*[:ঃ\\-]?\\s*[^:]{0,30}$")

    internal fun parseLinesToVoterEntries(
        lines: List<String>,
        documentId: Long,
        pageNumber: Int
    ): List<VoterEntryEntity> {
        val labeledEntries = parseLabeledFormat(lines, documentId, pageNumber)
        val numberedEntries = parseNumberedLineFormat(lines, documentId, pageNumber)

        // Pick whichever structured parser captured more records cleanly on this page
        if (labeledEntries.isNotEmpty() || numberedEntries.isNotEmpty()) {
            return if (labeledEntries.size >= numberedEntries.size) labeledEntries else numberedEntries
        }

        return parseFallbackLines(lines, documentId, pageNumber)
    }

    private fun parseLabeledFormat(
        lines: List<String>,
        documentId: Long,
        pageNumber: Int
    ): List<VoterEntryEntity> {
        val entries = ArrayList<VoterEntryEntity>()

        var pendingSerial: String? = null
        var expectNameOnNextLine = false
        var currentName: String? = null
        var currentSerial: String? = null
        var currentVoterNo = ""
        var currentFather = ""
        var currentMother = ""
        val currentExtra = ArrayList<String>()
        val currentRaw = ArrayList<String>()

        fun flushRecord() {
            val name = currentName?.trim()
            if (!name.isNullOrBlank() && name.length >= 2) {
                val serialStr = (currentSerial ?: pendingSerial ?: "").trim()
                val serialInt = BengaliTextNormalizer.bengaliDigitsToAscii(serialStr).toIntOrNull()
                val serialDisplay = if (serialStr.isNotBlank()) serialStr else "পৃঃ $pageNumber"
                entries.add(
                    VoterEntryEntity(
                        documentId = documentId,
                        serialNumber = serialInt,
                        serialDisplay = serialDisplay,
                        voterNumber = currentVoterNo.trim(),
                        name = name,
                        fatherOrHusbandName = currentFather.trim(),
                        motherName = currentMother.trim(),
                        extraInfo = currentExtra.joinToString(" • ").take(160),
                        pageNumber = pageNumber,
                        normalizedName = BengaliTextNormalizer.normalizeForSearch(name),
                        phoneticName = BengaliTextNormalizer.phoneticFold(name),
                        rawSnippet = currentRaw.joinToString(" | ").take(240)
                    )
                )
            }
            pendingSerial = null
            expectNameOnNextLine = false
            currentName = null
            currentSerial = null
            currentVoterNo = ""
            currentFather = ""
            currentMother = ""
            currentExtra.clear()
            currentRaw.clear()
        }

        for (line in lines) {
            if (headerOnlyRegex.matches(line)) continue

            val serialLabelMatch = labelSerialRegex.find(line)
            val standaloneSerialMatch = standaloneSerialRegex.matchEntire(line)
            val nameMatch = labelNameRegex.find(line)
            val emptyNameMatch = emptyNameLabelRegex.matches(line)
            val voterNoMatch = labelVoterNoRegex.find(line)
            val fatherMatch = labelFatherRegex.find(line)
            val motherMatch = labelMotherRegex.find(line)
            val extraMatch = labelExtraRegex.find(line)

            if ((serialLabelMatch != null || standaloneSerialMatch != null || nameMatch != null || emptyNameMatch) && currentName != null) {
                flushRecord()
            }

            if (standaloneSerialMatch != null) {
                pendingSerial = standaloneSerialMatch.groupValues[1]
                currentRaw.add(line)
                continue
            }

            if (serialLabelMatch != null) {
                currentSerial = serialLabelMatch.groupValues[1]
            }

            if (emptyNameMatch) {
                expectNameOnNextLine = true
                currentRaw.add(line)
                continue
            }

            if (expectNameOnNextLine && nameMatch == null && voterNoMatch == null && fatherMatch == null && motherMatch == null) {
                currentName = line.trim()
                expectNameOnNextLine = false
                currentRaw.add(line)
                continue
            }
            expectNameOnNextLine = false

            if (nameMatch != null) {
                var extractedName = nameMatch.groupValues[1].trim()
                val inlineVoter = labelVoterNoRegex.find(extractedName)
                if (inlineVoter != null) {
                    currentVoterNo = inlineVoter.groupValues[1]
                    extractedName = extractedName.substring(0, inlineVoter.range.first).trim()
                }
                val inlineFather = labelFatherRegex.find(extractedName)
                if (inlineFather != null) {
                    currentFather = inlineFather.groupValues[1].trim()
                    extractedName = extractedName.substring(0, inlineFather.range.first).trim()
                }
                val preSerial = Regex("^[#\\(\\[]?([০-৯0-9]{1,5})[\\)\\]]?[\\.\\)।\\s]+").find(line)
                if (preSerial != null && currentSerial == null) {
                    currentSerial = preSerial.groupValues[1]
                }
                currentName = extractedName
            }

            if (voterNoMatch != null && currentVoterNo.isBlank()) {
                currentVoterNo = voterNoMatch.groupValues[1]
            }
            if (fatherMatch != null && currentFather.isBlank()) {
                currentFather = fatherMatch.groupValues[1].trim()
            }
            if (motherMatch != null && currentMother.isBlank()) {
                currentMother = motherMatch.groupValues[1].trim()
            }
            if (extraMatch != null) {
                currentExtra.add(extraMatch.groupValues[1].trim())
            }
            currentRaw.add(line)
        }
        flushRecord()
        return entries
    }

    private fun parseNumberedLineFormat(
        lines: List<String>,
        documentId: Long,
        pageNumber: Int
    ): List<VoterEntryEntity> {
        val entries = ArrayList<VoterEntryEntity>()
        for (line in lines) {
            if (headerOnlyRegex.matches(line)) continue
            val match = leadingSerialWithNameRegex.matchEntire(line) ?: continue
            val serialRaw = match.groupValues[1]
            val rest = match.groupValues[2].trim()
            if (rest.length < 2) continue

            val asciiSerial = BengaliTextNormalizer.bengaliDigitsToAscii(serialRaw).toIntOrNull()
            if (asciiSerial == null || asciiSerial <= 0 || asciiSerial > 99999) continue

            val idMatch = Regex("\\b([০-৯0-9]{10,17})\\b").find(rest)
            val voterId = idMatch?.groupValues?.get(1) ?: ""
            val cleanName = if (idMatch != null) {
                rest.replace(voterId, "").replace(Regex("\\s{2,}"), " ").trim()
            } else {
                rest
            }

            entries.add(
                VoterEntryEntity(
                    documentId = documentId,
                    serialNumber = asciiSerial,
                    serialDisplay = serialRaw,
                    voterNumber = voterId,
                    name = cleanName,
                    pageNumber = pageNumber,
                    normalizedName = BengaliTextNormalizer.normalizeForSearch(cleanName),
                    phoneticName = BengaliTextNormalizer.phoneticFold(cleanName),
                    rawSnippet = line.take(240)
                )
            )
        }
        return entries
    }

    private fun parseFallbackLines(
        lines: List<String>,
        documentId: Long,
        pageNumber: Int
    ): List<VoterEntryEntity> {
        val entries = ArrayList<VoterEntryEntity>()
        for (line in lines) {
            if (line.length < 2 || headerOnlyRegex.matches(line)) continue
            val hasLetters = line.any { it.isLetter() || it in '\u0980'..'\u09FF' }
            if (!hasLetters) continue

            val anyNum = Regex("\\b([০-৯0-9]{1,5})\\b").find(line)?.groupValues?.get(1)
            val serialInt = anyNum?.let { BengaliTextNormalizer.bengaliDigitsToAscii(it).toIntOrNull() }

            entries.add(
                VoterEntryEntity(
                    documentId = documentId,
                    serialNumber = serialInt,
                    serialDisplay = anyNum ?: "পৃঃ $pageNumber",
                    name = line.take(140),
                    pageNumber = pageNumber,
                    normalizedName = BengaliTextNormalizer.normalizeForSearch(line),
                    phoneticName = BengaliTextNormalizer.phoneticFold(line),
                    rawSnippet = line.take(240)
                )
            )
        }
        return entries
    }
}
