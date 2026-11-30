package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.model.ChapterImportance
import com.example.data.model.ExamChapter
import com.example.data.model.ExamRecord
import com.example.data.model.StudySession
import com.example.data.repository.StudyRepository
import com.example.domain.logic.ExamCountdownPlanner
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFocusColors
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamModeScreen(
    exams: List<ExamRecord>,
    examChapters: List<ExamChapter>,
    sessionsState: UiState<List<StudySession>>,
    onBack: () -> Unit,
    onSaveExam: (ExamRecord?, String, String, Int, String, Boolean) -> Unit,
    onToggleExamCompleted: (ExamRecord) -> Unit,
    onDeleteExam: (String) -> Unit,
    onSaveChapter: (String, String, String, ChapterImportance, Boolean) -> Unit,
    onToggleChapterCompleted: (ExamChapter) -> Unit,
    onDeleteChapter: (String) -> Unit,
    onGeneratePrepPlan: (ExamRecord) -> Unit,
    onRescheduleMissed: () -> Unit,
    onToggleSessionCompleted: (StudySession) -> Unit,
    onNavigateToRevision: () -> Unit
) {
    val focusColors = LocalFocusColors.current
    val todayIso = StudyRepository.todayIso()
    val allSessions = (sessionsState as? UiState.Success)?.data ?: emptyList()

    var selectedExamId by remember { mutableStateOf<String?>(null) }
    var showExamDialog by remember { mutableStateOf(false) }
    var editingExam by remember { mutableStateOf<ExamRecord?>(null) }
    var showAddChapterForExamId by remember { mutableStateOf<String?>(null) }

    val selectedExam = exams.firstOrNull { it.id == selectedExamId }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(selectedExam?.name ?: "Exam Countdown & Prep Mode") },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (selectedExam != null) selectedExamId = null else onBack()
                        },
                        modifier = Modifier.testTag("exam_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = onNavigateToRevision) { Text("Revision") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedExam != null) {
                        showAddChapterForExamId = selectedExam.id
                    } else {
                        editingExam = null
                        showExamDialog = true
                    }
                },
                modifier = Modifier.testTag("exam_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = if (selectedExam != null) "Add chapter" else "Add exam")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (selectedExam == null) {
                if (exams.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(20.dp))
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Event, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
                                Text("No Exams Added Yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Add school or competitive exams to unlock live countdowns, chapter-level syllabus tracking, and automated revision plans.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(exams, key = { it.id }) { exam ->
                        val chapters = examChapters.filter { it.examId == exam.id }
                        val summary = ExamCountdownPlanner.summarizeExam(exam, chapters, todayIso)
                        val countdownText = when {
                            exam.completed -> "Completed"
                            summary.isPastDue -> "Exam date passed"
                            summary.daysRemaining == 0L -> "Today!"
                            else -> "${summary.daysRemaining}d left"
                        }
                        val countdownColor = when {
                            exam.completed -> focusColors.success
                            summary.isPastDue -> MaterialTheme.colorScheme.onSurfaceVariant
                            summary.daysRemaining <= 7L -> focusColors.errorAccent
                            else -> MaterialTheme.colorScheme.secondary
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { selectedExamId = exam.id }
                        ) {
                            Column(
                                modifier = Modifier
                                    .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(20.dp))
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(exam.name, style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            "${exam.examDateIso} • Target: ${exam.targetScorePercent}%",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = countdownColor.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            countdownText,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = countdownColor,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }

                                if (exam.subjects.isNotEmpty()) {
                                    Text("Subjects: ${exam.subjects.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium)
                                }

                                LinearProgressIndicator(
                                    progress = { summary.completionPercent / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = focusColors.success
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Syllabus: ${summary.completedChapters}/${summary.totalChapters} chapters (${summary.completionPercent}%)",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Row {
                                        TextButton(onClick = { onToggleExamCompleted(exam) }) {
                                            Text(if (exam.completed) "Reopen" else "Mark Done")
                                        }
                                        IconButton(onClick = { onDeleteExam(exam.id) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete exam", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Detailed Exam Workspace
                val chapters = examChapters.filter { it.examId == selectedExam.id }
                val summary = ExamCountdownPlanner.summarizeExam(selectedExam, chapters, todayIso)
                val linkedSessions = allSessions.filter { it.examId == selectedExam.id }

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
                            Text(
                                if (summary.isPastDue && !selectedExam.completed) "Exam Date Passed (${selectedExam.examDateIso})"
                                else if (selectedExam.completed) "Exam Completed"
                                else "${summary.daysRemaining} Days Remaining • Target ${selectedExam.targetScorePercent}%",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            LinearProgressIndicator(
                                progress = { summary.completionPercent / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = focusColors.success
                            )
                            Text("Syllabus Completion: ${summary.completionPercent}% (${summary.completedChapters}/${summary.totalChapters})")

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onGeneratePrepPlan(selectedExam) },
                                    modifier = Modifier.weight(1f).testTag("exam_generate_plan_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Build Prep Plan")
                                }
                                OutlinedButton(
                                    onClick = onRescheduleMissed,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Update, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Reschedule")
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Syllabus Chapters (${chapters.size})", style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = { showAddChapterForExamId = selectedExam.id }) {
                            Text("+ Add Chapter")
                        }
                    }
                }

                items(
                    chapters.sortedWith(
                        compareBy<ExamChapter> { it.completed }
                            .thenByDescending { ChapterImportance.fromRaw(it.importance).weight }
                            .thenByDescending { it.difficult }
                    ),
                    key = { it.id }
                ) { ch ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(16.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { onToggleChapterCompleted(ch) }) {
                                Icon(
                                    if (ch.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = "Toggle chapter done",
                                    tint = if (ch.completed) focusColors.success else MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${ch.subject} • ${ch.chapterName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    textDecoration = if (ch.completed) TextDecoration.LineThrough else TextDecoration.None
                                )
                                val diffText = if (ch.difficult) " • Difficult" else ""
                                Text(
                                    "${ChapterImportance.fromRaw(ch.importance).label} Priority$diffText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ch.difficult) focusColors.gold else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteChapter(ch.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete chapter", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                if (linkedSessions.isNotEmpty()) {
                    item {
                        Text("Preparation Schedule (${linkedSessions.size})", style = MaterialTheme.typography.titleLarge)
                    }
                    items(linkedSessions, key = { "es_${it.id}" }) { session ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(16.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { onToggleSessionCompleted(session) }) {
                                    Icon(
                                        if (session.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = "Complete session",
                                        tint = if (session.completed) focusColors.success else MaterialTheme.colorScheme.primary
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${session.subject}: ${session.chapter}", style = MaterialTheme.typography.titleSmall)
                                    Text("${session.dateIso} • ${session.durationMinutes}m • ${session.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExamDialog) {
        AddEditExamDialog(
            initial = editingExam,
            defaultDateIso = ExamCountdownPlanner.run {
                com.example.domain.logic.RevisionScheduler.addDaysIso(todayIso, 21)
            },
            onDismiss = { showExamDialog = false },
            onConfirm = { name, dateIso, targetPct, subjectsCsv, reminders ->
                onSaveExam(editingExam, name, dateIso, targetPct, subjectsCsv, reminders)
                showExamDialog = false
            }
        )
    }

    if (showAddChapterForExamId != null) {
        val examForChapter = exams.firstOrNull { it.id == showAddChapterForExamId }
        AddExamChapterDialog(
            suggestedSubjects = examForChapter?.subjects.orEmpty(),
            onDismiss = { showAddChapterForExamId = null },
            onConfirm = { sub, ch, imp, diff ->
                onSaveChapter(showAddChapterForExamId!!, sub, ch, imp, diff)
                showAddChapterForExamId = null
            }
        )
    }
}

@Composable
private fun AddEditExamDialog(
    initial: ExamRecord?,
    defaultDateIso: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Int, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var dateIso by remember { mutableStateOf(initial?.examDateIso ?: defaultDateIso) }
    var targetText by remember { mutableStateOf((initial?.targetScorePercent ?: 90).toString()) }
    var subjectsCsv by remember { mutableStateOf(initial?.subjectsCsv ?: "Physics, Chemistry, Math") }
    var reminders by remember { mutableStateOf(initial?.remindersEnabled ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Exam" else "Edit Exam") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Exam Name (e.g., JEE Finals)") }, singleLine = true)
                OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("Exam Date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(value = targetText, onValueChange = { targetText = it.filter { c -> c.isDigit() } }, label = { Text("Target Score (%)") }, singleLine = true)
                OutlinedTextField(value = subjectsCsv, onValueChange = { subjectsCsv = it }, label = { Text("Subjects (comma-separated)") }, maxLines = 2)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Exam Reminders")
                    Switch(checked = reminders, onCheckedChange = { reminders = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, dateIso, targetText.toIntOrNull() ?: 85, subjectsCsv, reminders) },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddExamChapterDialog(
    suggestedSubjects: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, ChapterImportance, Boolean) -> Unit
) {
    var subject by remember { mutableStateOf(suggestedSubjects.firstOrNull() ?: "Physics") }
    var chapter by remember { mutableStateOf("") }
    var importance by remember { mutableStateOf(ChapterImportance.HIGH) }
    var difficult by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Syllabus Chapter") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (suggestedSubjects.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestedSubjects.forEach { s ->
                            FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                        }
                    }
                }
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true)
                OutlinedTextField(value = chapter, onValueChange = { chapter = it }, label = { Text("Chapter Name") }, singleLine = true)
                Text("Priority", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChapterImportance.entries.forEach { imp ->
                        FilterChip(selected = importance == imp, onClick = { importance = imp }, label = { Text(imp.label) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = difficult, onCheckedChange = { difficult = it })
                    Text("Mark as Difficult chapter (gets extra revision time)")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(subject, chapter, importance, difficult) }, enabled = chapter.isNotBlank()) {
                Text("Add")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
