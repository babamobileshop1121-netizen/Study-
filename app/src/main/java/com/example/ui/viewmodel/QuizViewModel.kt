package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.StudyAiRepository
import com.example.data.model.FlashcardItem
import com.example.data.model.GeneratedQuiz
import com.example.data.model.QuizQuestion
import com.example.data.model.VaultNote
import com.example.data.model.VaultNoteType
import com.example.data.repository.StudyRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface QuizUiState {
    data object Idle : QuizUiState
    data object Generating : QuizUiState
    data class Playing(
        val quiz: GeneratedQuiz,
        val currentIndex: Int,
        val selectedOptionIndex: Int?,
        val answerChecked: Boolean,
        val correctCount: Int,
        val wrongQuestionSnippets: List<String> = emptyList()
    ) : QuizUiState

    data class Completed(
        val quiz: GeneratedQuiz,
        val correctCount: Int,
        val totalCount: Int,
        val coinsEarned: Long
    ) : QuizUiState

    data class Error(val message: String) : QuizUiState
}

class QuizViewModel(
    private val aiRepository: StudyAiRepository,
    private val studyRepository: StudyRepository,
    private val currentUserId: String,
    private val isGuest: Boolean
) : ViewModel() {

    private val _uiState = MutableStateFlow<QuizUiState>(QuizUiState.Idle)
    val uiState: StateFlow<QuizUiState> = _uiState.asStateFlow()

    private val _actionStatus = MutableStateFlow<String?>(null)
    val actionStatus: StateFlow<String?> = _actionStatus.asStateFlow()

    fun clearActionStatus() {
        _actionStatus.value = null
    }

    fun generateQuiz(
        context: Context,
        subject: String,
        topic: String,
        questionCount: Int,
        difficulty: String,
        imageUri: Uri?,
        includeDeepSummary: Boolean
    ) {
        if (subject.isBlank()) {
            _uiState.value = QuizUiState.Error("Please select or enter a subject.")
            return
        }
        if (imageUri == null && topic.isBlank()) {
            _uiState.value = QuizUiState.Error("Enter a topic or pick a photo of your study notes.")
            return
        }

        viewModelScope.launch {
            _uiState.value = QuizUiState.Generating
            try {
                val bitmap = imageUri?.let { aiRepository.loadSafeBitmap(context, it) }
                if (imageUri != null && bitmap == null) {
                    _uiState.value = QuizUiState.Error("Could not read selected image. Please try another photo.")
                    return@launch
                }
                val quiz = aiRepository.generateQuiz(
                    subject = subject.trim(),
                    topic = topic.trim(),
                    questionCount = questionCount.coerceIn(3, 15),
                    difficulty = difficulty,
                    bitmap = bitmap,
                    includeDeepSummary = includeDeepSummary
                )
                _uiState.value = QuizUiState.Playing(
                    quiz = quiz,
                    currentIndex = 0,
                    selectedOptionIndex = null,
                    answerChecked = false,
                    correctCount = 0
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Quiz generation timed out", e)
                _uiState.value = QuizUiState.Error("AI quiz generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Quiz generation failed", e)
                _uiState.value = QuizUiState.Error(e.localizedMessage ?: "Failed to generate quiz.")
            }
        }
    }

    fun selectOption(index: Int) {
        val state = _uiState.value as? QuizUiState.Playing ?: return
        if (state.answerChecked) return
        _uiState.value = state.copy(selectedOptionIndex = index)
    }

    fun checkAnswer() {
        val state = _uiState.value as? QuizUiState.Playing ?: return
        val selected = state.selectedOptionIndex ?: return
        if (state.answerChecked) return
        val question = state.quiz.questions[state.currentIndex]
        val isCorrect = selected == question.correctIndex
        val updatedWrong = if (!isCorrect) {
            state.wrongQuestionSnippets + question.question.take(90)
        } else {
            state.wrongQuestionSnippets
        }
        _uiState.value = state.copy(
            answerChecked = true,
            correctCount = if (isCorrect) state.correctCount + 1 else state.correctCount,
            wrongQuestionSnippets = updatedWrong
        )
    }

    fun nextQuestionOrFinish() {
        val state = _uiState.value as? QuizUiState.Playing ?: return
        val nextIndex = state.currentIndex + 1
        if (nextIndex < state.quiz.questions.size) {
            _uiState.value = state.copy(
                currentIndex = nextIndex,
                selectedOptionIndex = null,
                answerChecked = false
            )
        } else {
            finishQuiz(state)
        }
    }

    private fun finishQuiz(state: QuizUiState.Playing) {
        viewModelScope.launch {
            val total = state.quiz.questions.size
            val wrongSummary = state.wrongQuestionSnippets.take(3).joinToString(" | ")
            val result = studyRepository.recordQuizCompletion(
                isGuest = isGuest,
                subject = state.quiz.subject,
                topic = state.quiz.topic,
                difficulty = state.quiz.difficulty,
                questionCount = total,
                correctCount = state.correctCount,
                fromPhoto = state.quiz.fromPhoto,
                wrongTopicsSummary = wrongSummary
            )
            val coins = result.getOrElse { (state.correctCount * 10L) + 15L }
            _uiState.value = QuizUiState.Completed(
                quiz = state.quiz,
                correctCount = state.correctCount,
                totalCount = total,
                coinsEarned = coins
            )
        }
    }

    fun saveQuestionToVault(subject: String, topic: String, question: QuizQuestion) {
        viewModelScope.launch {
            val answer = question.options.getOrElse(question.correctIndex) { "" }
            val note = VaultNote(
                userId = currentUserId,
                title = "${subject}: ${question.question.take(60)}",
                content = "Question:\n${question.question}\n\nCorrect Answer: $answer\n\nExplanation:\n${question.explanation}",
                subject = subject,
                chapter = topic,
                tagsCsv = "quiz,mcq",
                noteType = VaultNoteType.QUIZ_QUESTION.name
            )
            studyRepository.saveVaultNote(isGuest, note)
                .onSuccess { _actionStatus.value = "Question saved to Knowledge Vault!" }
                .onFailure { _actionStatus.value = it.localizedMessage ?: "Save failed" }
        }
    }

    fun createFlashcardsFromQuiz(quiz: GeneratedQuiz) {
        viewModelScope.launch {
            try {
                val cards = quiz.questions.take(6).map { q ->
                    val ans = q.options.getOrElse(q.correctIndex) { "" }
                    FlashcardItem(
                        userId = currentUserId,
                        subject = quiz.subject,
                        chapter = quiz.topic,
                        front = q.question,
                        back = "$ans\n\n${q.explanation}",
                        sourceLabel = "AI Quiz"
                    )
                }
                studyRepository.saveFlashcards(isGuest, cards)
                    .onSuccess { _actionStatus.value = "${cards.size} flashcards added to Revision Center!" }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _actionStatus.value = e.localizedMessage ?: "Could not save flashcards"
            }
        }
    }

    fun retakeQuiz() {
        val completed = _uiState.value as? QuizUiState.Completed ?: return
        _uiState.value = QuizUiState.Playing(
            quiz = completed.quiz,
            currentIndex = 0,
            selectedOptionIndex = null,
            answerChecked = false,
            correctCount = 0
        )
    }

    fun resetToGenerator() {
        _uiState.value = QuizUiState.Idle
    }

    private companion object {
        const val TAG = "QuizViewModel"
    }
}
