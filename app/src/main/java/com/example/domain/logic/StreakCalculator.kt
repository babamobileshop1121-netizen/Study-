package com.example.domain.logic

import com.example.data.model.DailyActivityRecord
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class ActivityHeatLevel {
    NONE,
    LIGHT,
    HIGH
}

data class StreakSummary(
    val currentStreak: Int,
    val longestStreak: Int,
    val activeToday: Boolean,
    val canUseRecovery: Boolean,
    val recoverableDateIso: String?,
    val recoveryCooldownDaysRemaining: Int
) {
    val currentStreakDays: Int get() = currentStreak
    val longestStreakDays: Int get() = longestStreak
    val canRecoverStreak: Boolean get() = canUseRecovery
    val recoveryEligibleDateIso: String? get() = recoverableDateIso
}

object StreakCalculator {

    const val RECOVERY_COOLDOWN_DAYS = 14

    fun heatLevelFor(record: DailyActivityRecord?, dailyFocusTargetMinutes: Int): ActivityHeatLevel {
        if (record == null) return ActivityHeatLevel.NONE
        val target = dailyFocusTargetMinutes.coerceAtLeast(10)
        val hasAnyActivity = record.focusMinutes > 0 ||
            record.completedSessions > 0 ||
            record.quizzesCompleted > 0 ||
            record.revisionsCompleted > 0 ||
            record.streakRecovered
        if (!hasAnyActivity) return ActivityHeatLevel.NONE

        return if (record.focusMinutes >= target ||
            (record.focusMinutes >= target / 2 && (record.completedSessions >= 1 || record.quizzesCompleted >= 1))
        ) {
            ActivityHeatLevel.HIGH
        } else {
            ActivityHeatLevel.LIGHT
        }
    }

    fun isDayQualifyingForStreak(record: DailyActivityRecord?, dailyFocusTargetMinutes: Int): Boolean {
        if (record == null) return false
        if (record.streakRecovered || record.restDay) return true
        val minFocus = (dailyFocusTargetMinutes * 0.4).toInt().coerceAtLeast(10)
        return record.focusMinutes >= minFocus ||
            record.completedSessions >= 1 ||
            record.quizzesCompleted >= 1 ||
            record.revisionsCompleted >= 1
    }

    fun computeStreakSummary(
        records: List<DailyActivityRecord>,
        todayIso: String,
        dailyFocusTargetMinutes: Int,
        lastRecoveryDateIso: String?
    ): StreakSummary {
        val today = RevisionScheduler.parseDateSafe(todayIso) ?: LocalDate.now()
        val byDate = records.mapNotNull { rec ->
            val d = RevisionScheduler.parseDateSafe(rec.dateIso) ?: return@mapNotNull null
            d to rec
        }.toMap()

        val activeToday = isDayQualifyingForStreak(byDate[today], dailyFocusTargetMinutes)

        // Current streak counts backwards from today if active today, else from yesterday
        var cursor = if (activeToday) today else today.minusDays(1)
        var currentStreak = 0
        while (isDayQualifyingForStreak(byDate[cursor], dailyFocusTargetMinutes)) {
            currentStreak++
            cursor = cursor.minusDays(1)
        }

        // Longest streak across all recorded days
        val sortedDates = byDate.keys.sorted()
        var longest = currentStreak
        var run = 0
        var prevDate: LocalDate? = null
        for (d in sortedDates) {
            if (isDayQualifyingForStreak(byDate[d], dailyFocusTargetMinutes)) {
                run = if (prevDate != null && ChronoUnit.DAYS.between(prevDate, d) == 1L) run + 1 else 1
                if (run > longest) longest = run
                prevDate = d
            } else {
                run = 0
                prevDate = null
            }
        }

        // Streak recovery check: allowed if yesterday was missed, the day before yesterday WAS active,
        // and no recovery was used in the last 14 days.
        val yesterday = today.minusDays(1)
        val dayBefore = today.minusDays(2)
        val yesterdayMissed = !isDayQualifyingForStreak(byDate[yesterday], dailyFocusTargetMinutes)
        val priorStreakExists = isDayQualifyingForStreak(byDate[dayBefore], dailyFocusTargetMinutes)

        val lastRecoveryDate = lastRecoveryDateIso?.let { RevisionScheduler.parseDateSafe(it) }
        val daysSinceLastRecovery = if (lastRecoveryDate != null) {
            ChronoUnit.DAYS.between(lastRecoveryDate, today).toInt().coerceAtLeast(0)
        } else RECOVERY_COOLDOWN_DAYS

        val cooldownRemaining = (RECOVERY_COOLDOWN_DAYS - daysSinceLastRecovery).coerceAtLeast(0)
        val canRecover = yesterdayMissed && priorStreakExists && cooldownRemaining == 0

        return StreakSummary(
            currentStreak = currentStreak,
            longestStreak = longest,
            activeToday = activeToday,
            canUseRecovery = canRecover,
            recoverableDateIso = if (canRecover) yesterday.toString() else null,
            recoveryCooldownDaysRemaining = cooldownRemaining
        )
    }

    fun generateCalendarDates(todayIso: String, daysCount: Int = 35): List<String> {
        val today = RevisionScheduler.parseDateSafe(todayIso) ?: LocalDate.now()
        return (daysCount - 1 downTo 0).map { offset ->
            today.minusDays(offset.toLong()).toString()
        }
    }
}
