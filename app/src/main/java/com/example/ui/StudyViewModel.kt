package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiExamService
import com.example.data.AnalyticsEngine
import com.example.data.AppDatabase
import com.example.data.BookEntity
import com.example.data.BookFileManager
import com.example.data.ExamAttemptEntity
import com.example.data.ExamEntity
import com.example.data.QuestionResultEntity
import com.example.data.StudyRepository
import com.example.model.AnalyticsSummary
import com.example.model.DifficultyLevel
import com.example.model.ExamGenerationRequest
import com.example.model.ExamLanguage
import com.example.model.ExamMode
import com.example.model.ExamQuestion
import com.example.model.ExamStyle
import com.example.model.JsonCodec
import com.example.model.QuestionType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "StudyViewModel"

enum class MainTab {
    LIBRARY,
    EXAMS,
    ANALYTICS
}

sealed interface AppScreen {
    data object Home : AppScreen
    data class Generator(val bookId: Long, val prefilledInstruction: String = "") : AppScreen
    data class ExamSession(val examId: Long, val studyBankMode: Boolean) : AppScreen
    data class AttemptReview(val attemptId: Long) : AppScreen
}

sealed interface AsyncOperationState {
    data object Idle : AsyncOperationState
    data object Loading : AsyncOperationState
    data class Error(val message: String) : AsyncOperationState
}

sealed interface CoachUiState {
    data object Idle : CoachUiState
    data object Loading : CoachUiState
    data class Streaming(val text: String) : CoachUiState
    data class Success(val text: String) : CoachUiState
    data class Error(val message: String) : CoachUiState
}

data class ActiveExamState(
    val exam: ExamEntity,
    val questions: List<ExamQuestion>,
    val studyBankMode: Boolean,
    val currentIndex: Int = 0,
    val answers: Map<String, String> = emptyMap(),
    val revealedQuestionIds: Set<String> = emptySet(),
    val elapsedSeconds: Int = 0
)

data class AttemptReviewData(
    val attempt: ExamAttemptEntity,
    val results: List<QuestionResultEntity>
)

class StudyViewModel(private val repository: StudyRepository) : ViewModel() {

    val books: StateFlow<List<BookEntity>> = repository.books
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val exams: StateFlow<List<ExamEntity>> = repository.exams
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val attempts: StateFlow<List<ExamAttemptEntity>> = repository.attempts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val analytics: StateFlow<AnalyticsSummary> = combine(
        repository.attempts,
        repository.allQuestionResults
    ) { attemptList, resultList ->
        AnalyticsEngine.compute(attemptList, resultList)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalyticsSummary())

    val latestScoreByExamId: StateFlow<Map<Long, ExamAttemptEntity>> = combine(
        repository.attempts
    ) { array ->
        val list = array[0]
        list.groupBy { it.examId }.mapValues { (_, group) -> group.maxBy { it.completedAt } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val examCountByBookId: StateFlow<Map<Long, Int>> = combine(
        repository.exams
    ) { array ->
        val list = array[0]
        list.mapNotNull { it.bookId }.groupingBy { it }.eachCount()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _selectedTab = MutableStateFlow(MainTab.LIBRARY)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _backStack = MutableStateFlow<List<AppScreen>>(listOf(AppScreen.Home))
    val currentScreen: StateFlow<AppScreen> = combine(_backStack) { it[0].last() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppScreen.Home)

    private val _isImportingBook = MutableStateFlow(false)
    val isImportingBook: StateFlow<Boolean> = _isImportingBook.asStateFlow()

    private val _generatorRequest = MutableStateFlow(ExamGenerationRequest(bookId = -1L))
    val generatorRequest: StateFlow<ExamGenerationRequest> = _generatorRequest.asStateFlow()

    private val _generatorBook = MutableStateFlow<BookEntity?>(null)
    val generatorBook: StateFlow<BookEntity?> = _generatorBook.asStateFlow()

    private val _generationState = MutableStateFlow<AsyncOperationState>(AsyncOperationState.Idle)
    val generationState: StateFlow<AsyncOperationState> = _generationState.asStateFlow()

    private val _activeExam = MutableStateFlow<ActiveExamState?>(null)
    val activeExam: StateFlow<ActiveExamState?> = _activeExam.asStateFlow()

    private val _gradingState = MutableStateFlow<AsyncOperationState>(AsyncOperationState.Idle)
    val gradingState: StateFlow<AsyncOperationState> = _gradingState.asStateFlow()

    private val _reviewData = MutableStateFlow<AttemptReviewData?>(null)
    val reviewData: StateFlow<AttemptReviewData?> = _reviewData.asStateFlow()

    private val _coachState = MutableStateFlow<CoachUiState>(CoachUiState.Idle)
    val coachState: StateFlow<CoachUiState> = _coachState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun navigateBack(): Boolean {
        val current = _backStack.value
        if (current.size <= 1) return false
        _generationState.value = AsyncOperationState.Idle
        _gradingState.value = AsyncOperationState.Idle
        _backStack.value = current.dropLast(1)
        return true
    }

    fun navigateHome(tab: MainTab) {
        _selectedTab.value = tab
        _generationState.value = AsyncOperationState.Idle
        _gradingState.value = AsyncOperationState.Idle
        _backStack.value = listOf(AppScreen.Home)
    }

    fun importDocument(uri: Uri) {
        viewModelScope.launch {
            _isImportingBook.value = true
            try {
                val book = repository.importDocument(uri)
                _messages.tryEmit("تمت إضافة «${book.title}» إلى مكتبتك.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to import document", e)
                _messages.tryEmit(e.message ?: "تعذّر استيراد الملف.")
            } finally {
                _isImportingBook.value = false
            }
        }
    }

    fun importImage(uri: Uri) {
        viewModelScope.launch {
            _isImportingBook.value = true
            try {
                val book = repository.importImage(uri)
                _messages.tryEmit("تم حفظ الصفحة «${book.title}» بنجاح.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to import image", e)
                _messages.tryEmit(e.message ?: "تعذّر حفظ الصورة.")
            } finally {
                _isImportingBook.value = false
            }
        }
    }

    fun savePastedText(title: String, subject: String, content: String, openGeneratorAfter: Boolean = false) {
        viewModelScope.launch {
            _isImportingBook.value = true
            try {
                val book = repository.savePastedText(title, subject, content)
                _messages.tryEmit("تم حفظ «${book.title}» بنجاح.")
                if (openGeneratorAfter) {
                    openGenerator(book.id)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save pasted text", e)
                _messages.tryEmit(e.message ?: "تعذّر حفظ النص.")
            } finally {
                _isImportingBook.value = false
            }
        }
    }

    fun deleteBook(book: BookEntity) {
        viewModelScope.launch {
            repository.deleteBook(book)
            _messages.tryEmit("تم حذف «${book.title}».")
        }
    }

    fun deleteExam(exam: ExamEntity) {
        viewModelScope.launch {
            repository.deleteExam(exam.id)
            _messages.tryEmit("تم حذف الاختبار.")
        }
    }

    fun openGenerator(bookId: Long, prefilledInstruction: String = "") {
        viewModelScope.launch {
            val book = repository.getBookById(bookId)
            if (book == null) {
                _messages.tryEmit("الملف الأصلي لهذا الموضوع غير موجود حالياً في المكتبة.")
                return@launch
            }
            _generatorBook.value = book
            _generatorRequest.update { prev ->
                prev.copy(
                    bookId = book.id,
                    customInstruction = prefilledInstruction
                )
            }
            _generationState.value = AsyncOperationState.Idle
            _backStack.update { it + AppScreen.Generator(book.id, prefilledInstruction) }
        }
    }

    fun updateStyle(style: ExamStyle) {
        _generatorRequest.update { it.copy(style = style) }
    }

    fun toggleQuestionType(type: QuestionType) {
        _generatorRequest.update { req ->
            val updated = req.selectedTypes.toMutableSet()
            if (type in updated) {
                if (updated.size > 1) updated.remove(type)
            } else {
                updated.add(type)
            }
            req.copy(selectedTypes = updated)
        }
    }

    fun selectAllQuestionTypes() {
        _generatorRequest.update { it.copy(selectedTypes = QuestionType.entries.toSet()) }
    }

    fun updateDifficulty(difficulty: DifficultyLevel) {
        _generatorRequest.update { it.copy(difficulty = difficulty) }
    }

    fun updateQuestionCount(count: Int) {
        _generatorRequest.update { it.copy(questionCount = count.coerceIn(4, 15)) }
    }

    fun updateLanguage(language: ExamLanguage) {
        _generatorRequest.update { it.copy(language = language) }
    }

    fun updateMode(mode: ExamMode) {
        _generatorRequest.update { it.copy(mode = mode) }
    }

    fun updateCustomInstruction(text: String) {
        _generatorRequest.update { it.copy(customInstruction = text) }
    }

    fun generateExam() {
        val request = _generatorRequest.value
        if (request.bookId <= 0L) return
        viewModelScope.launch {
            _generationState.value = AsyncOperationState.Loading
            try {
                val exam = repository.generateExam(request)
                _generationState.value = AsyncOperationState.Idle
                val questions = JsonCodec.decodeQuestions(exam.questionsJson)
                val isStudyBank = request.mode == ExamMode.STUDY_BANK
                _activeExam.value = ActiveExamState(
                    exam = exam,
                    questions = questions,
                    studyBankMode = isStudyBank
                )
                _backStack.update { stack ->
                    stack.dropLastWhile { it is AppScreen.Generator } + AppScreen.ExamSession(exam.id, isStudyBank)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Exam generation timed out", e)
                _generationState.value = AsyncOperationState.Error(
                    "استغرق توليد الأسئلة وقتاً أطول من المتوقع. جرّب تقليل عدد الأسئلة أو تحديد فصل أقصر ثم أعد المحاولة."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Exam generation failed", e)
                _generationState.value = AsyncOperationState.Error(
                    e.localizedMessage ?: "حدث خطأ أثناء توليد الاختبار. تحقق من الاتصال وحاول مرة أخرى."
                )
            }
        }
    }

    fun openExam(examId: Long, studyBankMode: Boolean) {
        viewModelScope.launch {
            val exam = repository.getExamById(examId) ?: return@launch
            val questions = JsonCodec.decodeQuestions(exam.questionsJson)
            _gradingState.value = AsyncOperationState.Idle
            _activeExam.value = ActiveExamState(
                exam = exam,
                questions = questions,
                studyBankMode = studyBankMode
            )
            _backStack.update { it + AppScreen.ExamSession(exam.id, studyBankMode) }
        }
    }

    fun setAnswer(questionId: String, value: String) {
        _activeExam.update { state ->
            state?.copy(answers = state.answers + (questionId to value))
        }
    }

    fun goToQuestion(index: Int) {
        _activeExam.update { state ->
            state?.copy(currentIndex = index.coerceIn(0, state.questions.lastIndex.coerceAtLeast(0)))
        }
    }

    fun toggleRevealAnswer(questionId: String) {
        _activeExam.update { state ->
            if (state == null) null
            else {
                val next = if (questionId in state.revealedQuestionIds) {
                    state.revealedQuestionIds - questionId
                } else {
                    state.revealedQuestionIds + questionId
                }
                state.copy(revealedQuestionIds = next)
            }
        }
    }

    fun toggleExamSessionMode() {
        _activeExam.update { state ->
            state?.copy(studyBankMode = !state.studyBankMode)
        }
    }

    fun tickExamTimer() {
        _activeExam.update { state ->
            if (state == null || state.studyBankMode) state
            else state.copy(elapsedSeconds = state.elapsedSeconds + 1)
        }
    }

    fun submitActiveExam() {
        val session = _activeExam.value ?: return
        viewModelScope.launch {
            _gradingState.value = AsyncOperationState.Loading
            try {
                val attemptId = repository.submitAndGradeExam(
                    exam = session.exam,
                    questions = session.questions,
                    answers = session.answers,
                    durationSeconds = session.elapsedSeconds
                )
                val loaded = repository.getAttemptWithResults(attemptId)
                _gradingState.value = AsyncOperationState.Idle
                if (loaded != null) {
                    _reviewData.value = AttemptReviewData(loaded.first, loaded.second)
                    _coachState.value = CoachUiState.Idle
                    _backStack.update { stack ->
                        stack.dropLastWhile { it is AppScreen.ExamSession } + AppScreen.AttemptReview(attemptId)
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Exam grading timed out", e)
                _gradingState.value = AsyncOperationState.Error(
                    "انتهت مهلة تصحيح الإجابات المقالية. إجاباتك محفوظة — اضغط إعادة المحاولة."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Exam grading failed", e)
                _gradingState.value = AsyncOperationState.Error(
                    e.localizedMessage ?: "تعذّر تصحيح الإجابات حالياً. إجاباتك ما زالت محفوظة."
                )
            }
        }
    }

    fun openAttemptReview(attemptId: Long) {
        viewModelScope.launch {
            val loaded = repository.getAttemptWithResults(attemptId) ?: return@launch
            _reviewData.value = AttemptReviewData(loaded.first, loaded.second)
            _backStack.update { it + AppScreen.AttemptReview(attemptId) }
        }
    }

    fun requestStudyAdvice() {
        val summary = analytics.value
        if (summary.totalAttempts == 0) return
        viewModelScope.launch {
            _coachState.value = CoachUiState.Loading
            try {
                val finalAdvice = repository.streamStudyAdvice(summary) { partial ->
                    _coachState.value = CoachUiState.Streaming(partial)
                }
                _coachState.value = CoachUiState.Success(finalAdvice)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Study coach advice timed out", e)
                _coachState.value = CoachUiState.Error("استغرق التحليل وقتاً أطول من المعتاد. حاول مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Study coach advice failed", e)
                _coachState.value = CoachUiState.Error(
                    e.localizedMessage ?: "تعذّر توليد خطة المذاكرة حالياً."
                )
            }
        }
    }

    fun buildShareTextForExam(exam: ExamEntity, includeAnswers: Boolean = true): String {
        val questions = JsonCodec.decodeQuestions(exam.questionsJson)
        return BookFileManager.formatExamForSharing(exam, questions, includeAnswers)
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appContext = context.applicationContext
            val db = AppDatabase.getInstance(appContext)
            val repo = StudyRepository(
                bookDao = db.bookDao(),
                examDao = db.examDao(),
                analyticsDao = db.analyticsDao(),
                fileManager = BookFileManager(appContext),
                aiService = AiExamService()
            )
            return StudyViewModel(repo) as T
        }
    }
}
