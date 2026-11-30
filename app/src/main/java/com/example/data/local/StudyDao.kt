package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyDao {
    @Query("SELECT * FROM user_profiles WHERE userId = :userId LIMIT 1")
    fun observeProfile(userId: String): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getProfileOnce(userId: String): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    // Study Sessions
    @Query("SELECT * FROM study_sessions WHERE userId = :userId ORDER BY dateIso ASC, timeLabel ASC")
    fun observeSessions(userId: String): Flow<List<StudySessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: StudySessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessions(sessions: List<StudySessionEntity>)

    @Query("DELETE FROM study_sessions WHERE userId = :userId")
    suspend fun deleteSessionsForUser(userId: String)

    @Query("DELETE FROM study_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: String)

    @Transaction
    suspend fun replaceSessions(userId: String, sessions: List<StudySessionEntity>) {
        deleteSessionsForUser(userId)
        upsertSessions(sessions)
    }

    // Focus Logs
    @Query("SELECT * FROM focus_logs WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeFocusLogs(userId: String): Flow<List<FocusLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFocusLog(log: FocusLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFocusLogs(logs: List<FocusLogEntity>)

    @Query("DELETE FROM focus_logs WHERE userId = :userId")
    suspend fun deleteFocusLogsForUser(userId: String)

    @Transaction
    suspend fun replaceFocusLogs(userId: String, logs: List<FocusLogEntity>) {
        deleteFocusLogsForUser(userId)
        upsertFocusLogs(logs)
    }

    // Quiz History
    @Query("SELECT * FROM quiz_history WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeQuizHistory(userId: String): Flow<List<QuizHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuizHistory(item: QuizHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuizHistories(items: List<QuizHistoryEntity>)

    @Query("DELETE FROM quiz_history WHERE userId = :userId")
    suspend fun deleteQuizHistoryForUser(userId: String)

    @Transaction
    suspend fun replaceQuizHistory(userId: String, items: List<QuizHistoryEntity>) {
        deleteQuizHistoryForUser(userId)
        upsertQuizHistories(items)
    }

    // Revision Items
    @Query("SELECT * FROM revision_items WHERE userId = :userId ORDER BY nextDueDateIso ASC")
    fun observeRevisionItems(userId: String): Flow<List<RevisionItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRevisionItem(item: RevisionItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRevisionItems(items: List<RevisionItemEntity>)

    @Query("DELETE FROM revision_items WHERE userId = :userId")
    suspend fun deleteRevisionItemsForUser(userId: String)

    @Query("DELETE FROM revision_items WHERE id = :id")
    suspend fun deleteRevisionItemById(id: String)

    @Transaction
    suspend fun replaceRevisionItems(userId: String, items: List<RevisionItemEntity>) {
        deleteRevisionItemsForUser(userId)
        upsertRevisionItems(items)
    }

    // Flashcards
    @Query("SELECT * FROM flashcards WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeFlashcards(userId: String): Flow<List<FlashcardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlashcards(cards: List<FlashcardEntity>)

    @Query("DELETE FROM flashcards WHERE userId = :userId")
    suspend fun deleteFlashcardsForUser(userId: String)

    @Query("DELETE FROM flashcards WHERE id = :id")
    suspend fun deleteFlashcardById(id: String)

    @Transaction
    suspend fun replaceFlashcards(userId: String, cards: List<FlashcardEntity>) {
        deleteFlashcardsForUser(userId)
        upsertFlashcards(cards)
    }

    // Chapter Mastery Stats
    @Query("SELECT * FROM chapter_stats WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeChapterStats(userId: String): Flow<List<ChapterStatEntity>>

    @Query("SELECT * FROM chapter_stats WHERE id = :id LIMIT 1")
    suspend fun getChapterStatOnce(id: String): ChapterStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChapterStat(stat: ChapterStatEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChapterStats(stats: List<ChapterStatEntity>)

    @Query("DELETE FROM chapter_stats WHERE userId = :userId")
    suspend fun deleteChapterStatsForUser(userId: String)

    @Transaction
    suspend fun replaceChapterStats(userId: String, stats: List<ChapterStatEntity>) {
        deleteChapterStatsForUser(userId)
        upsertChapterStats(stats)
    }

    // Exams & Chapters
    @Query("SELECT * FROM exams WHERE userId = :userId ORDER BY examDateIso ASC")
    fun observeExams(userId: String): Flow<List<ExamEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExam(exam: ExamEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExams(exams: List<ExamEntity>)

    @Query("DELETE FROM exams WHERE userId = :userId")
    suspend fun deleteExamsForUser(userId: String)

    @Query("DELETE FROM exams WHERE id = :id")
    suspend fun deleteExamById(id: String)

    @Transaction
    suspend fun replaceExams(userId: String, exams: List<ExamEntity>) {
        deleteExamsForUser(userId)
        upsertExams(exams)
    }

    @Query("SELECT * FROM exam_chapters WHERE userId = :userId")
    fun observeExamChapters(userId: String): Flow<List<ExamChapterEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExamChapter(chapter: ExamChapterEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExamChapters(chapters: List<ExamChapterEntity>)

    @Query("DELETE FROM exam_chapters WHERE userId = :userId")
    suspend fun deleteExamChaptersForUser(userId: String)

    @Query("DELETE FROM exam_chapters WHERE id = :id")
    suspend fun deleteExamChapterById(id: String)

    @Query("DELETE FROM exam_chapters WHERE examId = :examId")
    suspend fun deleteChaptersForExam(examId: String)

    @Transaction
    suspend fun replaceExamChapters(userId: String, chapters: List<ExamChapterEntity>) {
        deleteExamChaptersForUser(userId)
        upsertExamChapters(chapters)
    }

    // Knowledge Vault
    @Query("SELECT * FROM vault_notes WHERE userId = :userId ORDER BY pinned DESC, updatedAtMs DESC")
    fun observeVaultNotes(userId: String): Flow<List<VaultNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVaultNote(note: VaultNoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVaultNotes(notes: List<VaultNoteEntity>)

    @Query("DELETE FROM vault_notes WHERE userId = :userId")
    suspend fun deleteVaultNotesForUser(userId: String)

    @Query("DELETE FROM vault_notes WHERE id = :id")
    suspend fun deleteVaultNoteById(id: String)

    @Transaction
    suspend fun replaceVaultNotes(userId: String, notes: List<VaultNoteEntity>) {
        deleteVaultNotesForUser(userId)
        upsertVaultNotes(notes)
    }

    // Daily Activity Records
    @Query("SELECT * FROM daily_activities WHERE userId = :userId ORDER BY dateIso DESC")
    fun observeDailyActivities(userId: String): Flow<List<DailyActivityEntity>>

    @Query("SELECT * FROM daily_activities WHERE id = :id LIMIT 1")
    suspend fun getDailyActivityOnce(id: String): DailyActivityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyActivity(record: DailyActivityEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyActivities(records: List<DailyActivityEntity>)

    @Query("DELETE FROM daily_activities WHERE userId = :userId")
    suspend fun deleteDailyActivitiesForUser(userId: String)

    @Transaction
    suspend fun replaceDailyActivities(userId: String, records: List<DailyActivityEntity>) {
        deleteDailyActivitiesForUser(userId)
        upsertDailyActivities(records)
    }

    // Coach Reflections
    @Query("SELECT * FROM coach_reflections WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeCoachReflections(userId: String): Flow<List<CoachReflectionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCoachReflection(reflection: CoachReflectionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCoachReflections(reflections: List<CoachReflectionEntity>)

    @Query("DELETE FROM coach_reflections WHERE userId = :userId")
    suspend fun deleteCoachReflectionsForUser(userId: String)

    @Transaction
    suspend fun replaceCoachReflections(userId: String, reflections: List<CoachReflectionEntity>) {
        deleteCoachReflectionsForUser(userId)
        upsertCoachReflections(reflections)
    }

    // User Study Settings
    @Query("SELECT * FROM user_settings WHERE userId = :userId LIMIT 1")
    fun observeUserSettings(userId: String): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE userId = :userId LIMIT 1")
    suspend fun getUserSettingsOnce(userId: String): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserSettings(settings: UserSettingsEntity)

    // Idempotent reward guard
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGrantedRewardIfNew(reward: GrantedRewardEntity): Long
}
