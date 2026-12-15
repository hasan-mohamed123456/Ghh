package com.example.model

import org.json.JSONArray
import org.json.JSONObject

enum class BookSourceType(val labelAr: String) {
    PDF("ملف PDF"),
    TEXT("ملف نصي"),
    IMAGE("صورة صفحة"),
    PASTED("نص مضاف");

    companion object {
        fun fromName(name: String): BookSourceType =
            entries.firstOrNull { it.name == name } ?: TEXT
    }
}

enum class ExamStyle(
    val titleAr: String,
    val badgeAr: String,
    val subtitleAr: String,
    val promptGuidance: String
) {
    IRAQI(
        titleAr = "وزاري عراقي",
        badgeAr = "عراقي",
        subtitleAr = "أسلوب السادس الإعدادي والوزاري الدقيق",
        promptGuidance = "Adopt the authentic Iraqi Ministerial Exam (الامتحان الوزاري العراقي - السادس الإعدادي) style: formal authoritative Arabic phrasing such as «عَرّف ما يأتي»، «علّل ما يأتي تعليلاً علمياً دقيقاً»، «قارن بين ... و ...»، «اختر الإجابة الصحيحة من بين الأقواس»، «املأ الفراغات الآتية بما يناسبها»، «ضع كلمة صح أو خطأ مع تصحيح الخطأ». Emphasize textbook precision, scientific terminology, and recurring ministerial details."
    ),
    JORDANIAN(
        titleAr = "توجيهي أردني",
        badgeAr = "أردني",
        subtitleAr = "فهم عميق وتطبيقات على نمط التوجيهي",
        promptGuidance = "Adopt the authentic Jordanian Tawjihi (الثانوية العامة الأردنية - التوجيهي) exam style: structured conceptual accuracy, multi-step analytical multiple-choice items, crisp MOE-style definitions, cause-and-effect justifications, and careful differentiation of similar curriculum concepts."
    ),
    AMERICAN(
        titleAr = "أمريكي (SAT / AP)",
        badgeAr = "أمريكي",
        subtitleAr = "تفكير نقدي، تحليل واستنتاج تطبيقي",
        promptGuidance = "Adopt the authentic American standardized exam (SAT / AP) style: emphasize reading evidence, critical thinking, conceptual application scenarios, plausible distractor elimination in MCQs, concise thesis-driven explanations, and analytical compare-and-contrast rubrics."
    ),
    EGYPTIAN(
        titleAr = "ثانوية عامة مصرية",
        badgeAr = "مصري",
        subtitleAr = "نظام حديث يركز على الفهم والربط",
        promptGuidance = "Adopt the modern Egyptian Thanaweya Amma (الثانوية العامة المصرية - النظام الحديث) style: open-book comprehension focus, linking ideas across sections, subtle analytical distractors, inference over rote memorization, and clear explanatory feedback."
    ),
    SAUDI(
        titleAr = "سعودي (تحصيلي)",
        badgeAr = "سعودي",
        subtitleAr = "أسئلة مركّزة سريعة تختبر الإتقان",
        promptGuidance = "Adopt the authentic Saudi Tahsili / Qudrat (الاختبار التحصيلي السعودي) style: crisp, concise, high-signal stems testing exact conceptual mastery, key laws/relationships, rapid distinction between terms, and unambiguous answer keys."
    ),
    BRITISH(
        titleAr = "بريطاني (IGCSE)",
        badgeAr = "بريطاني",
        subtitleAr = "كلمات أمر أكاديمية ومعيار تصحيح نقطي",
        promptGuidance = "Adopt the authentic British IGCSE / Cambridge exam style: explicit academic command words localized to the exam language (Define, State, Explain why, Compare and contrast, Identify), with strict bullet-point mark-scheme grading criteria."
    );

    companion object {
        fun fromCode(code: String): ExamStyle =
            entries.firstOrNull { it.name == code } ?: IRAQI
    }
}

enum class QuestionType(
    val titleAr: String,
    val shortAr: String,
    val isObjective: Boolean,
    val promptInstruction: String
) {
    MCQ(
        titleAr = "اختيار من متعدد",
        shortAr = "اختيارات",
        isObjective = true,
        promptInstruction = "MCQ: provide exactly 4 clear distinct options in `options` and set `correctOptionIndex` (0..3)."
    ),
    TRUE_FALSE(
        titleAr = "صح وخطأ",
        shortAr = "صح وخطأ",
        isObjective = true,
        promptInstruction = "TRUE_FALSE: provide a clear unambiguous statement in `prompt`, set `correctBoolean` (true or false), and explain/correct the mistake in `explanation` and `modelAnswer`."
    ),
    FILL_BLANK(
        titleAr = "املأ الفراغات",
        shortAr = "فراغات",
        isObjective = false,
        promptInstruction = "FILL_BLANK: include `_____` inside `prompt` marking the blank, and put the concise exact missing term/phrase in `modelAnswer`."
    ),
    DEFINITION(
        titleAr = "تعاريف",
        shortAr = "تعاريف",
        isObjective = false,
        promptInstruction = "DEFINITION: ask the student to define a key concept/term from the book, put the authoritative model definition in `modelAnswer`, and 2-4 essential rubric points in `keyPoints`."
    ),
    EXPLAIN_WHY(
        titleAr = "علّل / فسّر",
        shortAr = "علّل",
        isObjective = false,
        promptInstruction = "EXPLAIN_WHY: ask why a phenomenon, rule, or event occurs (e.g. «علّل ما يأتي...»), put the complete logical/scientific reason in `modelAnswer`, and 2-4 essential rubric points in `keyPoints`."
    ),
    COMPARE(
        titleAr = "مقارنة المفاهيم",
        shortAr = "مقارنة",
        isObjective = false,
        promptInstruction = "COMPARE: compare two concepts from the book. Populate `conceptA`, `conceptB`, and 3-4 structured rows in `comparisonRows` (`aspect`, `valueA`, `valueB`), plus a concise summary in `modelAnswer` and essential points in `keyPoints`."
    );

    companion object {
        fun fromCode(code: String): QuestionType =
            entries.firstOrNull { it.name == code.uppercase() } ?: MCQ
    }
}

enum class DifficultyLevel(val titleAr: String, val promptLabel: String) {
    EASY("سهل", "Easy (foundational recall and direct concepts)"),
    MEDIUM("متوسط", "Medium (balanced comprehension and standard exam challenge)"),
    HARD("صعب / متقدم", "Hard (challenging higher-order, ministerial/honors difficulty)"),
    MIXED("متنوع", "Mixed (graduated mix of easy, medium, and challenging questions)");

    companion object {
        fun fromCode(code: String): DifficultyLevel =
            entries.firstOrNull { it.name == code } ?: MIXED
    }
}

enum class ExamLanguage(val titleAr: String, val promptDirective: String) {
    AUTO("نفس لغة الكتاب", "Write all questions, options, topics, model answers, comparison tables, and explanations in the SAME primary language as the provided book content."),
    ARABIC("العربية", "Write all questions, options, topics, model answers, comparison tables, and explanations in clear, formal Academic Arabic (keep necessary foreign scientific symbols/terms in parentheses when helpful)."),
    ENGLISH("الإنجليزية", "Write all questions, options, topics, model answers, comparison tables, and explanations in clear academic English.")
}

enum class ExamMode(val titleAr: String, val subtitleAr: String) {
    INTERACTIVE("اختبار تفاعلي", "أجب بنفسك واحصل على تصحيح ذكي وتحديث لتحليلاتك"),
    STUDY_BANK("مراجعة نموذجية", "تصفّح الأسئلة مع إمكانية إظهار الإجابة النموذجية مباشرة");

    companion object {
        fun fromCode(code: String): ExamMode =
            entries.firstOrNull { it.name == code } ?: INTERACTIVE
    }
}

enum class AnswerVerdict(val titleAr: String) {
    CORRECT("صحيحة"),
    PARTIAL("جزئية"),
    WRONG("خاطئة");

    companion object {
        fun fromScore(scorePercent: Int): AnswerVerdict = when {
            scorePercent >= 80 -> CORRECT
            scorePercent >= 40 -> PARTIAL
            else -> WRONG
        }

        fun fromCode(code: String): AnswerVerdict =
            entries.firstOrNull { it.name == code } ?: WRONG
    }
}

data class ComparisonRow(
    val aspect: String,
    val valueA: String,
    val valueB: String
)

data class ExamQuestion(
    val id: String,
    val type: QuestionType,
    val topic: String,
    val prompt: String,
    val options: List<String> = emptyList(),
    val correctOptionIndex: Int? = null,
    val correctBoolean: Boolean? = null,
    val modelAnswer: String,
    val explanation: String,
    val keyPoints: List<String> = emptyList(),
    val conceptA: String? = null,
    val conceptB: String? = null,
    val comparisonRows: List<ComparisonRow> = emptyList()
)

data class GeneratedExamPayload(
    val title: String,
    val questions: List<ExamQuestion>
)

data class WrittenGradeItem(
    val questionId: String,
    val scorePercent: Int,
    val feedback: String
)

data class ExamGenerationRequest(
    val bookId: Long,
    val style: ExamStyle = ExamStyle.IRAQI,
    val selectedTypes: Set<QuestionType> = setOf(
        QuestionType.MCQ,
        QuestionType.TRUE_FALSE,
        QuestionType.FILL_BLANK,
        QuestionType.DEFINITION,
        QuestionType.EXPLAIN_WHY,
        QuestionType.COMPARE
    ),
    val difficulty: DifficultyLevel = DifficultyLevel.MIXED,
    val questionCount: Int = 6,
    val language: ExamLanguage = ExamLanguage.AUTO,
    val mode: ExamMode = ExamMode.INTERACTIVE,
    val customInstruction: String = ""
)

data class TopicStat(
    val topic: String,
    val bookId: Long,
    val bookTitle: String,
    val averagePercent: Int,
    val attemptsCount: Int
)

data class TypeStat(
    val type: QuestionType,
    val averagePercent: Int,
    val count: Int
)

data class StyleStat(
    val style: ExamStyle,
    val averagePercent: Int,
    val attemptsCount: Int
)

data class AttemptTrendPoint(
    val attemptId: Long,
    val label: String,
    val percentage: Int
)

data class AnalyticsSummary(
    val totalAttempts: Int = 0,
    val totalQuestionsAnswered: Int = 0,
    val averagePercent: Int = 0,
    val bestPercent: Int = 0,
    val recentDelta: Int? = null,
    val strengths: List<TopicStat> = emptyList(),
    val weaknesses: List<TopicStat> = emptyList(),
    val hasCriticalWeaknesses: Boolean = false,
    val typeStats: List<TypeStat> = emptyList(),
    val styleStats: List<StyleStat> = emptyList(),
    val trendPoints: List<AttemptTrendPoint> = emptyList()
)

object JsonCodec {
    fun encodeQuestions(questions: List<ExamQuestion>): String {
        val array = JSONArray()
        questions.forEach { q ->
            val obj = JSONObject().apply {
                put("id", q.id)
                put("type", q.type.name)
                put("topic", q.topic)
                put("prompt", q.prompt)
                put("options", JSONArray(q.options))
                if (q.correctOptionIndex != null) put("correctOptionIndex", q.correctOptionIndex)
                if (q.correctBoolean != null) put("correctBoolean", q.correctBoolean)
                put("modelAnswer", q.modelAnswer)
                put("explanation", q.explanation)
                put("keyPoints", JSONArray(q.keyPoints))
                if (!q.conceptA.isNullOrBlank()) put("conceptA", q.conceptA)
                if (!q.conceptB.isNullOrBlank()) put("conceptB", q.conceptB)
                put("comparisonRows", encodeComparisonRowsToArray(q.comparisonRows))
            }
            array.put(obj)
        }
        return array.toString()
    }

    fun decodeQuestions(json: String): List<ExamQuestion> {
        if (json.isBlank()) return emptyList()
        val array = JSONArray(json)
        return (0 until array.length()).map { i ->
            val obj = array.getJSONObject(i)
            ExamQuestion(
                id = obj.optString("id", "q_${i + 1}"),
                type = QuestionType.fromCode(obj.optString("type", "MCQ")),
                topic = obj.optString("topic", "مفهوم عام").ifBlank { "مفهوم عام" },
                prompt = obj.optString("prompt", ""),
                options = obj.optJSONArray("options").toStringList(),
                correctOptionIndex = if (obj.has("correctOptionIndex") && !obj.isNull("correctOptionIndex")) {
                    obj.optInt("correctOptionIndex")
                } else null,
                correctBoolean = if (obj.has("correctBoolean") && !obj.isNull("correctBoolean")) {
                    obj.optBoolean("correctBoolean")
                } else null,
                modelAnswer = obj.optString("modelAnswer", ""),
                explanation = obj.optString("explanation", ""),
                keyPoints = obj.optJSONArray("keyPoints").toStringList(),
                conceptA = obj.optString("conceptA", "").ifBlank { null },
                conceptB = obj.optString("conceptB", "").ifBlank { null },
                comparisonRows = decodeComparisonRowsArray(obj.optJSONArray("comparisonRows"))
            )
        }
    }

    fun encodeComparisonRows(rows: List<ComparisonRow>): String =
        encodeComparisonRowsToArray(rows).toString()

    fun decodeComparisonRows(json: String): List<ComparisonRow> {
        if (json.isBlank()) return emptyList()
        return decodeComparisonRowsArray(JSONArray(json))
    }

    fun encodeStringList(items: List<String>): String = JSONArray(items).toString()

    fun decodeStringList(json: String): List<String> {
        if (json.isBlank()) return emptyList()
        return JSONArray(json).toStringList()
    }

    private fun encodeComparisonRowsToArray(rows: List<ComparisonRow>): JSONArray {
        val array = JSONArray()
        rows.forEach { row ->
            array.put(
                JSONObject().apply {
                    put("aspect", row.aspect)
                    put("valueA", row.valueA)
                    put("valueB", row.valueB)
                }
            )
        }
        return array
    }

    private fun decodeComparisonRowsArray(array: JSONArray?): List<ComparisonRow> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            val aspect = obj.optString("aspect", "").trim()
            val valueA = obj.optString("valueA", "").trim()
            val valueB = obj.optString("valueB", "").trim()
            if (aspect.isEmpty() && valueA.isEmpty() && valueB.isEmpty()) null
            else ComparisonRow(aspect, valueA, valueB)
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { i ->
            optString(i, "").trim().takeIf { it.isNotEmpty() }
        }
    }
}
