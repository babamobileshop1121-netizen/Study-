package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.StudyAiRepository
import com.example.data.model.ChatMessage
import com.example.data.model.TutorPersona
import com.example.data.model.VaultNote
import com.example.data.model.VaultNoteType
import com.example.data.repository.StudyRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class TutorUiState(
    val persona: TutorPersona = TutorPersona.STUDY_TUTOR,
    val messages: List<ChatMessage> = listOf(
        ChatMessage(
            id = "welcome",
            fromUser = false,
            text = "Namaste! I'm your FocusStudy AI Tutor. Ask any doubt in English, Hindi, or Hinglish — or attach a photo of your textbook or handwritten problem!"
        )
    ),
    val isStreaming: Boolean = false,
    val streamingText: String = "",
    val errorMessage: String? = null,
    val infoBanner: String? = null
)

class TutorViewModel(
    private val aiRepository: StudyAiRepository,
    private val studyRepository: StudyRepository,
    private val currentUserId: String,
    private val isGuest: Boolean
) : ViewModel() {

    private val _uiState = MutableStateFlow(TutorUiState())
    val uiState: StateFlow<TutorUiState> = _uiState.asStateFlow()

    fun selectPersona(persona: TutorPersona) {
        _uiState.update { it.copy(persona = persona, errorMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, infoBanner = null) }
    }

    fun clearChat() {
        _uiState.update {
            TutorUiState(persona = it.persona)
        }
    }

    fun saveMessageToVault(message: ChatMessage) {
        viewModelScope.launch {
            val firstLine = message.text.lineSequence().firstOrNull { it.isNotBlank() }?.take(60) ?: "AI Tutor Note"
            val note = VaultNote(
                userId = currentUserId,
                title = firstLine,
                content = message.text,
                subject = _uiState.value.persona.title,
                chapter = "Tutor Explanation",
                tagsCsv = "tutor,explanation",
                noteType = VaultNoteType.AI_EXPLANATION.name,
                imageUriString = message.imageUriString
            )
            studyRepository.saveVaultNote(isGuest, note)
                .onSuccess {
                    _uiState.update { it.copy(infoBanner = "Saved explanation to Knowledge Vault!") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Save failed") }
                }
        }
    }

    fun generateFlashcardsFromChat(subject: String, chapter: String) {
        val transcript = _uiState.value.messages
            .filter { it.id != "welcome" && it.text.isNotBlank() }
            .takeLast(8)
            .joinToString("\n\n") { (if (it.fromUser) "Student: " else "Tutor: ") + it.text }
        if (transcript.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Ask a study question first to turn it into flashcards!") }
            return
        }
        viewModelScope.launch {
            try {
                val cards = aiRepository.generateFlashcards(
                    subject = subject.ifBlank { "General" },
                    chapter = chapter.ifBlank { "Tutor Session" },
                    sourceText = transcript,
                    sourceLabel = "AI Tutor"
                ).map { it.copy(userId = currentUserId) }
                studyRepository.saveFlashcards(isGuest, cards)
                    .onSuccess {
                        _uiState.update { it.copy(infoBanner = "${cards.size} flashcards added to Revision Center!") }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Flashcard generation failed") }
            }
        }
    }

    fun sendMessage(context: Context, prompt: String, imageUri: Uri?) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty() && imageUri == null) return
        if (_uiState.value.isStreaming) return

        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            fromUser = true,
            text = trimmed.ifEmpty { "Solve the problem in this photo step-by-step." },
            imageUriString = imageUri?.toString()
        )
        val historySnapshot = _uiState.value.messages
        val activePersona = _uiState.value.persona

        _uiState.update {
            it.copy(
                messages = it.messages + userMsg,
                isStreaming = true,
                streamingText = "",
                errorMessage = null
            )
        }

        viewModelScope.launch {
            try {
                val bitmap = imageUri?.let { aiRepository.loadSafeBitmap(context, it) }
                var finalReply = ""
                aiRepository.streamTutorReply(
                    persona = activePersona,
                    historyMessages = historySnapshot,
                    latestPrompt = userMsg.text,
                    latestBitmap = bitmap
                ).collect { accumulated ->
                    finalReply = accumulated
                    _uiState.update { it.copy(streamingText = accumulated) }
                }

                val aiMsg = ChatMessage(
                    id = UUID.randomUUID().toString(),
                    fromUser = false,
                    text = finalReply
                )
                _uiState.update {
                    it.copy(
                        messages = it.messages + aiMsg,
                        isStreaming = false,
                        streamingText = ""
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Tutor stream timed out", e)
                _uiState.update {
                    it.copy(
                        isStreaming = false,
                        streamingText = "",
                        errorMessage = "Response timed out. Please try again."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor stream failed", e)
                _uiState.update {
                    it.copy(
                        isStreaming = false,
                        streamingText = "",
                        errorMessage = e.localizedMessage ?: "Failed to get AI Tutor reply."
                    )
                }
            }
        }
    }

    private companion object {
        const val TAG = "TutorViewModel"
    }
}
