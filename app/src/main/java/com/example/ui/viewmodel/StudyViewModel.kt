package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.StudyAiRepository
import com.example.data.ai.VaultAiAction
import com.example.data.model.ChapterImportance
import com.example.data.model.ChapterMasteryStat
import com.example.data.model.CoachLanguage
import com.example.data.model.CoachReflection
import com.example.data.model.CoachStyle
import com.example.data.model.DailyActivityRecord
import com.example.data.model.ExamChapter
import com.example.data.model.ExamRecord
import com.example.data.model.FlashcardItem
import com.example.data.model.FocusLog
import com.example.data.model.QuizHistoryItem
import com.example.data.model.RecallDifficulty
import com.example.data.model.RecurrenceType
import com.example.data.model.RevisionItem
import com.example.data.model.StudySession
import com.example.data.model.UserProfile
import com.example.data.model.UserStudySettings
import com.example.data.model.VaultNote
import com.example.data.model.VaultNoteType
import com.example.data.repository.StudyRepository
import com.example.domain.logic.ChapterMasteryEvaluation
import com.example.domain.logic.DailyScoreCalculator
import com.example.domain.logic.DailyScoreReport
import com.example.domain.logic.ExamCountdownPlanner
import com.example.domain.logic.RevisionScheduler
import com.example.domain.logic.SessionRecoveryEvaluator
import com.example.domain.logic.StreakCalculator
import com.example.domain.logic.StreakSummary
import com.example.domain.logic.SubjectMasterySummary
import com.example.domain.logic.WeakChapterAnalyzer
import com.example.focus.FocusLockService
import com.example.notifications.InAppNotificationItem
import com.example.notifications.StudyNotificationScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StudyViewModel(
    private val repository: StudyRepository,
    private val aiRepository: StudyAiRepository,
    val currentUserId: String,
    val isGuest: Boolean,
    displayName: String,
    email: String?
) : ViewModel() {

    private val _feedback = MutableStateFlow<ActionFeedback?>(null)
    val feedback: StateFlow<ActionFeedback?> = _feedback.asStateFlow()

    private val _coachUiState = MutableStateFlow(CoachUiState())
    val coachUiState: StateFlow<CoachUiState> = _coachUiState.asStateFlow()

    private val _vaultAiState = MutableStateFlow(VaultAiState())
    val vaultAiState: StateFlow<VaultAiState> = _vaultAiState.asStateFlow()

    private val _weakAnalyses = MutableStateFlow<Map<String, String>>(emptyMap())
    val weakAnalyses: StateFlow<Map<String, String>> = _weakAnalyses.asStateFlow()

    private val _analyzingChapterId = MutableStateFlow<String?>(null)
    val analyzingChapterId: StateFlow<String?> = _analyzingChapterId.asStateFlow()

    private val _pendingRecovery = MutableStateFlow<PendingRecoverySession?>(null)
    val pendingRecovery: StateFlow<PendingRecoverySession?> = _pendingRecovery.asStateFlow()

    private fun <T> Flow<T>.safeCloudStream(tagLabel: String): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "$tagLabel stream error", firestoreError ?: error)
    }

    val darkMode: StateFlow<Boolean> = repository.preferences.darkModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val blockedPackages: StateFlow<Set<String>> = repository.preferences.focusLockFlow
        .map { it.blockedPackages }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val profile: StateFlow<UserProfile> = repository.observeProfile(currentUserId, isGuest)
        .safeCloudStream("Profile")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserProfile(
                id = currentUserId,
                userId = currentUserId,
                displayName = displayName,
                email = email
            )
        )

    val sessionsState: StateFlow<UiState<List<StudySession>>> =
        repository.observeSessions(currentUserId, isGuest)
            .map<List<StudySession>, UiState<List<StudySession>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load sessions"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val focusLogs: StateFlow<List<FocusLog>> =
        repository.observeFocusLogs(currentUserId, isGuest)
            .safeCloudStream("FocusLogs")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val quizHistory: StateFlow<List<QuizHistoryItem>> =
        repository.observeQuizHistory(currentUserId, isGuest)
            .safeCloudStream("QuizHistory")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val revisionItems: StateFlow<List<RevisionItem>> =
        repository.observeRevisionItems(currentUserId, isGuest)
            .safeCloudStream("RevisionItems")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val flashcards: StateFlow<List<FlashcardItem>> =
        repository.observeFlashcards(currentUserId, isGuest)
            .safeCloudStream("Flashcards")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chapterStats: StateFlow<List<ChapterMasteryStat>> =
        repository.observeChapterStats(currentUserId, isGuest)
            .safeCloudStream("ChapterStats")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val exams: StateFlow<List<ExamRecord>> =
        repository.observeExams(currentUserId, isGuest)
            .safeCloudStream("Exams")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val examChapters: StateFlow<List<ExamChapter>> =
        repository.observeExamChapters(currentUserId, isGuest)
            .safeCloudStream("ExamChapters")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val vaultNotes: StateFlow<List<VaultNote>> =
        repository.observeVaultNotes(currentUserId, isGuest)
            .safeCloudStream("VaultNotes")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val dailyActivities: StateFlow<List<DailyActivityRecord>> =
        repository.observeDailyActivities(currentUserId, isGuest)
            .safeCloudStream("DailyActivities")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val coachReflections: StateFlow<List<CoachReflection>> =
        repository.observeCoachReflections(currentUserId, isGuest)
            .safeCloudStream("CoachReflections")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val settings: StateFlow<UserStudySettings> =
        repository.observeUserSettings(currentUserId, isGuest)
            .safeCloudStream("Settings")
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000L),
                UserStudySettings(userId = currentUserId)
            )

    val streakSummary: StateFlow<StreakSummary> = combine(dailyActivities, settings) { recs, cfg ->
        StreakCalculator.computeStreakSummary(
            records = recs,
            todayIso = StudyRepository.todayIso(),
            dailyFocusTargetMinutes = cfg.dailyFocusTargetMinutes,
            lastRecoveryDateIso = cfg.lastRecoveryDateIso
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreakSummary(0, 0, false, false, null, 0))

    val dailyScoreReport: StateFlow<DailyScoreReport> = combine(
        sessionsState,
        revisionItems,
        dailyActivities,
        settings
    ) { sessState, revisions, recs, cfg ->
        val today = StudyRepository.todayIso()
        val sessions = (sessState as? UiState.Success)?.data ?: emptyList()
        val todaySessions = sessions.filter { it.dateIso == today }
        val plannedCount = todaySessions.size
        val completedSessions = todaySessions.count { it.completed }
        val todayRecord = recs.firstOrNull { it.dateIso == today }
        val effectiveRecord = (todayRecord ?: DailyActivityRecord(userId = currentUserId, dateIso = today))
            .copy(completedSessions = maxOf(completedSessions, todayRecord?.completedSessions ?: 0))
        val dueRevisions = revisions.count { item ->
            val bucket = RevisionScheduler.categorizeBucket(item, today)
            bucket == com.example.data.model.RevisionBucket.DUE_TODAY ||
                bucket == com.example.data.model.RevisionBucket.OVERDUE
        }
        DailyScoreCalculator.calculate(
            record = effectiveRecord,
            plannedSessionsToday = plannedCount,
            dueRevisionsToday = dueRevisions,
            settings = cfg
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        DailyScoreReport(0, false, emptyList(), "Ready to Start", "Plan your first session today to start building momentum.")
    )

    val weakEvaluations: StateFlow<List<ChapterMasteryEvaluation>> = chapterStats
        .map { stats -> stats.map { WeakChapterAnalyzer.evaluateChapter(it) }.sortedBy { it.masteryPercent ?: 999 } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val subjectMasteries: StateFlow<List<SubjectMasterySummary>> = weakEvaluations
        .map { evals -> WeakChapterAnalyzer.summarizeBySubject(evals) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeNotifications: StateFlow<List<InAppNotificationItem>> = combine(
        sessionsState,
        revisionItems,
        exams,
        settings
    ) { sessState, revs, examList, cfg ->
        val sessions = (sessState as? UiState.Success)?.data ?: emptyList()
        StudyNotificationScheduler.buildActiveFeed(
            todayIso = StudyRepository.todayIso(),
            sessions = sessions,
            revisions = revs,
            exams = examList,
            settings = cfg
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            repository.initializeUser(currentUserId, isGuest, displayName, email)
                .onFailure { err ->
                    _feedback.value = ActionFeedback(err.localizedMessage ?: "Profile sync failed", isError = true)
                }
            checkInterruptedFocusSession()
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    // --- Smart Focus Session Recovery (Feature 7) ---
    fun checkInterruptedFocusSession() {
        viewModelScope.launch {
            val persisted = repository.preferences.getFocusLockOnce()
            if (!persisted.active || persisted.sessionId.isBlank()) {
                _pendingRecovery.value = null
                return@launch
            }
            val now = System.currentTimeMillis()
            val eval = SessionRecoveryEvaluator.evaluate(
                active = persisted.active,
                sessionId = persisted.sessionId,
                startTimeMs = persisted.startTimeMs,
                endTimeMs = persisted.endTimeMs,
                plannedDurationMinutes = persisted.durationMinutes,
                activeVerifiedSeconds = persisted.activeVerifiedSeconds,
                nowMs = now
            )
            if (eval.hasRecoverableSession) {
                _pendingRecovery.value = PendingRecoverySession(
                    sessionId = persisted.sessionId,
                    subject = persisted.subject,
                    strictMode = persisted.strictMode,
                    evaluation = eval
                )
            } else {
                _pendingRecovery.value = null
            }
        }
    }

    fun resumeInterruptedFocus(context: Context) {
        viewModelScope.launch {
            _pendingRecovery.value = null
            ContextCompat.startForegroundService(context, FocusLockService.resumeRecoveredIntent(context))
            _feedback.value = ActionFeedback("Resuming Focus Lock session")
        }
    }

    fun finishInterruptedFocus(context: Context) {
        viewModelScope.launch {
            val pending = _pendingRecovery.value ?: return@launch
            val eval = pending.evaluation
            // Credit verified active minutes cleanly (never over-credit idle sleep hours)
            val creditedMinutes = maxOf(eval.activeVerifiedMinutes, 1).coerceAtMost(eval.plannedDurationMinutes)
            repository.preferences.clearFocusSession()
            val res = repository.recordFocusCompletion(
                sessionId = pending.sessionId,
                userId = currentUserId,
                isGuest = isGuest,
                subject = pending.subject,
                durationMinutes = creditedMinutes,
                strictMode = pending.strictMode
            )
            _pendingRecovery.value = null
            res.onSuccess { coins ->
                _feedback.value = if (coins > 0L) {
                    ActionFeedback("Recovered $creditedMinutes verified min! +$coins Focus Coins")
                } else {
                    ActionFeedback("Session already credited previously — no duplicate rewards added.")
                }
            }.onFailure { err ->
                _feedback.value = ActionFeedback(err.localizedMessage ?: "Failed to finalize session", isError = true)
            }
        }
    }

    fun discardInterruptedFocus(context: Context) {
        viewModelScope.launch {
            repository.preferences.clearFocusSession()
            context.startService(FocusLockService.emergencyStopIntent(context))
            _pendingRecovery.value = null
            _feedback.value = ActionFeedback("Interrupted session discarded")
        }
    }

    // --- Planner & Shop/Theme/Referrals ---
    fun saveStudySession(
        existingSession: StudySession?,
        subject: String,
        chapter: String,
        dateIso: String,
        timeLabel: String,
        durationMinutes: Long,
        notes: String,
        recurrence: RecurrenceType,
        examId: String? = existingSession?.examId
    ) {
        viewModelScope.launch {
            val session = (existingSession ?: StudySession(userId = currentUserId)).copy(
                userId = currentUserId,
                subject = subject.trim(),
                chapter = chapter.trim(),
                dateIso = dateIso.trim(),
                timeLabel = timeLabel.trim(),
                durationMinutes = durationMinutes.coerceIn(5L, 360L),
                notes = notes.trim(),
                recurrence = recurrence.name,
                examId = examId
            )
            repository.saveStudySession(isGuest, session)
                .onSuccess {
                    _feedback.value = ActionFeedback(
                        if (existingSession == null) "Study session added!" else "Study session updated!"
                    )
                }.onFailure { err ->
                    _feedback.value = ActionFeedback(err.localizedMessage ?: "Failed to save session", isError = true)
                }
        }
    }

    fun toggleSessionCompleted(session: StudySession) {
        viewModelScope.launch {
            val next = !session.completed
            repository.toggleStudySessionCompleted(
                isGuest = isGuest,
                session = session,
                completed = next,
                revisionIntervals = settings.value.revisionIntervals
            ).onSuccess {
                if (next) {
                    val hint = if (session.chapter.isNotBlank()) " • Revision scheduled!" else ""
                    _feedback.value = ActionFeedback("Session complete! +10 Focus Coins$hint")
                }
            }.onFailure { err ->
                _feedback.value = ActionFeedback(err.localizedMessage ?: "Update failed", isError = true)
            }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteStudySession(isGuest, sessionId)
                .onSuccess { _feedback.value = ActionFeedback("Session removed") }
                .onFailure { err -> _feedback.value = ActionFeedback(err.localizedMessage ?: "Delete failed", isError = true) }
        }
    }

    fun rescheduleMissedPlannerSessions() {
        viewModelScope.launch {
            val sessions = (sessionsState.value as? UiState.Success)?.data ?: return@launch
            val today = StudyRepository.todayIso()
            val updatedList = ExamCountdownPlanner.rescheduleMissedSessions(sessions, today)
            val originalById = sessions.associateBy { it.id }
            var changed = 0
            updatedList.forEach { updated ->
                val orig = originalById[updated.id]
                if (orig != null && orig.dateIso != updated.dateIso) {
                    repository.saveStudySession(isGuest, updated)
                    changed++
                }
            }
            _feedback.value = if (changed > 0) {
                ActionFeedback("Realistically rescheduled $changed missed session${if (changed > 1) "s" else ""}")
            } else {
                ActionFeedback("No missed incomplete sessions found!")
            }
        }
    }

    // --- Smart Revision AI (Feature 1) ---
    fun addRevisionItem(subject: String, chapter: String, summary: String, dueDateIso: String = StudyRepository.todayIso()) {
        if (subject.isBlank() || chapter.isBlank()) {
            _feedback.value = ActionFeedback("Subject and chapter are required", isError = true)
            return
        }
        viewModelScope.launch {
            val intervals = settings.value.revisionIntervals
            val item = RevisionItem(
                userId = currentUserId,
                subject = subject.trim(),
                chapter = chapter.trim(),
                sourceSummary = summary.trim(),
                nextDueDateIso = dueDateIso,
                intervalStep = 0,
                currentIntervalDays = intervals.firstOrNull() ?: 1,
                easeFactor = 2.5,
                reviewCount = 0
            )
            repository.saveRevisionItem(isGuest, item)
                .onSuccess { _feedback.value = ActionFeedback("Revision topic scheduled for $dueDateIso") }
                .onFailure { err -> _feedback.value = ActionFeedback(err.localizedMessage ?: "Failed to save", isError = true) }
        }
    }

    fun reviewRevisionItem(item: RevisionItem, rating: RecallDifficulty) {
        viewModelScope.launch {
            val intervals = settings.value.revisionIntervals
            val decision = RevisionScheduler.calculateNextRevision(
                currentStep = item.intervalStep,
                currentEase = item.easeFactor,
                rating = rating,
                intervals = intervals,
                reviewDateIso = StudyRepository.todayIso()
            )
            val updated = item.copy(
                nextDueDateIso = decision.nextDueDateIso,
                intervalStep = decision.nextStep,
                currentIntervalDays = decision.nextIntervalDays,
                easeFactor = decision.nextEaseFactor,
                reviewCount = item.reviewCount + 1,
                lastRating = rating.name,
                completed = decision.completedCycle,
                dismissed = false
            )
            repository.recordRevisionReview(isGuest, updated, rating)
                .onSuccess {
                    val label = if (decision.completedCycle) "Mastery cycle completed!" else "Next review in ${decision.nextIntervalDays}d (${decision.nextDueDateIso})"
                    _feedback.value = ActionFeedback(label)
                }.onFailure { err ->
                    _feedback.value = ActionFeedback(err.localizedMessage ?: "Could not update revision", isError = true)
                }
        }
    }

    fun rescheduleRevisionItem(item: RevisionItem, daysOffset: Int) {
        viewModelScope.launch {
            val nextDate = RevisionScheduler.addDaysIso(StudyRepository.todayIso(), daysOffset.coerceIn(1, 30))
            repository.saveRevisionItem(isGuest, item.copy(nextDueDateIso = nextDate, completed = false, dismissed = false))
                .onSuccess { _feedback.value = ActionFeedback("Rescheduled to $nextDate") }
        }
    }

    fun dismissRevisionItem(item: RevisionItem) {
        viewModelScope.launch {
            repository.saveRevisionItem(isGuest, item.copy(dismissed = true))
                .onSuccess { _feedback.value = ActionFeedback("Revision reminder dismissed") }
        }
    }

    fun deleteRevisionItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteRevisionItem(isGuest, itemId)
        }
    }

    fun generateFlashcardsFromSource(subject: String, chapter: String, sourceText: String, sourceLabel: String) {
        viewModelScope.launch {
            try {
                val cards = aiRepository.generateFlashcards(subject, chapter, sourceText, sourceLabel)
                val tagged = cards.map { it.copy(userId = currentUserId) }
                repository.saveFlashcards(isGuest, tagged)
                    .onSuccess { _feedback.value = ActionFeedback("Created ${tagged.size} flashcards!") }
                    .onFailure { err -> _feedback.value = ActionFeedback(err.localizedMessage ?: "Save failed", isError = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedback.value = ActionFeedback(e.localizedMessage ?: "Flashcard generation failed", isError = true)
            }
        }
    }

    fun deleteFlashcard(cardId: String) {
        viewModelScope.launch {
            repository.deleteFlashcard(isGuest, cardId)
        }
    }

    fun updateRevisionIntervals(csv: String) {
        val parsed = csv.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..365 }.distinct().sorted()
        if (parsed.isEmpty()) {
            _feedback.value = ActionFeedback("Enter comma-separated days like 1,3,7,14,30", isError = true)
            return
        }
        val cleanCsv = parsed.joinToString(",")
        viewModelScope.launch {
            repository.saveUserSettings(isGuest, currentUserId, settings.value.copy(revisionIntervalsCsv = cleanCsv))
                .onSuccess { _feedback.value = ActionFeedback("Spaced intervals updated: $cleanCsv") }
        }
    }

    // --- Weak Chapter Detector (Feature 2) ---
    fun analyzeWeakChapter(evaluation: ChapterMasteryEvaluation) {
        val id = evaluation.stat.id
        if (_analyzingChapterId.value == id) return
        viewModelScope.launch {
            _analyzingChapterId.value = id
            try {
                val analysis = aiRepository.analyzeWeakChapter(evaluation)
                _weakAnalyses.value = _weakAnalyses.value + (id to analysis)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedback.value = ActionFeedback(e.localizedMessage ?: "Analysis failed", isError = true)
            } finally {
                _analyzingChapterId.value = null
            }
        }
    }

    // --- Exam Countdown & Prep Mode (Feature 3) ---
    fun saveExam(existing: ExamRecord?, name: String, dateIso: String, targetPercent: Int, subjectsCsv: String, remindersEnabled: Boolean) {
        if (name.isBlank() || !Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateIso.trim())) {
            _feedback.value = ActionFeedback("Enter exam name and YYYY-MM-DD date", isError = true)
            return
        }
        viewModelScope.launch {
            val exam = (existing ?: ExamRecord(userId = currentUserId)).copy(
                userId = currentUserId,
                name = name.trim(),
                examDateIso = dateIso.trim(),
                targetScorePercent = targetPercent.coerceIn(1, 100),
                subjectsCsv = subjectsCsv.trim(),
                remindersEnabled = remindersEnabled
            )
            repository.saveExam(isGuest, exam)
                .onSuccess { _feedback.value = ActionFeedback(if (existing == null) "Exam added!" else "Exam updated!") }
                .onFailure { err -> _feedback.value = ActionFeedback(err.localizedMessage ?: "Failed to save exam", isError = true) }
        }
    }

    fun toggleExamCompleted(exam: ExamRecord) {
        viewModelScope.launch {
            repository.saveExam(isGuest, exam.copy(completed = !exam.completed))
        }
    }

    fun deleteExam(examId: String) {
        viewModelScope.launch {
            val chIds = examChapters.value.filter { it.examId == examId }.map { it.id }
            repository.deleteExamAndChapters(isGuest, examId, chIds)
                .onSuccess { _feedback.value = ActionFeedback("Exam removed") }
        }
    }

    fun saveExamChapter(examId: String, subject: String, chapterName: String, importance: ChapterImportance, difficult: Boolean) {
        if (chapterName.isBlank()) return
        viewModelScope.launch {
            val ch = ExamChapter(
                userId = currentUserId,
                examId = examId,
                subject = subject.trim().ifBlank { "General" },
                chapterName = chapterName.trim(),
                importance = importance.name,
                difficult = difficult,
                completed = false
            )
            repository.saveExamChapter(isGuest, ch)
        }
    }

    fun toggleExamChapterCompleted(chapter: ExamChapter) {
        viewModelScope.launch {
            repository.saveExamChapter(isGuest, chapter.copy(completed = !chapter.completed))
        }
    }

    fun deleteExamChapter(chapterId: String) {
        viewModelScope.launch {
            repository.deleteExamChapter(isGuest, chapterId)
        }
    }

    fun generateExamPrepPlan(exam: ExamRecord) {
        viewModelScope.launch {
            val chapters = examChapters.value.filter { it.examId == exam.id }
            if (chapters.none { !it.completed }) {
                _feedback.value = ActionFeedback("Add incomplete chapters to generate a preparation plan", isError = true)
                return@launch
            }
            val plan = ExamCountdownPlanner.generatePreparationPlan(
                exam = exam,
                chapters = chapters,
                userId = currentUserId,
                todayIso = StudyRepository.todayIso(),
                dailyMinutesBudget = settings.value.coachDailyAvailableMinutes
            )
            plan.forEach { session ->
                repository.saveStudySession(isGuest, session.copy(timeLabel = "18:00"))
            }
            _feedback.value = ActionFeedback("Generated ${plan.size} prep sessions for ${exam.name}!")
        }
    }

    // --- Personal AI Study Coach (Feature 4) ---
    private fun buildVerifiedTelemetryPrompt(): String {
        val p = profile.value
        val s = streakSummary.value
        val score = dailyScoreReport.value
        val sessions = (sessionsState.value as? UiState.Success)?.data ?: emptyList()
        val today = StudyRepository.todayIso()
        val todaySessions = sessions.filter { it.dateIso == today }
        val missedSessions = sessions.filter { !it.completed && it.dateIso < today }
        val dueRevs = revisionItems.value.count {
            val b = RevisionScheduler.categorizeBucket(it, today)
            b == com.example.data.model.RevisionBucket.DUE_TODAY || b == com.example.data.model.RevisionBucket.OVERDUE
        }
        val upcomingExams = exams.value
            .map { it to ExamCountdownPlanner.summarizeExam(it, examChapters.value.filter { c -> c.examId == it.id }, today) }
            .filter { !it.first.completed && !it.second.isPastDue }
        val weak = weakEvaluations.value.filter { it.category == com.example.data.model.MasteryCategory.NEEDS_PRACTICE }

        return buildString {
            appendLine("Student Name: ${p.displayName}")
            appendLine("Current Streak: ${s.currentStreakDays} days (longest ${s.longestStreakDays} days)")
            appendLine("Today's Focus Target: ${settings.value.dailyFocusTargetMinutes} min | Today's Daily Study Score: ${score.score}/100")
            appendLine("All-time Totals: ${p.totalFocusMinutes} focus mins, ${p.completedSessionsCount} completed sessions, ${p.quizzesCompleted} quizzes (avg ${p.averageQuizAccuracy}%)")
            appendLine("Today's Scheduled Sessions (${todaySessions.size}): " +
                todaySessions.take(5).joinToString { "${it.subject} (${it.chapter.ifBlank { "General" }}, ${it.durationMinutes}m, done=${it.completed})" }.ifBlank { "None" })
            appendLine("Missed Incomplete Past Sessions: ${missedSessions.size}")
            appendLine("Revisions Due/Overdue Today: $dueRevs")
            appendLine("Upcoming Exams: " + upcomingExams.take(3).joinToString { "${it.first.name} in ${it.second.daysRemaining}d (${it.second.completionPercent}% syllabus done)" }.ifBlank { "None" })
            appendLine("Weak Chapters Identified: " + weak.take(3).joinToString { "${it.stat.subject}: ${it.stat.chapter} (${it.masteryPercent}%)" }.ifBlank { "None with sufficient data yet" })
        }
    }

    fun updateCoachPreferences(style: CoachStyle, language: CoachLanguage, availableMinutes: Int) {
        viewModelScope.launch {
            repository.saveUserSettings(
                isGuest,
                currentUserId,
                settings.value.copy(
                    coachStyle = style.name,
                    coachLanguage = language.name,
                    coachDailyAvailableMinutes = availableMinutes.coerceIn(15, 600)
                )
            )
        }
    }

    fun generateCoachDailyBriefing() {
        viewModelScope.launch {
            _coachUiState.value = _coachUiState.value.copy(isLoading = true, error = null)
            try {
                val cfg = settings.value
                val text = aiRepository.generateCoachDailyBriefing(
                    style = CoachStyle.fromRaw(cfg.coachStyle),
                    language = CoachLanguage.fromRaw(cfg.coachLanguage),
                    availableMinutes = cfg.coachDailyAvailableMinutes,
                    telemetrySummary = buildVerifiedTelemetryPrompt()
                )
                _coachUiState.value = _coachUiState.value.copy(isLoading = false, dailyBriefing = text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _coachUiState.value = _coachUiState.value.copy(isLoading = false, error = e.localizedMessage ?: "Coach unavailable")
            }
        }
    }

    fun submitCoachReflection(completedToday: String, feltDifficult: String, focusTomorrow: String) {
        viewModelScope.launch {
            _coachUiState.value = _coachUiState.value.copy(isLoading = true, error = null)
            try {
                val cfg = settings.value
                val reply = aiRepository.generateCoachReflectionFeedback(
                    style = CoachStyle.fromRaw(cfg.coachStyle),
                    language = CoachLanguage.fromRaw(cfg.coachLanguage),
                    availableMinutes = cfg.coachDailyAvailableMinutes,
                    completedToday = completedToday,
                    feltDifficult = feltDifficult,
                    focusTomorrow = focusTomorrow,
                    telemetrySummary = buildVerifiedTelemetryPrompt()
                )
                val ref = CoachReflection(
                    userId = currentUserId,
                    dateIso = StudyRepository.todayIso(),
                    completedToday = completedToday.trim(),
                    feltDifficult = feltDifficult.trim(),
                    focusTomorrow = focusTomorrow.trim(),
                    aiFeedback = reply
                )
                repository.saveCoachReflection(isGuest, ref)
                _coachUiState.value = _coachUiState.value.copy(isLoading = false)
                _feedback.value = ActionFeedback("Reflection saved & coach responded!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _coachUiState.value = _coachUiState.value.copy(isLoading = false, error = e.localizedMessage ?: "Reflection failed")
            }
        }
    }

    fun generateCoachWeeklyReview() {
        viewModelScope.launch {
            _coachUiState.value = _coachUiState.value.copy(isLoading = true, error = null)
            try {
                val cfg = settings.value
                val text = aiRepository.generateCoachWeeklyReview(
                    style = CoachStyle.fromRaw(cfg.coachStyle),
                    language = CoachLanguage.fromRaw(cfg.coachLanguage),
                    availableMinutes = cfg.coachDailyAvailableMinutes,
                    telemetrySummary = buildVerifiedTelemetryPrompt()
                )
                _coachUiState.value = _coachUiState.value.copy(isLoading = false, weeklyReview = text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _coachUiState.value = _coachUiState.value.copy(isLoading = false, error = e.localizedMessage ?: "Weekly review failed")
            }
        }
    }

    // --- Streak & Daily Score Controls (Features 5 & 8) ---
    fun updateDailyFocusTarget(minutes: Int) {
        viewModelScope.launch {
            repository.saveUserSettings(isGuest, currentUserId, settings.value.copy(dailyFocusTargetMinutes = minutes.coerceIn(10, 300)))
                .onSuccess { _feedback.value = ActionFeedback("Daily target set to $minutes min") }
        }
    }

    fun claimStreakRecovery() {
        val gapIso = streakSummary.value.recoveryEligibleDateIso ?: return
        viewModelScope.launch {
            repository.applyStreakRecovery(isGuest, currentUserId, gapIso, settings.value)
                .onSuccess { _feedback.value = ActionFeedback("Streak recovered for $gapIso (historical logs unchanged).") }
                .onFailure { err -> _feedback.value = ActionFeedback(err.localizedMessage ?: "Recovery failed", isError = true) }
        }
    }

    fun toggleRestDayToday() {
        val today = StudyRepository.todayIso()
        val currentRec = dailyActivities.value.firstOrNull { it.dateIso == today }
        val nextRest = !(currentRec?.restDay ?: false)
        viewModelScope.launch {
            repository.markRestDay(isGuest, currentUserId, today, nextRest, currentRec)
                .onSuccess {
                    _feedback.value = ActionFeedback(
                        if (nextRest) "Rest Day enabled — your streak and daily score stay protected!" else "Rest Day cleared"
                    )
                }
        }
    }

    fun updateScoreWeights(sessionW: Int, focusW: Int, revW: Int, quizW: Int) {
        val sum = sessionW + focusW + revW + quizW
        if (sum <= 0) return
        viewModelScope.launch {
            repository.saveUserSettings(
                isGuest,
                currentUserId,
                settings.value.copy(
                    scoreSessionWeight = sessionW,
                    scoreFocusWeight = focusW,
                    scoreRevisionWeight = revW,
                    scoreQuizWeight = quizW
                )
            ).onSuccess { _feedback.value = ActionFeedback("Daily Study Score weights updated") }
        }
    }

    // --- Knowledge Vault (Feature 6) ---
    fun saveVaultNote(
        existing: VaultNote?,
        title: String,
        content: String,
        subject: String,
        chapter: String,
        tagsCsv: String,
        noteType: VaultNoteType,
        imageUriString: String?
    ) {
        if (title.isBlank() && content.isBlank()) {
            _feedback.value = ActionFeedback("Note title or content is required", isError = true)
            return
        }
        viewModelScope.launch {
            val note = (existing ?: VaultNote(userId = currentUserId)).copy(
                userId = currentUserId,
                title = title.trim().ifBlank { "Study Note" },
                content = content.trim(),
                subject = subject.trim().ifBlank { "General" },
                chapter = chapter.trim(),
                tagsCsv = tagsCsv.trim(),
                noteType = noteType.name,
                imageUriString = imageUriString ?: existing?.imageUriString
            )
            repository.saveVaultNote(isGuest, note)
                .onSuccess { _feedback.value = ActionFeedback(if (existing == null) "Saved to Knowledge Vault!" else "Note updated!") }
                .onFailure { err -> _feedback.value = ActionFeedback(err.localizedMessage ?: "Failed to save note", isError = true) }
        }
    }

    fun toggleVaultPinned(note: VaultNote) {
        viewModelScope.launch {
            repository.saveVaultNote(isGuest, note.copy(pinned = !note.pinned))
        }
    }

    fun toggleVaultFavorite(note: VaultNote) {
        viewModelScope.launch {
            repository.saveVaultNote(isGuest, note.copy(favorite = !note.favorite))
        }
    }

    fun deleteVaultNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteVaultNote(isGuest, noteId)
                .onSuccess { _feedback.value = ActionFeedback("Note removed from Vault") }
        }
    }

    fun runVaultAiHelper(context: Context, note: VaultNote, action: VaultAiAction) {
        viewModelScope.launch {
            _vaultAiState.value = VaultAiState(isLoading = true, activeNoteId = note.id)
            try {
                val bitmap = note.imageUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
                    ?.let { uri -> aiRepository.loadSafeBitmap(context, uri) }
                val res = aiRepository.generateVaultNoteStudyAid(
                    action = action,
                    subject = note.subject,
                    chapter = note.chapter,
                    noteContent = note.content,
                    bitmap = bitmap
                )
                repository.saveVaultNote(isGuest, note.copy(aiSummary = res))
                _vaultAiState.value = VaultAiState(isLoading = false, activeNoteId = note.id, resultText = res)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _vaultAiState.value = VaultAiState(isLoading = false, activeNoteId = note.id, error = e.localizedMessage ?: "AI helper failed")
            }
        }
    }

    fun clearVaultAiState() {
        _vaultAiState.value = VaultAiState()
    }

    // --- Notification Preferences (Feature 9) ---
    fun updateNotificationSettings(context: Context, updated: UserStudySettings) {
        viewModelScope.launch {
            repository.saveUserSettings(isGuest, currentUserId, updated)
                .onSuccess {
                    StudyNotificationScheduler.scheduleDailyReminderAlarm(context, updated)
                    _feedback.value = ActionFeedback("Notification preferences saved")
                }
        }
    }

    fun checkAndDispatchReminders(context: Context) {
        viewModelScope.launch {
            val sessions = (sessionsState.value as? UiState.Success)?.data ?: emptyList()
            StudyNotificationScheduler.evaluateAndDispatchSystemReminders(
                context = context,
                todayIso = StudyRepository.todayIso(),
                sessions = sessions,
                revisions = revisionItems.value,
                exams = exams.value,
                settings = settings.value
            )
        }
    }

    // --- Focus Packages & Shop / Theme / Referrals ---
    fun toggleBlockedPackage(packageName: String) {
        viewModelScope.launch {
            val current = blockedPackages.value
            val updated = if (current.contains(packageName)) current - packageName else current + packageName
            repository.preferences.saveBlockedPackages(updated)
        }
    }

    fun purchaseShopItem(itemId: String, costCoins: Long) {
        viewModelScope.launch {
            repository.purchaseShopItem(isGuest, itemId, costCoins)
                .onSuccess { _feedback.value = ActionFeedback("Unlocked! Item is now active.") }
                .onFailure { err -> _feedback.value = ActionFeedback(err.localizedMessage ?: "Purchase failed", isError = true) }
        }
    }

    fun setActiveTheme(themeId: String) {
        viewModelScope.launch {
            repository.setActiveTheme(isGuest, themeId)
                .onFailure { err -> _feedback.value = ActionFeedback(err.localizedMessage ?: "Theme switch failed", isError = true) }
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setDarkMode(enabled) }
    }

    fun claimReferralCode(code: String) {
        viewModelScope.launch {
            repository.claimReferralCode(isGuest, code)
                .onSuccess { bonus -> _feedback.value = ActionFeedback("Referral verified! +$bonus Focus Coins added.") }
                .onFailure { err -> _feedback.value = ActionFeedback(err.localizedMessage ?: "Could not verify referral code", isError = true) }
        }
    }

    private companion object {
        const val TAG = "StudyViewModel"
    }
}
