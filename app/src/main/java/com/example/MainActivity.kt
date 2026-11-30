package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.StudyAiRepository
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.signOutFromGoogle
import com.example.data.model.UserProfile
import com.example.data.repository.StudyRepository
import com.example.notifications.StudyNotificationScheduler
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainAppShell
import com.example.ui.theme.FocusStudyTheme
import com.example.ui.viewmodel.QuizViewModel
import com.example.ui.viewmodel.StudyViewModel
import com.example.ui.viewmodel.TutorViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private val deepLinkRouteState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        deepLinkRouteState.value = intent?.getStringExtra(StudyNotificationScheduler.EXTRA_NAV_ROUTE)

        // STEP 2: Enable Edge-to-Edge and render Compose UI
        enableEdgeToEdge()
        setContent {
            val pendingDeepLink by deepLinkRouteState
            FocusStudyRoot(
                pendingDeepLink = pendingDeepLink,
                onConsumeDeepLink = { deepLinkRouteState.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val route = intent.getStringExtra(StudyNotificationScheduler.EXTRA_NAV_ROUTE)
        if (!route.isNullOrBlank()) {
            deepLinkRouteState.value = route
        }
    }
}

@Composable
private fun FocusStudyRoot(
    pendingDeepLink: String?,
    onConsumeDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var guestMode by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                guestMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = { /* Stay on AuthScreen or Guest Preview */ },
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null && !guestMode) {
        FocusStudyTheme(darkTheme = true, cyberpunkNeon = false) {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    guestMode = false
                },
                onContinueAsGuest = {
                    guestMode = true
                }
            )
        }
    } else {
        val isGuest = user == null
        val activeUid = user?.uid ?: StudyRepository.GUEST_UID
        val displayName = user?.displayName?.takeIf { it.isNotBlank() } ?: "Guest Scholar"
        val email = user?.email

        key(activeUid) {
            val studyViewModel: StudyViewModel = viewModel(
                key = "study_$activeUid",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        StudyViewModel(
                            repository = StudyRepository.create(app),
                            aiRepository = StudyAiRepository(),
                            currentUserId = activeUid,
                            isGuest = isGuest,
                            displayName = displayName,
                            email = email
                        )
                    }
                }
            )
            val quizViewModel: QuizViewModel = viewModel(
                key = "quiz_$activeUid",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        QuizViewModel(
                            aiRepository = StudyAiRepository(),
                            studyRepository = StudyRepository.create(app),
                            currentUserId = activeUid,
                            isGuest = isGuest
                        )
                    }
                }
            )
            val tutorViewModel: TutorViewModel = viewModel(
                key = "tutor_$activeUid",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        TutorViewModel(
                            aiRepository = StudyAiRepository(),
                            studyRepository = StudyRepository.create(app),
                            currentUserId = activeUid,
                            isGuest = isGuest
                        )
                    }
                }
            )

            val profile by studyViewModel.profile.collectAsStateWithLifecycle()
            val darkMode by studyViewModel.darkMode.collectAsStateWithLifecycle()
            val cyberpunkActive = profile.hasItem(UserProfile.ITEM_CYBERPUNK_THEME) &&
                profile.activeTheme == UserProfile.THEME_CYBERPUNK_NEON

            FocusStudyTheme(
                darkTheme = darkMode,
                cyberpunkNeon = cyberpunkActive
            ) {
                MainAppShell(
                    studyViewModel = studyViewModel,
                    quizViewModel = quizViewModel,
                    tutorViewModel = tutorViewModel,
                    initialDeepLinkRoute = pendingDeepLink,
                    onConsumeDeepLinkRoute = onConsumeDeepLink,
                    onRequestSignIn = {
                        guestMode = false
                    },
                    onSignOut = {
                        signOutFromGoogle(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = {
                                guestMode = false
                                currentUser = null
                            }
                        )
                    }
                )
            }
        }
    }
}
