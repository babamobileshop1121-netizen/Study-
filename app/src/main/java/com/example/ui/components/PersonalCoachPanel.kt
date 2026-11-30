package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CoachLanguage
import com.example.data.model.CoachReflection
import com.example.data.model.CoachStyle
import com.example.data.model.UserStudySettings
import com.example.ui.theme.LocalFocusColors
import com.example.ui.viewmodel.CoachUiState

@Composable
fun PersonalCoachPanel(
    settings: UserStudySettings,
    coachUiState: CoachUiState,
    reflections: List<CoachReflection>,
    onUpdatePrefs: (CoachStyle, CoachLanguage, Int) -> Unit,
    onGenerateDailyBriefing: () -> Unit,
    onSubmitReflection: (String, String, String) -> Unit,
    onGenerateWeeklyReview: () -> Unit
) {
    val focusColors = LocalFocusColors.current
    var style by remember(settings.coachStyle) { mutableStateOf(CoachStyle.fromRaw(settings.coachStyle)) }
    var language by remember(settings.coachLanguage) { mutableStateOf(CoachLanguage.fromRaw(settings.coachLanguage)) }
    var budgetMinutes by remember(settings.coachDailyAvailableMinutes) { mutableIntStateOf(settings.coachDailyAvailableMinutes) }

    var completedToday by remember { mutableStateOf("") }
    var feltDifficult by remember { mutableStateOf("") }
    var focusTomorrow by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Preferences Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Coach Preferences", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Mentoring Style", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CoachStyle.entries.forEach { s ->
                            FilterChip(
                                selected = style == s,
                                onClick = {
                                    style = s
                                    onUpdatePrefs(style, language, budgetMinutes)
                                },
                                label = { Text(s.label) }
                            )
                        }
                    }

                    Text("Language", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CoachLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = language == lang,
                                onClick = {
                                    language = lang
                                    onUpdatePrefs(style, language, budgetMinutes)
                                },
                                label = { Text(lang.label) }
                            )
                        }
                    }

                    Text("Today's Realistic Study Budget", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(45, 90, 120, 180, 240).forEach { mins ->
                            FilterChip(
                                selected = budgetMinutes == mins,
                                onClick = {
                                    budgetMinutes = mins
                                    onUpdatePrefs(style, language, budgetMinutes)
                                },
                                label = { Text("${mins}m") }
                            )
                        }
                    }
                }
            }
        }

        // Daily Briefing & Weekly Review Actions
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Actionable Study Coaching", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "All insights are grounded strictly in your verified sessions, focus history, revisions, and exam dates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onGenerateDailyBriefing,
                            enabled = !coachUiState.isLoading,
                            modifier = Modifier.weight(1f).testTag("coach_daily_briefing_button")
                        ) {
                            Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Daily Briefing")
                        }
                        OutlinedButton(
                            onClick = onGenerateWeeklyReview,
                            enabled = !coachUiState.isLoading,
                            modifier = Modifier.weight(1f).testTag("coach_weekly_review_button")
                        ) {
                            Icon(Icons.Default.Summarize, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Weekly Review")
                        }
                    }

                    if (coachUiState.isLoading) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Text("Coach is reviewing your real study metrics...")
                        }
                    }
                    if (coachUiState.error != null) {
                        Text(coachUiState.error, color = MaterialTheme.colorScheme.error)
                    }
                    if (!coachUiState.dailyBriefing.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Today's Coach Briefing", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(coachUiState.dailyBriefing, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                    if (!coachUiState.weeklyReview.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Weekly Review & Top 3 Priorities", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                Text(coachUiState.weeklyReview, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }
                }
            }
        }

        // End-of-Day Reflection Form
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("End-of-Day Reflection", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = completedToday,
                        onValueChange = { completedToday = it },
                        label = { Text("What did you complete today?") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = feltDifficult,
                        onValueChange = { feltDifficult = it },
                        label = { Text("What felt difficult or blocked you?") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = focusTomorrow,
                        onValueChange = { focusTomorrow = it },
                        label = { Text("One main priority for tomorrow") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSubmitReflection(completedToday, feltDifficult, focusTomorrow)
                            completedToday = ""
                            feltDifficult = ""
                            focusTomorrow = ""
                        },
                        enabled = !coachUiState.isLoading && (completedToday.isNotBlank() || feltDifficult.isNotBlank() || focusTomorrow.isNotBlank()),
                        modifier = Modifier.fillMaxWidth().testTag("coach_submit_reflection_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Reflection & Get Coach Feedback")
                    }
                }
            }
        }

        if (reflections.isNotEmpty()) {
            item {
                Text("Recent Reflections", style = MaterialTheme.typography.titleMedium)
            }
            items(reflections.take(5), key = { it.id }) { ref ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(ref.dateIso, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        if (ref.completedToday.isNotBlank()) Text("Done: ${ref.completedToday}", style = MaterialTheme.typography.bodySmall)
                        if (ref.feltDifficult.isNotBlank()) Text("Challenge: ${ref.feltDifficult}", style = MaterialTheme.typography.bodySmall)
                        if (ref.aiFeedback.isNotBlank()) {
                            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                Text(ref.aiFeedback, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
