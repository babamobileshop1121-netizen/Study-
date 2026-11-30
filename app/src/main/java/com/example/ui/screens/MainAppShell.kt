package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.UserProfile
import com.example.ui.components.AccountSettingsDialog
import com.example.ui.components.CoinBalanceBadge
import com.example.ui.components.InterruptedSessionRecoveryDialog
import com.example.ui.components.NotificationCenterDialog
import com.example.ui.components.ReferralDialog
import com.example.ui.components.RewardShopDialog
import com.example.ui.viewmodel.QuizPresetRequest
import com.example.ui.viewmodel.QuizViewModel
import com.example.ui.viewmodel.StudyViewModel
import com.example.ui.viewmodel.TutorViewModel

private enum class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    PLANNER("planner", "Planner", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    FOCUS_LOCK("focus_lock", "Focus Lock", Icons.Filled.LockClock, Icons.Outlined.LockClock),
    AI_QUIZ("ai_quiz", "AI Quiz", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    PROGRESS("progress", "Progress", Icons.Filled.Insights, Icons.Outlined.Insights)
}

private enum class SecondaryWorkspace {
    NONE,
    TUTOR,
    REVISION,
    EXAMS,
    VAULT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppShell(
    studyViewModel: StudyViewModel,
    quizViewModel: QuizViewModel,
    tutorViewModel: TutorViewModel,
    initialDeepLinkRoute: String? = null,
    onConsumeDeepLinkRoute: () -> Unit = {},
    onRequestSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val profile by studyViewModel.profile.collectAsStateWithLifecycle()
    val sessionsState by studyViewModel.sessionsState.collectAsStateWithLifecycle()
    val focusLogs by studyViewModel.focusLogs.collectAsStateWithLifecycle()
    val quizHistory by studyViewModel.quizHistory.collectAsStateWithLifecycle()
    val blockedPackages by studyViewModel.blockedPackages.collectAsStateWithLifecycle()
    val darkMode by studyViewModel.darkMode.collectAsStateWithLifecycle()
    val feedback by studyViewModel.feedback.collectAsStateWithLifecycle()

    val revisionItems by studyViewModel.revisionItems.collectAsStateWithLifecycle()
    val flashcards by studyViewModel.flashcards.collectAsStateWithLifecycle()
    val exams by studyViewModel.exams.collectAsStateWithLifecycle()
    val examChapters by studyViewModel.examChapters.collectAsStateWithLifecycle()
    val vaultNotes by studyViewModel.vaultNotes.collectAsStateWithLifecycle()
    val vaultAiState by studyViewModel.vaultAiState.collectAsStateWithLifecycle()
    val dailyActivities by studyViewModel.dailyActivities.collectAsStateWithLifecycle()
    val coachReflections by studyViewModel.coachReflections.collectAsStateWithLifecycle()
    val coachUiState by studyViewModel.coachUiState.collectAsStateWithLifecycle()
    val settings by studyViewModel.settings.collectAsStateWithLifecycle()
    val streakSummary by studyViewModel.streakSummary.collectAsStateWithLifecycle()
    val dailyScoreReport by studyViewModel.dailyScoreReport.collectAsStateWithLifecycle()
    val weakEvaluations by studyViewModel.weakEvaluations.collectAsStateWithLifecycle()
    val subjectMasteries by studyViewModel.subjectMasteries.collectAsStateWithLifecycle()
    val weakAnalyses by studyViewModel.weakAnalyses.collectAsStateWithLifecycle()
    val analyzingChapterId by studyViewModel.analyzingChapterId.collectAsStateWithLifecycle()
    val activeNotifications by studyViewModel.activeNotifications.collectAsStateWithLifecycle()
    val pendingRecovery by studyViewModel.pendingRecovery.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: BottomTab.HOME.route

    var activeWorkspace by remember { mutableStateOf(SecondaryWorkspace.NONE) }
    var showRewardShop by remember { mutableStateOf(false) }
    var showReferralDialog by remember { mutableStateOf(false) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showNotificationCenter by remember { mutableStateOf(false) }
    var quizPresetRequest by remember { mutableStateOf<QuizPresetRequest?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        val msg = feedback?.message
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            studyViewModel.clearFeedback()
        }
    }

    LaunchedEffect(revisionItems.size, exams.size) {
        studyViewModel.checkAndDispatchReminders(context)
    }

    fun navigateToTab(route: String) {
        activeWorkspace = SecondaryWorkspace.NONE
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun routeToDestination(route: String) {
        when (route) {
            "tutor" -> activeWorkspace = SecondaryWorkspace.TUTOR
            "revision" -> activeWorkspace = SecondaryWorkspace.REVISION
            "exams" -> activeWorkspace = SecondaryWorkspace.EXAMS
            "vault" -> activeWorkspace = SecondaryWorkspace.VAULT
            BottomTab.PLANNER.route,
            BottomTab.FOCUS_LOCK.route,
            BottomTab.AI_QUIZ.route,
            BottomTab.PROGRESS.route,
            BottomTab.HOME.route -> navigateToTab(route)
            else -> navigateToTab(BottomTab.HOME.route)
        }
    }

    LaunchedEffect(initialDeepLinkRoute) {
        if (!initialDeepLinkRoute.isNullOrBlank()) {
            routeToDestination(initialDeepLinkRoute)
            onConsumeDeepLinkRoute()
        }
    }

    if (pendingRecovery != null) {
        InterruptedSessionRecoveryDialog(
            pending = pendingRecovery!!,
            onResume = {
                studyViewModel.resumeInterruptedFocus(context)
                navigateToTab(BottomTab.FOCUS_LOCK.route)
            },
            onFinish = { studyViewModel.finishInterruptedFocus(context) },
            onDiscard = { studyViewModel.discardInterruptedFocus(context) }
        )
    }

    when (activeWorkspace) {
        SecondaryWorkspace.TUTOR -> {
            BackHandler { activeWorkspace = SecondaryWorkspace.NONE }
            AiTutorScreen(
                tutorViewModel = tutorViewModel,
                settings = settings,
                coachUiState = coachUiState,
                reflections = coachReflections,
                onUpdateCoachPrefs = { style, lang, mins ->
                    studyViewModel.updateCoachPreferences(style, lang, mins)
                },
                onGenerateDailyBriefing = { studyViewModel.generateCoachDailyBriefing() },
                onSubmitReflection = { done, diff, tomorrow ->
                    studyViewModel.submitCoachReflection(done, diff, tomorrow)
                },
                onGenerateWeeklyReview = { studyViewModel.generateCoachWeeklyReview() },
                onBack = { activeWorkspace = SecondaryWorkspace.NONE }
            )
            return
        }
        SecondaryWorkspace.REVISION -> {
            BackHandler { activeWorkspace = SecondaryWorkspace.NONE }
            RevisionCenterScreen(
                revisionItems = revisionItems,
                flashcards = flashcards,
                vaultNotes = vaultNotes,
                settings = settings,
                onBack = { activeWorkspace = SecondaryWorkspace.NONE },
                onAddRevision = { sub, ch, sum -> studyViewModel.addRevisionItem(sub, ch, sum) },
                onReviewItem = { item, rating -> studyViewModel.reviewRevisionItem(item, rating) },
                onRescheduleItem = { item, days -> studyViewModel.rescheduleRevisionItem(item, days) },
                onDismissItem = { item -> studyViewModel.dismissRevisionItem(item) },
                onDeleteItem = { id -> studyViewModel.deleteRevisionItem(id) },
                onGenerateFlashcards = { sub, ch, src, lbl ->
                    studyViewModel.generateFlashcardsFromSource(sub, ch, src, lbl)
                },
                onDeleteFlashcard = { id -> studyViewModel.deleteFlashcard(id) },
                onUpdateIntervals = { csv -> studyViewModel.updateRevisionIntervals(csv) }
            )
            return
        }
        SecondaryWorkspace.EXAMS -> {
            BackHandler { activeWorkspace = SecondaryWorkspace.NONE }
            ExamModeScreen(
                exams = exams,
                examChapters = examChapters,
                sessionsState = sessionsState,
                onBack = { activeWorkspace = SecondaryWorkspace.NONE },
                onSaveExam = { ex, n, d, pct, subs, rem -> studyViewModel.saveExam(ex, n, d, pct, subs, rem) },
                onToggleExamCompleted = { studyViewModel.toggleExamCompleted(it) },
                onDeleteExam = { studyViewModel.deleteExam(it) },
                onSaveChapter = { exId, sub, ch, imp, diff -> studyViewModel.saveExamChapter(exId, sub, ch, imp, diff) },
                onToggleChapterCompleted = { studyViewModel.toggleExamChapterCompleted(it) },
                onDeleteChapter = { studyViewModel.deleteExamChapter(it) },
                onGeneratePrepPlan = { studyViewModel.generateExamPrepPlan(it) },
                onRescheduleMissed = { studyViewModel.rescheduleMissedPlannerSessions() },
                onToggleSessionCompleted = { studyViewModel.toggleSessionCompleted(it) },
                onNavigateToRevision = { activeWorkspace = SecondaryWorkspace.REVISION }
            )
            return
        }
        SecondaryWorkspace.VAULT -> {
            BackHandler { activeWorkspace = SecondaryWorkspace.NONE }
            KnowledgeVaultScreen(
                notes = vaultNotes,
                vaultAiState = vaultAiState,
                onBack = { activeWorkspace = SecondaryWorkspace.NONE },
                onSaveNote = { ex, t, c, sub, ch, tags, type, img ->
                    studyViewModel.saveVaultNote(ex, t, c, sub, ch, tags, type, img)
                },
                onTogglePinned = { studyViewModel.toggleVaultPinned(it) },
                onToggleFavorite = { studyViewModel.toggleVaultFavorite(it) },
                onDeleteNote = { studyViewModel.deleteVaultNote(it) },
                onRunAiAction = { note, act -> studyViewModel.runVaultAiHelper(context, note, act) },
                onCreateFlashcards = { note ->
                    studyViewModel.generateFlashcardsFromSource(
                        subject = note.subject,
                        chapter = note.chapter.ifBlank { note.title },
                        sourceText = note.content.ifBlank { note.title },
                        sourceLabel = "Knowledge Vault"
                    )
                },
                onDismissAiResult = { studyViewModel.clearVaultAiState() }
            )
            return
        }
        SecondaryWorkspace.NONE -> Unit
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = when (currentRoute) {
                                BottomTab.PLANNER.route -> "Smart Study Planner"
                                BottomTab.FOCUS_LOCK.route -> "Distraction Focus Lock"
                                BottomTab.AI_QUIZ.route -> "AI Photo-to-Quiz"
                                BottomTab.PROGRESS.route -> "Progress & Analytics"
                                else -> "FocusStudy AI"
                            },
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    actions = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            IconButton(
                                onClick = { showNotificationCenter = true },
                                modifier = Modifier.testTag("top_bar_notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (activeNotifications.isNotEmpty()) {
                                            Badge { Text("${activeNotifications.size}") }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Notifications,
                                        contentDescription = "Open notification center"
                                    )
                                }
                            }
                            IconButton(
                                onClick = { activeWorkspace = SecondaryWorkspace.TUTOR },
                                modifier = Modifier.testTag("top_bar_tutor_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Psychology,
                                    contentDescription = "Open AI Study Tutor",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            CoinBalanceBadge(
                                coins = profile.coins,
                                onClick = { showRewardShop = true }
                            )
                            IconButton(
                                onClick = { showAccountDialog = true },
                                modifier = Modifier.testTag("top_bar_account_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountCircle,
                                    contentDescription = "Account and appearance"
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        BottomTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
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
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        BottomTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = BottomTab.HOME.route
                    ) {
                        composable(BottomTab.HOME.route) {
                            HomeScreen(
                                profile = profile,
                                sessionsState = sessionsState,
                                revisionItems = revisionItems,
                                exams = exams,
                                examChapters = examChapters,
                                streakSummary = streakSummary,
                                dailyScore = dailyScoreReport,
                                isGuest = studyViewModel.isGuest,
                                onToggleSessionCompleted = { studyViewModel.toggleSessionCompleted(it) },
                                onNavigateToFocusLock = { navigateToTab(BottomTab.FOCUS_LOCK.route) },
                                onNavigateToAiQuiz = { navigateToTab(BottomTab.AI_QUIZ.route) },
                                onNavigateToTutor = { activeWorkspace = SecondaryWorkspace.TUTOR },
                                onNavigateToPlanner = { navigateToTab(BottomTab.PLANNER.route) },
                                onNavigateToRevision = { activeWorkspace = SecondaryWorkspace.REVISION },
                                onNavigateToExams = { activeWorkspace = SecondaryWorkspace.EXAMS },
                                onNavigateToVault = { activeWorkspace = SecondaryWorkspace.VAULT },
                                onNavigateToProgress = { navigateToTab(BottomTab.PROGRESS.route) },
                                onOpenSignIn = onRequestSignIn
                            )
                        }
                        composable(BottomTab.PLANNER.route) {
                            PlannerScreen(
                                sessionsState = sessionsState,
                                onSaveSession = { existing, subject, chapter, date, time, dur, notes, rec ->
                                    studyViewModel.saveStudySession(existing, subject, chapter, date, time, dur, notes, rec)
                                },
                                onToggleCompleted = { studyViewModel.toggleSessionCompleted(it) },
                                onDeleteSession = { studyViewModel.deleteSession(it) },
                                onRescheduleMissed = { studyViewModel.rescheduleMissedPlannerSessions() },
                                onOpenExamMode = { activeWorkspace = SecondaryWorkspace.EXAMS }
                            )
                        }
                        composable(BottomTab.FOCUS_LOCK.route) {
                            FocusLockScreen(
                                currentUserId = studyViewModel.currentUserId,
                                profile = profile,
                                blockedPackages = blockedPackages,
                                onToggleBlockedPackage = { studyViewModel.toggleBlockedPackage(it) }
                            )
                        }
                        composable(BottomTab.AI_QUIZ.route) {
                            AiQuizScreen(
                                quizViewModel = quizViewModel,
                                profile = profile,
                                quizHistory = quizHistory,
                                presetRequest = quizPresetRequest,
                                onConsumePreset = { quizPresetRequest = null }
                            )
                        }
                        composable(BottomTab.PROGRESS.route) {
                            ProgressScreen(
                                profile = profile,
                                focusLogs = focusLogs,
                                quizHistory = quizHistory,
                                dailyActivities = dailyActivities,
                                streakSummary = streakSummary,
                                dailyScoreReport = dailyScoreReport,
                                settings = settings,
                                subjectMasteries = subjectMasteries,
                                weakEvaluations = weakEvaluations,
                                weakAnalyses = weakAnalyses,
                                analyzingChapterId = analyzingChapterId,
                                onOpenRewardShop = { showRewardShop = true },
                                onOpenReferralDialog = { showReferralDialog = true },
                                onOpenRevisionCenter = { activeWorkspace = SecondaryWorkspace.REVISION },
                                onOpenExamMode = { activeWorkspace = SecondaryWorkspace.EXAMS },
                                onOpenKnowledgeVault = { activeWorkspace = SecondaryWorkspace.VAULT },
                                onToggleRestDay = { studyViewModel.toggleRestDayToday() },
                                onUpdateScoreWeights = { s, f, r, q -> studyViewModel.updateScoreWeights(s, f, r, q) },
                                onUpdateDailyTarget = { studyViewModel.updateDailyFocusTarget(it) },
                                onClaimStreakRecovery = { studyViewModel.claimStreakRecovery() },
                                onAnalyzeWeakChapter = { studyViewModel.analyzeWeakChapter(it) },
                                onStartTargetedQuiz = { sub, chap ->
                                    quizPresetRequest = QuizPresetRequest(subject = sub, topic = chap, difficulty = "Easy")
                                    navigateToTab(BottomTab.AI_QUIZ.route)
                                },
                                onStartRevisionForTopic = { sub, chap ->
                                    studyViewModel.addRevisionItem(sub, chap, "Scheduled from Weak Chapter Detector")
                                    activeWorkspace = SecondaryWorkspace.REVISION
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNotificationCenter) {
        NotificationCenterDialog(
            notifications = activeNotifications,
            settings = settings,
            onNavigateRoute = { route -> routeToDestination(route) },
            onSaveSettings = { updated -> studyViewModel.updateNotificationSettings(context, updated) },
            onDismiss = { showNotificationCenter = false }
        )
    }

    if (showRewardShop) {
        RewardShopDialog(
            profile = profile,
            onPurchaseItem = { id, cost -> studyViewModel.purchaseShopItem(id, cost) },
            onToggleCyberpunkTheme = { active ->
                studyViewModel.setActiveTheme(
                    if (active) UserProfile.THEME_CYBERPUNK_NEON else UserProfile.THEME_DEFAULT_SLATE
                )
            },
            onDismiss = { showRewardShop = false }
        )
    }

    if (showReferralDialog) {
        ReferralDialog(
            profile = profile,
            isGuest = studyViewModel.isGuest,
            onClaimCode = { code -> studyViewModel.claimReferralCode(code) },
            onSignInClick = onRequestSignIn,
            onDismiss = { showReferralDialog = false }
        )
    }

    if (showAccountDialog) {
        AccountSettingsDialog(
            profile = profile,
            isGuest = studyViewModel.isGuest,
            darkMode = darkMode,
            onToggleDarkMode = { studyViewModel.setDarkMode(it) },
            onToggleCyberpunkTheme = { active ->
                studyViewModel.setActiveTheme(
                    if (active) UserProfile.THEME_CYBERPUNK_NEON else UserProfile.THEME_DEFAULT_SLATE
                )
            },
            onSignInClick = onRequestSignIn,
            onSignOutClick = onSignOut,
            onDismiss = { showAccountDialog = false }
        )
    }
}
