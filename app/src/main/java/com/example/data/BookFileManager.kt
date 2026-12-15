package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.example.model.BookSourceType
import com.example.model.ExamQuestion
import com.example.model.ExamStyle
import com.example.model.QuestionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private const val MAX_INLINE_FILE_BYTES = 18L * 1024L * 1024L
private const val MAX_IMAGE_DIMENSION = 1920
private const val MAX_TEXT_CHARS = 120_000

class BookFileManager(private val context: Context) {

    private val booksDir: File
        get() = File(context.filesDir, "books").apply { if (!exists()) mkdirs() }

    suspend fun importDocument(uri: Uri): BookEntity = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rawName = queryDisplayName(uri) ?: "كتاب_${System.currentTimeMillis()}"
        val reportedSize = queryFileSize(uri)
        if (reportedSize != null && reportedSize > MAX_INLINE_FILE_BYTES) {
            throw IllegalArgumentException("حجم الملف كبير جداً (الحد الأقصى 18 ميجابايت). جرّب اختيار جزء أو فصل من الكتاب.")
        }

        val detectedMime = resolver.getType(uri).orEmpty()
        val isPdf = detectedMime.contains("pdf", ignoreCase = true) ||
            rawName.endsWith(".pdf", ignoreCase = true)
        val extension = if (isPdf) "pdf" else "txt"
        val mimeType = if (isPdf) "application/pdf" else "text/plain"
        val sourceType = if (isPdf) BookSourceType.PDF else BookSourceType.TEXT

        val destFile = File(booksDir, "book_${UUID.randomUUID()}.$extension")
        var totalCopied = 0L
        resolver.openInputStream(uri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    totalCopied += read
                    if (totalCopied > MAX_INLINE_FILE_BYTES) {
                        output.flush()
                        destFile.delete()
                        throw IllegalArgumentException("حجم الملف يتجاوز الحد الأقصى المسموح به (18 ميجابايت).")
                    }
                    output.write(buffer, 0, read)
                }
            }
        } ?: throw IllegalStateException("تعذّر فتح الملف المختار. تأكد من صلاحية الوصول للملف.")

        if (totalCopied == 0L) {
            destFile.delete()
            throw IllegalArgumentException("الملف المختار فارغ ولا يحتوي على محتوى.")
        }

        val pageCount = if (isPdf) countPdfPages(destFile) else 1
        val preview = if (isPdf) {
            if (pageCount > 0) "مستند PDF جاهز للتوليد ($pageCount صفحة)" else "مستند PDF جاهز للتوليد"
        } else {
            destFile.readText(Charsets.UTF_8).trim().replace(Regex("\\s+"), " ").take(140)
        }

        val cleanTitle = rawName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .ifBlank { "كتاب دراسي" }

        BookEntity(
            title = cleanTitle,
            subjectTag = if (isPdf) "كتاب PDF" else "ملف نصي",
            sourceType = sourceType.name,
            localFilePath = destFile.absolutePath,
            mimeType = mimeType,
            fileSizeBytes = totalCopied,
            pageCount = pageCount,
            previewText = preview
        )
    }

    suspend fun importImage(uri: Uri): BookEntity = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("تعذّر قراءة الصورة المختارة.")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while (maxSide / sampleSize > MAX_IMAGE_DIMENSION) {
            sampleSize *= 2
        }

        val decoded = BitmapFactory.decodeByteArray(
            rawBytes,
            0,
            rawBytes.size,
            BitmapFactory.Options().apply { inSampleSize = sampleSize }
        ) ?: throw IllegalArgumentException("تعذّر معالجة الصورة المختارة.")

        val outputStream = ByteArrayOutputStream()
        decoded.compress(Bitmap.CompressFormat.JPEG, 86, outputStream)
        val jpegBytes = outputStream.toByteArray()
        decoded.recycle()

        val destFile = File(booksDir, "page_${UUID.randomUUID()}.jpg")
        destFile.writeBytes(jpegBytes)

        val rawName = queryDisplayName(uri)
            ?.substringBeforeLast('.')
            ?.replace('_', ' ')
            ?.trim()
            .orEmpty()
            .ifBlank { "صفحة كتاب مصوّرة" }

        BookEntity(
            title = rawName,
            subjectTag = "صورة صفحة",
            sourceType = BookSourceType.IMAGE.name,
            localFilePath = destFile.absolutePath,
            mimeType = "image/jpeg",
            fileSizeBytes = jpegBytes.size.toLong(),
            pageCount = 1,
            previewText = "صورة عالية الوضوح جاهزة لاستخراج الأسئلة"
        )
    }

    suspend fun savePastedText(
        title: String,
        subject: String,
        content: String
    ): BookEntity = withContext(Dispatchers.IO) {
        val trimmedContent = content.trim()
        require(trimmedContent.length >= 30) { "يرجى إدخال نص كافٍ (30 حرفاً على الأقل) لتوليد أسئلة مفيدة." }

        val bounded = trimmedContent.take(MAX_TEXT_CHARS)
        val bytes = bounded.toByteArray(Charsets.UTF_8)
        val destFile = File(booksDir, "note_${UUID.randomUUID()}.txt")
        destFile.writeBytes(bytes)

        val approxPages = (bounded.length / 1800).coerceAtLeast(1)
        BookEntity(
            title = title.trim().ifBlank { "ملخص دراسي" },
            subjectTag = subject.trim().ifBlank { "ملخص نصي" },
            sourceType = BookSourceType.PASTED.name,
            localFilePath = destFile.absolutePath,
            mimeType = "text/plain",
            fileSizeBytes = bytes.size.toLong(),
            pageCount = approxPages,
            previewText = bounded.replace(Regex("\\s+"), " ").take(140)
        )
    }

    suspend fun readBytes(book: BookEntity): ByteArray = withContext(Dispatchers.IO) {
        val file = File(book.localFilePath)
        if (!file.exists()) {
            throw IllegalStateException("ملف الكتاب غير موجود على الجهاز. يرجى إعادة رفعه.")
        }
        file.readBytes()
    }

    suspend fun readBitmap(book: BookEntity): Bitmap = withContext(Dispatchers.IO) {
        val file = File(book.localFilePath)
        if (!file.exists()) {
            throw IllegalStateException("صورة الصفحة غير موجودة على الجهاز.")
        }
        BitmapFactory.decodeFile(file.absolutePath)
            ?: throw IllegalStateException("تعذّر فتح صورة الصفحة.")
    }

    suspend fun readText(book: BookEntity): String = withContext(Dispatchers.IO) {
        val file = File(book.localFilePath)
        if (!file.exists()) {
            throw IllegalStateException("ملف النص غير موجود على الجهاز.")
        }
        file.readText(Charsets.UTF_8).take(MAX_TEXT_CHARS)
    }

    suspend fun deleteFile(path: String) = withContext(Dispatchers.IO) {
        runCatching { File(path).takeIf { it.exists() }?.delete() }
    }

    private fun countPdfPages(file: File): Int = runCatching {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer -> renderer.pageCount }
        }
    }.getOrDefault(0)

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    private fun queryFileSize(uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
            }
    }.getOrNull()

    companion object {
        fun formatFileSize(bytes: Long): String = when {
            bytes < 1024L -> "$bytes بايت"
            bytes < 1024L * 1024L -> "${(bytes / 1024.0).let { "%.0f".format(it) }} ك.ب"
            else -> "${(bytes / (1024.0 * 1024.0)).let { "%.1f".format(it) }} م.ب"
        }

        fun formatExamForSharing(
            exam: ExamEntity,
            questions: List<ExamQuestion>,
            includeAnswers: Boolean = true
        ): String {
            val style = ExamStyle.fromCode(exam.styleCode)
            val letters = listOf("أ", "ب", "ج", "د")
            return buildString {
                appendLine("══════════════")
                appendLine(exam.title)
                appendLine("المصدر: ${exam.bookTitle} | النمط: ${style.titleAr}")
                appendLine("══════════════")
                appendLine()
                questions.forEachIndexed { index, q ->
                    appendLine("س${index + 1}) [${q.type.titleAr}] ${q.prompt}")
                    if (q.type == QuestionType.MCQ && q.options.isNotEmpty()) {
                        q.options.forEachIndexed { optIdx, opt ->
                            val prefix = letters.getOrElse(optIdx) { "${optIdx + 1}" }
                            appendLine("   $prefix) $opt")
                        }
                    } else if (q.type == QuestionType.TRUE_FALSE) {
                        appendLine("   ( صح / خطأ )")
                    }
                    if (includeAnswers) {
                        appendLine("✓ الإجابة النموذجية: ${q.modelAnswer}")
                        if (q.comparisonRows.isNotEmpty()) {
                            appendLine("   مقارنة (${q.conceptA ?: "أ"} × ${q.conceptB ?: "ب"}):")
                            q.comparisonRows.forEach { row ->
                                appendLine("   - ${row.aspect}: ${row.valueA} | ${row.valueB}")
                            }
                        }
                        if (q.explanation.isNotBlank()) {
                            appendLine("   التوضيح: ${q.explanation}")
                        }
                    }
                    appendLine()
                }
            }
        }
    }
}
