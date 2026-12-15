package com.example.data

import com.example.model.AnalyticsSummary
import com.example.model.AttemptTrendPoint
import com.example.model.ExamStyle
import com.example.model.QuestionType
import com.example.model.StyleStat
import com.example.model.TopicStat
import com.example.model.TypeStat
import kotlin.math.roundToInt

object AnalyticsEngine {

    fun compute(
        attempts: List<ExamAttemptEntity>,
        results: List<QuestionResultEntity>
    ): AnalyticsSummary {
        if (attempts.isEmpty()) return AnalyticsSummary()

        val totalAttempts = attempts.size
        val averagePercent = attempts.map { it.percentage }.average().roundToInt()
        val bestPercent = attempts.maxOf { it.percentage }
        val totalQuestions = results.size.takeIf { it > 0 } ?: attempts.sumOf { it.totalQuestions }

        val chronological = attempts.sortedBy { it.completedAt }
        val recentDelta = if (chronological.size >= 2) {
            val latest = chronological.last().percentage
            val previousAvg = chronological.dropLast(1).map { it.percentage }.average().roundToInt()
            latest - previousAvg
        } else {
            null
        }

        val trendPoints = chronological.takeLast(10).mapIndexed { index, attempt ->
            AttemptTrendPoint(
                attemptId = attempt.id,
                label = "#${index + 1}",
                percentage = attempt.percentage
            )
        }

        val topicStats = results
            .groupBy { it.topic.trim().ifBlank { "مفاهيم عامة" } }
            .map { (topic, items) ->
                val latestItem = items.maxByOrNull { it.answeredAt } ?: items.first()
                TopicStat(
                    topic = topic,
                    bookId = latestItem.bookId ?: -1L,
                    bookTitle = latestItem.bookTitle,
                    averagePercent = items.map { it.scorePercent }.average().roundToInt(),
                    attemptsCount = items.size
                )
            }

        val strengths = topicStats
            .filter { it.averagePercent >= 75 }
            .sortedWith(compareByDescending<TopicStat> { it.averagePercent }.thenByDescending { it.attemptsCount })
            .take(6)

        val criticalWeaknesses = topicStats
            .filter { it.averagePercent < 65 }
            .sortedWith(compareBy<TopicStat> { it.averagePercent }.thenByDescending { it.attemptsCount })
            .take(6)

        val weaknesses = if (criticalWeaknesses.isNotEmpty()) {
            criticalWeaknesses
        } else {
            topicStats
                .filter { it.averagePercent < 80 }
                .sortedBy { it.averagePercent }
                .take(4)
        }

        val typeStats = results
            .groupBy { QuestionType.fromCode(it.questionTypeCode) }
            .map { (type, items) ->
                TypeStat(
                    type = type,
                    averagePercent = items.map { it.scorePercent }.average().roundToInt(),
                    count = items.size
                )
            }
            .sortedByDescending { it.count }

        val styleStats = attempts
            .groupBy { ExamStyle.fromCode(it.styleCode) }
            .map { (style, items) ->
                StyleStat(
                    style = style,
                    averagePercent = items.map { it.percentage }.average().roundToInt(),
                    attemptsCount = items.size
                )
            }
            .sortedByDescending { it.attemptsCount }

        return AnalyticsSummary(
            totalAttempts = totalAttempts,
            totalQuestionsAnswered = totalQuestions,
            averagePercent = averagePercent,
            bestPercent = bestPercent,
            recentDelta = recentDelta,
            strengths = strengths,
            weaknesses = weaknesses,
            hasCriticalWeaknesses = criticalWeaknesses.isNotEmpty(),
            typeStats = typeStats,
            styleStats = styleStats,
            trendPoints = trendPoints
        )
    }

    fun buildReportPromptText(summary: AnalyticsSummary): String = buildString {
        appendLine("إحصائيات أداء الطالب من اختباراته السابقة:")
        appendLine("- عدد الاختبارات المكتملة: ${summary.totalAttempts}")
        appendLine("- إجمالي الأسئلة المحلولة: ${summary.totalQuestionsAnswered}")
        appendLine("- المعدل العام: ${summary.averagePercent}%")
        appendLine("- أفضل درجة: ${summary.bestPercent}%")
        if (summary.strengths.isNotEmpty()) {
            appendLine("- نقاط القوة (المواضيع المتقنة):")
            summary.strengths.forEach {
                appendLine("  * ${it.topic} (${it.bookTitle}): ${it.averagePercent}% من ${it.attemptsCount} سؤال")
            }
        }
        if (summary.weaknesses.isNotEmpty()) {
            appendLine("- نقاط الضعف / المواضيع التي تحتاج مراجعة:")
            summary.weaknesses.forEach {
                appendLine("  * ${it.topic} (${it.bookTitle}): ${it.averagePercent}% من ${it.attemptsCount} سؤال")
            }
        }
        if (summary.typeStats.isNotEmpty()) {
            appendLine("- الدقة حسب نوع السؤال:")
            summary.typeStats.forEach {
                appendLine("  * ${it.type.titleAr}: ${it.averagePercent}% (${it.count} سؤال)")
            }
        }
        if (summary.styleStats.isNotEmpty()) {
            appendLine("- الأداء حسب نمط الامتحان:")
            summary.styleStats.forEach {
                appendLine("  * ${it.style.titleAr}: ${it.averagePercent}% (${it.attemptsCount} اختبار)")
            }
        }
    }
}
