package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.FocusPreferences
import com.example.data.model.ExamRecord
import com.example.data.model.RevisionBucket
import com.example.data.model.RevisionItem
import com.example.data.model.StudySession
import com.example.data.model.UserStudySettings
import com.example.domain.logic.ExamCountdownPlanner
import com.example.domain.logic.RevisionScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class InAppNotificationItem(
    val id: String,
    val category: NotificationCategory,
    val title: String,
    val message: String,
    val targetRoute: String,
    val priorityLabel: String
)

enum class NotificationCategory(val label: String) {
    SESSIONS("Upcoming Sessions"),
    REVISIONS("Overdue Revisions"),
    EXAMS("Exam Countdowns"),
    PLANNING("Daily Planning")
}

object StudyNotificationScheduler {
    const val CHANNEL_REMINDERS = "study_reminders_channel"
    const val EXTRA_NAV_ROUTE = "extra_nav_route"
    private const val DAILY_ALARM_REQ_CODE = 5101

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_REMINDERS,
                "Study Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Helpful reminders for scheduled study sessions, revisions, and upcoming exams."
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    fun isInQuietHours(settings: UserStudySettings, currentHour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): Boolean {
        val start = settings.quietHoursStartHour.coerceIn(0, 23)
        val end = settings.quietHoursEndHour.coerceIn(0, 23)
        return if (start == end) {
            false
        } else if (start < end) {
            currentHour in start until end
        } else {
            currentHour >= start || currentHour < end
        }
    }

    fun buildActiveFeed(
        todayIso: String,
        sessions: List<StudySession>,
        revisions: List<RevisionItem>,
        exams: List<ExamRecord>,
        settings: UserStudySettings
    ): List<InAppNotificationItem> {
        val items = mutableListOf<InAppNotificationItem>()

        if (settings.notifyRevisions) {
            val overdue = revisions.filter { RevisionScheduler.categorizeBucket(it, todayIso) == RevisionBucket.OVERDUE }
            val dueToday = revisions.filter { RevisionScheduler.categorizeBucket(it, todayIso) == RevisionBucket.DUE_TODAY }
            if (overdue.isNotEmpty()) {
                items.add(
                    InAppNotificationItem(
                        id = "rev_overdue_$todayIso",
                        category = NotificationCategory.REVISIONS,
                        title = "${overdue.size} Overdue Revision${if (overdue.size > 1) "s" else ""}",
                        message = "Top due: ${overdue.first().subject} - ${overdue.first().chapter}. Quick recall preserves memory.",
                        targetRoute = "revision",
                        priorityLabel = "Action Needed"
                    )
                )
            } else if (dueToday.isNotEmpty()) {
                items.add(
                    InAppNotificationItem(
                        id = "rev_due_$todayIso",
                        category = NotificationCategory.REVISIONS,
                        title = "${dueToday.size} Topic${if (dueToday.size > 1) "s" else ""} Ready for Revision Today",
                        message = "Tap to review ${dueToday.first().chapter} in Revision Center.",
                        targetRoute = "revision",
                        priorityLabel = "Due Today"
                    )
                )
            }
        }

        if (settings.notifyExams) {
            val upcomingExam = exams
                .map { it to ExamCountdownPlanner.summarizeExam(it, emptyList(), todayIso) }
                .filter { (exam, summary) -> !exam.completed && exam.remindersEnabled && !summary.isPastDue && summary.daysRemaining in 0..14 }
                .minByOrNull { it.second.daysRemaining }
            if (upcomingExam != null) {
                val (exam, summary) = upcomingExam
                val daysText = if (summary.daysRemaining == 0L) "Today!" else "${summary.daysRemaining} days left"
                items.add(
                    InAppNotificationItem(
                        id = "exam_${exam.id}_$todayIso",
                        category = NotificationCategory.EXAMS,
                        title = "${exam.name} • $daysText",
                        message = "Stay on track with your exam preparation checklist and mock revisions.",
                        targetRoute = "exams",
                        priorityLabel = "Exam Alert"
                    )
                )
            }
        }

        if (settings.notifySessions) {
            val upcomingToday = sessions.filter { !it.completed && it.dateIso == todayIso }
            if (upcomingToday.isNotEmpty()) {
                val first = upcomingToday.first()
                items.add(
                    InAppNotificationItem(
                        id = "sess_${first.id}_$todayIso",
                        category = NotificationCategory.SESSIONS,
                        title = "${upcomingToday.size} Pending Session${if (upcomingToday.size > 1) "s" else ""} Today",
                        message = "Next: ${first.subject} (${first.durationMinutes} min at ${first.timeLabel}).",
                        targetRoute = "planner",
                        priorityLabel = "Scheduled"
                    )
                )
            }
        }

        if (settings.notifyDailyPlanning && sessions.none { it.dateIso == todayIso }) {
            items.add(
                InAppNotificationItem(
                    id = "plan_prompt_$todayIso",
                    category = NotificationCategory.PLANNING,
                    title = "Plan Today's Study Blocks",
                    message = "No study sessions scheduled for today yet. Add a focused block or check your Personal Coach.",
                    targetRoute = "tutor",
                    priorityLabel = "Daily Planning"
                )
            )
        }

        return items
    }

    suspend fun evaluateAndDispatchSystemReminders(
        context: Context,
        todayIso: String,
        sessions: List<StudySession>,
        revisions: List<RevisionItem>,
        exams: List<ExamRecord>,
        settings: UserStudySettings
    ) {
        if (isInQuietHours(settings)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        ensureChannel(context)
        val prefs = FocusPreferences(context.applicationContext)
        val sentKeys = prefs.getNotifiedEventKeys()
        val feed = buildActiveFeed(todayIso, sessions, revisions, exams, settings)

        // Dispatch at most 1 highest-priority unseen notification per trigger to stay helpful and never spam
        val nextToNotify = feed.firstOrNull { !sentKeys.contains(it.id) } ?: return
        prefs.markNotificationSent(nextToNotify.id)
        postNotification(context, nextToNotify)
    }

    fun postNotification(context: Context, item: InAppNotificationItem) {
        ensureChannel(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NAV_ROUTE, item.targetRoute)
        }
        val pi = PendingIntent.getActivity(
            context,
            item.id.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(item.title)
            .setContentText(item.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(item.message))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(item.id.hashCode(), notif)
    }

    fun scheduleDailyReminderAlarm(context: Context, settings: UserStudySettings) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, StudyReminderReceiver::class.java).apply {
            action = StudyReminderReceiver.ACTION_DAILY_CHECK
        }
        val pi = PendingIntent.getBroadcast(
            context,
            DAILY_ALARM_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!settings.notifyDailyPlanning && !settings.notifyRevisions && !settings.notifyExams && !settings.notifySessions) {
            alarmManager.cancel(pi)
            return
        }

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, settings.preferredReminderHour.coerceIn(0, 23))
            set(Calendar.MINUTE, settings.preferredReminderMinute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pi
        )
    }
}

class StudyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_DAILY_CHECK) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appCtx = context.applicationContext
                val db = com.example.data.local.AppDatabase.getInstance(appCtx)
                val dao = db.studyDao()
                val prefs = FocusPreferences(appCtx)
                val lock = prefs.getFocusLockOnce()
                val uid = lock.activeUserId.ifBlank { com.example.data.repository.StudyRepository.GUEST_UID }
                val settings = dao.getUserSettingsOnce(uid)?.toDomain() ?: UserStudySettings(userId = uid)
                if (StudyNotificationScheduler.isInQuietHours(settings)) return@launch

                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                StudyNotificationScheduler.ensureChannel(appCtx)
                val sentKeys = prefs.getNotifiedEventKeys()
                val key = "daily_checkin_$today"
                if (!sentKeys.contains(key)) {
                    prefs.markNotificationSent(key)
                    StudyNotificationScheduler.postNotification(
                        appCtx,
                        InAppNotificationItem(
                            id = key,
                            category = NotificationCategory.PLANNING,
                            title = "FocusStudy AI Daily Study Check-In",
                            message = "Review today's scheduled sessions, spaced revisions, and exam countdowns.",
                            targetRoute = "home",
                            priorityLabel = "Daily"
                        )
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_DAILY_CHECK = "com.example.notifications.DAILY_CHECK"
    }
}
