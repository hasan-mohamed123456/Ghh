package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ExamQuestion
import com.example.model.ExamStyle
import com.example.model.QuestionType
import com.example.ui.ActiveExamState
import com.example.ui.AsyncOperationState
import com.example.ui.components.ComparisonTableCard
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.ExamStylePill
import com.example.ui.components.FullScreenAiLoader
import com.example.ui.components.KeyPointsSection
import com.example.ui.components.QuestionTypePill
import com.example.ui.components.formatDurationAr
import com.example.ui.theme.LocalSemanticColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamSessionScreen(
    session: ActiveExamState,
    gradingState: AsyncOperationState,
    onBack: () -> Unit,
    onSetAnswer: (questionId: String, value: String) -> Unit,
    onGoToQuestion: (Int) -> Unit,
    onToggleReveal: (String) -> Unit,
    onToggleMode: () -> Unit,
    onTickTimer: () -> Unit,
    onShare: () -> Unit,
    onSubmit: () -> Unit
) {
    val isGrading = gradingState is AsyncOperationState.Loading
    var showLeaveDialog by remember { mutableStateOf(false) }
    var showSubmitDialog by remember { mutableStateOf(false) }

    val handleBackAttempt = {
        if (!session.studyBankMode && session.answers.values.any { it.isNotBlank() }) {
            showLeaveDialog = true
        } else {
            onBack()
        }
    }

    BackHandler(enabled = !isGrading) { handleBackAttempt() }

    LaunchedEffect(session.exam.id, session.studyBankMode, isGrading) {
        if (!session.studyBankMode && !isGrading) {
            while (true) {
                delay(1_000L)
                onTickTimer()
            }
        }
    }

    if (isGrading) {
        FullScreenAiLoader(
            title = stringResource(R.string.grading_loading_title),
            subtitle = stringResource(R.string.grading_loading_subtitle)
        )
        return
    }

    val questions = session.questions
    val currentQuestion = questions.getOrNull(session.currentIndex)
    val answeredCount = questions.count { !session.answers[it.id].isNullOrBlank() }
    val style = ExamStyle.fromCode(session.exam.styleCode)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = session.exam.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (session.studyBankMode) "وضع المراجعة النموذجية"
                                else "تمت الإجابة عن $answeredCount من ${questions.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = handleBackAttempt,
                            modifier = Modifier.testTag("exam_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back)
                            )
                        }
                    },
                    actions = {
                        if (!session.studyBankMode) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Timer,
                                        contentDescription = "الوقت المنقضي",
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = formatDurationAr(session.elapsedSeconds),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = onToggleMode,
                            modifier = Modifier.testTag("toggle_exam_mode_button")
                        ) {
                            Icon(
                                imageVector = if (session.studyBankMode) Icons.Rounded.Edit
                                else Icons.Rounded.AutoStories,
                                contentDescription = if (session.studyBankMode) "التبديل لوضع الاختبار"
                                else "التبديل لوضع المراجعة"
                            )
                        }
                        IconButton(
                            onClick = onShare,
                            modifier = Modifier.testTag("exam_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.action_share_exam)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
                LinearProgressIndicator(
                    progress = {
                        if (questions.isEmpty()) 0f
                        else if (session.studyBankMode) (session.currentIndex + 1f) / questions.size
                        else answeredCount.toFloat() / questions.size
                    },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        },
        bottomBar = {
            if (currentQuestion != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 760.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onGoToQuestion(session.currentIndex - 1) },
                                enabled = session.currentIndex > 0,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("prev_question_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.action_previous))
                            }

                            val isLast = session.currentIndex >= questions.lastIndex
                            if (!isLast) {
                                Button(
                                    onClick = { onGoToQuestion(session.currentIndex + 1) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("next_question_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(stringResource(R.string.action_next))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else if (!session.studyBankMode) {
                                Button(
                                    onClick = {
                                        if (answeredCount < questions.size) showSubmitDialog = true
                                        else onSubmit()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("submit_exam_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DoneAll,
                                        contentDescription = null,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_submit_exam))
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = onToggleMode,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("اختبر نفسك الآن")
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (currentQuestion == null) return@Scaffold

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "jumper") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        itemsIndexed(questions) { idx, q ->
                            val isCurrent = idx == session.currentIndex
                            val isAnswered = !session.answers[q.id].isNullOrBlank()
                            Surface(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable { onGoToQuestion(idx) }
                                    .testTag("question_dot_${idx + 1}"),
                                shape = CircleShape,
                                color = when {
                                    isCurrent -> MaterialTheme.colorScheme.primary
                                    isAnswered -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    width = if (isCurrent) 2.dp else 1.dp,
                                    color = when {
                                        isCurrent -> MaterialTheme.colorScheme.primary
                                        isAnswered -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = when {
                                            isCurrent -> MaterialTheme.colorScheme.onPrimary
                                            isAnswered -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (gradingState is AsyncOperationState.Error) {
                    item(key = "grading_error") {
                        ErrorBannerCard(
                            message = gradingState.message,
                            onRetry = onSubmit
                        )
                    }
                }

                item(key = "question_${currentQuestion.id}") {
                    QuestionBodyCard(
                        index = session.currentIndex,
                        total = questions.size,
                        style = style,
                        question = currentQuestion,
                        answer = session.answers[currentQuestion.id].orEmpty(),
                        studyBankMode = session.studyBankMode,
                        isRevealed = currentQuestion.id in session.revealedQuestionIds,
                        onAnswerChange = { onSetAnswer(currentQuestion.id, it) },
                        onToggleReveal = { onToggleReveal(currentQuestion.id) }
                    )
                }

                if (!session.studyBankMode && session.currentIndex < questions.lastIndex && answeredCount == questions.size) {
                    item(key = "early_submit") {
                        FilledTonalButton(
                            onClick = onSubmit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("early_submit_exam_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.DoneAll, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("أنهيت جميع الأسئلة — اضغط للتصحيح")
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(10.dp)) }
            }
        }
    }

    if (showLeaveDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = { Text("مغادرة الاختبار؟") },
            text = { Text("لن يتم حفظ إجاباتك الحالية إذا غادرت قبل الضغط على «إنهاء وتصحيح الاختبار».") },
            confirmButton = {
                Button(onClick = {
                    showLeaveDialog = false
                    onBack()
                }) {
                    Text("مغادرة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }) {
                    Text("متابعة الاختبار")
                }
            }
        )
    }

    if (showSubmitDialog) {
        val remaining = questions.size - answeredCount
        AlertDialog(
            onDismissRequest = { showSubmitDialog = false },
            title = { Text("تأكيد تسليم الاختبار") },
            text = { Text("تبقّى $remaining سؤال بدون إجابة. هل تريد إنهاء الاختبار وتصحيحه الآن؟") },
            confirmButton = {
                Button(onClick = {
                    showSubmitDialog = false
                    onSubmit()
                }) {
                    Text("تصحيح الآن")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitDialog = false }) {
                    Text("مراجعة الأسئلة")
                }
            }
        )
    }
}

@Composable
private fun QuestionBodyCard(
    index: Int,
    total: Int,
    style: ExamStyle,
    question: ExamQuestion,
    answer: String,
    studyBankMode: Boolean,
    isRevealed: Boolean,
    onAnswerChange: (String) -> Unit,
    onToggleReveal: () -> Unit
) {
    val letters = listOf("أ", "ب", "ج", "د")
    val semantic = LocalSemanticColors.current

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuestionTypePill(type = question.type)
                    ExamStylePill(style = style)
                }
                Text(
                    text = "${index + 1} / $total",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (question.topic.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = "الموضوع: ${question.topic}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = question.prompt,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            if (question.type == QuestionType.COMPARE &&
                (!question.conceptA.isNullOrBlank() || !question.conceptB.isNullOrBlank())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = question.conceptA ?: "المفهوم الأول",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.CompareArrows,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                    ) {
                        Text(
                            text = question.conceptB ?: "المفهوم الثاني",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            // Input controls tailored to each of the 6 question types
            when (question.type) {
                QuestionType.MCQ -> {
                    val selectedIdx = answer.toIntOrNull()
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        question.options.forEachIndexed { optIdx, optionText ->
                            val isSelected = selectedIdx == optIdx
                            val highlightCorrect = studyBankMode && isRevealed && question.correctOptionIndex == optIdx
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(15.dp))
                                    .clickable(enabled = !studyBankMode) { onAnswerChange(optIdx.toString()) }
                                    .testTag("mcq_option_$optIdx"),
                                shape = RoundedCornerShape(15.dp),
                                color = when {
                                    highlightCorrect -> semantic.strengthContainer
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.background
                                },
                                border = BorderStroke(
                                    width = if (isSelected || highlightCorrect) 2.dp else 1.dp,
                                    color = when {
                                        highlightCorrect -> semantic.strength
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    highlightCorrect -> semantic.strength
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = letters.getOrElse(optIdx) { "${optIdx + 1}" },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isSelected || highlightCorrect) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = optionText,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                QuestionType.TRUE_FALSE -> {
                    val chosen = when (answer.lowercase()) {
                        "true" -> true
                        "false" -> false
                        else -> null
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        listOf(true to "صح", false to "خطأ").forEach { (value, label) ->
                            val isSelected = chosen == value
                            val isCorrectRevealed = studyBankMode && isRevealed && question.correctBoolean == value
                            val accent = if (value) semantic.strength else semantic.weakness
                            val accentContainer = if (value) semantic.strengthContainer else semantic.weaknessContainer
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(72.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(enabled = !studyBankMode) { onAnswerChange(value.toString()) }
                                    .testTag(if (value) "tf_option_true" else "tf_option_false"),
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected || isCorrectRevealed) accentContainer
                                else MaterialTheme.colorScheme.background,
                                border = BorderStroke(
                                    width = if (isSelected || isCorrectRevealed) 2.dp else 1.dp,
                                    color = if (isSelected || isCorrectRevealed) accent
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = if (value) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                                        contentDescription = null,
                                        tint = accent
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                QuestionType.FILL_BLANK -> {
                    if (!studyBankMode) {
                        OutlinedTextField(
                            value = answer,
                            onValueChange = onAnswerChange,
                            placeholder = { Text(stringResource(R.string.fill_blank_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fill_blank_input")
                        )
                    }
                }

                QuestionType.DEFINITION, QuestionType.EXPLAIN_WHY, QuestionType.COMPARE -> {
                    if (!studyBankMode) {
                        val hint = when (question.type) {
                            QuestionType.DEFINITION -> "اكتب التعريف العلمي بأسلوبك الدقيق…"
                            QuestionType.EXPLAIN_WHY -> "اذكر السبب والتفسير العلمي بوضوح…"
                            QuestionType.COMPARE -> "اذكر أبرز أوجه الشبه والاختلاف بين المفهومين (يمكنك كتابتها كنقاط)…"
                            else -> stringResource(R.string.answer_field_hint)
                        }
                        OutlinedTextField(
                            value = answer,
                            onValueChange = onAnswerChange,
                            placeholder = { Text(hint) },
                            minLines = if (question.type == QuestionType.COMPARE) 5 else 4,
                            maxLines = 9,
                            shape = RoundedCornerShape(14.dp),
                            supportingText = { Text("سيتم تصحيح إجابتك دلالياً بالذكاء الاصطناعي وفق نقاط الدرجة.") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("written_answer_input")
                        )
                    }
                }
            }

            if (studyBankMode) {
                FilledTonalButton(
                    onClick = onToggleReveal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("reveal_answer_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = if (isRevealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isRevealed) stringResource(R.string.hide_answer)
                        else stringResource(R.string.reveal_answer)
                    )
                }

                AnimatedVisibility(
                    visible = isRevealed,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = semantic.strengthContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, semantic.strength.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lightbulb,
                                    contentDescription = null,
                                    tint = semantic.strength,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.model_answer_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = semantic.strength
                                )
                            }
                            Text(
                                text = question.modelAnswer,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (question.comparisonRows.isNotEmpty()) {
                                ComparisonTableCard(
                                    conceptA = question.conceptA.orEmpty(),
                                    conceptB = question.conceptB.orEmpty(),
                                    rows = question.comparisonRows
                                )
                            }
                            KeyPointsSection(keyPoints = question.keyPoints)
                            if (question.explanation.isNotBlank()) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = stringResource(R.string.explanation_label),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = question.explanation,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
