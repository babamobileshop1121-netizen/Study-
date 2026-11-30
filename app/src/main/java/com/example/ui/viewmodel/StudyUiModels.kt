package com.example.ui.viewmodel

import com.example.data.model.DailyActivityRecord
import com.example.data.model.FocusLog
import com.example.data.model.QuizHistoryItem
import com.example.data.model.RevisionItem
import com.example.data.model.StudySession
import com.example.data.model.UserProfile
import com.example.data.model.UserStudySettings
import com.example.domain.logic.DailyScoreReport
import com.example.domain.logic.InterruptedFocusEvaluation
import com.example.domain.logic.StreakSummary

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ActionFeedback(
    val message: String,
    val isError: Boolean = false
)

data class CoachUiState(
    val isLoading: Boolean = false,
    val dailyBriefing: String? = null,
    val weeklyReview: String? = null,
    val error: String? = null
)

data class VaultAiState(
    val isLoading: Boolean = false,
    val activeNoteId: String? = null,
    val resultText: String? = null,
    val error: String? = null
)

data class PendingRecoverySession(
    val sessionId: String,
    val subject: String,
    val strictMode: Boolean,
    val evaluation: InterruptedFocusEvaluation
)

data class QuizPresetRequest(
    val subject: String,
    val topic: String,
    val difficulty: String = "Medium",
    val nonce: Long = System.currentTimeMillis()
)

data class TelemetryBundle(
    val profile: UserProfile,
    val sessions: List<StudySession>,
    val focusLogs: List<FocusLog>,
    val quizHistory: List<QuizHistoryItem>,
    val revisions: List<RevisionItem>,
    val activities: List<DailyActivityRecord>,
    val settings: UserStudySettings,
    val streakSummary: StreakSummary,
    val dailyScore: DailyScoreReport
)
