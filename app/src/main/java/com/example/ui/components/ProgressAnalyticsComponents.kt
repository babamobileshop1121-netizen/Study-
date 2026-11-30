package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyActivityRecord
import com.example.data.model.MasteryCategory
import com.example.data.model.UserStudySettings
import com.example.data.repository.StudyRepository
import com.example.domain.logic.ActivityHeatLevel
import com.example.domain.logic.ChapterMasteryEvaluation
import com.example.domain.logic.DailyScoreReport
import com.example.domain.logic.StreakCalculator
import com.example.domain.logic.StreakSummary
import com.example.domain.logic.SubjectMasterySummary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFocusColors

@Composable
fun DailyScoreSectionCard(
    scoreReport: DailyScoreReport,
    settings: UserStudySettings,
    onToggleRestDay: () -> Unit,
    onUpdateWeights: (Int, Int, Int, Int) -> Unit
) {
    val focusColors = LocalFocusColors.current
    var showWeightsDialog by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Daily Study Score", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Consistent effort score (not a grade)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    if (scoreReport.isRestDay) "Rest Day" else "${scoreReport.score}/100",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (scoreReport.isRestDay) focusColors.success else MaterialTheme.colorScheme.primary
                )
            }

            scoreReport.factors.forEach { factor ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${factor.name} (${factor.maxPoints}%)", style = MaterialTheme.typography.labelMedium)
                        Text("${factor.pointsEarned} / ${factor.maxPoints} pts • ${factor.detail}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall)
                    }
                    LinearProgressIndicator(
                        progress = { if (factor.maxPoints > 0) factor.pointsEarned.toFloat() / factor.maxPoints else 0f },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50))
                    )
                }
            }

            Text(
                "Tip: ${scoreReport.suggestion}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onToggleRestDay,
                    modifier = Modifier.weight(1f).testTag("toggle_rest_day_button")
                ) {
                    Icon(Icons.Default.Hotel, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (scoreReport.isRestDay) "Clear Rest Day" else "Mark Rest Day")
                }
                OutlinedButton(
                    onClick = { showWeightsDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Weights")
                }
            }
        }
    }

    if (showWeightsDialog) {
        var sW by remember { mutableStateOf(settings.scoreSessionWeight.toString()) }
        var fW by remember { mutableStateOf(settings.scoreFocusWeight.toString()) }
        var rW by remember { mutableStateOf(settings.scoreRevisionWeight.toString()) }
        var qW by remember { mutableStateOf(settings.scoreQuizWeight.toString()) }

        AlertDialog(
            onDismissRequest = { showWeightsDialog = false },
            title = { Text("Customize Study Score Weights") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sW, onValueChange = { sW = it.filter { c -> c.isDigit() } }, label = { Text("Planned Sessions Weight") }, singleLine = true)
                    OutlinedTextField(value = fW, onValueChange = { fW = it.filter { c -> c.isDigit() } }, label = { Text("Focus Target Weight") }, singleLine = true)
                    OutlinedTextField(value = rW, onValueChange = { rW = it.filter { c -> c.isDigit() } }, label = { Text("Revision Weight") }, singleLine = true)
                    OutlinedTextField(value = qW, onValueChange = { qW = it.filter { c -> c.isDigit() } }, label = { Text("Quiz Practice Weight") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateWeights(
                        sW.toIntOrNull() ?: 30,
                        fW.toIntOrNull() ?: 35,
                        rW.toIntOrNull() ?: 20,
                        qW.toIntOrNull() ?: 15
                    )
                    showWeightsDialog = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showWeightsDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun ConsistencyCalendarCard(
    dailyActivities: List<DailyActivityRecord>,
    streakSummary: StreakSummary,
    settings: UserStudySettings,
    onUpdateDailyTarget: (Int) -> Unit,
    onClaimRecovery: () -> Unit
) {
    val focusColors = LocalFocusColors.current
    val todayIso = StudyRepository.todayIso()
    val dates = remember(todayIso) { StreakCalculator.generateCalendarDates(todayIso, 35) }
    val recByDate = remember(dailyActivities) { dailyActivities.associateBy { it.dateIso } }
    var selectedDate by remember { mutableStateOf(todayIso) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("35-Day Consistency Calendar", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Current: ${streakSummary.currentStreakDays}d • Longest: ${streakSummary.longestStreakDays}d • Target: ${settings.dailyFocusTargetMinutes}m/day",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Daily Target presets
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(25, 45, 60, 90).forEach { target ->
                    FilterChip(
                        selected = settings.dailyFocusTargetMinutes == target,
                        onClick = { onUpdateDailyTarget(target) },
                        label = { Text("${target}m") }
                    )
                }
            }

            // 5 rows of 7 days heatmap
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                dates.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        week.forEach { date ->
                            val rec = recByDate[date]
                            val heat = StreakCalculator.heatLevelFor(rec, settings.dailyFocusTargetMinutes)
                            val boxColor = when {
                                rec?.restDay == true -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                                rec?.streakRecovered == true -> focusColors.gold.copy(alpha = 0.65f)
                                heat == ActivityHeatLevel.HIGH -> focusColors.success
                                heat == ActivityHeatLevel.LIGHT -> focusColors.success.copy(alpha = 0.42f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            val isSelected = selectedDate == date
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(boxColor)
                                    .then(
                                        if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                                        else Modifier
                                    )
                                    .clickable { selectedDate = date },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = date.takeLast(2),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Selected Day Breakdown
            val dayRec = recByDate[selectedDate]
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (dayRec == null) "$selectedDate: No activity recorded"
                        else "$selectedDate: ${dayRec.focusMinutes}m focus • ${dayRec.completedSessions} sessions • ${dayRec.quizzesCompleted} quizzes" +
                            when {
                                dayRec.restDay -> " (Rest Day)"
                                dayRec.streakRecovered -> " (Recovered)"
                                else -> ""
                            },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (streakSummary.canRecoverStreak && streakSummary.recoveryEligibleDateIso != null) {
                OutlinedButton(
                    onClick = onClaimRecovery,
                    modifier = Modifier.fillMaxWidth().testTag("claim_streak_recovery_button")
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Recover Missed Day (${streakSummary.recoveryEligibleDateIso}) • 1 per 14 days")
                }
            }
        }
    }
}

@Composable
fun WeakChapterDetectorSection(
    subjectSummaries: List<SubjectMasterySummary>,
    evaluations: List<ChapterMasteryEvaluation>,
    analyses: Map<String, String>,
    analyzingId: String?,
    onRequestAiAnalysis: (ChapterMasteryEvaluation) -> Unit,
    onStartTargetedQuiz: (subject: String, chapter: String) -> Unit,
    onStartRevision: (subject: String, chapter: String) -> Unit
) {
    val focusColors = LocalFocusColors.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Weak Chapter Detector", style = MaterialTheme.typography.titleLarge)

        if (subjectSummaries.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                subjectSummaries.take(3).forEach { sub ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier
                                .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(14.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(sub.subject, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            Text(
                                if (sub.evaluatedChaptersCount > 0) "${sub.averageMasteryPercent}%" else "Need Data",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }

        if (evaluations.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Complete a couple of AI Quizzes or Smart Revisions to unlock data-driven chapter mastery analysis.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            evaluations.forEach { eval ->
                val catColor = when (eval.category) {
                    MasteryCategory.STRONG -> focusColors.success
                    MasteryCategory.IMPROVING -> MaterialTheme.colorScheme.secondary
                    MasteryCategory.NEEDS_PRACTICE -> focusColors.errorAccent
                    MasteryCategory.NOT_ENOUGH_DATA -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val analysis = analyses[eval.stat.id]
                val isAnalyzing = analyzingId == eval.stat.id

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${eval.stat.subject} • ${eval.stat.chapter}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(eval.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(shape = RoundedCornerShape(50), color = catColor.copy(alpha = 0.16f)) {
                                Text(
                                    if (eval.category == MasteryCategory.NOT_ENOUGH_DATA) eval.category.label
                                    else "${eval.masteryPercent}% • ${eval.category.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = catColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        if (!analysis.isNullOrBlank()) {
                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                Text(analysis, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { onRequestAiAnalysis(eval) },
                                enabled = !isAnalyzing,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isAnalyzing) CircularProgressIndicator(modifier = Modifier.size(14.dp))
                                else Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Mistakes", maxLines = 1)
                            }
                            Button(
                                onClick = { onStartTargetedQuiz(eval.stat.subject, eval.stat.chapter) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Quiz, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Practice", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onStartRevision(eval.stat.subject, eval.stat.chapter) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Revise", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}
