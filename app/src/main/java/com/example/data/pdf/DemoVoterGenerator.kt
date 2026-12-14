package com.example.data.pdf

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.VoterEntryEntity
import com.example.domain.search.BengaliTextNormalizer
import java.io.File
import java.io.FileOutputStream

data class DemoVoterSeed(
    val serial: Int,
    val serialBn: String,
    val name: String,
    val fatherOrHusband: String,
    val mother: String,
    val voterNo: String,
    val address: String,
    val pageNumber: Int
)

object DemoVoterGenerator {

    val seeds: List<DemoVoterSeed> = listOf(
        // Page 1 (Serials 101 - 112 & 845)
        DemoVoterSeed(101, "১০১", "আব্দুল করিম মিয়া", "মৃত হাসেম আলী", "আয়েশা বেগম", "২৬১০৪৫৮৯১২৩৪১", "পশ্চিম পাড়া, ওয়ার্ড-০৪", 1),
        DemoVoterSeed(102, "১০২", "বশির ইসলাম", "আব্দুর রহিম", "ফাতেমা বেগম", "২৬১০৪৫৮৯১২৩৪২", "পূর্ব পাড়া, ওয়ার্ড-০৪", 1),
        DemoVoterSeed(103, "১০৩", "রফিকুল ইসলাম", "জয়নাল আবেদীন", "সাহেরা খাতুন", "২৬১০৪৫৮৯১২৩৪৩", "বাজার রোড, ওয়ার্ড-০৪", 1),
        DemoVoterSeed(104, "১০৪", "সালমা আক্তার", "কামাল উদ্দিন", "রোকসানা বেগম", "২৬১০৪৫৮৯১২৩৪৪", "স্কুল পাড়া, ওয়ার্ড-০৪", 1),
        DemoVoterSeed(105, "১০৫", "নাজমুল হাসান", "মোস্তফা কামাল", "নাসিমা আক্তার", "২৬১০৪৫৮৯১২৩৪৫", "উত্তর পাড়া, ওয়ার্ড-০৪", 1),
        DemoVoterSeed(106, "১০৬", "মোঃ বশির উদ্দিন", "সুলতান আহমেদ", "হালিমা খাতুন", "২৬১০৪৫৮৯১২৩৪৬", "মধ্য পাড়া, ওয়ার্ড-০৪", 1),
        DemoVoterSeed(107, "১০৭", "তাসলিমা বেগম", "রশিদ মিয়া", "আমেনা খাতুন", "২৬১০৪৫৮৯১২৩৪৭", "দক্ষিণ পাড়া, ওয়ার্ড-০৪", 1),
        DemoVoterSeed(108, "১০৮", "জাহাঙ্গীর আলম", "হাবিবুর রহমান", "মাজেদা বেগম", "২৬১০৪৫৮৯১২৩৪৮", "কলেজ রোড, ওয়ার্ড-০৪", 1),
        DemoVoterSeed(845, "৮৪৫", "আবুল বশীর আহমেদ", "মকবুল হোসেন", "জোহরা বেগম", "২৬১০৪৫৮৯১২৮৪৫", "মসজিদ পাড়া, ওয়ার্ড-০৪", 1),
        DemoVoterSeed(846, "৮৪৬", "মাহমুদুল হক", "আনোয়ার হোসেন", "সুলতানা রাজিয়া", "২৬১০৪৫৮৯১২৮৪৬", "পশ্চিম পাড়া, ওয়ার্ড-০৪", 1),

        // Page 2 (Serials 2476 - 2486)
        DemoVoterSeed(2476, "২৪৭৬", "শফিকুল ইসলাম", "তৈয়ব আলী", "মনোয়ারা বেগম", "২৬১০৪৫৮৯২২৪৭৬", "চকবাজার, ওয়ার্ড-০৪", 2),
        DemoVoterSeed(2477, "২৪৭৭", "মোঃ বশির আহমেদ", "নূরুল ইসলাম", "রেহানা পারভীন", "২৬১০৪৫৮৯২২৪৭৭", "নয়াপাড়া, ওয়ার্ড-০৪", 2),
        DemoVoterSeed(2478, "২৪৭৮", "ফরিদা ইয়াসমিন", "আব্দুল মান্নান", "শামসুন্নাহার", "২৬১০৪৫৮৯২২৪৭৮", "নয়াপাড়া, ওয়ার্ড-০৪", 2),
        DemoVoterSeed(2479, "২৪৭৯", "সাইফুল ইসলাম", "আবুল কাশেম", "হোসনে আরা", "২৬১০৪৫৮৯২২৪৭৯", "বটতলা, ওয়ার্ড-০৪", 2),
        DemoVoterSeed(2480, "২৪৮০", "কামরুজ্জামান", "আতাউর রহমান", "লতিফা বেগম", "২৬১০৪৫৮৯২২৪৮০", "বটতলা, ওয়ার্ড-০৪", 2),
        DemoVoterSeed(2481, "২৪৮১", "মোহাম্মদ বশির হোসাইন", "আলতাফ হোসেন", "জাহানারা বেগম", "২৬১০৪৫৮৯২২৪৮১", "শান্তিনগর, ওয়ার্ড-০৪", 2),
        DemoVoterSeed(2482, "২৪৮২", "শাহাদাত হোসেন", "আব্দুল জলিল", "রোকেয়া বেগম", "২৬১০৪৫৮৯২২৪৮২", "শান্তিনগর, ওয়ার্ড-০৪", 2),
        DemoVoterSeed(2483, "২৪৮৩", "রুনা লায়লা", "মজিবুর রহমান", "আনোয়ারা খাতুন", "২৬১০৪৫৮৯২২৪৮৩", "স্টেশন রোড, ওয়ার্ড-০৪", 2),
        DemoVoterSeed(2484, "২৪৮৪", "বশির মিয়া", "হাকিম উদ্দিন", "সখিনা বেগম", "২৬১০৪৫৮৯২২৪৮৪", "পূর্ব পাড়া, ওয়ার্ড-০৪", 2),
        DemoVoterSeed(2485, "২৪৮৫", "মাসুদ রানা", "আব্দুল হামিদ", "নূরজাহান বেগম", "২৬১০৪৫৮৯২২৪৮৫", "কলেজ রোড, ওয়ার্ড-০৪", 2),

        // Page 3 (Serials 3108 - 3117)
        DemoVoterSeed(3108, "৩১০৮", "ইমরান হোসেন", "শাহজাহান মিয়া", "পারভীন আক্তার", "২৬১০৪৫৮৯৩৩১০৮", "পশ্চিম পাড়া, ওয়ার্ড-০৪", 3),
        DemoVoterSeed(3109, "৩১০৯", "মোছাঃ বশিরন নেছা", "আব্দুল লতিফ", "কুলসুম বিবি", "২৬১০৪৫৮৯৩৩১০৯", "দক্ষিণ পাড়া, ওয়ার্ড-০৪", 3),
        DemoVoterSeed(3110, "৩১১০", "মোহাম্মদ আলী", "ইয়াকুব আলী", "আম্বিয়া খাতুন", "২৬১০৪৫৮৯৩৩১১০", "বাজার রোড, ওয়ার্ড-০৪", 3),
        DemoVoterSeed(3111, "৩১১১", "নূরজাহান আক্তার", "দেওয়ান বাবুল", "রহিমা বেগম", "২৬১০৪৫৮৯৩৩১১১", "স্কুল পাড়া, ওয়ার্ড-০৪", 3),
        DemoVoterSeed(3112, "৩১১২", "তরিকুল ইসলাম", "আব্দুস সামাদ", "মমতাজ বেগম", "২৬১০৪৫৮৯৩৩১১২", "উত্তর পাড়া, ওয়ার্ড-০৪", 3),
        DemoVoterSeed(3113, "৩১১৩", "হাবিবুর রহমান বশির", "গিয়াস উদ্দিন", "সুরাইয়া বেগম", "২৬১০৪৫৮৯৩৩১১৩", "মসজিদ পাড়া, ওয়ার্ড-০৪", 3),
        DemoVoterSeed(3114, "৩১১৪", "জয়নাল আবেদীন", "আব্দুর রব", "তাহেরা খাতুন", "২৬১০৪৫৮৯৩৩১১৪", "বটতলা, ওয়ার্ড-০৪", 3),
        DemoVoterSeed(3115, "৩১১৫", "ফারজানা আক্তার", "আব্দুল কাদের", "মেহেরুন নেছা", "২৬১০৪৫৮৯৩৩১১৫", "শান্তিনগর, ওয়ার্ড-০৪", 3)
    )

    const val TOTAL_PAGES = 3

    fun buildDemoEntries(documentId: Long): List<VoterEntryEntity> {
        return seeds.map { seed ->
            VoterEntryEntity(
                documentId = documentId,
                serialNumber = seed.serial,
                serialDisplay = seed.serialBn,
                voterNumber = seed.voterNo,
                name = seed.name,
                fatherOrHusbandName = seed.fatherOrHusband,
                motherName = seed.mother,
                extraInfo = seed.address,
                pageNumber = seed.pageNumber,
                normalizedName = BengaliTextNormalizer.normalizeForSearch(seed.name),
                phoneticName = BengaliTextNormalizer.phoneticFold(seed.name),
                rawSnippet = "${seed.serialBn}. নাম: ${seed.name} | পিতা: ${seed.fatherOrHusband}"
            )
        }
    }

    fun writeDemoPdfFile(targetFile: File) {
        val pdfDocument = PdfDocument()
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(4, 107, 88)
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 11f
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 217, 211)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val serialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(4, 107, 88)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11f
        }

        val byPage = seeds.groupBy { it.pageNumber }
        for (pageNum in 1..TOTAL_PAGES) {
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNum).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            canvas.drawText("ডেমো ভোটার তালিকা — ওয়ার্ড নং ০৪ (টেস্ট কপি)", 36f, 44f, titlePaint)
            canvas.drawText(
                "পৃষ্ঠা: ${BengaliTextNormalizer.asciiDigitsToBengali(pageNum.toString())} / ${BengaliTextNormalizer.asciiDigitsToBengali(TOTAL_PAGES.toString())}",
                490f,
                44f,
                subtitlePaint
            )
            canvas.drawLine(36f, 56f, 559f, 56f, cardBorderPaint)

            val pageSeeds = byPage[pageNum].orEmpty()
            var y = 76f
            for (seed in pageSeeds) {
                canvas.drawRect(36f, y, 559f, y + 64f, cardBorderPaint)
                canvas.drawText("ক্রমিক নং: ${seed.serialBn}", 48f, y + 19f, serialPaint)
                canvas.drawText("ভোটার নং: ${seed.voterNo}", 320f, y + 19f, subtitlePaint)
                canvas.drawText("নাম: ${seed.name}", 48f, y + 37f, bodyPaint)
                canvas.drawText(
                    "পিতা/স্বামী: ${seed.fatherOrHusband}  •  মাতা: ${seed.mother}",
                    48f,
                    y + 53f,
                    subtitlePaint
                )
                y += 72f
            }

            pdfDocument.finishPage(page)
        }

        FileOutputStream(targetFile).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()
    }
}
