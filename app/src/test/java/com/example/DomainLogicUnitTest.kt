package com.example

import com.example.data.model.ChapterImportance
import com.example.data.model.ChapterMasteryStat
import com.example.data.model.DailyActivityRecord
import com.example.data.model.ExamChapter
import com.example.data.model.ExamRecord
import com.example.data.model.MasteryCategory
import com.example.data.model.RecallDifficulty
import com.example.data.model.RevisionBucket
import com.example.data.model.RevisionItem
import com.example.data.model.StudySession
import com.example.data.model.UserStudySettings
import com.example.domain.logic.ActivityHeatLevel
import com.example.domain.logic.DailyScoreCalculator
import com.example.domain.logic.ExamCountdownPlanner
import com.example.domain.logic.ExamTimelineState
import com.example.domain.logic.RevisionScheduler
import com.example.domain.logic.SessionRecoveryEvaluator
import com.example.domain.logic.StreakCalculator
import com.example.domain.logic.WeakChapterAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainLogicUnitTest {

    @Test
    fun revisionScheduler_adjustsIntervalsByRecallRating() {
        val reviewDate = "2026-11-30"
        val intervals = listOf(1, 3, 7, 14, 30)

        // EASY jumps faster from step 0 -> step 2 (7 days) with higher ease
        val easyUpdate = RevisionScheduler.calculateNextRevision(
            currentStep = 0,
            currentEase = 2.5,
            rating = RecallDifficulty.EASY,
            intervals = intervals,
            reviewDateIso = reviewDate
        )
        assertEquals(2, easyUpdate.nextStep)
        assertTrue(easyUpdate.nextIntervalDays >= 7)
        assertTrue(easyUpdate.nextEaseFactor > 2.5)

        // DIFFICULT resets step to 0 and reduces easeFactor
        val hardUpdate = RevisionScheduler.calculateNextRevision(
            currentStep = 3,
            currentEase = 2.4,
            rating = RecallDifficulty.DIFFICULT,
            intervals = intervals,
            reviewDateIso = reviewDate
        )
        assertEquals(0, hardUpdate.nextStep)
        assertEquals(1, hardUpdate.nextIntervalDays)
        assertTrue(hardUpdate.nextEaseFactor < 2.4)
        assertEquals("2026-12-01", hardUpdate.nextDueDateIso)
    }

    @Test
    fun revisionScheduler_categorizesBucketsAccurately() {
        val today = "2026-11-30"
        val overdue = RevisionItem(id = "1", nextDueDateIso = "2026-11-28")
        val dueToday = RevisionItem(id = "2", nextDueDateIso = "2026-11-30")
        val upcoming = RevisionItem(id = "3", nextDueDateIso = "2026-12-03")
        val completed = RevisionItem(id = "4", nextDueDateIso = "2026-11-29", completed = true)
        val dismissed = RevisionItem(id = "5", nextDueDateIso = "2026-11-29", dismissed = true)

        assertEquals(RevisionBucket.OVERDUE, RevisionScheduler.categorizeBucket(overdue, today))
        assertEquals(RevisionBucket.DUE_TODAY, RevisionScheduler.categorizeBucket(dueToday, today))
        assertEquals(RevisionBucket.UPCOMING, RevisionScheduler.categorizeBucket(upcoming, today))
        assertEquals(RevisionBucket.COMPLETED, RevisionScheduler.categorizeBucket(completed, today))
        assertEquals(RevisionBucket.DISMISSED, RevisionScheduler.categorizeBucket(dismissed, today))
    }

    @Test
    fun weakChapterAnalyzer_neverMarksWeakWithInsufficientData() {
        val sparse = ChapterMasteryStat(
            id = "math_limits",
            subject = "Math",
            chapter = "Limits",
            totalQuestions = 2,
            correctAnswers = 0,
            quizAttempts = 1
        )
        val sparseReport = WeakChapterAnalyzer.evaluateChapter(sparse)
        assertEquals(MasteryCategory.NOT_ENOUGH_DATA, sparseReport.category)

        val weak = ChapterMasteryStat(
            id = "physics_optics",
            subject = "Physics",
            chapter = "Optics",
            totalQuestions = 10,
            correctAnswers = 4,
            quizAttempts = 2,
            revisionDifficultCount = 2
        )
        val weakReport = WeakChapterAnalyzer.evaluateChapter(weak)
        assertEquals(MasteryCategory.NEEDS_PRACTICE, weakReport.category)
        assertTrue((weakReport.masteryPercent ?: 100) < 60)

        val strong = ChapterMasteryStat(
            id = "chem_bonding",
            subject = "Chemistry",
            chapter = "Chemical Bonding",
            totalQuestions = 10,
            correctAnswers = 9,
            quizAttempts = 2,
            revisionEasyCount = 2
        )
        val strongReport = WeakChapterAnalyzer.evaluateChapter(strong)
        assertEquals(MasteryCategory.STRONG, strongReport.category)
        assertTrue((strongReport.masteryPercent ?: 0) >= 80)
    }

    @Test
    fun streakCalculator_computesHeatmapRecoveryAndCooldown() {
        val today = "2026-11-30"
        val records = listOf(
            DailyActivityRecord(dateIso = "2026-11-28", focusMinutes = 50, completedSessions = 1),
            // 2026-11-29 missed (yesterday)
            DailyActivityRecord(dateIso = "2026-11-30", focusMinutes = 25, quizzesCompleted = 1)
        )

        val noCooldownSummary = StreakCalculator.computeStreakSummary(
            records = records,
            todayIso = today,
            dailyFocusTargetMinutes = 45,
            lastRecoveryDateIso = null
        )
        assertEquals(1, noCooldownSummary.currentStreak)
        assertTrue(noCooldownSummary.canUseRecovery)
        assertEquals("2026-11-29", noCooldownSummary.recoverableDateIso)

        val recentCooldownSummary = StreakCalculator.computeStreakSummary(
            records = records,
            todayIso = today,
            dailyFocusTargetMinutes = 45,
            lastRecoveryDateIso = "2026-11-25"
        )
        assertFalse(recentCooldownSummary.canUseRecovery)
        assertEquals(9, recentCooldownSummary.recoveryCooldownDaysRemaining)

        assertEquals(
            ActivityHeatLevel.HIGH,
            StreakCalculator.heatLevelFor(records.first(), 45)
        )
        assertEquals(
            ActivityHeatLevel.LIGHT,
            StreakCalculator.heatLevelFor(DailyActivityRecord(dateIso = "2026-11-30", focusMinutes = 15), 45)
        )
        assertEquals(ActivityHeatLevel.NONE, StreakCalculator.heatLevelFor(null, 45))
    }

    @Test
    fun examCountdownPlanner_handlesPastCompletedPriorityAndMissedReschedule() {
        val today = "2026-11-30"
        val upcomingExam = ExamRecord(
            id = "ex1",
            name = "Physics Midterm",
            examDateIso = "2026-12-06",
            subjectsCsv = "Physics"
        )
        val pastExam = ExamRecord(
            id = "ex2",
            name = "Old Quiz",
            examDateIso = "2026-11-20",
            completed = false
        )
        val chapters = listOf(
            ExamChapter(id = "c1", examId = "ex1", subject = "Physics", chapterName = "Kinematics", importance = ChapterImportance.LOW.name, completed = false),
            ExamChapter(id = "c2", examId = "ex1", subject = "Physics", chapterName = "Electromagnetism", importance = ChapterImportance.HIGH.name, difficult = true, completed = false),
            ExamChapter(id = "c3", examId = "ex1", subject = "Physics", chapterName = "Units", importance = ChapterImportance.MEDIUM.name, completed = true)
        )

        val summary = ExamCountdownPlanner.summarizeExam(upcomingExam, chapters, today)
        assertEquals(ExamTimelineState.UPCOMING, summary.timelineState)
        assertEquals(6L, summary.daysRemaining)
        assertEquals(33, summary.syllabusPercent)
        assertEquals("Electromagnetism", summary.prioritizedPendingChapters.first().chapterName)

        val pastSummary = ExamCountdownPlanner.summarizeExam(pastExam, emptyList(), today)
        assertEquals(ExamTimelineState.PAST, pastSummary.timelineState)

        val plan = ExamCountdownPlanner.generatePreparationPlan(
            exam = upcomingExam,
            chapters = chapters,
            userId = "u1",
            todayIso = today
        )
        assertTrue(plan.isNotEmpty())
        assertTrue(plan.any { it.chapter.contains("Mock Test") })
        assertTrue(plan.any { it.chapter.contains("Revision") })

        val sessions = listOf(
            StudySession(id = "s_done", dateIso = "2026-11-28", completed = true),
            StudySession(id = "s_missed1", dateIso = "2026-11-28", completed = false),
            StudySession(id = "s_missed2", dateIso = "2026-11-29", completed = false)
        )
        val rescheduled = ExamCountdownPlanner.rescheduleMissedSessions(sessions, today)
        assertEquals(2, rescheduled.size)
        assertTrue(rescheduled.none { it.id == "s_done" })
        assertTrue(rescheduled.all { it.dateIso >= today })
    }

    @Test
    fun dailyScoreCalculator_andSessionRecoveryEvaluator_computeAccurately() {
        val settings = UserStudySettings(dailyFocusTargetMinutes = 50)
        val activity = DailyActivityRecord(
            dateIso = "2026-11-30",
            focusMinutes = 50,
            completedSessions = 2,
            quizzesCompleted = 1,
            revisionsCompleted = 1
        )
        val report = DailyScoreCalculator.calculate(
            record = activity,
            plannedSessionsToday = 2,
            dueRevisionsToday = 1,
            settings = settings
        )
        assertEquals(100, report.score)
        assertFalse(report.isRestDay)

        val restReport = DailyScoreCalculator.calculate(
            record = activity.copy(restDay = true, dailyScore = 72),
            plannedSessionsToday = 2,
            dueRevisionsToday = 1,
            settings = settings
        )
        assertTrue(restReport.isRestDay)
        assertEquals(72, restReport.score)

        // Session recovery distinguishes wall elapsed time from verified active heartbeat seconds
        val eval = SessionRecoveryEvaluator.evaluate(
            active = true,
            sessionId = "sess-uuid",
            startTimeMs = 1_000_000L,
            endTimeMs = 2_800_000L, // +30 min
            plannedDurationMinutes = 30,
            activeVerifiedSeconds = 720L, // 12 min verified active
            nowMs = 1_900_000L // +15 min wall elapsed
        )
        assertTrue(eval.hasRecoverableSession)
        assertEquals(15, eval.wallElapsedMinutes)
        assertEquals(12, eval.activeVerifiedMinutes)
        assertFalse(eval.finishedWhileAway)
        assertEquals(39L, SessionRecoveryEvaluator.calculateFocusCoins(12, strictMode = true))

        val inactive = SessionRecoveryEvaluator.evaluate(
            active = false,
            sessionId = "",
            startTimeMs = 0L,
            endTimeMs = 0L,
            plannedDurationMinutes = 25,
            activeVerifiedSeconds = 0L,
            nowMs = 100_000L
        )
        assertFalse(inactive.hasRecoverableSession)
        assertNull(if (inactive.hasRecoverableSession) "yes" else null)
    }
}
