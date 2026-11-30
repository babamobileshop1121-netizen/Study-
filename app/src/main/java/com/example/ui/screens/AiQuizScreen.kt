package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.QuizHistoryItem
import com.example.data.model.UserProfile
import com.example.ui.components.CameraFileHelper
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFocusColors
import com.example.ui.viewmodel.QuizPresetRequest
import com.example.ui.viewmodel.QuizUiState
import com.example.ui.viewmodel.QuizViewModel

@Composable
fun AiQuizScreen(
    quizViewModel: QuizViewModel,
    profile: UserProfile,
    quizHistory: List<QuizHistoryItem>,
    presetRequest: QuizPresetRequest? = null,
    onConsumePreset: () -> Unit = {}
) {
    val context = LocalContext.current
    val focusColors = LocalFocusColors.current
    val uiState by quizViewModel.uiState.collectAsStateWithLifecycle()
    val actionStatus by quizViewModel.actionStatus.collectAsStateWithLifecycle()
    val hasDeepScanner = profile.hasItem(UserProfile.ITEM_UNLIMITED_SCANNER)

    var subject by remember { mutableStateOf("Physics") }
    var topic by remember { mutableStateOf("") }
    var questionCount by remember { mutableIntStateOf(5) }
    var difficulty by remember { mutableStateOf("Medium") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(presetRequest?.nonce) {
        if (presetRequest != null) {
            subject = presetRequest.subject.ifBlank { "Physics" }
            topic = presetRequest.topic
            difficulty = presetRequest.difficulty
            quizViewModel.resetToGenerator()
            onConsumePreset()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) selectedImageUri = uri
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && pendingCameraUri != null) {
            selectedImageUri = pendingCameraUri
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (actionStatus != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = focusColors.success.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(actionStatus!!, style = MaterialTheme.typography.bodyMedium, color = focusColors.success)
                            TextButton(onClick = { quizViewModel.clearActionStatus() }) { Text("OK") }
                        }
                    }
                }
            }

            when (val state = uiState) {
                is QuizUiState.Idle, is QuizUiState.Error -> {
                    item {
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_quiz_scanner),
                                        contentDescription = "AI Photo-to-Quiz scanner",
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(14.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("AI Photo-to-Quiz Generator", style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            if (hasDeepScanner) {
                                                "Pro Scanner Active: Includes key notes summary"
                                            } else {
                                                "Generate MCQs from any topic or textbook photo"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (hasDeepScanner) focusColors.gold else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // Photo Picker + Camera buttons
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("quiz_pick_photo_button"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Pick Notes")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val uri = CameraFileHelper.createTempImageUri(context)
                                            pendingCameraUri = uri
                                            cameraLauncher.launch(uri)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("quiz_camera_button"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Take Photo")
                                    }
                                }

                                if (selectedImageUri != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(150.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .border(1.dp, MaterialTheme.colorScheme.secondary, RoundedCornerShape(16.dp))
                                    ) {
                                        AsyncImage(
                                            model = selectedImageUri,
                                            contentDescription = "Selected study notes photo",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                        IconButton(
                                            onClick = { selectedImageUri = null },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .background(
                                                    MaterialTheme.colorScheme.background.copy(alpha = 0.75f),
                                                    RoundedCornerShape(50)
                                                )
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Remove photo")
                                        }
                                    }
                                }

                                Text("Subject", style = MaterialTheme.typography.labelLarge)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    (listOf("Physics", "Math", "Chemistry", "Biology", "Computer Science", "History") + subject)
                                        .distinct()
                                        .forEach { s ->
                                            FilterChip(
                                                selected = subject == s,
                                                onClick = { subject = s },
                                                label = { Text(s) }
                                            )
                                        }
                                }

                                OutlinedTextField(
                                    value = topic,
                                    onValueChange = { topic = it },
                                    label = {
                                        Text(
                                            if (selectedImageUri != null) {
                                                "Optional focus instructions"
                                            } else {
                                                "Topic (e.g., Thermodynamics, Calculus)"
                                            }
                                        )
                                    },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("quiz_topic_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Questions", style = MaterialTheme.typography.labelLarge)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf(5, 10, 15).forEach { cnt ->
                                                FilterChip(
                                                    selected = questionCount == cnt,
                                                    onClick = { questionCount = cnt },
                                                    label = { Text("$cnt") }
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1.3f)) {
                                        Text("Difficulty", style = MaterialTheme.typography.labelLarge)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf("Easy", "Medium", "Hard").forEach { diff ->
                                                FilterChip(
                                                    selected = difficulty == diff,
                                                    onClick = { difficulty = diff },
                                                    label = { Text(diff) }
                                                )
                                            }
                                        }
                                    }
                                }

                                if (state is QuizUiState.Error) {
                                    Text(
                                        text = state.message,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }

                                Button(
                                    onClick = {
                                        quizViewModel.generateQuiz(
                                            context = context,
                                            subject = subject,
                                            topic = topic,
                                            questionCount = questionCount,
                                            difficulty = difficulty,
                                            imageUri = selectedImageUri,
                                            includeDeepSummary = hasDeepScanner
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("generate_quiz_button"),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Generate AI Quiz")
                                }
                            }
                        }
                    }

                    if (quizHistory.isNotEmpty()) {
                        item {
                            Text("Recent Quiz History", style = MaterialTheme.typography.titleLarge)
                        }
                        items(quizHistory.take(10), key = { it.id }) { item ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(16.dp))
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${item.subject} • ${item.topic}",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            "${item.correctCount}/${item.questionCount} correct • ${item.difficulty}" +
                                                if (item.fromPhoto) " • Photo Scan" else "",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        "${item.accuracyPercent}%",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = if (item.accuracyPercent >= 70) focusColors.success else focusColors.gold,
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                }
                            }
                        }
                    }
                }

                is QuizUiState.Generating -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(22.dp))
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator()
                                Text("Crafting your $subject quiz...", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Analyzing key concepts and writing detailed explanations.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is QuizUiState.Playing -> {
                    item {
                        val question = state.quiz.questions[state.currentIndex]
                        val progress = (state.currentIndex + 1).toFloat() / state.quiz.questions.size

                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(22.dp))
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Question ${state.currentIndex + 1} of ${state.quiz.questions.size}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            "Score: ${state.correctCount}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = focusColors.gold
                                        )
                                        IconButton(
                                            onClick = {
                                                quizViewModel.saveQuestionToVault(
                                                    state.quiz.subject,
                                                    state.quiz.topic,
                                                    question
                                                )
                                            }
                                        ) {
                                            Icon(Icons.Default.BookmarkAdd, contentDescription = "Save question to Vault")
                                        }
                                    }
                                }

                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50))
                                )

                                Text(
                                    text = question.question,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                question.options.forEachIndexed { idx, optionText ->
                                    val isSelected = state.selectedOptionIndex == idx
                                    val isCorrectOpt = idx == question.correctIndex
                                    val borderColor = when {
                                        state.answerChecked && isCorrectOpt -> focusColors.success
                                        state.answerChecked && isSelected && !isCorrectOpt -> MaterialTheme.colorScheme.error
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        else -> focusColors.borderSubtle
                                    }
                                    val bgColor = when {
                                        state.answerChecked && isCorrectOpt -> focusColors.success.copy(alpha = 0.14f)
                                        state.answerChecked && isSelected && !isCorrectOpt -> MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                    val labelChar = ('A' + idx)

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(bgColor)
                                            .border(1.5.dp, borderColor, RoundedCornerShape(14.dp))
                                            .clickable(enabled = !state.answerChecked) {
                                                quizViewModel.selectOption(idx)
                                            }
                                            .padding(14.dp)
                                            .testTag("quiz_option_$idx"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "$labelChar.",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = optionText,
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                if (state.answerChecked) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                "Explanation",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            Text(
                                                question.explanation,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (!state.answerChecked) {
                                            quizViewModel.checkAnswer()
                                        } else {
                                            quizViewModel.nextQuestionOrFinish()
                                        }
                                    },
                                    enabled = state.selectedOptionIndex != null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("quiz_action_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(
                                        when {
                                            !state.answerChecked -> "Check Answer"
                                            state.currentIndex + 1 < state.quiz.questions.size -> "Next Question"
                                            else -> "Finish & Claim Coins"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                is QuizUiState.Completed -> {
                    item {
                        val accuracy = ((state.correctCount * 100) / state.totalCount.coerceAtLeast(1))
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .border(1.dp, focusColors.borderSubtle, RoundedCornerShape(24.dp))
                                    .padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    Icons.Default.EmojiEvents,
                                    contentDescription = "Quiz complete",
                                    tint = focusColors.gold,
                                    modifier = Modifier.size(54.dp)
                                )
                                Text("Quiz Complete!", style = MaterialTheme.typography.headlineMedium)
                                Text(
                                    "${state.correctCount} / ${state.totalCount} Correct ($accuracy%)",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = focusColors.success
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = focusColors.gold.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        "+${state.coinsEarned} Focus Coins Earned",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = focusColors.gold,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                }

                                if (!state.quiz.notesSummary.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text("AI Notes Summary", style = MaterialTheme.typography.labelLarge)
                                            Text(state.quiz.notesSummary, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = { quizViewModel.createFlashcardsFromQuiz(state.quiz) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Default.Style, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save as Revision Flashcards")
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { quizViewModel.retakeQuiz() },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Retake")
                                    }
                                    Button(
                                        onClick = { quizViewModel.resetToGenerator() },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("quiz_new_button")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("New Quiz")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
