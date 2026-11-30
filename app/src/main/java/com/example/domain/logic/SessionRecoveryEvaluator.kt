package com.example.domain.logic

data class InterruptedFocusEvaluation(
    val hasRecoverableSession: Boolean,
    val plannedDurationMinutes: Int,
    val wallElapsedMinutes: Int,
    val activeVerifiedMinutes: Int,
    val remainingSeconds: Long,
    val finishedWhileAway: Boolean
)

object SessionRecoveryEvaluator {

    fun evaluate(
        active: Boolean,
        sessionId: String,
        startTimeMs: Long,
        endTimeMs: Long,
        plannedDurationMinutes: Int,
        activeVerifiedSeconds: Long,
        nowMs: Long
    ): InterruptedFocusEvaluation {
        if (!active || sessionId.isBlank() || startTimeMs <= 0L) {
            return InterruptedFocusEvaluation(
                hasRecoverableSession = false,
                plannedDurationMinutes = plannedDurationMinutes,
                wallElapsedMinutes = 0,
                activeVerifiedMinutes = 0,
                remainingSeconds = 0L,
                finishedWhileAway = false
            )
        }

        val safeWallElapsedMs = (nowMs - startTimeMs).coerceAtLeast(0L)
        val wallElapsedMin = (safeWallElapsedMs / 60_000L).toInt().coerceIn(0, plannedDurationMinutes)
        val activeMin = (activeVerifiedSeconds / 60L).toInt().coerceIn(0, plannedDurationMinutes)
        val remainingSec = ((endTimeMs - nowMs) / 1000L).coerceAtLeast(0L)

        return InterruptedFocusEvaluation(
            hasRecoverableSession = true,
            plannedDurationMinutes = plannedDurationMinutes,
            wallElapsedMinutes = wallElapsedMin,
            activeVerifiedMinutes = activeMin,
            remainingSeconds = remainingSec,
            finishedWhileAway = nowMs >= endTimeMs
        )
    }

    fun calculateFocusCoins(creditedMinutes: Int, strictMode: Boolean): Long {
        if (creditedMinutes <= 0) return 0L
        return (creditedMinutes * 2L) + if (strictMode) 15L else 0L
    }
}
