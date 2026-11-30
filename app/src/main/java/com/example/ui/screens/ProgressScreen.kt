package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyActivityRecord
import com.example.data.model.FocusLog
import com.example.data.model.QuizHistoryItem
import com.example.data.model.UserProfile
import com.example.data.model.UserStudySettings
import com.example.domain.logic.ChapterMasteryEvaluation
import com.example.domain.logic.DailyScoreReport
import com.example.domain.logic.StreakSummary
import com.example.domain.logic.SubjectMasterySummary
import com.example.ui.components.ConsistencyCalendarCard
import com.example.ui.components.DailyScoreSectionCard
import com.example.ui.components.StatMetricCard
import com.example.ui.components.WeakChapterDetectorSection
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFocusColors

@Composable
fun ProgressScreen(
    profile: UserProfile,
    focusLogs: List<FocusLog>,
    quizHistory: List<QuizHistoryItem>,
    dailyActivities: List<DailyActivityRecord>,
    streakSummary: StreakSummary,
    dailyScoreReport: DailyScoreReport,
    settings: UserStudySettings,
    subjectMasteries: List<SubjectMasterySummary>,
    weakEvaluations: List<ChapterMasteryEvaluation>,
    weakAnalyses: Map<String, String>,
    analyzingChapterId: String?,
    onOpenRewardShop: () -> Unit,
    onOpenReferralDialog: () -> Unit,
    onOpenRevisionCenter: () -> Unit,
    onOpenExamMode: () -> Unit,
    onOpenKnowledgeVault: () -> Unit,
    onToggleRestDay: () -> Unit,
    onUpdateScoreWeights: (Int, Int, Int, Int) -> Unit,
    onUpdateDailyTarget: (Int) -> Unit,
    onClaimStreakRecovery: () -> Unit,
    onAnalyzeWeakChapter: (ChapterMasteryEvaluation) -> Unit,
    onStartTargetedQuiz: (subject: String, chapter: String) -> Unit,
    onStartRevisionForTopic: (subject: String, chapter: String) -> Unit
) {
    val focusColors = LocalFocusColors.current

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Gamification Actions Row (Reward Shop + Referral)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenRewardShop,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("open_reward_shop_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reward Shop")
                    }
                    OutlinedButton(
                        onClick = onOpenReferralDialog,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("open_referral_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Refer (+100)")
                    }
                }
            }

            // Workspaces Shortcut Row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onOpenRevisionCenter) {
                        Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Revision Center")
                    }
                    OutlinedButton(onClick = onOpenExamMode) {
                        Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Exam Mode")
                    }
                    OutlinedButton(onClick = onOpenKnowledgeVault) {
                        Icon(Icons.Default.FolderSpecial, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Knowledge Vault")
                    }
                }
            }

            // Personalized Daily Study Score (Feature 8)
            item {
                DailyScoreSectionCard(
                    scoreReport = dailyScoreReport,
                    settings = settings,
                    onToggleRestDay = onToggleRestDay,
                    onUpdateWeights = onUpdateScoreWeights
                )
            }

            // 35-Day Consistency Calendar & Streak Recovery (Feature 5)
            item {
                ConsistencyCalendarCard(
                    dailyActivities = dailyActivities,
                    streakSummary = streakSummary,
                    settings = settings,
                    onUpdateDailyTarget = onUpdateDailyTarget,
                    onClaimRecovery = onClaimStreakRecovery
                )
            }

            // Stats Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatMetricCard(
                            title = "Study Streak",
                            value = "${streakSummary.currentStreakDays} Days",
                            icon = Icons.Default.LocalFireDepartment,
                            accentColor = focusColors.gold,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            title = "Total Focus",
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
                            title = "Completed",
                            value = "${profile.completedSessionsCount}",
                            icon = Icons.Default.CheckCircle,
                            accentColor = focusColors.success,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            title = "Quiz Accuracy",
                            value = "${profile.averageQuizAccuracy}%",
                            icon = Icons.Default.TrendingUp,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Weak Chapter Detector Section (Feature 2)
            item {
                WeakChapterDetectorSection(
                    subjectSummaries = subjectMasteries,
                    evaluations = weakEvaluations,
                    analyses = weakAnalyses,
                    analyzingId = analyzingChapterId,
                    onRequestAiAnalysis = onAnalyzeWeakChapter,
                    onStartTargetedQuiz = onStartTargetedQuiz,
                    onStartRevision = onStartRevisionForTopic
                )
            }

            // Quiz Accuracy Bar Chart
            item {
                val recentQuizzes = quizHistory.take(7).reversed()
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(22.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Quiz Accuracy Trend", style = MaterialTheme.typography.titleLarge)
                        if (recentQuizzes.isEmpty()) {
                            Text(
                                "Complete an AI Quiz to visualize your accuracy trend.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val primaryCol = MaterialTheme.colorScheme.primary
                            val secondaryCol = MaterialTheme.colorScheme.secondary
                            val trackCol = MaterialTheme.colorScheme.surfaceVariant
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                            ) {
                                val count = recentQuizzes.size
                                val slotW = size.width / count.coerceAtLeast(1)
                                val barW = (slotW * 0.52f).coerceAtMost(42.dp.toPx())
                                recentQuizzes.forEachIndexed { idx, item ->
                                    val x = idx * slotW + (slotW - barW) / 2f
                                    drawRoundRect(
                                        color = trackCol,
                                        topLeft = Offset(x, 0f),
                                        size = Size(barW, size.height),
                                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                                    )
                                    val pct = (item.accuracyPercent.toFloat() / 100f).coerceIn(0.05f, 1f)
                                    val barH = size.height * pct
                                    drawRoundRect(
                                        brush = Brush.verticalGradient(listOf(secondaryCol, primaryCol)),
                                        topLeft = Offset(x, size.height - barH),
                                        size = Size(barW, barH),
                                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceAround
                            ) {
                                recentQuizzes.forEach { item ->
                                    Text(
                                        text = "${item.accuracyPercent}%",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recent Activity Logs
            item {
                Text("Recent Activity", style = MaterialTheme.typography.titleLarge)
            }

            if (focusLogs.isEmpty() && quizHistory.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "No focus sessions or quizzes logged yet. Start a Focus Lock or AI Quiz to earn Focus Coins!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(focusLogs.take(5), key = { "focus_${it.id}" }) { log ->
                    ActivityRow(
                        icon = Icons.Default.LockClock,
                        title = "Focus Lock • ${log.subject}",
                        subtitle = "${log.durationMinutes} min" + if (log.strictMode) " • Strict VIP" else "",
                        coinsText = "+${log.coinsEarned}"
                    )
                }
                items(quizHistory.take(5), key = { "quiz_${it.id}" }) { quiz ->
                    ActivityRow(
                        icon = Icons.Default.Quiz,
                        title = "AI Quiz • ${quiz.subject}",
                        subtitle = "${quiz.correctCount}/${quiz.questionCount} (${quiz.accuracyPercent}%)",
                        coinsText = "+${quiz.coinsEarned}"
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ActivityRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    coinsText: String
) {
    val focusColors = LocalFocusColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                coinsText,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = focusColors.gold,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}
