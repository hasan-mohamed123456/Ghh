package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.ui.AppScreen
import com.example.ui.MainTab
import com.example.ui.StudyViewModel
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AttemptReviewScreen
import com.example.ui.screens.ExamSessionScreen
import com.example.ui.screens.ExamsScreen
import com.example.ui.screens.GeneratorScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.theme.IkhtibarakTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI, ViewModels, or AI operations.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                IkhtibarakTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        IkhtibarakApp()
                    }
                }
            }
        }
    }
}

private data class NavDestination(
    val tab: MainTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val mainDestinations = listOf(
    NavDestination(
        tab = MainTab.LIBRARY,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Rounded.LibraryBooks,
        unselectedIcon = Icons.Outlined.LibraryBooks,
        tag = "nav_tab_library"
    ),
    NavDestination(
        tab = MainTab.EXAMS,
        labelRes = R.string.nav_exams,
        selectedIcon = Icons.Rounded.Quiz,
        unselectedIcon = Icons.Outlined.Quiz,
        tag = "nav_tab_exams"
    ),
    NavDestination(
        tab = MainTab.ANALYTICS,
        labelRes = R.string.nav_analytics,
        selectedIcon = Icons.Rounded.Analytics,
        unselectedIcon = Icons.Outlined.Analytics,
        tag = "nav_tab_analytics"
    )
)

@Composable
private fun IkhtibarakApp() {
    val context = LocalContext.current
    val viewModel: StudyViewModel = viewModel(factory = remember { StudyViewModel.Factory(context) })

    val books by viewModel.books.collectAsStateWithLifecycle()
    val exams by viewModel.exams.collectAsStateWithLifecycle()
    val attempts by viewModel.attempts.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val latestScoreByExamId by viewModel.latestScoreByExamId.collectAsStateWithLifecycle()
    val examCountByBookId by viewModel.examCountByBookId.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val isImporting by viewModel.isImportingBook.collectAsStateWithLifecycle()
    val generatorBook by viewModel.generatorBook.collectAsStateWithLifecycle()
    val generatorRequest by viewModel.generatorRequest.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val activeExam by viewModel.activeExam.collectAsStateWithLifecycle()
    val gradingState by viewModel.gradingState.collectAsStateWithLifecycle()
    val reviewData by viewModel.reviewData.collectAsStateWithLifecycle()
    val coachState by viewModel.coachState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importDocument(uri)
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.importImage(uri)
    }

    val shareText: (String, String) -> Unit = { title, text ->
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(sendIntent, title))
    }

    Crossfade(targetState = currentScreen, label = "root_screen") { screen ->
        when (screen) {
            AppScreen.Home -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp
                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        containerColor = MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 2.dp
                                ) {
                                    mainDestinations.forEach { dest ->
                                        val isSelected = selectedTab == dest.tab
                                        NavigationBarItem(
                                            selected = isSelected,
                                            onClick = { viewModel.selectTab(dest.tab) },
                                            modifier = Modifier.testTag(dest.tag),
                                            icon = {
                                                Icon(
                                                    imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = stringResource(dest.labelRes)
                                                )
                                            },
                                            label = { Text(stringResource(dest.labelRes)) }
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    mainDestinations.forEach { dest ->
                                        val isSelected = selectedTab == dest.tab
                                        NavigationRailItem(
                                            selected = isSelected,
                                            onClick = { viewModel.selectTab(dest.tab) },
                                            modifier = Modifier.testTag(dest.tag),
                                            icon = {
                                                Icon(
                                                    imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = stringResource(dest.labelRes)
                                                )
                                            },
                                            label = { Text(stringResource(dest.labelRes)) }
                                        )
                                    }
                                }
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                Crossfade(targetState = selectedTab, label = "home_tab") { tab ->
                                    when (tab) {
                                        MainTab.LIBRARY -> LibraryScreen(
                                            books = books,
                                            examCountByBookId = examCountByBookId,
                                            isImporting = isImporting,
                                            onPickDocument = {
                                                documentPicker.launch(
                                                    arrayOf("application/pdf", "text/plain", "text/markdown")
                                                )
                                            },
                                            onPickImage = {
                                                imagePicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            onSavePastedText = viewModel::savePastedText,
                                            onCreateExam = { bookId -> viewModel.openGenerator(bookId) },
                                            onDeleteBook = viewModel::deleteBook
                                        )

                                        MainTab.EXAMS -> ExamsScreen(
                                            exams = exams,
                                            latestScoreByExamId = latestScoreByExamId,
                                            onStartExam = { id -> viewModel.openExam(id, studyBankMode = false) },
                                            onOpenStudyBank = { id -> viewModel.openExam(id, studyBankMode = true) },
                                            onShareExam = { exam ->
                                                shareText(exam.title, viewModel.buildShareTextForExam(exam))
                                            },
                                            onDeleteExam = viewModel::deleteExam,
                                            onGoToLibrary = { viewModel.selectTab(MainTab.LIBRARY) }
                                        )

                                        MainTab.ANALYTICS -> AnalyticsScreen(
                                            summary = analytics,
                                            attempts = attempts,
                                            coachState = coachState,
                                            onRequestCoachAdvice = viewModel::requestStudyAdvice,
                                            onPracticeWeakTopic = { bookId, topic ->
                                                viewModel.openGenerator(
                                                    bookId = bookId,
                                                    prefilledInstruction = "ركّز الاختبار على تقوية موضوع: $topic مع شرح واضح للإجابات."
                                                )
                                            },
                                            onOpenAttempt = viewModel::openAttemptReview,
                                            onGoToLibrary = { viewModel.selectTab(MainTab.LIBRARY) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            is AppScreen.Generator -> GeneratorScreen(
                book = generatorBook,
                request = generatorRequest,
                generationState = generationState,
                onBack = { viewModel.navigateBack() },
                onSelectStyle = viewModel::updateStyle,
                onToggleType = viewModel::toggleQuestionType,
                onSelectAllTypes = viewModel::selectAllQuestionTypes,
                onSelectDifficulty = viewModel::updateDifficulty,
                onChangeCount = viewModel::updateQuestionCount,
                onSelectLanguage = viewModel::updateLanguage,
                onSelectMode = viewModel::updateMode,
                onChangeInstruction = viewModel::updateCustomInstruction,
                onGenerate = viewModel::generateExam
            )

            is AppScreen.ExamSession -> {
                val session = activeExam
                if (session != null) {
                    ExamSessionScreen(
                        session = session,
                        gradingState = gradingState,
                        onBack = { viewModel.navigateBack() },
                        onSetAnswer = viewModel::setAnswer,
                        onGoToQuestion = viewModel::goToQuestion,
                        onToggleReveal = viewModel::toggleRevealAnswer,
                        onToggleMode = viewModel::toggleExamSessionMode,
                        onTickTimer = viewModel::tickExamTimer,
                        onShare = {
                            shareText(session.exam.title, viewModel.buildShareTextForExam(session.exam))
                        },
                        onSubmit = viewModel::submitActiveExam
                    )
                }
            }

            is AppScreen.AttemptReview -> {
                val data = reviewData
                if (data != null) {
                    AttemptReviewScreen(
                        data = data,
                        onBack = { viewModel.navigateBack() },
                        onRetake = { examId -> viewModel.openExam(examId, studyBankMode = false) },
                        onOpenAnalytics = { viewModel.navigateHome(MainTab.ANALYTICS) }
                    )
                }
            }
        }
    }
}
