package com.example.data.repository

import android.content.Context
import com.example.data.firebase.StudyCloudRepository
import com.example.data.local.AppDatabase
import com.example.data.local.ChapterStatEntity
import com.example.data.local.CoachReflectionEntity
import com.example.data.local.DailyActivityEntity
import com.example.data.local.ExamChapterEntity
import com.example.data.local.ExamEntity
import com.example.data.local.FlashcardEntity
import com.example.data.local.FocusLogEntity
import com.example.data.local.FocusPreferences
import com.example.data.local.GrantedRewardEntity
import com.example.data.local.QuizHistoryEntity
import com.example.data.local.RevisionItemEntity
import com.example.data.local.StudyDao
import com.example.data.local.StudySessionEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.local.VaultNoteEntity
import com.example.data.model.ChapterMasteryStat
import com.example.data.model.CoachReflection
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
import com.example.domain.logic.RevisionScheduler
import com.example.domain.logic.SessionRecoveryEvaluator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class StudyRepository(
    private val dao: StudyDao,
    private val cloud: StudyCloudRepository,
    val preferences: FocusPreferences
) {
    companion object {
        const val GUEST_UID = "guest_local"

        fun create(context: Context): StudyRepository {
            val appCtx = context.applicationContext
            val db = AppDatabase.getInstance(appCtx)
            return StudyRepository(
                dao = db.studyDao(),
                cloud = StudyCloudRepository(appCtx),
                preferences = FocusPreferences(appCtx)
            )
        }

        fun todayIso(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    suspend fun initializeUser(userId: String, isGuest: Boolean, displayName: String, email: String?): Result<UserProfile> {
        if (isGuest) {
            val existing = dao.getProfileOnce(GUEST_UID)
            if (existing != null) return Result.success(existing.toDomain())
            val guestProfile = UserProfile(
                id = GUEST_UID,
                userId = GUEST_UID,
                displayName = "Guest Scholar",
                email = null,
                coins = 75L,
                streakDays = 1L,
                referralCode = "SIGNIN",
                referralClaimed = false,
                unlockedItems = emptyList(),
                activeTheme = UserProfile.THEME_DEFAULT_SLATE
            )
            dao.upsertProfile(UserProfileEntity.fromDomain(guestProfile, GUEST_UID))
            if (dao.getUserSettingsOnce(GUEST_UID) == null) {
                dao.upsertUserSettings(UserSettingsEntity.fromDomain(UserStudySettings(userId = GUEST_UID), GUEST_UID))
            }
            seedInitialGuestSessionIfEmpty()
            return Result.success(guestProfile)
        }

        val result = cloud.ensureUserProfile(userId, displayName, email)
        result.onSuccess { profile ->
            dao.upsertProfile(UserProfileEntity.fromDomain(profile, userId))
        }
        return result
    }

    private suspend fun seedInitialGuestSessionIfEmpty() {
        val today = todayIso()
        val sample = StudySessionEntity(
            id = "guest_sample_1",
            userId = GUEST_UID,
            subject = "Physics",
            chapter = "Wave Optics & Interference",
            dateIso = today,
            timeLabel = "17:00",
            durationMinutes = 45L,
            notes = "Review Young's double slit formula & solve 5 practice questions.",
            recurrence = RecurrenceType.DAILY.name,
            completed = false,
            examId = null,
            createdAtMs = System.currentTimeMillis(),
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertSession(sample)
    }

    fun observeProfile(userId: String, isGuest: Boolean): Flow<UserProfile> {
        if (isGuest) {
            return dao.observeProfile(GUEST_UID).map { entity ->
                entity?.toDomain() ?: UserProfile(
                    id = GUEST_UID,
                    userId = GUEST_UID,
                    displayName = "Guest Scholar",
                    coins = 75L
                )
            }
        }
        return flow {
            val cached = dao.getProfileOnce(userId)?.toDomain()
            if (cached != null) emit(cached)
            emitAll(
                cloud.observeUserProfile(userId)
                    .map { it ?: dao.getProfileOnce(userId)?.toDomain() ?: UserProfile(id = userId, userId = userId) }
                    .onEach { profile ->
                        dao.upsertProfile(UserProfileEntity.fromDomain(profile, userId))
                    }
                    .catch { e ->
                        if (e is CancellationException) throw e
                        val fallback = dao.getProfileOnce(userId)?.toDomain()
                        if (fallback != null) emit(fallback) else throw e
                    }
            )
        }
    }

    fun observeSessions(userId: String, isGuest: Boolean): Flow<List<StudySession>> {
        if (isGuest) {
            return dao.observeSessions(GUEST_UID).map { list -> list.map { it.toDomain() } }
        }
        return cloud.observeStudySessions(userId)
            .onEach { sessions ->
                dao.replaceSessions(userId, sessions.map { StudySessionEntity.fromDomain(it) })
            }
            .catch { e ->
                if (e is CancellationException) throw e
                emitAll(dao.observeSessions(userId).map { list -> list.map { it.toDomain() } })
            }
    }

    fun observeFocusLogs(userId: String, isGuest: Boolean): Flow<List<FocusLog>> {
        if (isGuest) {
            return dao.observeFocusLogs(GUEST_UID).map { list -> list.map { it.toDomain() } }
        }
        return cloud.observeFocusLogs(userId)
            .onEach { logs ->
                dao.replaceFocusLogs(userId, logs.map { FocusLogEntity.fromDomain(it) })
            }
            .catch { e ->
                if (e is CancellationException) throw e
                emitAll(dao.observeFocusLogs(userId).map { list -> list.map { it.toDomain() } })
            }
    }

    fun observeQuizHistory(userId: String, isGuest: Boolean): Flow<List<QuizHistoryItem>> {
        if (isGuest) {
            return dao.observeQuizHistory(GUEST_UID).map { list -> list.map { it.toDomain() } }
        }
        return cloud.observeQuizHistory(userId)
            .onEach { items ->
                dao.replaceQuizHistory(userId, items.map { QuizHistoryEntity.fromDomain(it) })
            }
            .catch { e ->
                if (e is CancellationException) throw e
                emitAll(dao.observeQuizHistory(userId).map { list -> list.map { it.toDomain() } })
            }
    }

    fun observeRevisionItems(userId: String, isGuest: Boolean): Flow<List<RevisionItem>> {
        if (isGuest) {
            return dao.observeRevisionItems(GUEST_UID).map { list -> list.map { it.toDomain() } }
        }
        return cloud.observeRevisionItems(userId)
            .onEach { items ->
                dao.replaceRevisionItems(userId, items.map { RevisionItemEntity.fromDomain(it) })
            }
            .catch { e ->
                if (e is CancellationException) throw e
                emitAll(dao.observeRevisionItems(userId).map { list -> list.map { it.toDomain() } })
            }
    }

    fun observeFlashcards(userId: String, isGuest: Boolean): Flow<List<FlashcardItem>> {
        if (isGuest) {
            return dao.observeFlashcards(GUEST_UID).map { list -> list.map { it.toDomain() } }
        }
        return cloud.observeFlashcards(userId)
            .onEach { cards ->
                dao.replaceFlashcards(userId, cards.map { FlashcardEntity.fromDomain(it) })
            }
            .catch { e ->
                if (e is CancellationException) throw e
                emitAll(dao.observeFlashcards(userId).map { list -> list.map { it.toDomain() } })
            }
    }

    fun observeChapterStats(userId: String, isGuest: Boolean): Flow<List<ChapterMasteryStat>> {
        if (isGuest) {
            return dao.observeChapterStats(GUEST_UID).map { list -> list.map { it.toDomain() } }
        }
        return cloud.observeChapterStats(userId)
            .onEach { stats ->
                dao.replaceChapterStats(userId, stats.map { ChapterStatEntity.fromDomain(it) })
            }
            .catch { e ->
                if (e is CancellationException) throw e
                emitAll(dao.observeChapterStats(userId).map { list -> list.map { it.toDomain() } })
            }
    }

    fun observeExams(userId: String, isGuest: Boolean): Flow<List<ExamRecord>> {
        if (isGuest) {
            return dao.observeExams(GUEST_UID).map { list -> list.map { it.toDomain() } }
        }
        return cloud.observeExams(userId)
            .onEach { exams ->
                dao.replaceExams(userId, exams.map { ExamEntity.fromDomain(it) })
            }
            .catch { e ->
                if (e is CancellationException) throw e
                emitAll(dao.observeExams(userId).map { list -> list.map { it.toDomain() } })
            }
    }

    fun observeExamChapters(userId: String, isGuest: Boolean): Flow<List<ExamChapter>> {
        if (isGuest) {
            return dao.observeExamChapters(GUEST_UID).map { list -> list.map { it.toDomain() } }
        }
        return cloud.observeExamChapters(userId)
            .onEach { chapters ->
                dao.replaceExamChapters(userId, chapters.map { ExamChapterEntity.fromDomain(it) })
            }
            .catch { e ->
                if (e is CancellationException) throw e
                emitAll(dao.observeExamChapters(userId).map { list -> list.map { it.toDomain() } })
            }
    }

    fun observeVaultNotes(userId: String, isGuest: Boolean): Flow<List<VaultNote>> {
        if (isGuest) {
            return dao.observeVaultNotes(GUEST_UID).map { list -> list.map { it.toDomain() } }
        }
        return cloud.observeVaultNotes(userId)
            .onEach { notes ->
                dao.replaceVaultNotes(userId, notes.map { VaultNoteEntity.fromDomain(it) })
            }
            .catch { e ->
                if (e is CancellationException) throw e
                emitAll(dao.observeVaultNotes(userId).map { list -> list.map { it.toDomain() } })
            }
    }

    fun observeDailyActivities(userId: String, isGuest: Boolean): Flow<List<DailyActivityRecord>> {
        if (isGuest) {
            return dao.observeDailyActivities(GUEST_UID).map { list -> list.map { it.toDomain() } }
        }
        return cloud.observeDailyActivities(userId)
            .onEach { recs ->
                dao.replaceDailyActivities(userId, recs.map { DailyActivityEntity.fromDomain(it) })
            }
            .catch { e ->
                if (e is CancellationException) throw e
                emitAll(dao.observeDailyActivities(userId).map { list -> list.map { it.toDomain() } })
            }
    }

    fun observeCoachReflections(userId: String, isGuest: Boolean): Flow<List<CoachReflection>> {
        if (isGuest) {
            return dao.observeCoachReflections(GUEST_UID).map { list -> list.map { it.toDomain() } }
        }
        return cloud.observeCoachReflections(userId)
            .onEach { refs ->
                dao.replaceCoachReflections(userId, refs.map { CoachReflectionEntity.fromDomain(it) })
            }
            .catch { e ->
                if (e is CancellationException) throw e
                emitAll(dao.observeCoachReflections(userId).map { list -> list.map { it.toDomain() } })
            }
    }

    fun observeUserSettings(userId: String, isGuest: Boolean): Flow<UserStudySettings> {
        if (isGuest) {
            return dao.observeUserSettings(GUEST_UID).map { it?.toDomain() ?: UserStudySettings(userId = GUEST_UID) }
        }
        return flow {
            val cached = dao.getUserSettingsOnce(userId)?.toDomain()
            if (cached != null) emit(cached) else emit(UserStudySettings(userId = userId))
            emitAll(
                cloud.observeUserSettings(userId)
                    .map { it ?: dao.getUserSettingsOnce(userId)?.toDomain() ?: UserStudySettings(userId = userId) }
                    .onEach { settings ->
                        dao.upsertUserSettings(UserSettingsEntity.fromDomain(settings, userId))
                    }
                    .catch { e ->
                        if (e is CancellationException) throw e
                        val fallback = dao.getUserSettingsOnce(userId)?.toDomain()
                        if (fallback != null) emit(fallback) else throw e
                    }
            )
        }
    }

    suspend fun saveStudySession(isGuest: Boolean, session: StudySession): Result<Unit> {
        if (isGuest) {
            val id = session.id.ifBlank { UUID.randomUUID().toString() }
            val now = System.currentTimeMillis()
            dao.upsertSession(
                StudySessionEntity(
                    id = id,
                    userId = GUEST_UID,
                    subject = session.subject.trim(),
                    chapter = session.chapter.trim(),
                    dateIso = session.dateIso.trim(),
                    timeLabel = session.timeLabel.trim(),
                    durationMinutes = session.durationMinutes.coerceIn(5L, 360L),
                    notes = session.notes.trim(),
                    recurrence = session.recurrence,
                    completed = session.completed,
                    examId = session.examId,
                    createdAtMs = session.createdAt?.toDate()?.time ?: now,
                    updatedAtMs = now
                )
            )
            return Result.success(Unit)
        }
        return cloud.saveStudySession(session).map { }
    }

    suspend fun toggleStudySessionCompleted(
        isGuest: Boolean,
        session: StudySession,
        completed: Boolean,
        revisionIntervals: List<Int> = listOf(1, 3, 7, 14, 30)
    ): Result<Unit> {
        val result = if (isGuest) {
            val wasCompleted = session.completed
            dao.upsertSession(StudySessionEntity.fromDomain(session.copy(completed = completed)))
            if (!wasCompleted && completed) {
                val p = dao.getProfileOnce(GUEST_UID)
                if (p != null) {
                    dao.upsertProfile(
                        p.copy(
                            completedSessionsCount = p.completedSessionsCount + 1L,
                            coins = p.coins + 10L,
                            updatedAtMs = System.currentTimeMillis()
                        )
                    )
                }
                bumpGuestDailyActivity(completedSessionsDelta = 1)
            }
            Result.success(Unit)
        } else {
            cloud.toggleStudySessionCompleted(session.id, completed)
        }

        // Automatically schedule spaced-repetition item when a chapter study session is completed
        if (result.isSuccess && !session.completed && completed && session.chapter.isNotBlank()) {
            val firstInterval = revisionIntervals.firstOrNull() ?: 1
            val dueDate = RevisionScheduler.addDaysIso(todayIso(), firstInterval)
            val rev = RevisionItem(
                userId = if (isGuest) GUEST_UID else session.userId,
                subject = session.subject,
                chapter = session.chapter,
                sourceSummary = session.notes.ifBlank { "Studied in planner session (${session.durationMinutes} min)" },
                nextDueDateIso = dueDate,
                intervalStep = 0,
                currentIntervalDays = firstInterval,
                easeFactor = 2.5,
                reviewCount = 0,
                lastRating = RecallDifficulty.MEDIUM.name
            )
            saveRevisionItem(isGuest, rev)
        }
        return result
    }

    suspend fun deleteStudySession(isGuest: Boolean, sessionId: String): Result<Unit> {
        if (isGuest) {
            dao.deleteSessionById(sessionId)
            return Result.success(Unit)
        }
        return cloud.deleteStudySession(sessionId)
    }

    /**
     * Idempotent focus completion guarded locally by [GrantedRewardEntity] and in Firestore
     * by `focusLogs/{sessionId}` transaction. Returns earned coins (>0 if newly granted, 0 if duplicate).
     */
    suspend fun recordFocusCompletion(
        sessionId: String,
        userId: String,
        isGuest: Boolean,
        subject: String,
        durationMinutes: Int,
        strictMode: Boolean
    ): Result<Long> {
        val safeSessionId = sessionId.ifBlank { UUID.randomUUID().toString() }
        val insertedRow = dao.insertGrantedRewardIfNew(
            GrantedRewardEntity(
                sessionId = safeSessionId,
                userId = if (isGuest) GUEST_UID else userId,
                grantedAtMs = System.currentTimeMillis()
            )
        )
        if (insertedRow == -1L) {
            // Already rewarded for this sessionId! Prevent duplicate coins/minutes/streak.
            return Result.success(0L)
        }

        val coins = SessionRecoveryEvaluator.calculateFocusCoins(durationMinutes, strictMode)
        if (isGuest) {
            dao.upsertFocusLog(
                FocusLogEntity(
                    id = safeSessionId,
                    userId = GUEST_UID,
                    subject = subject,
                    durationMinutes = durationMinutes.toLong(),
                    strictMode = strictMode,
                    coinsEarned = coins,
                    completed = true,
                    createdAtMs = System.currentTimeMillis()
                )
            )
            val p = dao.getProfileOnce(GUEST_UID)
            if (p != null) {
                dao.upsertProfile(
                    p.copy(
                        totalFocusMinutes = p.totalFocusMinutes + durationMinutes.toLong(),
                        coins = p.coins + coins,
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }
            bumpGuestDailyActivity(focusMinutesDelta = durationMinutes)
            return Result.success(coins)
        }
        return cloud.recordFocusCompletion(safeSessionId, subject, durationMinutes, strictMode, coins)
            .map { newlyGranted -> if (newlyGranted) coins else 0L }
    }

    suspend fun recordQuizCompletion(
        isGuest: Boolean,
        subject: String,
        topic: String,
        difficulty: String,
        questionCount: Int,
        correctCount: Int,
        fromPhoto: Boolean,
        wrongTopicsSummary: String = ""
    ): Result<Long> {
        val coins = (correctCount * 10L) + 15L
        val accuracy = ((correctCount * 100L) / questionCount.coerceAtLeast(1)).coerceIn(0L, 100L)
        if (isGuest) {
            dao.upsertQuizHistory(
                QuizHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    userId = GUEST_UID,
                    subject = subject,
                    topic = topic,
                    difficulty = difficulty,
                    questionCount = questionCount.toLong(),
                    correctCount = correctCount.toLong(),
                    accuracyPercent = accuracy,
                    coinsEarned = coins,
                    fromPhoto = fromPhoto,
                    createdAtMs = System.currentTimeMillis()
                )
            )
            val p = dao.getProfileOnce(GUEST_UID)
            if (p != null) {
                dao.upsertProfile(
                    p.copy(
                        quizzesCompleted = p.quizzesCompleted + 1L,
                        totalQuizAccuracySum = p.totalQuizAccuracySum + accuracy,
                        coins = p.coins + coins,
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }
            val statId = "${subject.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_${topic.lowercase().replace(Regex("[^a-z0-9]+"), "_")}".take(80)
            val prevStat = dao.getChapterStatOnce(statId)
            val combinedWrong = listOf(prevStat?.wrongTopicsSummary.orEmpty(), wrongTopicsSummary)
                .filter { it.isNotBlank() }
                .joinToString("; ")
                .take(500)
            dao.upsertChapterStat(
                ChapterStatEntity(
                    id = statId,
                    userId = GUEST_UID,
                    subject = subject,
                    chapter = topic,
                    totalQuestions = (prevStat?.totalQuestions ?: 0) + questionCount,
                    correctAnswers = (prevStat?.correctAnswers ?: 0) + correctCount,
                    quizAttempts = (prevStat?.quizAttempts ?: 0) + 1,
                    revisionEasyCount = prevStat?.revisionEasyCount ?: 0,
                    revisionMediumCount = prevStat?.revisionMediumCount ?: 0,
                    revisionDifficultCount = prevStat?.revisionDifficultCount ?: 0,
                    wrongTopicsSummary = combinedWrong,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            bumpGuestDailyActivity(quizzesDelta = 1)
            return Result.success(coins)
        }
        return cloud.recordQuizCompletion(subject, topic, difficulty, questionCount, correctCount, fromPhoto, coins, wrongTopicsSummary)
            .map { coins }
    }

    suspend fun saveRevisionItem(isGuest: Boolean, item: RevisionItem): Result<String> {
        if (isGuest) {
            val id = item.id.ifBlank { UUID.randomUUID().toString() }
            dao.upsertRevisionItem(RevisionItemEntity.fromDomain(item.copy(id = id, userId = GUEST_UID)))
            return Result.success(id)
        }
        return cloud.saveRevisionItem(item)
    }

    suspend fun recordRevisionReview(
        isGuest: Boolean,
        updatedItem: RevisionItem,
        rating: RecallDifficulty
    ): Result<Unit> {
        if (isGuest) {
            dao.upsertRevisionItem(
                RevisionItemEntity.fromDomain(
                    updatedItem.copy(
                        userId = GUEST_UID,
                        lastRating = rating.name,
                        lastReviewedDateIso = todayIso()
                    )
                )
            )
            val statId = "${updatedItem.subject.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_${updatedItem.chapter.lowercase().replace(Regex("[^a-z0-9]+"), "_")}".take(80)
            val prevStat = dao.getChapterStatOnce(statId)
            dao.upsertChapterStat(
                ChapterStatEntity(
                    id = statId,
                    userId = GUEST_UID,
                    subject = updatedItem.subject,
                    chapter = updatedItem.chapter,
                    totalQuestions = prevStat?.totalQuestions ?: 0,
                    correctAnswers = prevStat?.correctAnswers ?: 0,
                    quizAttempts = prevStat?.quizAttempts ?: 0,
                    revisionEasyCount = (prevStat?.revisionEasyCount ?: 0) + if (rating == RecallDifficulty.EASY) 1 else 0,
                    revisionMediumCount = (prevStat?.revisionMediumCount ?: 0) + if (rating == RecallDifficulty.MEDIUM) 1 else 0,
                    revisionDifficultCount = (prevStat?.revisionDifficultCount ?: 0) + if (rating == RecallDifficulty.DIFFICULT) 1 else 0,
                    wrongTopicsSummary = prevStat?.wrongTopicsSummary ?: "",
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            bumpGuestDailyActivity(revisionsDelta = 1)
            return Result.success(Unit)
        }
        return cloud.recordRevisionReview(updatedItem, rating)
    }

    suspend fun deleteRevisionItem(isGuest: Boolean, itemId: String): Result<Unit> {
        if (isGuest) {
            dao.deleteRevisionItemById(itemId)
            return Result.success(Unit)
        }
        return cloud.deleteRevisionItem(itemId)
    }

    suspend fun saveFlashcards(isGuest: Boolean, cards: List<FlashcardItem>): Result<Unit> {
        if (isGuest) {
            dao.upsertFlashcards(
                cards.map { c ->
                    val id = c.id.ifBlank { UUID.randomUUID().toString() }
                    FlashcardEntity.fromDomain(c.copy(id = id, userId = GUEST_UID))
                }
            )
            return Result.success(Unit)
        }
        return cloud.saveFlashcards(cards)
    }

    suspend fun deleteFlashcard(isGuest: Boolean, cardId: String): Result<Unit> {
        if (isGuest) {
            dao.deleteFlashcardById(cardId)
            return Result.success(Unit)
        }
        return cloud.deleteFlashcard(cardId)
    }

    suspend fun saveExam(isGuest: Boolean, exam: ExamRecord): Result<String> {
        if (isGuest) {
            val id = exam.id.ifBlank { UUID.randomUUID().toString() }
            dao.upsertExam(ExamEntity.fromDomain(exam.copy(id = id, userId = GUEST_UID)))
            return Result.success(id)
        }
        return cloud.saveExam(exam)
    }

    suspend fun deleteExamAndChapters(isGuest: Boolean, examId: String, chapterIds: List<String>): Result<Unit> {
        if (isGuest) {
            dao.deleteChaptersForExam(examId)
            dao.deleteExamById(examId)
            return Result.success(Unit)
        }
        return cloud.deleteExamAndChapters(examId, chapterIds)
    }

    suspend fun saveExamChapter(isGuest: Boolean, chapter: ExamChapter): Result<String> {
        if (isGuest) {
            val id = chapter.id.ifBlank { UUID.randomUUID().toString() }
            dao.upsertExamChapter(ExamChapterEntity.fromDomain(chapter.copy(id = id, userId = GUEST_UID)))
            return Result.success(id)
        }
        return cloud.saveExamChapter(chapter)
    }

    suspend fun deleteExamChapter(isGuest: Boolean, chapterId: String): Result<Unit> {
        if (isGuest) {
            dao.deleteExamChapterById(chapterId)
            return Result.success(Unit)
        }
        return cloud.deleteExamChapter(chapterId)
    }

    suspend fun saveVaultNote(isGuest: Boolean, note: VaultNote): Result<String> {
        if (isGuest) {
            val id = note.id.ifBlank { UUID.randomUUID().toString() }
            dao.upsertVaultNote(VaultNoteEntity.fromDomain(note.copy(id = id, userId = GUEST_UID)))
            return Result.success(id)
        }
        return cloud.saveVaultNote(note)
    }

    suspend fun deleteVaultNote(isGuest: Boolean, noteId: String): Result<Unit> {
        if (isGuest) {
            dao.deleteVaultNoteById(noteId)
            return Result.success(Unit)
        }
        return cloud.deleteVaultNote(noteId)
    }

    suspend fun saveCoachReflection(isGuest: Boolean, reflection: CoachReflection): Result<String> {
        if (isGuest) {
            val id = reflection.id.ifBlank { UUID.randomUUID().toString() }
            dao.upsertCoachReflection(CoachReflectionEntity.fromDomain(reflection.copy(id = id, userId = GUEST_UID)))
            return Result.success(id)
        }
        return cloud.saveCoachReflection(reflection)
    }

    suspend fun saveUserSettings(isGuest: Boolean, userId: String, settings: UserStudySettings): Result<Unit> {
        if (isGuest) {
            dao.upsertUserSettings(UserSettingsEntity.fromDomain(settings.copy(userId = GUEST_UID), GUEST_UID))
            return Result.success(Unit)
        }
        dao.upsertUserSettings(UserSettingsEntity.fromDomain(settings.copy(userId = userId), userId))
        return cloud.saveUserSettings(settings)
    }

    suspend fun markRestDay(
        isGuest: Boolean,
        userId: String,
        dateIso: String,
        restDay: Boolean,
        currentRecord: DailyActivityRecord?
    ): Result<Unit> {
        val targetUid = if (isGuest) GUEST_UID else userId
        val next = (currentRecord ?: DailyActivityRecord(id = dateIso, userId = targetUid, dateIso = dateIso))
            .copy(id = dateIso, userId = targetUid, dateIso = dateIso, restDay = restDay)
        if (isGuest) {
            dao.upsertDailyActivity(DailyActivityEntity.fromDomain(next))
            return Result.success(Unit)
        }
        return cloud.upsertDailyActivity(next)
    }

    suspend fun updateTodayDailyScore(
        isGuest: Boolean,
        userId: String,
        dateIso: String,
        dailyScore: Int,
        currentRecord: DailyActivityRecord?
    ): Result<Unit> {
        val targetUid = if (isGuest) GUEST_UID else userId
        val next = (currentRecord ?: DailyActivityRecord(id = dateIso, userId = targetUid, dateIso = dateIso))
            .copy(id = dateIso, userId = targetUid, dateIso = dateIso, dailyScore = dailyScore.coerceIn(0, 100))
        if (isGuest) {
            dao.upsertDailyActivity(DailyActivityEntity.fromDomain(next))
            return Result.success(Unit)
        }
        return cloud.upsertDailyActivity(next)
    }

    suspend fun applyStreakRecovery(
        isGuest: Boolean,
        userId: String,
        recoveryDateIso: String,
        currentSettings: UserStudySettings
    ): Result<Unit> {
        val targetUid = if (isGuest) GUEST_UID else userId
        val recoveryRec = DailyActivityRecord(
            id = recoveryDateIso,
            userId = targetUid,
            dateIso = recoveryDateIso,
            streakRecovered = true
        )
        val updatedSettings = currentSettings.copy(lastRecoveryDateIso = todayIso())
        return if (isGuest) {
            dao.upsertDailyActivity(DailyActivityEntity.fromDomain(recoveryRec))
            dao.upsertUserSettings(UserSettingsEntity.fromDomain(updatedSettings, GUEST_UID))
            Result.success(Unit)
        } else {
            cloud.upsertDailyActivity(recoveryRec)
            cloud.saveUserSettings(updatedSettings)
        }
    }

    suspend fun syncStreakToProfile(isGuest: Boolean, streakDays: Long): Result<Unit> {
        if (isGuest) {
            val p = dao.getProfileOnce(GUEST_UID) ?: return Result.success(Unit)
            if (p.streakDays != streakDays) {
                dao.upsertProfile(p.copy(streakDays = streakDays, updatedAtMs = System.currentTimeMillis()))
            }
            return Result.success(Unit)
        }
        return cloud.updateUserStreakCount(streakDays)
    }

    private suspend fun bumpGuestDailyActivity(
        focusMinutesDelta: Int = 0,
        completedSessionsDelta: Int = 0,
        quizzesDelta: Int = 0,
        revisionsDelta: Int = 0
    ) {
        val today = todayIso()
        val prev = dao.getDailyActivityOnce(today)?.toDomain()
            ?: DailyActivityRecord(id = today, userId = GUEST_UID, dateIso = today)
        val next = prev.copy(
            id = today,
            userId = GUEST_UID,
            dateIso = today,
            focusMinutes = prev.focusMinutes + focusMinutesDelta,
            completedSessions = prev.completedSessions + completedSessionsDelta,
            quizzesCompleted = prev.quizzesCompleted + quizzesDelta,
            revisionsCompleted = prev.revisionsCompleted + revisionsDelta
        )
        dao.upsertDailyActivity(DailyActivityEntity.fromDomain(next))
    }

    suspend fun purchaseShopItem(isGuest: Boolean, itemId: String, costCoins: Long): Result<Unit> {
        if (isGuest) {
            val p = dao.getProfileOnce(GUEST_UID) ?: return Result.failure(IllegalStateException("Profile missing"))
            val existing = if (p.unlockedItemsCsv.isBlank()) emptyList() else p.unlockedItemsCsv.split(",")
            if (existing.contains(itemId)) return Result.failure(IllegalStateException("Already unlocked"))
            if (p.coins < costCoins) return Result.failure(IllegalStateException("Need $costCoins Focus Coins."))
            val updatedItems = (existing + itemId).distinct().joinToString(",")
            val nextTheme = if (itemId == UserProfile.ITEM_CYBERPUNK_THEME) UserProfile.THEME_CYBERPUNK_NEON else p.activeTheme
            dao.upsertProfile(
                p.copy(
                    coins = p.coins - costCoins,
                    unlockedItemsCsv = updatedItems,
                    activeTheme = nextTheme,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            return Result.success(Unit)
        }
        return cloud.purchaseShopItem(itemId, costCoins)
    }

    suspend fun setActiveTheme(isGuest: Boolean, themeId: String): Result<Unit> {
        if (isGuest) {
            val p = dao.getProfileOnce(GUEST_UID) ?: return Result.success(Unit)
            dao.upsertProfile(p.copy(activeTheme = themeId, updatedAtMs = System.currentTimeMillis()))
            return Result.success(Unit)
        }
        return cloud.setActiveTheme(themeId)
    }

    suspend fun claimReferralCode(isGuest: Boolean, rawCode: String): Result<Long> {
        if (isGuest) {
            return Result.failure(IllegalStateException("Sign in with Google to generate and redeem referral codes."))
        }
        return cloud.claimReferralCode(rawCode)
    }
}
