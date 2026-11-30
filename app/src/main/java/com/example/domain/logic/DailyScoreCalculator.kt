package com.example.domain.logic

import com.example.data.model.DailyActivityRecord
import com.example.data.model.UserStudySettings
import kotlin.math.roundToInt

data class DailyScoreFactor(
    val name: String,
    val pointsEarned: Int,
    val maxPoints: Int,
    val detail: String
)

data class DailyScoreReport(
    val score: Int,
    val isRestDay: Boolean,
    val factors: List<DailyScoreFactor>,
    val summaryLabel: String,
    val suggestion: String
)

object DailyScoreCalculator {

    fun calculate(
        record: DailyActivityRecord?,
        plannedSessionsToday: Int,
        dueRevisionsToday: Int,
        settings: UserStudySettings
    ): DailyScoreReport {
        val rec = record ?: DailyActivityRecord()
        if (rec.restDay) {
            return DailyScoreReport(
                score = rec.dailyScore.coerceIn(0, 100),
                isRestDay = true,
                factors = emptyList(),
                summaryLabel = "Rest Day Protected",
                suggestion = "Rest is part of consistent learning. Your streak and progress score are protected today."
            )
        }

        // Normalize weights to sum to 100
        val rawSessionW = settings.scoreSessionWeight.coerceAtLeast(0)
        val rawFocusW = settings.scoreFocusWeight.coerceAtLeast(0)
        val rawRevW = settings.scoreRevisionWeight.coerceAtLeast(0)
        val rawQuizW = settings.scoreQuizWeight.coerceAtLeast(0)
        val totalWeight = (rawSessionW + rawFocusW + rawRevW + rawQuizW).coerceAtLeast(1)

        val sessionMax = ((rawSessionW * 100.0) / totalWeight).roundToInt()
        val focusMax = ((rawFocusW * 100.0) / totalWeight).roundToInt()
        val revMax = ((rawRevW * 100.0) / totalWeight).roundToInt()
        val quizMax = (100 - sessionMax - focusMax - revMax).coerceAtLeast(0)

        // Planned sessions: if none were scheduled today, give neutral full credit if student did focus/quiz, else don't over-penalize
        val sessionRatio = when {
            plannedSessionsToday > 0 -> (rec.completedSessions.toDouble() / plannedSessionsToday).coerceIn(0.0, 1.0)
            rec.completedSessions > 0 -> 1.0
            rec.focusMinutes > 0 || rec.quizzesCompleted > 0 -> 0.75
            else -> 0.0
        }
        val sessionPts = (sessionMax * sessionRatio).roundToInt()

        val focusTarget = settings.dailyFocusTargetMinutes.coerceAtLeast(10)
        val focusRatio = (rec.focusMinutes.toDouble() / focusTarget).coerceIn(0.0, 1.0)
        val focusPts = (focusMax * focusRatio).roundToInt()

        val revRatio = when {
            dueRevisionsToday > 0 -> (rec.revisionsCompleted.toDouble() / dueRevisionsToday).coerceIn(0.0, 1.0)
            rec.revisionsCompleted > 0 -> 1.0
            rec.focusMinutes > 0 || rec.completedSessions > 0 -> 0.8
            else -> 0.0
        }
        val revPts = (revMax * revRatio).roundToInt()

        // Quiz practice measures effort (completing a quiz), NEVER academic grade!
        val quizRatio = if (rec.quizzesCompleted >= 1) 1.0 else 0.0
        val quizPts = (quizMax * quizRatio).roundToInt()

        val totalScore = (sessionPts + focusPts + revPts + quizPts).coerceIn(0, 100)

        val factors = listOf(
            DailyScoreFactor(
                name = "Planned Sessions",
                pointsEarned = sessionPts,
                maxPoints = sessionMax,
                detail = if (plannedSessionsToday > 0) "${rec.completedSessions}/$plannedSessionsToday completed" else "${rec.completedSessions} completed"
            ),
            DailyScoreFactor(
                name = "Focus Goal",
                pointsEarned = focusPts,
                maxPoints = focusMax,
                detail = "${rec.focusMinutes}/$focusTarget min focused"
            ),
            DailyScoreFactor(
                name = "Revision Practice",
                pointsEarned = revPts,
                maxPoints = revMax,
                detail = "${rec.revisionsCompleted} topics reviewed"
            ),
            DailyScoreFactor(
                name = "Quiz Effort",
                pointsEarned = quizPts,
                maxPoints = quizMax,
                detail = "${rec.quizzesCompleted} practice quizzes"
            )
        )

        val label = when {
            totalScore >= 85 -> "Deep Momentum"
            totalScore >= 60 -> "Steady Progress"
            totalScore >= 30 -> "Warming Up"
            else -> "Ready to Start"
        }

        val suggestion = when {
            focusPts < focusMax * 0.5 -> "Try one ${focusTarget.coerceAtMost(25)}-minute Focus Lock block to boost your daily momentum."
            plannedSessionsToday > rec.completedSessions -> "Complete your next planned session or mark today as a Rest Day if unavailable."
            dueRevisionsToday > rec.revisionsCompleted -> "Review ${dueRevisionsToday - rec.revisionsCompleted} due topic(s) in Revision Center."
            quizPts == 0 -> "Take a quick 5-question AI practice quiz to reinforce recall."
            else -> "Great consistency today! Keep your target sustainable for tomorrow."
        }

        return DailyScoreReport(
            score = totalScore,
            isRestDay = false,
            factors = factors,
            summaryLabel = label,
            suggestion = suggestion
        )
    }
}
