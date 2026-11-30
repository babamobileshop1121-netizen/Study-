package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.ChapterMasteryStat
import com.example.data.model.CoachReflection
import com.example.data.model.DailyActivityRecord
import com.example.data.model.ExamChapter
import com.example.data.model.ExamRecord
import com.example.data.model.FlashcardItem
import com.example.data.model.FocusLog
import com.example.data.model.QuizHistoryItem
import com.example.data.model.RevisionItem
import com.example.data.model.StudySession
import com.example.data.model.UserProfile
import com.example.data.model.UserStudySettings
import com.example.data.model.VaultNote
import com.google.firebase.Timestamp

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val userId: String,
    val displayName: String,
    val email: String?,
    val coins: Long,
    val streakDays: Long,
    val totalFocusMinutes: Long,
    val completedSessionsCount: Long,
    val quizzesCompleted: Long,
    val totalQuizAccuracySum: Long,
    val referralCode: String,
    val referralClaimed: Boolean,
    val referredByUid: String?,
    val unlockedItemsCsv: String,
    val activeTheme: String,
    val updatedAtMs: Long
) {
    fun toDomain(): UserProfile = UserProfile(
        id = userId,
        userId = userId,
        displayName = displayName,
        email = email,
        coins = coins,
        streakDays = streakDays,
        totalFocusMinutes = totalFocusMinutes,
        completedSessionsCount = completedSessionsCount,
        quizzesCompleted = quizzesCompleted,
        totalQuizAccuracySum = totalQuizAccuracySum,
        referralCode = referralCode,
        referralClaimed = referralClaimed,
        referredByUid = referredByUid,
        unlockedItems = if (unlockedItemsCsv.isBlank()) emptyList() else unlockedItemsCsv.split(","),
        activeTheme = activeTheme
    )

    companion object {
        fun fromDomain(profile: UserProfile, uid: String): UserProfileEntity = UserProfileEntity(
            userId = uid,
            displayName = profile.displayName,
            email = profile.email,
            coins = profile.coins,
            streakDays = profile.streakDays,
            totalFocusMinutes = profile.totalFocusMinutes,
            completedSessionsCount = profile.completedSessionsCount,
            quizzesCompleted = profile.quizzesCompleted,
            totalQuizAccuracySum = profile.totalQuizAccuracySum,
            referralCode = profile.referralCode,
            referralClaimed = profile.referralClaimed,
            referredByUid = profile.referredByUid,
            unlockedItemsCsv = profile.unlockedItems.joinToString(","),
            activeTheme = profile.activeTheme,
            updatedAtMs = profile.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "study_sessions")
data class StudySessionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val subject: String,
    val chapter: String,
    val dateIso: String,
    val timeLabel: String,
    val durationMinutes: Long,
    val notes: String,
    val recurrence: String,
    val completed: Boolean,
    val examId: String? = null,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toDomain(): StudySession = StudySession(
        id = id,
        userId = userId,
        subject = subject,
        chapter = chapter,
        dateIso = dateIso,
        timeLabel = timeLabel,
        durationMinutes = durationMinutes,
        notes = notes,
        recurrence = recurrence,
        completed = completed,
        examId = examId,
        createdAt = Timestamp(createdAtMs / 1000, 0),
        updatedAt = Timestamp(updatedAtMs / 1000, 0)
    )

    companion object {
        fun fromDomain(s: StudySession): StudySessionEntity = StudySessionEntity(
            id = s.id,
            userId = s.userId,
            subject = s.subject,
            chapter = s.chapter,
            dateIso = s.dateIso,
            timeLabel = s.timeLabel,
            durationMinutes = s.durationMinutes,
            notes = s.notes,
            recurrence = s.recurrence,
            completed = s.completed,
            examId = s.examId,
            createdAtMs = s.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
            updatedAtMs = s.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "focus_logs")
data class FocusLogEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val subject: String,
    val durationMinutes: Long,
    val strictMode: Boolean,
    val coinsEarned: Long,
    val completed: Boolean,
    val createdAtMs: Long
) {
    fun toDomain(): FocusLog = FocusLog(
        id = id,
        userId = userId,
        subject = subject,
        durationMinutes = durationMinutes,
        strictMode = strictMode,
        coinsEarned = coinsEarned,
        completed = completed,
        createdAt = Timestamp(createdAtMs / 1000, 0)
    )

    companion object {
        fun fromDomain(log: FocusLog): FocusLogEntity = FocusLogEntity(
            id = log.id,
            userId = log.userId,
            subject = log.subject,
            durationMinutes = log.durationMinutes,
            strictMode = log.strictMode,
            coinsEarned = log.coinsEarned,
            completed = log.completed,
            createdAtMs = log.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "quiz_history")
data class QuizHistoryEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val subject: String,
    val topic: String,
    val difficulty: String,
    val questionCount: Long,
    val correctCount: Long,
    val accuracyPercent: Long,
    val coinsEarned: Long,
    val fromPhoto: Boolean,
    val createdAtMs: Long
) {
    fun toDomain(): QuizHistoryItem = QuizHistoryItem(
        id = id,
        userId = userId,
        subject = subject,
        topic = topic,
        difficulty = difficulty,
        questionCount = questionCount,
        correctCount = correctCount,
        accuracyPercent = accuracyPercent,
        coinsEarned = coinsEarned,
        fromPhoto = fromPhoto,
        createdAt = Timestamp(createdAtMs / 1000, 0)
    )

    companion object {
        fun fromDomain(item: QuizHistoryItem): QuizHistoryEntity = QuizHistoryEntity(
            id = item.id,
            userId = item.userId,
            subject = item.subject,
            topic = item.topic,
            difficulty = item.difficulty,
            questionCount = item.questionCount,
            correctCount = item.correctCount,
            accuracyPercent = item.accuracyPercent,
            coinsEarned = item.coinsEarned,
            fromPhoto = item.fromPhoto,
            createdAtMs = item.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "revision_items")
data class RevisionItemEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val subject: String,
    val chapter: String,
    val sourceSummary: String,
    val nextDueDateIso: String,
    val intervalStep: Int,
    val currentIntervalDays: Int,
    val easeFactor: Double,
    val reviewCount: Int,
    val lastRating: String,
    val completed: Boolean,
    val dismissed: Boolean,
    val lastReviewedDateIso: String?,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toDomain(): RevisionItem = RevisionItem(
        id = id,
        userId = userId,
        subject = subject,
        chapter = chapter,
        sourceSummary = sourceSummary,
        nextDueDateIso = nextDueDateIso,
        intervalStep = intervalStep,
        currentIntervalDays = currentIntervalDays,
        easeFactor = easeFactor,
        reviewCount = reviewCount,
        lastRating = lastRating,
        completed = completed,
        dismissed = dismissed,
        lastReviewedDateIso = lastReviewedDateIso,
        createdAt = Timestamp(createdAtMs / 1000, 0),
        updatedAt = Timestamp(updatedAtMs / 1000, 0)
    )

    companion object {
        fun fromDomain(item: RevisionItem): RevisionItemEntity = RevisionItemEntity(
            id = item.id,
            userId = item.userId,
            subject = item.subject,
            chapter = item.chapter,
            sourceSummary = item.sourceSummary,
            nextDueDateIso = item.nextDueDateIso,
            intervalStep = item.intervalStep,
            currentIntervalDays = item.currentIntervalDays,
            easeFactor = item.easeFactor,
            reviewCount = item.reviewCount,
            lastRating = item.lastRating,
            completed = item.completed,
            dismissed = item.dismissed,
            lastReviewedDateIso = item.lastReviewedDateIso,
            createdAtMs = item.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
            updatedAtMs = item.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "flashcards")
data class FlashcardEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val subject: String,
    val chapter: String,
    val front: String,
    val back: String,
    val sourceLabel: String,
    val createdAtMs: Long
) {
    fun toDomain(): FlashcardItem = FlashcardItem(
        id = id,
        userId = userId,
        subject = subject,
        chapter = chapter,
        front = front,
        back = back,
        sourceLabel = sourceLabel,
        createdAt = Timestamp(createdAtMs / 1000, 0)
    )

    companion object {
        fun fromDomain(item: FlashcardItem): FlashcardEntity = FlashcardEntity(
            id = item.id,
            userId = item.userId,
            subject = item.subject,
            chapter = item.chapter,
            front = item.front,
            back = item.back,
            sourceLabel = item.sourceLabel,
            createdAtMs = item.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "chapter_stats")
data class ChapterStatEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val subject: String,
    val chapter: String,
    val totalQuestions: Int,
    val correctAnswers: Int,
    val quizAttempts: Int,
    val revisionEasyCount: Int,
    val revisionMediumCount: Int,
    val revisionDifficultCount: Int,
    val wrongTopicsSummary: String,
    val updatedAtMs: Long
) {
    fun toDomain(): ChapterMasteryStat = ChapterMasteryStat(
        id = id,
        userId = userId,
        subject = subject,
        chapter = chapter,
        totalQuestions = totalQuestions,
        correctAnswers = correctAnswers,
        quizAttempts = quizAttempts,
        revisionEasyCount = revisionEasyCount,
        revisionMediumCount = revisionMediumCount,
        revisionDifficultCount = revisionDifficultCount,
        wrongTopicsSummary = wrongTopicsSummary,
        updatedAt = Timestamp(updatedAtMs / 1000, 0)
    )

    companion object {
        fun fromDomain(stat: ChapterMasteryStat): ChapterStatEntity = ChapterStatEntity(
            id = stat.id,
            userId = stat.userId,
            subject = stat.subject,
            chapter = stat.chapter,
            totalQuestions = stat.totalQuestions,
            correctAnswers = stat.correctAnswers,
            quizAttempts = stat.quizAttempts,
            revisionEasyCount = stat.revisionEasyCount,
            revisionMediumCount = stat.revisionMediumCount,
            revisionDifficultCount = stat.revisionDifficultCount,
            wrongTopicsSummary = stat.wrongTopicsSummary,
            updatedAtMs = stat.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "exams")
data class ExamEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val examDateIso: String,
    val targetScorePercent: Int,
    val subjectsCsv: String,
    val remindersEnabled: Boolean,
    val completed: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toDomain(): ExamRecord = ExamRecord(
        id = id,
        userId = userId,
        name = name,
        examDateIso = examDateIso,
        targetScorePercent = targetScorePercent,
        subjectsCsv = subjectsCsv,
        remindersEnabled = remindersEnabled,
        completed = completed,
        createdAt = Timestamp(createdAtMs / 1000, 0),
        updatedAt = Timestamp(updatedAtMs / 1000, 0)
    )

    companion object {
        fun fromDomain(exam: ExamRecord): ExamEntity = ExamEntity(
            id = exam.id,
            userId = exam.userId,
            name = exam.name,
            examDateIso = exam.examDateIso,
            targetScorePercent = exam.targetScorePercent,
            subjectsCsv = exam.subjectsCsv,
            remindersEnabled = exam.remindersEnabled,
            completed = exam.completed,
            createdAtMs = exam.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
            updatedAtMs = exam.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "exam_chapters")
data class ExamChapterEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val examId: String,
    val subject: String,
    val chapterName: String,
    val importance: String,
    val difficult: Boolean,
    val completed: Boolean,
    val updatedAtMs: Long
) {
    fun toDomain(): ExamChapter = ExamChapter(
        id = id,
        userId = userId,
        examId = examId,
        subject = subject,
        chapterName = chapterName,
        importance = importance,
        difficult = difficult,
        completed = completed,
        updatedAt = Timestamp(updatedAtMs / 1000, 0)
    )

    companion object {
        fun fromDomain(ch: ExamChapter): ExamChapterEntity = ExamChapterEntity(
            id = ch.id,
            userId = ch.userId,
            examId = ch.examId,
            subject = ch.subject,
            chapterName = ch.chapterName,
            importance = ch.importance,
            difficult = ch.difficult,
            completed = ch.completed,
            updatedAtMs = ch.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "vault_notes")
data class VaultNoteEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val content: String,
    val subject: String,
    val chapter: String,
    val tagsCsv: String,
    val noteType: String,
    val pinned: Boolean,
    val favorite: Boolean,
    val imageUriString: String?,
    val aiSummary: String?,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toDomain(): VaultNote = VaultNote(
        id = id,
        userId = userId,
        title = title,
        content = content,
        subject = subject,
        chapter = chapter,
        tagsCsv = tagsCsv,
        noteType = noteType,
        pinned = pinned,
        favorite = favorite,
        imageUriString = imageUriString,
        aiSummary = aiSummary,
        createdAt = Timestamp(createdAtMs / 1000, 0),
        updatedAt = Timestamp(updatedAtMs / 1000, 0)
    )

    companion object {
        fun fromDomain(note: VaultNote): VaultNoteEntity = VaultNoteEntity(
            id = note.id,
            userId = note.userId,
            title = note.title,
            content = note.content,
            subject = note.subject,
            chapter = note.chapter,
            tagsCsv = note.tagsCsv,
            noteType = note.noteType,
            pinned = note.pinned,
            favorite = note.favorite,
            imageUriString = note.imageUriString,
            aiSummary = note.aiSummary,
            createdAtMs = note.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
            updatedAtMs = note.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "daily_activities")
data class DailyActivityEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val dateIso: String,
    val focusMinutes: Int,
    val completedSessions: Int,
    val quizzesCompleted: Int,
    val revisionsCompleted: Int,
    val dailyScore: Int,
    val restDay: Boolean,
    val streakRecovered: Boolean,
    val updatedAtMs: Long
) {
    fun toDomain(): DailyActivityRecord = DailyActivityRecord(
        id = id,
        userId = userId,
        dateIso = dateIso,
        focusMinutes = focusMinutes,
        completedSessions = completedSessions,
        quizzesCompleted = quizzesCompleted,
        revisionsCompleted = revisionsCompleted,
        dailyScore = dailyScore,
        restDay = restDay,
        streakRecovered = streakRecovered,
        updatedAt = Timestamp(updatedAtMs / 1000, 0)
    )

    companion object {
        fun fromDomain(rec: DailyActivityRecord): DailyActivityEntity = DailyActivityEntity(
            id = rec.id,
            userId = rec.userId,
            dateIso = rec.dateIso,
            focusMinutes = rec.focusMinutes,
            completedSessions = rec.completedSessions,
            quizzesCompleted = rec.quizzesCompleted,
            revisionsCompleted = rec.revisionsCompleted,
            dailyScore = rec.dailyScore,
            restDay = rec.restDay,
            streakRecovered = rec.streakRecovered,
            updatedAtMs = rec.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "coach_reflections")
data class CoachReflectionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val dateIso: String,
    val completedToday: String,
    val feltDifficult: String,
    val focusTomorrow: String,
    val aiFeedback: String,
    val createdAtMs: Long
) {
    fun toDomain(): CoachReflection = CoachReflection(
        id = id,
        userId = userId,
        dateIso = dateIso,
        completedToday = completedToday,
        feltDifficult = feltDifficult,
        focusTomorrow = focusTomorrow,
        aiFeedback = aiFeedback,
        createdAt = Timestamp(createdAtMs / 1000, 0)
    )

    companion object {
        fun fromDomain(ref: CoachReflection): CoachReflectionEntity = CoachReflectionEntity(
            id = ref.id,
            userId = ref.userId,
            dateIso = ref.dateIso,
            completedToday = ref.completedToday,
            feltDifficult = ref.feltDifficult,
            focusTomorrow = ref.focusTomorrow,
            aiFeedback = ref.aiFeedback,
            createdAtMs = ref.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val userId: String,
    val dailyFocusTargetMinutes: Int,
    val revisionIntervalsCsv: String,
    val coachStyle: String,
    val coachLanguage: String,
    val coachDailyAvailableMinutes: Int,
    val scoreSessionWeight: Int,
    val scoreFocusWeight: Int,
    val scoreRevisionWeight: Int,
    val scoreQuizWeight: Int,
    val notifySessions: Boolean,
    val notifyRevisions: Boolean,
    val notifyExams: Boolean,
    val notifyDailyPlanning: Boolean,
    val quietHoursStartHour: Int,
    val quietHoursEndHour: Int,
    val preferredReminderHour: Int,
    val preferredReminderMinute: Int,
    val lastRecoveryDateIso: String?,
    val updatedAtMs: Long
) {
    fun toDomain(): UserStudySettings = UserStudySettings(
        id = "preferences",
        userId = userId,
        dailyFocusTargetMinutes = dailyFocusTargetMinutes,
        revisionIntervalsCsv = revisionIntervalsCsv,
        coachStyle = coachStyle,
        coachLanguage = coachLanguage,
        coachDailyAvailableMinutes = coachDailyAvailableMinutes,
        scoreSessionWeight = scoreSessionWeight,
        scoreFocusWeight = scoreFocusWeight,
        scoreRevisionWeight = scoreRevisionWeight,
        scoreQuizWeight = scoreQuizWeight,
        notifySessions = notifySessions,
        notifyRevisions = notifyRevisions,
        notifyExams = notifyExams,
        notifyDailyPlanning = notifyDailyPlanning,
        quietHoursStartHour = quietHoursStartHour,
        quietHoursEndHour = quietHoursEndHour,
        preferredReminderHour = preferredReminderHour,
        preferredReminderMinute = preferredReminderMinute,
        lastRecoveryDateIso = lastRecoveryDateIso,
        updatedAt = Timestamp(updatedAtMs / 1000, 0)
    )

    companion object {
        fun fromDomain(s: UserStudySettings, uid: String): UserSettingsEntity = UserSettingsEntity(
            userId = uid,
            dailyFocusTargetMinutes = s.dailyFocusTargetMinutes,
            revisionIntervalsCsv = s.revisionIntervalsCsv,
            coachStyle = s.coachStyle,
            coachLanguage = s.coachLanguage,
            coachDailyAvailableMinutes = s.coachDailyAvailableMinutes,
            scoreSessionWeight = s.scoreSessionWeight,
            scoreFocusWeight = s.scoreFocusWeight,
            scoreRevisionWeight = s.scoreRevisionWeight,
            scoreQuizWeight = s.scoreQuizWeight,
            notifySessions = s.notifySessions,
            notifyRevisions = s.notifyRevisions,
            notifyExams = s.notifyExams,
            notifyDailyPlanning = s.notifyDailyPlanning,
            quietHoursStartHour = s.quietHoursStartHour,
            quietHoursEndHour = s.quietHoursEndHour,
            preferredReminderHour = s.preferredReminderHour,
            preferredReminderMinute = s.preferredReminderMinute,
            lastRecoveryDateIso = s.lastRecoveryDateIso,
            updatedAtMs = s.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "granted_reward_ids")
data class GrantedRewardEntity(
    @PrimaryKey val sessionId: String,
    val userId: String,
    val grantedAtMs: Long
)
