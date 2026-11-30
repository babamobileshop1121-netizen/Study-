package com.example.domain.logic

import com.example.data.model.RecallDifficulty
import com.example.data.model.RevisionBucket
import com.example.data.model.RevisionItem
import java.time.LocalDate
import java.time.format.DateTimeParseException

data class RevisionScheduleUpdate(
    val nextStep: Int,
    val nextIntervalDays: Int,
    val nextEaseFactor: Double,
    val nextDueDateIso: String,
    val completedCycle: Boolean = false
)

object RevisionScheduler {

    val DEFAULT_INTERVALS = listOf(1, 3, 7, 14, 30)

    fun calculateNextRevision(
        currentStep: Int,
        currentEase: Double,
        rating: RecallDifficulty,
        intervals: List<Int> = DEFAULT_INTERVALS,
        reviewDateIso: String
    ): RevisionScheduleUpdate {
        val safeIntervals = intervals.filter { it >= 1 }.sorted().ifEmpty { DEFAULT_INTERVALS }
        val reviewDate = parseDateSafe(reviewDateIso) ?: LocalDate.now()

        val (nextStep, nextEase) = when (rating) {
            RecallDifficulty.EASY -> {
                val jump = if (currentStep == 0 && safeIntervals.size > 2) 2 else 1
                (currentStep + jump).coerceAtMost(safeIntervals.lastIndex) to (currentEase + 0.15).coerceAtMost(3.0)
            }
            RecallDifficulty.MEDIUM -> {
                (currentStep + 1).coerceAtMost(safeIntervals.lastIndex) to currentEase.coerceIn(1.3, 3.0)
            }
            RecallDifficulty.DIFFICULT -> {
                0 to (currentEase - 0.30).coerceAtLeast(1.3)
            }
        }

        val baseInterval = safeIntervals[nextStep]
        val scaledDays = when (rating) {
            RecallDifficulty.DIFFICULT -> safeIntervals.first().coerceAtLeast(1)
            RecallDifficulty.EASY -> (baseInterval * (nextEase / 2.5)).toInt().coerceAtLeast(baseInterval)
            RecallDifficulty.MEDIUM -> baseInterval
        }

        val completedCycle = currentStep >= safeIntervals.lastIndex && rating == RecallDifficulty.EASY
        val nextDue = reviewDate.plusDays(scaledDays.toLong())
        return RevisionScheduleUpdate(
            nextStep = nextStep,
            nextIntervalDays = scaledDays,
            nextEaseFactor = nextEase,
            nextDueDateIso = nextDue.toString(),
            completedCycle = completedCycle
        )
    }

    fun categorizeBucket(item: RevisionItem, todayIso: String): RevisionBucket {
        if (item.dismissed) return RevisionBucket.DISMISSED
        if (item.completed) return RevisionBucket.COMPLETED
        val due = parseDateSafe(item.nextDueDateIso) ?: return RevisionBucket.DUE_TODAY
        val today = parseDateSafe(todayIso) ?: LocalDate.now()
        return when {
            due.isBefore(today) -> RevisionBucket.OVERDUE
            due.isEqual(today) -> RevisionBucket.DUE_TODAY
            else -> RevisionBucket.UPCOMING
        }
    }

    fun addDaysIso(dateIso: String, days: Int): String {
        val base = parseDateSafe(dateIso) ?: LocalDate.now()
        return base.plusDays(days.toLong()).toString()
    }

    fun parseDateSafe(dateIso: String): LocalDate? = try {
        LocalDate.parse(dateIso.trim())
    } catch (_: DateTimeParseException) {
        null
    }
}
