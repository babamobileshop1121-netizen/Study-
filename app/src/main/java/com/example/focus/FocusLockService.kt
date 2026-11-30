package com.example.focus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.FocusPreferences
import com.example.data.repository.StudyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

class FocusLockService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickerJob: Job? = null
    private lateinit var preferences: FocusPreferences
    private var lastOverlayTriggerMs = 0L

    override fun onCreate() {
        super.onCreate()
        preferences = FocusPreferences(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_EMERGENCY_STOP -> {
                tickerJob?.cancel()
                serviceScope.launch {
                    preferences.clearFocusSession()
                    FocusLockStateHolder.update {
                        it.copy(active = false, remainingSeconds = 0L)
                    }
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_RESUME_RECOVERED -> {
                startForeground(NOTIFICATION_ID, buildNotification("Resuming Focus Lock", "Restoring your verified study timer..."))
                launchSessionLoop(
                    durationMinArg = -1,
                    subjectArg = null,
                    strictArg = false,
                    userIdArg = StudyRepository.GUEST_UID,
                    blockedArg = null,
                    recomputeEndFromVerified = true
                )
            }
            else -> {
                val durationMin = intent?.getIntExtra(EXTRA_DURATION_MIN, -1) ?: -1
                val subject = intent?.getStringExtra(EXTRA_SUBJECT)
                val strict = intent?.getBooleanExtra(EXTRA_STRICT_MODE, false) ?: false
                val userId = intent?.getStringExtra(EXTRA_USER_ID) ?: StudyRepository.GUEST_UID
                val blocked = intent?.getStringArrayListExtra(EXTRA_BLOCKED_PACKAGES)?.toSet()

                startForeground(NOTIFICATION_ID, buildNotification("Focus Lock Active", "Preparing study shield..."))
                launchSessionLoop(durationMin, subject, strict, userId, blocked, recomputeEndFromVerified = false)
            }
        }
        return START_STICKY
    }

    private fun launchSessionLoop(
        durationMinArg: Int,
        subjectArg: String?,
        strictArg: Boolean,
        userIdArg: String,
        blockedArg: Set<String>?,
        recomputeEndFromVerified: Boolean
    ) {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            val existing = preferences.getFocusLockOnce()
            val now = System.currentTimeMillis()
            val sessionId: String
            var endTimeMs: Long
            val durationMin: Int
            val subject: String
            val strictMode: Boolean
            val blockedPackages: Set<String>
            val activeUserId: String
            var activeVerifiedSeconds: Long

            if (durationMinArg > 0) {
                sessionId = UUID.randomUUID().toString()
                durationMin = durationMinArg
                endTimeMs = now + durationMin * 60_000L
                subject = subjectArg ?: "Deep Study"
                strictMode = strictArg
                blockedPackages = blockedArg ?: existing.blockedPackages
                activeUserId = userIdArg
                activeVerifiedSeconds = 0L
                preferences.startFocusSession(
                    sessionId = sessionId,
                    startTimeMs = now,
                    endTimeMs = endTimeMs,
                    durationMinutes = durationMin,
                    subject = subject,
                    strictMode = strictMode,
                    blockedPackages = blockedPackages,
                    userId = activeUserId
                )
            } else if (existing.active && (existing.endTimeMs > now || recomputeEndFromVerified)) {
                sessionId = existing.sessionId.ifBlank { UUID.randomUUID().toString() }
                durationMin = existing.durationMinutes
                subject = existing.subject
                strictMode = existing.strictMode
                blockedPackages = existing.blockedPackages
                activeUserId = existing.activeUserId
                activeVerifiedSeconds = existing.activeVerifiedSeconds
                val remainingActiveSec = ((durationMin * 60L) - activeVerifiedSeconds).coerceAtLeast(30L)
                endTimeMs = if (recomputeEndFromVerified) {
                    val recomputed = now + remainingActiveSec * 1000L
                    preferences.updateActiveHeartbeat(activeVerifiedSeconds, now, recomputed)
                    recomputed
                } else {
                    existing.endTimeMs
                }
            } else {
                // Keep active state if not explicitly cleared so user gets Recovery prompt if interrupted
                FocusLockStateHolder.update { it.copy(active = false, remainingSeconds = 0L) }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@launch
            }

            val totalSeconds = durationMin * 60L
            var heartbeatTick = 0
            while (isActive) {
                val loopNow = System.currentTimeMillis()
                val remainingMs = endTimeMs - loopNow
                if (remainingMs <= 0L) {
                    onSessionCompletedNaturally(sessionId, activeUserId, subject, durationMin, strictMode)
                    break
                }

                val remainingSec = (remainingMs / 1000L).coerceAtLeast(1L)
                FocusLockStateHolder.update {
                    it.copy(
                        active = true,
                        remainingSeconds = remainingSec,
                        totalSeconds = totalSeconds,
                        subject = subject,
                        strictMode = strictMode,
                        blockedPackages = blockedPackages
                    )
                }

                val mm = remainingSec / 60L
                val ss = remainingSec % 60L
                val timeFormatted = "%02d:%02d".format(mm, ss)
                updateNotification("$subject • $timeFormatted remaining", "Focus Shield is blocking distractions")

                checkForegroundAppAndBlock(blockedPackages, subject, remainingSec, strictMode)
                delay(1000L)
                activeVerifiedSeconds = (activeVerifiedSeconds + 1L).coerceAtMost(totalSeconds)
                heartbeatTick++
                if (heartbeatTick % 5 == 0) {
                    preferences.updateActiveHeartbeat(activeVerifiedSeconds, System.currentTimeMillis())
                }
            }
        }
    }

    private fun checkForegroundAppAndBlock(
        blockedPackages: Set<String>,
        subject: String,
        remainingSec: Long,
        strictMode: Boolean
    ) {
        if (blockedPackages.isEmpty()) return
        val now = System.currentTimeMillis()
        if (now - lastOverlayTriggerMs < 2200L) return

        val fgPkg = FocusPermissionHelper.getForegroundAppPackage(this) ?: return
        if (fgPkg != packageName && blockedPackages.contains(fgPkg)) {
            lastOverlayTriggerMs = now
            val blockerIntent = Intent(this, FocusBlockerActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                putExtra(FocusBlockerActivity.EXTRA_BLOCKED_PACKAGE, fgPkg)
                putExtra(FocusBlockerActivity.EXTRA_SUBJECT, subject)
                putExtra(FocusBlockerActivity.EXTRA_REMAINING_SEC, remainingSec)
                putExtra(FocusBlockerActivity.EXTRA_STRICT_MODE, strictMode)
            }
            startActivity(blockerIntent)
        }
    }

    private suspend fun onSessionCompletedNaturally(
        sessionId: String,
        userId: String,
        subject: String,
        durationMinutes: Int,
        strictMode: Boolean
    ) {
        preferences.clearFocusSession()
        val isGuest = userId == StudyRepository.GUEST_UID
        val repo = StudyRepository.create(applicationContext)
        val coinsResult = repo.recordFocusCompletion(
            sessionId = sessionId,
            userId = userId,
            isGuest = isGuest,
            subject = subject,
            durationMinutes = durationMinutes,
            strictMode = strictMode
        )
        val earned = coinsResult.getOrElse { (durationMinutes * 2L) + if (strictMode) 15L else 0L }
        FocusLockStateHolder.update {
            it.copy(
                active = false,
                remainingSeconds = 0L,
                lastCompletedCoins = earned
            )
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(
            COMPLETION_NOTIFICATION_ID,
            buildNotification("Focus Session Complete!", "You earned +$earned Focus Coins for $subject.")
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.focus_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.focus_channel_description)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(title: String, text: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(title, text))
    }

    private fun buildNotification(title: String, content: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        tickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "focus_lock_channel"
        private const val NOTIFICATION_ID = 2041
        private const val COMPLETION_NOTIFICATION_ID = 2042

        const val ACTION_START = "com.example.focus.START"
        const val ACTION_RESUME_RECOVERED = "com.example.focus.RESUME_RECOVERED"
        const val ACTION_EMERGENCY_STOP = "com.example.focus.EMERGENCY_STOP"
        const val EXTRA_DURATION_MIN = "extra_duration_min"
        const val EXTRA_SUBJECT = "extra_subject"
        const val EXTRA_STRICT_MODE = "extra_strict_mode"
        const val EXTRA_USER_ID = "extra_user_id"
        const val EXTRA_BLOCKED_PACKAGES = "extra_blocked_packages"

        fun startIntent(
            context: Context,
            durationMinutes: Int,
            subject: String,
            strictMode: Boolean,
            userId: String,
            blockedPackages: Set<String>
        ): Intent = Intent(context, FocusLockService::class.java).apply {
            action = ACTION_START
            putExtra(EXTRA_DURATION_MIN, durationMinutes)
            putExtra(EXTRA_SUBJECT, subject)
            putExtra(EXTRA_STRICT_MODE, strictMode)
            putExtra(EXTRA_USER_ID, userId)
            putStringArrayListExtra(EXTRA_BLOCKED_PACKAGES, ArrayList(blockedPackages))
        }

        fun restoreIntent(context: Context): Intent = Intent(context, FocusLockService::class.java).apply {
            action = ACTION_START
        }

        fun resumeRecoveredIntent(context: Context): Intent = Intent(context, FocusLockService::class.java).apply {
            action = ACTION_RESUME_RECOVERED
        }

        fun emergencyStopIntent(context: Context): Intent = Intent(context, FocusLockService::class.java).apply {
            action = ACTION_EMERGENCY_STOP
        }
    }
}
