package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ExamChapter
import com.example.data.model.ExamRecord
import com.example.data.model.RevisionBucket
import com.example.data.model.RevisionItem
import com.example.data.model.StudySession
import com.example.data.model.UserProfile
import com.example.data.repository.StudyRepository
import com.example.domain.logic.DailyScoreReport
import com.example.domain.logic.ExamCountdownPlanner
import com.example.domain.logic.RevisionScheduler
import com.example.domain.logic.StreakSummary
import com.example.ui.components.AdFreePill
import com.example.ui.components.StatMetricCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFocusColors
import com.example.ui.viewmodel.UiState

@Composable
fun HomeScreen(
    profile: UserProfile,
    sessionsState: UiState<List<StudySession>>,
    revisionItems: List<RevisionItem>,
    exams: List<ExamRecord>,
    examChapters: List<ExamChapter>,
    streakSummary: StreakSummary,
    dailyScore: DailyScoreReport,
    isGuest: Boolean,
    onToggleSessionCompleted: (StudySession) -> Unit,
    onNavigateToFocusLock: () -> Unit,
    onNavigateToAiQuiz: () -> Unit,
    onNavigateToTutor: () -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToRevision: () -> Unit,
    onNavigateToExams: () -> Unit,
    onNavigateToVault: () -> Unit,
    onNavigateToProgress: () -> Unit,
    onOpenSignIn: () -> Unit
) {
    val focusColors = LocalFocusColors.current
    val todayIso = StudyRepository.todayIso()
    val allSessions = (sessionsState as? UiState.Success)?.data ?: emptyList()
    val todaySessions = allSessions.filter { it.dateIso == todayIso || !it.completed }.take(4)

    val dueRevisionCount = revisionItems.count { item ->
        val b = RevisionScheduler.categorizeBucket(item, todayIso)
        b == RevisionBucket.DUE_TODAY || b == RevisionBucket.OVERDUE
    }
    val nextExamPair = exams
        .map { ex -> ex to ExamCountdownPlanner.summarizeExam(ex, examChapters.filter { it.examId == ex.id }, todayIso) }
        .filter { !it.first.completed && !it.second.isPastDue }
        .minByOrNull { it.second.daysRemaining }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isGuest) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Guest Preview Mode",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    "Data saved offline. Sign in to sync & claim referral coins.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = onOpenSignIn,
                                modifier = Modifier.testTag("guest_banner_sign_in")
                            ) {
                                Text("Sign In")
                            }
                        }
                    }
                }
            }

            // Hero Greeting Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(24.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_focus),
                        contentDescription = null,
                        modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.65f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AdFreePill()
                            if (profile.hasItem(UserProfile.ITEM_VIP_SHIELD)) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(focusColors.gold.copy(alpha = 0.18f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Shield,
                                        contentDescription = "VIP Scholar",
                                        tint = focusColors.gold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        "VIP Scholar",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = focusColors.gold
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Ready to focus, ${profile.displayName.split(" ").firstOrNull() ?: "Scholar"}?",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Stay distraction-free, quiz your notes with AI, and keep your ${streakSummary.currentStreakDays}-day streak alive.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Daily Study Score + Revision Due Today Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onNavigateToProgress)
                            .testTag("home_daily_score_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(20.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Daily Study Score", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            Text(
                                if (dailyScore.isRestDay) "Rest Day" else "${dailyScore.score}/100",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.headlineSmall,
                                color = if (dailyScore.isRestDay) focusColors.success else MaterialTheme.colorScheme.primary
                            )
                            LinearProgressIndicator(
                                progress = { (dailyScore.score / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50))
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onNavigateToRevision)
                            .testTag("home_revision_due_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(20.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Smart Revision Due", style = MaterialTheme.typography.labelMedium, color = focusColors.gold)
                            Text(
                                "$dueRevisionCount topics",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.headlineSmall,
                                color = if (dueRevisionCount > 0) focusColors.gold else focusColors.success
                            )
                            Text(
                                if (dueRevisionCount > 0) "Tap to revise today" else "All caught up!",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Upcoming Exam Countdown Banner (Feature 3)
            if (nextExamPair != null) {
                val (exam, summary) = nextExamPair
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onNavigateToExams)
                            .testTag("home_exam_countdown_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Exam Countdown • ${exam.name}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Syllabus: ${summary.completedChapters}/${summary.totalChapters} chapters (${summary.completionPercent}%)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    if (summary.daysRemaining == 0L) "Today!" else "${summary.daysRemaining}d left",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Metrics Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatMetricCard(
                            title = "Study Streak",
                            value = "${streakSummary.currentStreakDays}d",
                            icon = Icons.Default.LocalFireDepartment,
                            accentColor = focusColors.gold,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            title = "Focus Time",
                            value = "${profile.totalFocusMinutes}m",
                            icon = Icons.Default.Schedule,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatMetricCard(
                            title = "Avg Quiz Score",
                            value = "${profile.averageQuizAccuracy}%",
                            icon = Icons.Default.TrendingUp,
                            accentColor = focusColors.success,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            title = "Sessions Done",
                            value = "${profile.completedSessionsCount}",
                            icon = Icons.Default.CheckCircle,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Launch Tools
            item {
                Text(
                    text = "Quick Launch & Workspaces",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickLaunchCard(
                            title = "Focus Lock",
                            subtitle = "Block apps",
                            icon = Icons.Default.LockClock,
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = onNavigateToFocusLock,
                            modifier = Modifier.weight(1f).testTag("quick_launch_focus")
                        )
                        QuickLaunchCard(
                            title = "AI Quiz",
                            subtitle = "Snap notes",
                            icon = Icons.Default.AutoAwesome,
                            accent = MaterialTheme.colorScheme.secondary,
                            onClick = onNavigateToAiQuiz,
                            modifier = Modifier.weight(1f).testTag("quick_launch_quiz")
                        )
                        QuickLaunchCard(
                            title = "AI Tutor",
                            subtitle = "Chat & Coach",
                            icon = Icons.Default.Psychology,
                            accent = focusColors.success,
                            onClick = onNavigateToTutor,
                            modifier = Modifier.weight(1f).testTag("quick_launch_tutor")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickLaunchCard(
                            title = "Revision",
                            subtitle = "$dueRevisionCount due",
                            icon = Icons.Default.MenuBook,
                            accent = focusColors.gold,
                            onClick = onNavigateToRevision,
                            modifier = Modifier.weight(1f).testTag("quick_launch_revision")
                        )
                        QuickLaunchCard(
                            title = "Exams",
                            subtitle = "${exams.count { !it.completed }} active",
                            icon = Icons.Default.Event,
                            accent = MaterialTheme.colorScheme.secondary,
                            onClick = onNavigateToExams,
                            modifier = Modifier.weight(1f).testTag("quick_launch_exams")
                        )
                        QuickLaunchCard(
                            title = "Vault",
                            subtitle = "Saved notes",
                            icon = Icons.Default.FolderSpecial,
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = onNavigateToVault,
                            modifier = Modifier.weight(1f).testTag("quick_launch_vault")
                        )
                    }
                }
            }

            // Today's Scheduled Study Sessions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Today's Study Plan",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "View all",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onNavigateToPlanner)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (todaySessions.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onNavigateToPlanner)
                    ) {
                        Column(
                            modifier = Modifier
                                .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(20.dp))
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No sessions scheduled yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap to plan your subjects and chapters in Smart Study Planner.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(todaySessions, key = { it.id }) { session ->
                    HomeSessionPreviewCard(
                        session = session,
                        onToggle = { onToggleSessionCompleted(session) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun QuickLaunchCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusColors = LocalFocusColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(20.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HomeSessionPreviewCard(
    session: StudySession,
    onToggle: () -> Unit
) {
    val focusColors = LocalFocusColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(18.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggle,
                modifier = Modifier.testTag("home_toggle_session_${session.id}")
            ) {
                Icon(
                    imageVector = if (session.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = if (session.completed) "Completed" else "Mark complete",
                    tint = if (session.completed) focusColors.success else MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.subject,
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (session.completed) TextDecoration.LineThrough else TextDecoration.None,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (session.chapter.isNotBlank()) {
                    Text(
                        text = session.chapter,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = "${session.timeLabel} • ${session.durationMinutes}m",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
