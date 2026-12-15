package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.AnalyticsEngine
import com.example.model.AnalyticsSummary
import com.example.model.ComparisonRow
import com.example.model.ExamGenerationRequest
import com.example.model.ExamQuestion
import com.example.model.GeneratedExamPayload
import com.example.model.QuestionType
import com.example.model.WrittenGradeItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiExamService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

sealed interface BookInputPayload {
    data class PdfBytes(val bytes: ByteArray) : BookInputPayload
    data class PageImage(val bitmap: Bitmap) : BookInputPayload
    data class PlainText(val text: String) : BookInputPayload
}

data class WrittenSubmission(
    val question: ExamQuestion,
    val userAnswer: String
)

class AiExamService {

    private val examResponseSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "A concise, informative exam title matching the requested curriculum style"),
            "questions" to Schema.array(
                description = "List of generated exam questions grounded strictly in the provided book material",
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string(description = "Unique sequential ID such as q1, q2, q3"),
                        "type" to Schema.enumeration(
                            values = QuestionType.entries.map { it.name },
                            description = "Question type code"
                        ),
                        "topic" to Schema.string(description = "Short 2-4 word topic or concept tag from the book for analytics grouping"),
                        "prompt" to Schema.string(description = "The full exam question text in the requested regional exam phrasing"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 answer choices for MCQ questions; empty array otherwise"
                        ),
                        "correctOptionIndex" to Schema.integer(
                            description = "0-based index (0..3) of the correct option for MCQ questions",
                            nullable = true
                        ),
                        "correctBoolean" to Schema.boolean(
                            description = "True or false for TRUE_FALSE questions",
                            nullable = true
                        ),
                        "modelAnswer" to Schema.string(description = "Complete authoritative model answer or exact missing phrase for FILL_BLANK"),
                        "explanation" to Schema.string(description = "Concise textbook-grounded explanation or correction for the student"),
                        "keyPoints" to Schema.array(
                            items = Schema.string(),
                            description = "2 to 4 concise essential rubric points for grading written answers"
                        ),
                        "conceptA" to Schema.string(
                            description = "First concept label for COMPARE questions",
                            nullable = true
                        ),
                        "conceptB" to Schema.string(
                            description = "Second concept label for COMPARE questions",
                            nullable = true
                        ),
                        "comparisonRows" to Schema.array(
                            description = "3 to 4 structured rows for COMPARE questions; empty array otherwise",
                            items = Schema.obj(
                                properties = mapOf(
                                    "aspect" to Schema.string(description = "Comparison criterion / وجه المقارنة"),
                                    "valueA" to Schema.string(description = "Attribute of conceptA"),
                                    "valueB" to Schema.string(description = "Attribute of conceptB")
                                )
                            )
                        )
                    ),
                    optionalProperties = listOf(
                        "options",
                        "correctOptionIndex",
                        "correctBoolean",
                        "keyPoints",
                        "conceptA",
                        "conceptB",
                        "comparisonRows"
                    )
                )
            )
        )
    )

    private val gradingResponseSchema = Schema.obj(
        properties = mapOf(
            "grades" to Schema.array(
                description = "Evaluation for each submitted written answer",
                items = Schema.obj(
                    properties = mapOf(
                        "questionId" to Schema.string(description = "Exact ID of the graded question"),
                        "scorePercent" to Schema.integer(description = "Fair score from 0 to 100 based on conceptual correctness and rubric points"),
                        "feedback" to Schema.string(description = "Short constructive Arabic feedback (1-2 sentences) explaining what was right or missing")
                    )
                )
            )
        )
    )

    private val examSystemInstruction = content {
        text(
            """
            You are an expert academic examiner and curriculum author experienced in Iraqi Ministerial (السادس الإعدادي), Jordanian Tawjihi, American SAT/AP, Egyptian Thanaweya Amma, Saudi Tahsili, and British IGCSE assessments.
            Rules:
            1. Base EVERY question strictly on facts, definitions, causes, relationships, and concepts inside the provided book material. Never invent external facts contradicting the source.
            2. Respect the exact requested exam style phrasing, difficulty level, language directive, and question count.
            3. Use ONLY the requested question types, distributed evenly across the requested count.
            4. Assign each question a clean, consistent, short `topic` tag (2 to 4 words) so related questions group cleanly in the student's strengths and weaknesses report.
            5. Keep explanations crisp, accurate, and pedagogically clear.
            """.trimIndent()
        )
    }

    private fun examGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = examResponseSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun gradingGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = gradingResponseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun coachGenerationConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryExamModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = examGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = examSystemInstruction
        )
    }

    private val fallbackExamModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = examGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = examSystemInstruction
        )
    }

    private val primaryGradingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = gradingGenerationConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackGradingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = gradingGenerationConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryCoachModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = coachGenerationConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackCoachModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = coachGenerationConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun generateExam(
        bookTitle: String,
        payload: BookInputPayload,
        request: ExamGenerationRequest
    ): GeneratedExamPayload {
        val typesList = request.selectedTypes.ifEmpty { setOf(QuestionType.MCQ) }.toList()
        val typeCodes = typesList.joinToString(", ") { it.name }
        val typeRules = typesList.joinToString("\n") { "- ${it.promptInstruction}" }
        val focusClause = request.customInstruction.trim().takeIf { it.isNotEmpty() }
            ?.let { "User focus / chapter / custom instructions (follow strictly): $it" }
            ?: "Cover the most important and testable concepts across the provided material."

        val promptText = """
            Source book title: $bookTitle
            Requested question count: ${request.questionCount}
            Exam curriculum style: ${request.style.titleAr} (${request.style.name})
            Style directive: ${request.style.promptGuidance}
            Difficulty level: ${request.difficulty.promptLabel}
            Language directive: ${request.language.promptDirective}
            $focusClause

            Allowed question types (ONLY use these, balanced across the ${request.questionCount} questions): $typeCodes
            Formatting requirements per type:
            $typeRules

            Generate exactly ${request.questionCount} high-quality exam questions now.
        """.trimIndent()

        val requestContent: Content = content {
            when (payload) {
                is BookInputPayload.PdfBytes -> {
                    inlineData(payload.bytes, "application/pdf")
                    text(promptText)
                }
                is BookInputPayload.PageImage -> {
                    image(payload.bitmap)
                    text(promptText)
                }
                is BookInputPayload.PlainText -> {
                    text("BOOK CONTENT START:\n${payload.text}\nBOOK CONTENT END\n\n$promptText")
                }
            }
        }

        val rawJson = runWithFallback(primaryExamModel, fallbackExamModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(requestContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("لم يُرجِع الذكاء الاصطناعي أسئلة. يرجى المحاولة مرة أخرى.")
        }

        return parseGeneratedExamJson(rawJson, fallbackTitle = "اختبار ${request.style.badgeAr} - $bookTitle")
    }

    suspend fun gradeWrittenAnswers(
        submissions: List<WrittenSubmission>
    ): Map<String, WrittenGradeItem> {
        if (submissions.isEmpty()) return emptyMap()

        val prompt = buildString {
            appendLine("أنت مصحّح أكاديمي عادل ودقيق. قيّم إجابات الطالب التالية مقارنةً بالإجابة النموذجية ونقاط الدرجة.")
            appendLine("امنح درجة عادلة من 0 إلى 100 تعتمد على الفهم العلمي والمعنى الصحيح حتى لو اختلف التعبير اللفظي.")
            appendLine("اكتب ملاحظة عربية موجزة وبنّاءة (جملة أو جملتان) توضّح ما أصاب فيه الطالب وما ينقصه.")
            appendLine()
            submissions.forEach { (q, answer) ->
                appendLine("---")
                appendLine("questionId: ${q.id}")
                appendLine("type: ${q.type.titleAr}")
                appendLine("question: ${q.prompt}")
                appendLine("modelAnswer: ${q.modelAnswer}")
                if (q.keyPoints.isNotEmpty()) {
                    appendLine("keyPoints: ${q.keyPoints.joinToString(" | ")}")
                }
                if (q.comparisonRows.isNotEmpty()) {
                    val tableSummary = q.comparisonRows.joinToString("; ") {
                        "${it.aspect}: (${q.conceptA ?: "أ"}) ${it.valueA} مقابل (${q.conceptB ?: "ب"}) ${it.valueB}"
                    }
                    appendLine("comparisonRubric: $tableSummary")
                }
                appendLine("studentAnswer: $answer")
            }
        }

        val rawJson = runWithFallback(primaryGradingModel, fallbackGradingModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("تعذّر استلام نتيجة التصحيح من الذكاء الاصطناعي.")
        }

        val root = JSONObject(rawJson)
        val gradesArray = root.getJSONArray("grades")
        val map = LinkedHashMap<String, WrittenGradeItem>()
        for (i in 0 until gradesArray.length()) {
            val item = gradesArray.getJSONObject(i)
            val id = item.getString("questionId")
            val score = item.optInt("scorePercent", 0).coerceIn(0, 100)
            val feedback = item.optString("feedback", "").trim()
            map[id] = WrittenGradeItem(
                questionId = id,
                scorePercent = score,
                feedback = feedback
            )
        }
        return map
    }

    suspend fun streamStudyAdvice(
        summary: AnalyticsSummary,
        onPartialText: (String) -> Unit
    ): String {
        val statsText = AnalyticsEngine.buildReportPromptText(summary)
        val prompt = """
            $statsText

            بناءً على هذه البيانات الحقيقية فقط، قدّم للطالب تقريراً تشخيصياً موجزاً ومشجّعاً باللغة العربية الواضحة (بدون رموز ماركداون معقّدة أو جداول)، منظماً في 3 فقرات قصيرة مرقّمة:
            1. خلاصة المستوى ونقاط القوة الأبرز.
            2. أهم نقطتين أو ثلاث تحتاج إلى مراجعة فورية ولماذا.
            3. خطة عملية سريعة من 3 خطوات للمذاكرة والتدرّب على نوع الأسئلة الأقل دقة.
        """.trimIndent()

        val result = runWithFallback(primaryCoachModel, fallbackCoachModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString().trim()
        }

        if (result.isBlank()) {
            throw IllegalStateException("لم يتم استلام توصية تحليلية. حاول مرة أخرى.")
        }
        return result
    }

    private fun parseGeneratedExamJson(rawJson: String, fallbackTitle: String): GeneratedExamPayload {
        val root = JSONObject(rawJson)
        val title = root.optString("title", fallbackTitle).trim().ifBlank { fallbackTitle }
        val questionsArray = root.getJSONArray("questions")
        val questions = (0 until questionsArray.length()).map { index ->
            val obj = questionsArray.getJSONObject(index)
            val type = QuestionType.fromCode(obj.optString("type", QuestionType.MCQ.name))
            val optionsArray = obj.optJSONArray("options")
            val options = if (optionsArray != null) {
                (0 until optionsArray.length()).mapNotNull { i ->
                    optionsArray.optString(i, "").trim().takeIf { it.isNotEmpty() }
                }
            } else emptyList()

            val rawOptIdx = if (obj.has("correctOptionIndex") && !obj.isNull("correctOptionIndex")) {
                obj.optInt("correctOptionIndex", 0)
            } else null
            val safeOptIdx = if (type == QuestionType.MCQ && options.isNotEmpty()) {
                (rawOptIdx ?: 0).coerceIn(0, options.lastIndex)
            } else null

            val correctBool = if (type == QuestionType.TRUE_FALSE) {
                if (obj.has("correctBoolean") && !obj.isNull("correctBoolean")) {
                    obj.optBoolean("correctBoolean", true)
                } else {
                    val m = obj.optString("modelAnswer", "")
                    !(m.contains("خطأ") || m.equals("false", ignoreCase = true))
                }
            } else null

            val keyPointsArray = obj.optJSONArray("keyPoints")
            val keyPoints = if (keyPointsArray != null) {
                (0 until keyPointsArray.length()).mapNotNull { i ->
                    keyPointsArray.optString(i, "").trim().takeIf { it.isNotEmpty() }
                }
            } else emptyList()

            val rowsArray = obj.optJSONArray("comparisonRows")
            val rows = if (rowsArray != null) {
                (0 until rowsArray.length()).mapNotNull { i ->
                    val r = rowsArray.optJSONObject(i) ?: return@mapNotNull null
                    val aspect = r.optString("aspect", "").trim()
                    val valueA = r.optString("valueA", "").trim()
                    val valueB = r.optString("valueB", "").trim()
                    if (aspect.isEmpty() && valueA.isEmpty() && valueB.isEmpty()) null
                    else ComparisonRow(aspect, valueA, valueB)
                }
            } else emptyList()

            val rawModelAnswer = obj.optString("modelAnswer", "").trim()
            val resolvedModelAnswer = when {
                rawModelAnswer.isNotBlank() -> rawModelAnswer
                type == QuestionType.MCQ && safeOptIdx != null -> options[safeOptIdx]
                type == QuestionType.TRUE_FALSE && correctBool != null -> if (correctBool) "صح" else "خطأ"
                else -> "راجع التوضيح العلمي المرفق."
            }

            ExamQuestion(
                id = obj.optString("id", "q_${index + 1}").ifBlank { "q_${index + 1}" },
                type = type,
                topic = obj.optString("topic", "مفاهيم عامة").trim().ifBlank { "مفاهيم عامة" },
                prompt = obj.getString("prompt").trim(),
                options = options,
                correctOptionIndex = safeOptIdx,
                correctBoolean = correctBool,
                modelAnswer = resolvedModelAnswer,
                explanation = obj.optString("explanation", "").trim(),
                keyPoints = keyPoints,
                conceptA = obj.optString("conceptA", "").trim().ifBlank { null },
                conceptB = obj.optString("conceptB", "").trim().ifBlank { null },
                comparisonRows = rows
            )
        }

        if (questions.isEmpty()) {
            throw IllegalStateException("لم يتم استخراج أي أسئلة من المحتوى. جرّب تحديد نطاق أوضح أو نص أطول.")
        }

        return GeneratedExamPayload(title = title, questions = questions)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }
}
