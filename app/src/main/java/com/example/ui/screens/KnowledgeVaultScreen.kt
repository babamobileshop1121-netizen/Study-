package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ai.VaultAiAction
import com.example.data.model.VaultNote
import com.example.data.model.VaultNoteType
import com.example.ui.theme.LocalFocusColors
import com.example.ui.viewmodel.VaultAiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KnowledgeVaultScreen(
    notes: List<VaultNote>,
    vaultAiState: VaultAiState,
    onBack: () -> Unit,
    onSaveNote: (VaultNote?, String, String, String, String, String, VaultNoteType, String?) -> Unit,
    onTogglePinned: (VaultNote) -> Unit,
    onToggleFavorite: (VaultNote) -> Unit,
    onDeleteNote: (String) -> Unit,
    onRunAiAction: (VaultNote, VaultAiAction) -> Unit,
    onCreateFlashcards: (VaultNote) -> Unit,
    onDismissAiResult: () -> Unit
) {
    val focusColors = LocalFocusColors.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<VaultNoteType?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<VaultNote?>(null) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var selectedNoteForAi by remember { mutableStateOf<VaultNote?>(null) }

    val filteredNotes = remember(notes, searchQuery, selectedType, favoritesOnly) {
        val q = searchQuery.trim().lowercase()
        notes.filter { note ->
            val matchesType = selectedType == null || note.noteType == selectedType?.name
            val matchesFav = !favoritesOnly || note.favorite
            val matchesQuery = q.isEmpty() ||
                note.title.lowercase().contains(q) ||
                note.content.lowercase().contains(q) ||
                note.subject.lowercase().contains(q) ||
                note.chapter.lowercase().contains(q) ||
                note.tagsCsv.lowercase().contains(q)
            matchesType && matchesFav && matchesQuery
        }.sortedWith(compareByDescending<VaultNote> { it.pinned }.thenByDescending { it.favorite })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Study Notes & Vault") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("vault_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingNote = null
                    showNoteDialog = true
                },
                modifier = Modifier.testTag("vault_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Vault Note")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search notes, tags, formulas, chapters...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("vault_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = favoritesOnly,
                    onClick = { favoritesOnly = !favoritesOnly },
                    label = { Text("Favorites") }
                )
                FilterChip(
                    selected = selectedType == null,
                    onClick = { selectedType = null },
                    label = { Text("All (${notes.size})") }
                )
                VaultNoteType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        label = { Text(type.label) }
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
                if (filteredNotes.isEmpty()) {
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
                                Text("Knowledge Vault is empty", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Save personal notes, textbook photos, AI Tutor explanations, or tricky quiz questions here.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredNotes, key = { it.id }) { note ->
                        VaultNoteCard(
                            note = note,
                            onPin = { onTogglePinned(note) },
                            onFav = { onToggleFavorite(note) },
                            onEdit = {
                                editingNote = note
                                showNoteDialog = true
                            },
                            onDelete = { onDeleteNote(note.id) },
                            onAiClick = { selectedNoteForAi = note },
                            onFlashcardsClick = { onCreateFlashcards(note) }
                        )
                    }
                }
            }
        }
    }

    if (showNoteDialog) {
        AddEditVaultNoteDialog(
            initial = editingNote,
            onDismiss = { showNoteDialog = false },
            onConfirm = { title, content, subject, chapter, tagsCsv, type, imgUri ->
                onSaveNote(editingNote, title, content, subject, chapter, tagsCsv, type, imgUri)
                showNoteDialog = false
            }
        )
    }

    if (selectedNoteForAi != null) {
        val note = selectedNoteForAi!!
        AlertDialog(
            onDismissRequest = {
                selectedNoteForAi = null
                onDismissAiResult()
            },
            title = { Text("AI Note Study Helper") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("${note.title} (${note.subject})", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VaultAiAction.entries.forEach { act ->
                            Button(onClick = { onRunAiAction(note, act) }, enabled = !vaultAiState.isLoading) {
                                Text(act.label)
                            }
                        }
                    }
                    if (vaultAiState.isLoading) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Text("Analyzing note with Gemini AI...")
                        }
                    }
                    val display = vaultAiState.resultText ?: note.aiSummary
                    if (!display.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(display, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                        }
                    }
                    if (vaultAiState.error != null) {
                        Text(vaultAiState.error, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedNoteForAi = null
                    onDismissAiResult()
                }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun VaultNoteCard(
    note: VaultNote,
    onPin: () -> Unit,
    onFav: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAiClick: () -> Unit,
    onFlashcardsClick: () -> Unit
) {
    val focusColors = LocalFocusColors.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(20.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(note.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${note.subject}${if (note.chapter.isNotBlank()) " • ${note.chapter}" else ""} • ${VaultNoteType.fromRaw(note.noteType).label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(onClick = onPin) {
                    Icon(
                        if (note.pinned) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Pin note",
                        tint = if (note.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onFav) {
                    Icon(
                        if (note.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favorite note",
                        tint = if (note.favorite) focusColors.errorAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit note")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete note", tint = MaterialTheme.colorScheme.error)
                }
            }

            if (!note.imageUriString.isNullOrBlank()) {
                AsyncImage(
                    model = Uri.parse(note.imageUriString),
                    contentDescription = "Note attachment",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
            }

            if (note.content.isNotBlank()) {
                Text(note.content, style = MaterialTheme.typography.bodyMedium, maxLines = 5)
            }

            if (note.tags.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    note.tags.take(4).forEach { tag ->
                        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Text("#$tag", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onAiClick, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("AI Study Aid")
                }
                OutlinedButton(onClick = onFlashcardsClick, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Style, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Flashcards")
                }
            }
        }
    }
}

@Composable
private fun AddEditVaultNoteDialog(
    initial: VaultNote?,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String, String, VaultNoteType, String?) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var content by remember { mutableStateOf(initial?.content ?: "") }
    var subject by remember { mutableStateOf(initial?.subject ?: "Physics") }
    var chapter by remember { mutableStateOf(initial?.chapter ?: "") }
    var tagsCsv by remember { mutableStateOf(initial?.tagsCsv ?: "") }
    var noteType by remember { mutableStateOf(VaultNoteType.fromRaw(initial?.noteType)) }
    var imageUriString by remember { mutableStateOf(initial?.imageUriString) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) imageUriString = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Save to Knowledge Vault" else "Edit Vault Note") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true)
                OutlinedTextField(value = chapter, onValueChange = { chapter = it }, label = { Text("Chapter (optional)") }, singleLine = true)
                OutlinedTextField(value = tagsCsv, onValueChange = { tagsCsv = it }, label = { Text("Tags (comma-separated)") }, singleLine = true)
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Note content, key points, or formulas") },
                    minLines = 3,
                    maxLines = 6
                )
                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (imageUriString == null) "Attach Photo (Photo Picker)" else "Change Attached Photo")
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VaultNoteType.entries.forEach { t ->
                        FilterChip(selected = noteType == t, onClick = { noteType = t }, label = { Text(t.label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, content, subject, chapter, tagsCsv, noteType, imageUriString) },
                enabled = title.isNotBlank() || content.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
