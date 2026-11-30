package com.example.domain.logic

import com.example.data.model.ChapterImportance
import com.example.data.model.ExamChapter
import com.example.data.model.ExamRecord
import com.example.data.model.RecurrenceType
import com.example.data.model.StudySession
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

enum class ExamTimelineState {
    UPCOMING,
    TODAY,
    PAST,
    COMPLETED
}

data class ExamStatusSummary(
    val exam: ExamRecord,
    val daysRemaining: Long,
    val timelineState: ExamTimelineState,
    val totalChapters: Int,
    val completedChapters: Int,
    val syllabusPercent: Int,
    val prioritizedPendingChapters: List<ExamChapter>
) {
    val isPastDue: Boolean get() = timelineState == ExamTimelineState.PAST
    val completionPercent: Int get() = syllabusPercent
}

object ExamCountdownPlanner {

    fun summarizeExam(
        exam: ExamRecord,
        chapters: List<ExamChapter>,
        todayIso: String
    ): ExamStatusSummary {
        val today = RevisionScheduler.parseDateSafe(todayIso) ?: LocalDate.now()
        val examDate = RevisionScheduler.parseDateSafe(exam.examDateIso) ?: today
        val days = ChronoUnit.DAYS.between(today, examDate)

        val state = when {
            exam.completed -> ExamTimelineState.COMPLETED
            days > 0 -> ExamTimelineState.UPCOMING
            days == 0L -> ExamTimelineState.TODAY
            else -> ExamTimelineState.PAST
        }

        val examChapters = chapters.filter { it.examId == exam.id }
        val completedCount = examChapters.count { it.completed }
        val pct = if (examChapters.isEmpty()) 0 else ((completedCount * 100.0) / examChapters.size).roundToInt().coerceIn(0, 100)

        val pendingSorted = examChapters
            .filter { !it.completed }
            .sortedWith(
                compareByDescending<ExamChapter> { ChapterImportance.fromRaw(it.importance).weight }
                    .thenByDescending { it.difficult }
                    .thenBy { it.subject }
                    .thenBy { it.chapterName }
            )

        return ExamStatusSummary(
            exam = exam,
            daysRemaining = days,
            timelineState = state,
            totalChapters = examChapters.size,
            completedChapters = completedCount,
            syllabusPercent = pct,
            prioritizedPendingChapters = pendingSorted
        )
    }

    fun generatePreparationPlan(
        exam: ExamRecord,
        chapters: List<ExamChapter>,
        userId: String,
        todayIso: String,
        dailyMinutesBudget: Int = 90
    ): List<StudySession> {
        val summary = summarizeExam(exam, chapters, todayIso)
        if (summary.timelineState == ExamTimelineState.COMPLETED || summary.timelineState == ExamTimelineState.PAST) {
            return emptyList()
        }

        val today = RevisionScheduler.parseDateSafe(todayIso) ?: LocalDate.now()
        val horizonDays = summary.daysRemaining.coerceIn(1L, 14L).toInt()
        val pending = summary.prioritizedPendingChapters
        val generated = mutableListOf<StudySession>()
        val perSessionMin = dailyMinutesBudget.coerceIn(30, 180).toLong()

        var chapterIdx = 0
        for (dayOffset in 0 until horizonDays) {
            val targetDate = today.plusDays(dayOffset.toLong()).toString()
            val isMockDay = horizonDays >= 4 && ((dayOffset + 1) % 4 == 0 || dayOffset == horizonDays - 1)
            val isRevisionDay = !isMockDay && (dayOffset % 3 == 2)

            when {
                isMockDay -> {
                    generated.add(
                        StudySession(
                            userId = userId,
                            subject = exam.subjects.firstOrNull() ?: exam.name,
                            chapter = "${exam.name} • Mock Test & Error Review",
                            dateIso = targetDate,
                            timeLabel = "17:00",
                            durationMinutes = perSessionMin,
                            notes = "Timed mock test followed by mistake analysis.",
                            recurrence = RecurrenceType.NONE.name,
                            completed = false,
                            examId = exam.id
                        )
                    )
                }
                isRevisionDay -> {
                    val difficultFocus = pending.firstOrNull { it.difficult }
                    generated.add(
                        StudySession(
                            userId = userId,
                            subject = difficultFocus?.subject ?: (exam.subjects.firstOrNull() ?: exam.name),
                            chapter = difficultFocus?.let { "Revision: ${it.chapterName}" } ?: "${exam.name} • Cumulative Revision",
                            dateIso = targetDate,
                            timeLabel = "17:00",
                            durationMinutes = (perSessionMin * 0.75).toLong().coerceAtLeast(25L),
                            notes = "Active recall & formula revision reserved before exam.",
                            recurrence = RecurrenceType.NONE.name,
                            completed = false,
                            examId = exam.id
                        )
                    )
                }
                pending.isNotEmpty() -> {
                    val ch = pending[chapterIdx % pending.size]
                    chapterIdx++
                    val extra = if (ch.difficult) " (Difficult chapter — extra practice)" else ""
                    generated.add(
                        StudySession(
                            userId = userId,
                            subject = ch.subject,
                            chapter = ch.chapterName,
                            dateIso = targetDate,
                            timeLabel = "17:00",
                            durationMinutes = if (ch.difficult) (perSessionMin + 15L).coerceAtMost(180L) else perSessionMin,
                            notes = "Priority ${ChapterImportance.fromRaw(ch.importance).label}$extra • ${exam.name}",
                            recurrence = RecurrenceType.NONE.name,
                            completed = false,
                            examId = exam.id
                        )
                    )
                }
            }
        }
        return generated
    }

    /**
     * Reschedules missed (incomplete past) sessions forward starting from today without modifying or deleting completed sessions.
     */
    fun rescheduleMissedSessions(
        sessions: List<StudySession>,
        todayIso: String
    ): List<StudySession> {
        val today = RevisionScheduler.parseDateSafe(todayIso) ?: LocalDate.now()
        val missed = sessions.filter { s ->
            !s.completed && (RevisionScheduler.parseDateSafe(s.dateIso)?.isBefore(today) == true)
        }.sortedBy { it.dateIso }

        return missed.mapIndexed { idx, session ->
            // Spread missed sessions over the next few days (max 2 per day) to stay realistic
            val offsetDays = (idx / 2).toLong()
            val newDate = today.plusDays(offsetDays).toString()
            session.copy(dateIso = newDate)
        }
    }
}
