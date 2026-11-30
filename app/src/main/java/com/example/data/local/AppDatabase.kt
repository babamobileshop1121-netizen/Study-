package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        StudySessionEntity::class,
        FocusLogEntity::class,
        QuizHistoryEntity::class,
        RevisionItemEntity::class,
        FlashcardEntity::class,
        ChapterStatEntity::class,
        ExamEntity::class,
        ExamChapterEntity::class,
        VaultNoteEntity::class,
        DailyActivityEntity::class,
        CoachReflectionEntity::class,
        UserSettingsEntity::class,
        GrantedRewardEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun studyDao(): StudyDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE study_sessions ADD COLUMN examId TEXT")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS revision_items (
                        id TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        subject TEXT NOT NULL,
                        chapter TEXT NOT NULL,
                        sourceSummary TEXT NOT NULL,
                        nextDueDateIso TEXT NOT NULL,
                        intervalStep INTEGER NOT NULL,
                        currentIntervalDays INTEGER NOT NULL,
                        easeFactor REAL NOT NULL,
                        reviewCount INTEGER NOT NULL,
                        lastRating TEXT NOT NULL,
                        completed INTEGER NOT NULL,
                        dismissed INTEGER NOT NULL,
                        lastReviewedDateIso TEXT,
                        createdAtMs INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS flashcards (
                        id TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        subject TEXT NOT NULL,
                        chapter TEXT NOT NULL,
                        front TEXT NOT NULL,
                        back TEXT NOT NULL,
                        sourceLabel TEXT NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS chapter_stats (
                        id TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        subject TEXT NOT NULL,
                        chapter TEXT NOT NULL,
                        totalQuestions INTEGER NOT NULL,
                        correctAnswers INTEGER NOT NULL,
                        quizAttempts INTEGER NOT NULL,
                        revisionEasyCount INTEGER NOT NULL,
                        revisionMediumCount INTEGER NOT NULL,
                        revisionDifficultCount INTEGER NOT NULL,
                        wrongTopicsSummary TEXT NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS exams (
                        id TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        name TEXT NOT NULL,
                        examDateIso TEXT NOT NULL,
                        targetScorePercent INTEGER NOT NULL,
                        subjectsCsv TEXT NOT NULL,
                        remindersEnabled INTEGER NOT NULL,
                        completed INTEGER NOT NULL,
                        createdAtMs INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS exam_chapters (
                        id TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        examId TEXT NOT NULL,
                        subject TEXT NOT NULL,
                        chapterName TEXT NOT NULL,
                        importance TEXT NOT NULL,
                        difficult INTEGER NOT NULL,
                        completed INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS vault_notes (
                        id TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        content TEXT NOT NULL,
                        subject TEXT NOT NULL,
                        chapter TEXT NOT NULL,
                        tagsCsv TEXT NOT NULL,
                        noteType TEXT NOT NULL,
                        pinned INTEGER NOT NULL,
                        favorite INTEGER NOT NULL,
                        imageUriString TEXT,
                        aiSummary TEXT,
                        createdAtMs INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS daily_activities (
                        id TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        dateIso TEXT NOT NULL,
                        focusMinutes INTEGER NOT NULL,
                        completedSessions INTEGER NOT NULL,
                        quizzesCompleted INTEGER NOT NULL,
                        revisionsCompleted INTEGER NOT NULL,
                        dailyScore INTEGER NOT NULL,
                        restDay INTEGER NOT NULL,
                        streakRecovered INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS coach_reflections (
                        id TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        dateIso TEXT NOT NULL,
                        completedToday TEXT NOT NULL,
                        feltDifficult TEXT NOT NULL,
                        focusTomorrow TEXT NOT NULL,
                        aiFeedback TEXT NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS user_settings (
                        userId TEXT NOT NULL PRIMARY KEY,
                        dailyFocusTargetMinutes INTEGER NOT NULL,
                        revisionIntervalsCsv TEXT NOT NULL,
                        coachStyle TEXT NOT NULL,
                        coachLanguage TEXT NOT NULL,
                        coachDailyAvailableMinutes INTEGER NOT NULL,
                        scoreSessionWeight INTEGER NOT NULL,
                        scoreFocusWeight INTEGER NOT NULL,
                        scoreRevisionWeight INTEGER NOT NULL,
                        scoreQuizWeight INTEGER NOT NULL,
                        notifySessions INTEGER NOT NULL,
                        notifyRevisions INTEGER NOT NULL,
                        notifyExams INTEGER NOT NULL,
                        notifyDailyPlanning INTEGER NOT NULL,
                        quietHoursStartHour INTEGER NOT NULL,
                        quietHoursEndHour INTEGER NOT NULL,
                        preferredReminderHour INTEGER NOT NULL,
                        preferredReminderMinute INTEGER NOT NULL,
                        lastRecoveryDateIso TEXT,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS granted_reward_ids (
                        sessionId TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        grantedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "focusstudy_ai.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
