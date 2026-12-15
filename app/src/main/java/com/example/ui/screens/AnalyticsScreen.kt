package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExamAttemptEntity
import com.example.model.AnalyticsSummary
import com.example.model.ExamStyle
import com.example.model.TopicStat
import com.example.ui.CoachUiState
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.ExamStylePill
import com.example.ui.components.ScoreCircleIndicator
import com.example.ui.components.ScoreTrendChart
import com.example.ui.components.formatDateShortAr
import com.example.ui.components.formatDurationAr
import com.example.ui.components.questionTypeIcon
import com.example.ui.components.scoreAccentColor
import com.example.ui.theme.LocalSemanticColors

@Composable
fun AnalyticsScreen(
    summary: AnalyticsSummary,
    attempts: List<ExamAttemptEntity>,
    coachState: CoachUiState,
    onRequestCoachAdvice: () -> Unit,
    onPracticeWeakTopic: (bookId: Long, topic: String) -> Unit,
    onOpenAttempt: (Long) -> Unit,
    onGoToLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.analytics_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "تحليل مستمر لمستواك، نقاط القوة والضعف، وتطور درجاتك",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (summary.totalAttempts == 0) {
                item(key = "empty_analytics") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Insights,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(46.dp)
                            )
                            Text(
                                text = stringResource(R.string.analytics_empty_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(R.string.analytics_empty_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onGoToLibrary,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("go_to_library_from_analytics"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("ابدأ من المكتبة")
                            }
                        }
                    }
                }
                return@LazyColumn
            }

            // KPI 2x2 Grid
            item(key = "kpis") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiCard(
                            label = "المعدل العام",
                            value = "${summary.averagePercent}%",
                            accent = scoreAccentColor(summary.averagePercent),
                            delta = summary.recentDelta,
                            modifier = Modifier.weight(1f)
                        )
                        KpiCard(
                            label = "أفضل نتيجة",
                            value = "${summary.bestPercent}%",
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiCard(
                            label = "الاختبارات المكتملة",
                            value = "${summary.totalAttempts}",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        KpiCard(
                            label = "الأسئلة المحلولة",
                            value = "${summary.totalQuestionsAnswered}",
                            accent = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Trend Line Chart
            item(key = "trend_chart") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.analytics_trend_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "الخط المتقطع: 75%",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.strength
                            )
                        }
                        ScoreTrendChart(points = summary.trendPoints)
                    }
                }
            }

            // Weaknesses Card with Direct Remedial Quiz Action
            item(key = "weaknesses") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (summary.hasCriticalWeaknesses) {
                            semantic.weaknessContainer.copy(alpha = 0.35f)
                        } else {
                            semantic.partialContainer.copy(alpha = 0.35f)
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        (if (summary.hasCriticalWeaknesses) semantic.weakness else semantic.partial).copy(alpha = 0.35f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PriorityHigh,
                                contentDescription = null,
                                tint = if (summary.hasCriticalWeaknesses) semantic.weakness else semantic.partial
                            )
                            Text(
                                text = if (summary.hasCriticalWeaknesses) stringResource(R.string.analytics_weaknesses_title)
                                else "مواضيع يمكنك رفع إتقانها",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        if (summary.weaknesses.isEmpty()) {
                            Text(
                                text = "أداء رائع! جميع المواضيع التي اختبرت بها حالياً عند 80% فأكثر.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        } else {
                            summary.weaknesses.forEach { stat ->
                                TopicProgressRow(
                                    stat = stat,
                                    accentColor = scoreAccentColor(stat.averagePercent),
                                    onPractice = if (stat.bookId > 0L) {
                                        { onPracticeWeakTopic(stat.bookId, stat.topic) }
                                    } else null
                                )
                            }
                        }
                    }
                }
            }

            // Strengths Card
            item(key = "strengths") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = semantic.strengthContainer.copy(alpha = 0.32f)
                    ),
                    border = BorderStroke(1.dp, semantic.strength.copy(alpha = 0.32f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = semantic.strength
                            )
                            Text(
                                text = stringResource(R.string.analytics_strengths_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        if (summary.strengths.isEmpty()) {
                            Text(
                                text = "أجب بدقة 75% أو أعلى في أي موضوع ليُدرج تلقائياً ضمن نقاط قوتك.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            summary.strengths.forEach { stat ->
                                TopicProgressRow(
                                    stat = stat,
                                    accentColor = semantic.strength,
                                    onPractice = null
                                )
                            }
                        }
                    }
                }
            }

            // Accuracy by Question Type (all 6 types!)
            if (summary.typeStats.isNotEmpty()) {
                item(key = "by_type") {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.analytics_by_type_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            summary.typeStats.forEach { stat ->
                                val barColor = scoreAccentColor(stat.averagePercent)
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = questionTypeIcon(stat.type),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "${stat.type.titleAr} (${stat.count})",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                        Text(
                                            text = "${stat.averagePercent}%",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = barColor
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { stat.averagePercent / 100f },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(9.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = barColor,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        strokeCap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Accuracy by Exam Style
            if (summary.styleStats.isNotEmpty()) {
                item(key = "by_style") {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.analytics_by_style_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            summary.styleStats.forEach { stat ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        ExamStylePill(style = stat.style)
                                        Text(
                                            text = "${stat.attemptsCount} اختبار",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "${stat.averagePercent}%",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = scoreAccentColor(stat.averagePercent)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // AI Study Coach Diagnostic Card
            item(key = "ai_coach") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.analytics_ai_coach_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        when (coachState) {
                            CoachUiState.Idle -> {
                                Text(
                                    text = "احصل على تحليل مخصّص وخطة مذاكرة عملية من 3 خطوات استناداً إلى نتائجك الفعلية ونقاط ضعفك.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onRequestCoachAdvice,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("request_ai_coach_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.analytics_ai_coach_button))
                                }
                            }

                            CoachUiState.Loading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                    Text(
                                        text = "جاري تحليل أدائك وبناء خطة المذاكرة…",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }

                            is CoachUiState.Streaming -> {
                                Text(
                                    text = coachState.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            is CoachUiState.Success -> {
                                Text(
                                    text = coachState.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FilledTonalButton(
                                    onClick = onRequestCoachAdvice,
                                    modifier = Modifier.height(44.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تحديث التوصية")
                                }
                            }

                            is CoachUiState.Error -> {
                                ErrorBannerCard(
                                    message = coachState.message,
                                    onRetry = onRequestCoachAdvice
                                )
                            }
                        }
                    }
                }
            }

            // Recent Attempts History
            item(key = "history_header") {
                Text(
                    text = stringResource(R.string.analytics_history_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(attempts, key = { it.id }) { attempt ->
                val style = ExamStyle.fromCode(attempt.styleCode)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onOpenAttempt(attempt.id) }
                        .testTag("attempt_history_${attempt.id}"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ScoreCircleIndicator(
                            percentage = attempt.percentage,
                            size = 56.dp,
                            strokeWidth = 6.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = attempt.examTitle,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${style.titleAr} • ${attempt.correctCount}✓ ${attempt.partialCount}~ ${attempt.wrongCount}✗ • ${formatDurationAr(attempt.durationSeconds)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatDateShortAr(attempt.completedAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    accent: Color,
    delta: Int? = null,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium,
                    color = accent
                )
                if (delta != null && delta != 0) {
                    val positive = delta > 0
                    val deltaColor = if (positive) semantic.strength else semantic.weakness
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (positive) Icons.AutoMirrored.Rounded.TrendingUp
                            else Icons.AutoMirrored.Rounded.TrendingDown,
                            contentDescription = null,
                            tint = deltaColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (positive) "+$delta%" else "$delta%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = deltaColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopicProgressRow(
    stat: TopicStat,
    accentColor: Color,
    onPractice: (() -> Unit)?
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stat.topic,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${stat.bookTitle} • ${stat.attemptsCount} سؤال",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${stat.averagePercent}%",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = accentColor
            )
        }
        LinearProgressIndicator(
            progress = { stat.averagePercent / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50)),
            color = accentColor,
            trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
            strokeCap = StrokeCap.Round
        )
        if (onPractice != null) {
            FilledTonalButton(
                onClick = onPractice,
                modifier = Modifier
                    .height(40.dp)
                    .testTag("practice_weak_topic_${stat.topic}"),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FitnessCenter,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.analytics_practice_weak_topic),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}
