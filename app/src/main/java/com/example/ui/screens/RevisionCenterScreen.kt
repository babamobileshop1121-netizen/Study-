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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import com.example.data.model.FlashcardItem
import com.example.data.model.RecallDifficulty
import com.example.data.model.RevisionBucket
import com.example.data.model.RevisionItem
import com.example.data.model.UserStudySettings
import com.example.data.model.VaultNote
import com.example.data.repository.StudyRepository
import com.example.domain.logic.RevisionScheduler
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFocusColors

private enum class RevisionTab(val label: String) {
    DUE("Due Today & Overdue"),
    UPCOMING("Upcoming"),
    COMPLETED("Completed"),
    FLASHCARDS("Flashcards")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RevisionCenterScreen(
    revisionItems: List<RevisionItem>,
    flashcards: List<FlashcardItem>,
    vaultNotes: List<VaultNote>,
    settings: UserStudySettings,
    onBack: () -> Unit,
    onAddRevision: (subject: String, chapter: String, summary: String) -> Unit,
    onReviewItem: (RevisionItem, RecallDifficulty) -> Unit,
    onRescheduleItem: (RevisionItem, Int) -> Unit,
    onDismissItem: (RevisionItem) -> Unit,
    onDeleteItem: (String) -> Unit,
    onGenerateFlashcards: (subject: String, chapter: String, source: String, sourceLabel: String) -> Unit,
    onDeleteFlashcard: (String) -> Unit,
    onUpdateIntervals: (String) -> Unit
) {
    val focusColors = LocalFocusColors.current
    val todayIso = StudyRepository.todayIso()
    var selectedTab by remember { mutableStateOf(RevisionTab.DUE) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showIntervalDialog by remember { mutableStateOf(false) }
    var showFlashcardGenDialog by remember { mutableStateOf(false) }

    val bucketed = remember(revisionItems, todayIso) {
        revisionItems.groupBy { RevisionScheduler.categorizeBucket(it, todayIso) }
    }
    val overdue = bucketed[RevisionBucket.OVERDUE].orEmpty()
    val dueToday = bucketed[RevisionBucket.DUE_TODAY].orEmpty()
    val upcoming = bucketed[RevisionBucket.UPCOMING].orEmpty()
    val completed = bucketed[RevisionBucket.COMPLETED].orEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Smart Revision AI") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("revision_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showFlashcardGenDialog = true },
                        modifier = Modifier.testTag("revision_gen_flashcards_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "Generate AI Flashcards", tint = MaterialTheme.colorScheme.secondary)
                    }
                    IconButton(
                        onClick = { showIntervalDialog = true },
                        modifier = Modifier.testTag("revision_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Spaced repetition settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("revision_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Schedule revision topic")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RevisionTab.entries.forEach { tab ->
                    val count = when (tab) {
                        RevisionTab.DUE -> overdue.size + dueToday.size
                        RevisionTab.UPCOMING -> upcoming.size
                        RevisionTab.COMPLETED -> completed.size
                        RevisionTab.FLASHCARDS -> flashcards.size
                    }
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text("${tab.label} ($count)") },
                        modifier = Modifier.testTag("revision_tab_${tab.name.lowercase()}")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    RevisionTab.DUE -> {
                        if (overdue.isNotEmpty()) {
                            item {
                                Text("Overdue (${overdue.size})", style = MaterialTheme.typography.titleMedium, color = focusColors.errorAccent)
                            }
                            items(overdue, key = { "ov_${it.id}" }) { item ->
                                RevisionItemCard(
                                    item = item,
                                    isOverdue = true,
                                    onRate = { onReviewItem(item, it) },
                                    onReschedule = { onRescheduleItem(item, it) },
                                    onDismiss = { onDismissItem(item) },
                                    onDelete = { onDeleteItem(item.id) }
                                )
                            }
                        }
                        if (dueToday.isNotEmpty()) {
                            item {
                                Text("Due Today (${dueToday.size})", style = MaterialTheme.typography.titleMedium, color = focusColors.gold)
                            }
                            items(dueToday, key = { "due_${it.id}" }) { item ->
                                RevisionItemCard(
                                    item = item,
                                    isOverdue = false,
                                    onRate = { onReviewItem(item, it) },
                                    onReschedule = { onRescheduleItem(item, it) },
                                    onDismiss = { onDismissItem(item) },
                                    onDelete = { onDeleteItem(item.id) }
                                )
                            }
                        }
                        if (overdue.isEmpty() && dueToday.isEmpty()) {
                            item {
                                EmptyRevisionState(
                                    title = "You're caught up for today!",
                                    subtitle = "Complete study sessions with a chapter name or tap + to add topics into your ${settings.revisionIntervalsCsv} day spaced cycle."
                                )
                            }
                        }
                    }

                    RevisionTab.UPCOMING -> {
                        if (upcoming.isEmpty()) {
                            item {
                                EmptyRevisionState(
                                    title = "No upcoming revisions scheduled",
                                    subtitle = "Rate due topics as Easy, Medium, or Difficult to automatically space future reviews."
                                )
                            }
                        } else {
                            items(upcoming, key = { "up_${it.id}" }) { item ->
                                RevisionItemCard(
                                    item = item,
                                    isOverdue = false,
                                    onRate = { onReviewItem(item, it) },
                                    onReschedule = { onRescheduleItem(item, it) },
                                    onDismiss = { onDismissItem(item) },
                                    onDelete = { onDeleteItem(item.id) }
                                )
                            }
                        }
                    }

                    RevisionTab.COMPLETED -> {
                        if (completed.isEmpty()) {
                            item {
                                EmptyRevisionState(
                                    title = "No completed revision cycles yet",
                                    subtitle = "Finish all spaced-repetition steps for a chapter to graduate it here."
                                )
                            }
                        } else {
                            items(completed, key = { "done_${it.id}" }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(18.dp))
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = focusColors.success)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${item.subject} • ${item.chapter}", style = MaterialTheme.typography.titleMedium)
                                            Text("Reviewed ${item.reviewCount} times", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        OutlinedButton(onClick = { onRescheduleItem(item, 1) }) {
                                            Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Review Again")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    RevisionTab.FLASHCARDS -> {
                        item {
                            OutlinedButton(
                                onClick = { showFlashcardGenDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generate AI Flashcards from Notes")
                            }
                        }
                        if (flashcards.isEmpty()) {
                            item {
                                EmptyRevisionState(
                                    title = "No flashcards yet",
                                    subtitle = "Generate active-recall flashcards from your Vault notes, AI Quizzes, or AI Tutor chats."
                                )
                            }
                        } else {
                            items(flashcards, key = { it.id }) { card ->
                                FlashcardFlipCard(
                                    card = card,
                                    onDelete = { onDeleteFlashcard(card.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddRevisionDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { sub, ch, sum ->
                onAddRevision(sub, ch, sum)
                showAddDialog = false
            }
        )
    }

    if (showIntervalDialog) {
        var intervalsInput by remember { mutableStateOf(settings.revisionIntervalsCsv) }
        AlertDialog(
            onDismissRequest = { showIntervalDialog = false },
            title = { Text("Spaced Repetition Intervals") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Customize day gaps (comma-separated). Default is 1,3,7,14,30 days.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = intervalsInput,
                        onValueChange = { intervalsInput = it },
                        label = { Text("Days CSV") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateIntervals(intervalsInput)
                    showIntervalDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showIntervalDialog = false }) { Text("Cancel") } }
        )
    }

    if (showFlashcardGenDialog) {
        GenerateFlashcardsDialog(
            vaultNotes = vaultNotes,
            onDismiss = { showFlashcardGenDialog = false },
            onGenerate = { sub, ch, txt, label ->
                onGenerateFlashcards(sub, ch, txt, label)
                showFlashcardGenDialog = false
                selectedTab = RevisionTab.FLASHCARDS
            }
        )
    }
}

@Composable
private fun RevisionItemCard(
    item: RevisionItem,
    isOverdue: Boolean,
    onRate: (RecallDifficulty) -> Unit,
    onReschedule: (Int) -> Unit,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    val focusColors = LocalFocusColors.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .border(
                    1.dp,
                    if (isOverdue) focusColors.errorAccent.copy(alpha = 0.55f) else focusColors.borderSubtle,
                    RoundedCornerShape(20.dp)
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${item.subject} • ${item.chapter}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                        Text(
                            "Due ${item.nextDueDateIso} • Every ${item.currentIntervalDays}d • Reviews: ${item.reviewCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss reminder", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete revision", tint = MaterialTheme.colorScheme.error)
                }
            }

            if (item.sourceSummary.isNotBlank()) {
                Text(item.sourceSummary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Text("How well did you recall this?", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onRate(RecallDifficulty.DIFFICULT) },
                    modifier = Modifier.weight(1f).testTag("rate_difficult_${item.id}")
                ) { Text("Difficult", maxLines = 1) }
                OutlinedButton(
                    onClick = { onRate(RecallDifficulty.MEDIUM) },
                    modifier = Modifier.weight(1f).testTag("rate_medium_${item.id}")
                ) { Text("Medium", maxLines = 1) }
                Button(
                    onClick = { onRate(RecallDifficulty.EASY) },
                    modifier = Modifier.weight(1f).testTag("rate_easy_${item.id}")
                ) { Text("Easy", maxLines = 1) }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(onClick = { onReschedule(1) }) { Text("Snooze +1d") }
                TextButton(onClick = { onReschedule(3) }) { Text("Snooze +3d") }
            }
        }
    }
}

@Composable
private fun FlashcardFlipCard(card: FlashcardItem, onDelete: () -> Unit) {
    val focusColors = LocalFocusColors.current
    var showBack by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (showBack) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable { showBack = !showBack }
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Style, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                    Text("${card.subject} • ${card.chapter} (${card.sourceLabel})", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete flashcard", modifier = Modifier.size(18.dp))
                }
            }
            Text(
                text = if (showBack) "ANSWER" else "QUESTION / PROMPT",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = if (showBack) card.back else card.front,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = if (showBack) "Tap to show front" else "Tap card to reveal answer",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyRevisionState(title: String, subtitle: String) {
    val focusColors = LocalFocusColors.current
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
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AddRevisionDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    var subject by remember { mutableStateOf("") }
    var chapter by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Topic for Revision") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true)
                OutlinedTextField(value = chapter, onValueChange = { chapter = it }, label = { Text("Chapter / Concept") }, singleLine = true)
                OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Key formulas or summary (optional)") }, maxLines = 3)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(subject, chapter, summary) },
                enabled = subject.isNotBlank() && chapter.isNotBlank()
            ) { Text("Schedule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun GenerateFlashcardsDialog(
    vaultNotes: List<VaultNote>,
    onDismiss: () -> Unit,
    onGenerate: (String, String, String, String) -> Unit
) {
    var subject by remember { mutableStateOf(vaultNotes.firstOrNull()?.subject ?: "Physics") }
    var chapter by remember { mutableStateOf(vaultNotes.firstOrNull()?.chapter ?: "Core Concepts") }
    var sourceText by remember { mutableStateOf(vaultNotes.firstOrNull()?.content ?: "") }
    var label by remember { mutableStateOf(if (vaultNotes.isNotEmpty()) "Vault Note" else "Custom Notes") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AI Flashcard Generator") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (vaultNotes.isNotEmpty()) {
                    Text("Quick-fill from Knowledge Vault:", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        vaultNotes.take(5).forEach { note ->
                            FilterChip(
                                selected = sourceText == note.content,
                                onClick = {
                                    subject = note.subject
                                    chapter = note.chapter.ifBlank { note.title }
                                    sourceText = note.content
                                    label = "Vault Note"
                                },
                                label = { Text(note.title.take(18)) }
                            )
                        }
                    }
                }
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true)
                OutlinedTextField(value = chapter, onValueChange = { chapter = it }, label = { Text("Chapter") }, singleLine = true)
                OutlinedTextField(
                    value = sourceText,
                    onValueChange = { sourceText = it },
                    label = { Text("Paste notes, definitions, or topic focus") },
                    minLines = 3,
                    maxLines = 5
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onGenerate(subject, chapter, sourceText, label) },
                enabled = sourceText.isNotBlank()
            ) { Text("Generate") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
