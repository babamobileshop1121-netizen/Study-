package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.CoachLanguage
import com.example.data.model.CoachReflection
import com.example.data.model.CoachStyle
import com.example.data.model.TutorPersona
import com.example.data.model.UserStudySettings
import com.example.ui.components.AdFreePill
import com.example.ui.components.CameraFileHelper
import com.example.ui.components.PersonalCoachPanel
import com.example.ui.theme.LocalFocusColors
import com.example.ui.viewmodel.CoachUiState
import com.example.ui.viewmodel.TutorViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiTutorScreen(
    tutorViewModel: TutorViewModel,
    settings: UserStudySettings,
    coachUiState: CoachUiState,
    reflections: List<CoachReflection>,
    onUpdateCoachPrefs: (CoachStyle, CoachLanguage, Int) -> Unit,
    onGenerateDailyBriefing: () -> Unit,
    onSubmitReflection: (String, String, String) -> Unit,
    onGenerateWeeklyReview: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val focusColors = LocalFocusColors.current
    val uiState by tutorViewModel.uiState.collectAsStateWithLifecycle()

    var activeTabIndex by remember { mutableIntStateOf(0) } // 0 = Chat Tutor, 1 = Personal Coach
    var inputText by remember { mutableStateOf("") }
    var attachedImageUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    val listState = rememberLazyListState()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) attachedImageUri = uri
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && pendingCameraUri != null) {
            attachedImageUri = pendingCameraUri
        }
    }

    LaunchedEffect(uiState.messages.size, uiState.streamingText) {
        if (activeTabIndex == 0 && uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.size - 1)
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_tutor_avatar),
                            contentDescription = "AI Study Tutor",
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                        Column {
                            Text(
                                if (activeTabIndex == 0) "AI Study Tutor" else "Personal AI Coach",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                if (activeTabIndex == 0) "${uiState.persona.title} • Unlimited" else "${CoachStyle.fromRaw(settings.coachStyle).label} • ${CoachLanguage.fromRaw(settings.coachLanguage).label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("tutor_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    AdFreePill(modifier = Modifier.padding(end = 4.dp))
                    if (activeTabIndex == 0) {
                        IconButton(
                            onClick = {
                                tutorViewModel.generateFlashcardsFromChat(uiState.persona.title, "Tutor Session")
                            },
                            modifier = Modifier.testTag("tutor_flashcards_button")
                        ) {
                            Icon(Icons.Default.Style, contentDescription = "Turn chat into flashcards")
                        }
                        IconButton(onClick = { tutorViewModel.clearChat() }) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Clear chat")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = activeTabIndex) {
                Tab(
                    selected = activeTabIndex == 0,
                    onClick = { activeTabIndex = 0 },
                    text = { Text("Chat Tutor") },
                    modifier = Modifier.testTag("tutor_mode_chat")
                )
                Tab(
                    selected = activeTabIndex == 1,
                    onClick = { activeTabIndex = 1 },
                    text = { Text("Personal Coach") },
                    modifier = Modifier.testTag("tutor_mode_coach")
                )
            }

            if (activeTabIndex == 1) {
                PersonalCoachPanel(
                    settings = settings,
                    coachUiState = coachUiState,
                    reflections = reflections,
                    onUpdatePrefs = onUpdateCoachPrefs,
                    onGenerateDailyBriefing = onGenerateDailyBriefing,
                    onSubmitReflection = onSubmitReflection,
                    onGenerateWeeklyReview = onGenerateWeeklyReview
                )
            } else {
                // Persona Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TutorPersona.entries.forEach { persona ->
                        FilterChip(
                            selected = uiState.persona == persona,
                            onClick = { tutorViewModel.selectPersona(persona) },
                            label = { Text(persona.title) },
                            modifier = Modifier.testTag("persona_${persona.name.lowercase()}")
                        )
                    }
                }

                if (uiState.infoBanner != null) {
                    Surface(
                        color = focusColors.success.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(uiState.infoBanner!!, color = focusColors.success, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { tutorViewModel.clearError() }) { Text("OK") }
                        }
                    }
                }

                // Messages List
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.messages, key = { it.id }) { msg ->
                        TutorChatBubble(
                            message = msg,
                            onSaveToVault = if (!msg.fromUser && msg.id != "welcome") {
                                { tutorViewModel.saveMessageToVault(msg) }
                            } else null
                        )
                    }

                    if (uiState.isStreaming) {
                        item {
                            TutorChatBubble(
                                message = ChatMessage(
                                    id = "streaming",
                                    fromUser = false,
                                    text = uiState.streamingText.ifBlank { "Thinking..." }
                                ),
                                onSaveToVault = null
                            )
                        }
                    }
                }

                if (uiState.messages.size <= 1 && !uiState.isStreaming) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "Explain Newton's 2nd Law step by step",
                            "Integration by parts samjhao Hinglish mein",
                            "प्रकाश संश्लेषण (Photosynthesis) सरल शब्दों में बताओ"
                        ).forEach { starter ->
                            AssistChip(
                                onClick = {
                                    tutorViewModel.sendMessage(context, starter, null)
                                },
                                label = { Text(starter, maxLines = 1) }
                            )
                        }
                    }
                }

                if (uiState.errorMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = uiState.errorMessage!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (attachedImageUri != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, MaterialTheme.colorScheme.secondary, RoundedCornerShape(12.dp))
                        ) {
                            AsyncImage(
                                model = attachedImageUri,
                                contentDescription = "Attached problem photo",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Photo attached", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        IconButton(onClick = { attachedImageUri = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Remove attached photo")
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .border(1.dp, focusColors.borderSubtle)
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("tutor_photo_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Pick photo")
                        }
                        IconButton(
                            onClick = {
                                val uri = CameraFileHelper.createTempImageUri(context)
                                pendingCameraUri = uri
                                cameraLauncher.launch(uri)
                            },
                            modifier = Modifier.testTag("tutor_camera_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Take photo")
                        }
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Ask in English, Hindi, or Hinglish...") },
                            maxLines = 4,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tutor_message_input")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = {
                                val txt = inputText
                                val img = attachedImageUri
                                inputText = ""
                                attachedImageUri = null
                                tutorViewModel.sendMessage(context, txt, img)
                            },
                            enabled = !uiState.isStreaming && (inputText.isNotBlank() || attachedImageUri != null),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("tutor_send_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send message",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TutorChatBubble(
    message: ChatMessage,
    onSaveToVault: (() -> Unit)?
) {
    val focusColors = LocalFocusColors.current
    val align = if (message.fromUser) Alignment.End else Alignment.Start

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = align
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.fromUser) 18.dp else 4.dp,
                bottomEnd = if (message.fromUser) 4.dp else 18.dp
            ),
            color = if (message.fromUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier
                    .border(
                        1.dp,
                        if (message.fromUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else focusColors.borderSubtle,
                        RoundedCornerShape(18.dp)
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!message.imageUriString.isNullOrBlank()) {
                    AsyncImage(
                        model = Uri.parse(message.imageUriString),
                        contentDescription = "Uploaded problem image",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (message.fromUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                if (onSaveToVault != null) {
                    TextButton(
                        onClick = onSaveToVault,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save to Vault", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
