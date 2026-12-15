package com.example.data

import android.net.Uri
import com.example.ai.AiExamService
import com.example.ai.BookInputPayload
import com.example.ai.WrittenSubmission
import com.example.model.AnalyticsSummary
import com.example.model.AnswerVerdict
import com.example.model.BookSourceType
import com.example.model.ExamGenerationRequest
import com.example.model.ExamQuestion
import com.example.model.JsonCodec
import com.example.model.QuestionType
import kotlinx.coroutines.flow.Flow
import kotlin.math.roundToInt

class StudyRepository(
    private val bookDao: BookDao,
    private val examDao: ExamDao,
    private val analyticsDao: AnalyticsDao,
    private val fileManager: BookFileManager,
    private val aiService: AiExamService
) {
    val books: Flow<List<BookEntity>> = bookDao.observeBooks()
    val exams: Flow<List<ExamEntity>> = examDao.observeExams()
    val attempts: Flow<List<ExamAttemptEntity>> = analyticsDao.observeAttempts()
    val allQuestionResults: Flow<List<QuestionResultEntity>> = analyticsDao.observeAllQuestionResults()

    suspend fun importDocument(uri: Uri): BookEntity {
        val entity = fileManager.importDocument(uri)
        val id = bookDao.insertBook(entity)
        return entity.copy(id = id)
    }

    suspend fun importImage(uri: Uri): BookEntity {
        val entity = fileManager.importImage(uri)
        val id = bookDao.insertBook(entity)
        return entity.copy(id = id)
    }

    suspend fun savePastedText(title: String, subject: String, content: String): BookEntity {
        val entity = fileManager.savePastedText(title, subject, content)
        val id = bookDao.insertBook(entity)
        return entity.copy(id = id)
    }

    suspend fun deleteBook(book: BookEntity) {
        bookDao.deleteBookById(book.id)
        fileManager.deleteFile(book.localFilePath)
    }

    suspend fun deleteExam(examId: Long) {
        examDao.deleteExamById(examId)
    }

    suspend fun deleteAttempt(attemptId: Long) {
        analyticsDao.deleteAttemptById(attemptId)
    }

    suspend fun getBookById(bookId: Long): BookEntity? = bookDao.getBookById(bookId)

    suspend fun getExamById(examId: Long): ExamEntity? = examDao.getExamById(examId)

    suspend fun getAttemptWithResults(attemptId: Long): Pair<ExamAttemptEntity, List<QuestionResultEntity>>? {
        val attempt = analyticsDao.getAttemptById(attemptId) ?: return null
        val results = analyticsDao.getResultsForAttempt(attemptId)
        return attempt to results
    }

    suspend fun generateExam(request: ExamGenerationRequest): ExamEntity {
        val book = bookDao.getBookById(request.bookId)
            ?: throw IllegalStateException("الكتاب المحدد غير موجود في المكتبة.")

        val sourceType = BookSourceType.fromName(book.sourceType)
        val payload = when (sourceType) {
            BookSourceType.PDF -> BookInputPayload.PdfBytes(fileManager.readBytes(book))
            BookSourceType.IMAGE -> BookInputPayload.PageImage(fileManager.readBitmap(book))
            BookSourceType.TEXT, BookSourceType.PASTED -> BookInputPayload.PlainText(fileManager.readText(book))
        }

        val generated = try {
            aiService.generateExam(
                bookTitle = book.title,
                payload = payload,
                request = request
            )
        } finally {
            if (payload is BookInputPayload.PageImage) {
                payload.bitmap.recycle()
            }
        }

        val distinctTypes = generated.questions.map { it.type.name }.distinct().joinToString(",")
        val entity = ExamEntity(
            bookId = book.id,
            bookTitle = book.title,
            title = generated.title,
            styleCode = request.style.name,
            difficultyCode = request.difficulty.name,
            customInstruction = request.customInstruction.trim(),
            modeCode = request.mode.name,
            questionCount = generated.questions.size,
            questionTypesCsv = distinctTypes,
            questionsJson = JsonCodec.encodeQuestions(generated.questions)
        )
        val id = examDao.insertExam(entity)
        return entity.copy(id = id)
    }

    suspend fun submitAndGradeExam(
        exam: ExamEntity,
        questions: List<ExamQuestion>,
        answers: Map<String, String>,
        durationSeconds: Int
    ): Long {
        val pendingWritten = mutableListOf<WrittenSubmission>()
        val preGraded = mutableMapOf<String, Pair<Int, String>>()

        questions.forEach { q ->
            val rawAnswer = answers[q.id].orEmpty().trim()
            when (q.type) {
                QuestionType.MCQ -> {
                    val chosenIdx = rawAnswer.toIntOrNull()
                    val correctIdx = q.correctOptionIndex
                    if (chosenIdx == null) {
                        preGraded[q.id] = 0 to "لم يتم اختيار إجابة لهذا السؤال."
                    } else if (chosenIdx == correctIdx) {
                        preGraded[q.id] = 100 to "إجابة صحيحة وموفّقة."
                    } else {
                        preGraded[q.id] = 0 to "إجابة غير صحيحة. راجع الخيار الصحيح والتوضيح أدناه."
                    }
                }
                QuestionType.TRUE_FALSE -> {
                    val chosenBool = when (rawAnswer.lowercase()) {
                        "true" -> true
                        "false" -> false
                        else -> null
                    }
                    val correctBool = q.correctBoolean
                    if (chosenBool == null) {
                        preGraded[q.id] = 0 to "لم يتم تحديد صح أو خطأ."
                    } else if (chosenBool == correctBool) {
                        preGraded[q.id] = 100 to "أحسنت! تحديد دقيق للعبارة."
                    } else {
                        val correctWord = if (correctBool == true) "صح" else "خطأ"
                        preGraded[q.id] = 0 to "العبارة في الحقيقة ($correctWord). اطّلع على التوضيح العلمي."
                    }
                }
                QuestionType.FILL_BLANK -> {
                    if (rawAnswer.isBlank()) {
                        preGraded[q.id] = 0 to "تركت الفراغ بدون إجابة."
                    } else if (normalizeForComparison(rawAnswer) == normalizeForComparison(q.modelAnswer)) {
                        preGraded[q.id] = 100 to "إجابة دقيقة ومطابقة تماماً."
                    } else {
                        pendingWritten.add(WrittenSubmission(q, rawAnswer))
                    }
                }
                QuestionType.DEFINITION, QuestionType.EXPLAIN_WHY, QuestionType.COMPARE -> {
                    if (rawAnswer.isBlank()) {
                        preGraded[q.id] = 0 to "لم تُكتب إجابة لهذا السؤال."
                    } else {
                        pendingWritten.add(WrittenSubmission(q, rawAnswer))
                    }
                }
            }
        }

        val aiGrades = if (pendingWritten.isNotEmpty()) {
            aiService.gradeWrittenAnswers(pendingWritten)
        } else {
            emptyMap()
        }

        val now = System.currentTimeMillis()
        val tempResults = questions.mapIndexed { index, q ->
            val rawAnswer = answers[q.id].orEmpty().trim()
            val displayUserAnswer = when (q.type) {
                QuestionType.MCQ -> rawAnswer.toIntOrNull()?.let { q.options.getOrNull(it) }.orEmpty()
                QuestionType.TRUE_FALSE -> when (rawAnswer.lowercase()) {
                    "true" -> "صح"
                    "false" -> "خطأ"
                    else -> ""
                }
                else -> rawAnswer
            }

            val (scorePercent, feedback) = preGraded[q.id] ?: aiGrades[q.id]?.let {
                it.scorePercent to it.feedback.ifBlank { "تم التقييم بناءً على مدى تطابق الفكرة مع النموذج." }
            } ?: (0 to "لم يتوفر تقييم تلقائي لهذه الإجابة؛ يرجى مقارنتها بالنموذج.")

            val verdict = AnswerVerdict.fromScore(scorePercent)
            QuestionResultEntity(
                attemptId = 0L,
                examId = exam.id,
                bookId = exam.bookId,
                bookTitle = exam.bookTitle,
                questionId = q.id,
                questionIndex = index,
                questionTypeCode = q.type.name,
                styleCode = exam.styleCode,
                topic = q.topic,
                prompt = q.prompt,
                userAnswer = displayUserAnswer,
                modelAnswer = q.modelAnswer,
                explanation = q.explanation,
                scorePercent = scorePercent,
                verdictCode = verdict.name,
                feedback = feedback,
                conceptA = q.conceptA,
                conceptB = q.conceptB,
                comparisonJson = JsonCodec.encodeComparisonRows(q.comparisonRows),
                keyPointsJson = JsonCodec.encodeStringList(q.keyPoints),
                answeredAt = now
            )
        }

        val total = tempResults.size.coerceAtLeast(1)
        val avgPercentage = (tempResults.sumOf { it.scorePercent }.toDouble() / total).roundToInt()
        val earnedPoints = tempResults.sumOf { it.scorePercent / 100.0 }
        val correctCount = tempResults.count { it.verdictCode == AnswerVerdict.CORRECT.name }
        val partialCount = tempResults.count { it.verdictCode == AnswerVerdict.PARTIAL.name }
        val wrongCount = tempResults.count { it.verdictCode == AnswerVerdict.WRONG.name }

        val attempt = ExamAttemptEntity(
            examId = exam.id,
            bookId = exam.bookId,
            bookTitle = exam.bookTitle,
            examTitle = exam.title,
            styleCode = exam.styleCode,
            totalQuestions = questions.size,
            earnedPoints = earnedPoints,
            percentage = avgPercentage,
            correctCount = correctCount,
            partialCount = partialCount,
            wrongCount = wrongCount,
            durationSeconds = durationSeconds,
            completedAt = now
        )
        val attemptId = analyticsDao.insertAttempt(attempt)
        analyticsDao.insertQuestionResults(tempResults.map { it.copy(attemptId = attemptId) })
        return attemptId
    }

    suspend fun streamStudyAdvice(
        summary: AnalyticsSummary,
        onPartialText: (String) -> Unit
    ): String = aiService.streamStudyAdvice(summary, onPartialText)

    private fun normalizeForComparison(input: String): String {
        val noDiacritics = input.replace(Regex("[\u064B-\u065F\u0670\u0640]"), "")
        return noDiacritics
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase()
    }
}
