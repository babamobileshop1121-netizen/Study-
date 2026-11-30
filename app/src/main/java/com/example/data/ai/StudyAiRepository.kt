package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.data.model.ChatMessage
import com.example.data.model.CoachLanguage
import com.example.data.model.CoachStyle
import com.example.data.model.FlashcardItem
import com.example.data.model.GeneratedQuiz
import com.example.data.model.QuizQuestion
import com.example.data.model.TutorPersona
import com.example.domain.logic.ChapterMasteryEvaluation
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max

private const val TAG = "StudyAiRepo"

enum class VaultAiAction(val label: String, val instruction: String) {
    SUMMARY("Summary", "Write a crisp 3-5 sentence clear summary of these notes."),
    KEY_POINTS("Key Points", "Extract the top 5-7 high-yield bullet key points for quick revision."),
    FORMULAS("Formulas & Rules", "List all formulas, definitions, laws, or structured rules mentioned or implied in the material."),
    PRACTICE_QS("Practice Qs", "Create 3 short self-test practice questions with concise answers.")
}

class StudyAiRepository {

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Short quiz title"),
            "notesSummary" to Schema.string("Optional 2-3 sentence key takeaway summary of the material"),
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string("Clear multiple choice question"),
                        "options" to Schema.array(
                            items = Schema.string("Answer option text"),
                            description = "Exactly 4 concise answer options"
                        ),
                        "correctIndex" to Schema.integer("Zero-based index (0 to 3) of the correct option"),
                        "explanation" to Schema.string("Clear 1-2 sentence explanation of why the answer is right")
                    )
                ),
                description = "List of generated multiple-choice questions"
            )
        ),
        optionalProperties = listOf("notesSummary")
    )

    private val flashcardsSchema = Schema.obj(
        properties = mapOf(
            "flashcards" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "front" to Schema.string("Concise question, concept prompt, or formula name"),
                        "back" to Schema.string("Clear, direct answer, formula, or key explanation")
                    )
                ),
                description = "List of 4 to 6 high-yield study flashcards"
            )
        )
    )

    private val quizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizSchema
                temperature = 0.4f
            }
        )
    }

    private val flashcardModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = flashcardsSchema
                temperature = 0.35f
            }
        )
    }

    private val generalTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.5f
            }
        )
    }

    private fun tutorModelFor(persona: TutorPersona) = Firebase.ai.generativeModel(
        modelName = "gemini-3.8-flash",
        systemInstruction = content { text(persona.systemPrompt) },
        generationConfig = generationConfig {
            temperature = 0.6f
        }
    )

    suspend fun loadSafeBitmap(context: Context, uri: Uri, maxDim: Int = 1280): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val original = BitmapFactory.decodeStream(stream) ?: return@use null
                    val width = original.width
                    val height = original.height
                    val largest = max(width, height)
                    if (largest <= maxDim) return@use original
                    val scale = maxDim.toFloat() / largest.toFloat()
                    val targetW = (width * scale).toInt().coerceAtLeast(1)
                    val targetH = (height * scale).toInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(original, targetW, targetH, true).also {
                        if (it !== original) original.recycle()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode image uri", e)
                null
            }
        }

    suspend fun generateQuiz(
        subject: String,
        topic: String,
        questionCount: Int,
        difficulty: String,
        bitmap: Bitmap?,
        includeDeepSummary: Boolean
    ): GeneratedQuiz {
        val promptText = buildString {
            appendLine("Generate exactly $questionCount high-quality multiple-choice questions for a student.")
            appendLine("Subject: $subject")
            if (topic.isNotBlank()) appendLine("Topic / Focus: $topic")
            appendLine("Difficulty: $difficulty")
            if (bitmap != null) {
                appendLine("Base all questions directly on the concepts, diagrams, equations, or handwritten notes shown in the attached image.")
            }
            if (includeDeepSummary) {
                appendLine("Also include a concise, high-yield 'notesSummary' extracting the core formulas/definitions.")
            }
            appendLine("Every question MUST have exactly 4 distinct options and a valid correctIndex in 0..3.")
        }

        val response = withTimeout(60_000L) {
            if (bitmap != null) {
                quizModel.generateContent(
                    content {
                        image(bitmap)
                        text(promptText)
                    }
                )
            } else {
                quizModel.generateContent(promptText)
            }
        }

        val jsonText = response.text ?: throw IllegalStateException("AI returned an empty quiz response.")
        val root = JSONObject(jsonText)
        val title = root.optString("title", "$subject Quiz").ifBlank { "$subject Quiz" }
        val notesSummary = root.optString("notesSummary", "").takeIf { it.isNotBlank() }
        val arr = root.getJSONArray("questions")
        val questions = (0 until arr.length()).map { idx ->
            val qObj = arr.getJSONObject(idx)
            val optsJson = qObj.getJSONArray("options")
            val opts = (0 until optsJson.length()).map { oIdx -> optsJson.getString(oIdx) }
                .take(4)
                .let { list ->
                    if (list.size >= 4) list else list + List(4 - list.size) { "Option ${it + list.size + 1}" }
                }
            val correctIdx = qObj.optInt("correctIndex", 0).coerceIn(0, 3)
            QuizQuestion(
                question = qObj.getString("question"),
                options = opts,
                correctIndex = correctIdx,
                explanation = qObj.optString("explanation", "Review this concept in your study notes.")
            )
        }
        if (questions.isEmpty()) {
            throw IllegalStateException("No questions were generated. Try another topic or clearer photo.")
        }

        return GeneratedQuiz(
            title = title,
            subject = subject,
            topic = topic.ifBlank { if (bitmap != null) "Scanned Notes" else subject },
            difficulty = difficulty,
            fromPhoto = bitmap != null,
            questions = questions,
            notesSummary = notesSummary
        )
    }

    suspend fun generateFlashcards(
        subject: String,
        chapter: String,
        sourceText: String,
        sourceLabel: String,
        count: Int = 5
    ): List<FlashcardItem> {
        val trimmedSource = sourceText.trim().take(3500)
        require(trimmedSource.isNotBlank()) { "Provide notes, quiz context, or chat content to build flashcards." }
        val prompt = buildString {
            appendLine("Create $count crisp active-recall flashcards for a student.")
            appendLine("Subject: $subject")
            appendLine("Chapter / Topic: $chapter")
            appendLine("Source material:")
            appendLine(trimmedSource)
            appendLine("Each card must have a focused 'front' question/term and a clear, concise 'back' explanation/formula.")
        }
        val response = withTimeout(45_000L) {
            flashcardModel.generateContent(prompt)
        }
        val jsonText = response.text ?: throw IllegalStateException("AI returned empty flashcards.")
        val root = JSONObject(jsonText)
        val arr = root.getJSONArray("flashcards")
        val parsed = (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.getJSONObject(idx)
            val front = obj.optString("front").trim()
            val back = obj.optString("back").trim()
            if (front.isNotBlank() && back.isNotBlank()) {
                FlashcardItem(
                    subject = subject.ifBlank { "General" },
                    chapter = chapter.ifBlank { "Revision" },
                    front = front,
                    back = back,
                    sourceLabel = sourceLabel
                )
            } else null
        }
        if (parsed.isEmpty()) throw IllegalStateException("No valid flashcards generated.")
        return parsed
    }

    suspend fun analyzeWeakChapter(evaluation: ChapterMasteryEvaluation): String {
        val stat = evaluation.stat
        val prompt = buildString {
            appendLine("You are a study diagnostics coach. Give a concise, practical 2-part analysis (under 110 words total):")
            appendLine("1. Likely Common Mistake Pattern")
            appendLine("2. Concrete 2-Step Next Action")
            appendLine("Verified student telemetry (DO NOT invent extra history):")
            appendLine("- Subject: ${stat.subject}")
            appendLine("- Chapter: ${stat.chapter}")
            appendLine("- Mastery Estimate: ${evaluation.masteryPercent}% (${evaluation.category.label})")
            appendLine("- Quiz Questions Answered: ${stat.correctAnswers}/${stat.totalQuestions} across ${stat.quizAttempts} attempts")
            appendLine("- Revision Ratings: Easy=${stat.revisionEasyCount}, Medium=${stat.revisionMediumCount}, Difficult=${stat.revisionDifficultCount}")
            if (stat.wrongTopicsSummary.isNotBlank()) {
                appendLine("- Incorrect questions observed: ${stat.wrongTopicsSummary.take(400)}")
            }
        }
        val res = withTimeout(35_000L) { generalTextModel.generateContent(prompt) }
        return res.text?.trim().orEmpty().ifBlank {
            "Review core definitions in ${stat.chapter}, then solve a 5-question Easy practice quiz before retrying."
        }
    }

    private fun coachGroundRules(style: CoachStyle, language: CoachLanguage, availableMinutes: Int): String = """
        You are the Personal AI Study Coach inside FocusStudy AI.
        COACH STYLE: ${style.label} — ${style.directive}
        OUTPUT LANGUAGE: Respond strictly in ${language.label} (if Hinglish, write natural conversational Hindi+English in Roman script; if Hindi, write natural Devanagari Hindi; if English, clear English).
        DAILY BUDGET: Student has ~$availableMinutes minutes available today. Recommend realistic tasks fitting inside that budget.
        STRICT ANTI-FABRICATION RULE: Base every statement ONLY on the verified telemetry supplied below. NEVER invent, guess, or pretend the student completed chapters, quizzes, scores, or streaks that are missing or 0. If data is sparse, acknowledge it honestly and propose a gentle starting step.
        Keep the response scannable with short bullet points (max ~150 words).
    """.trimIndent()

    suspend fun generateCoachDailyBriefing(
        style: CoachStyle,
        language: CoachLanguage,
        availableMinutes: Int,
        telemetrySummary: String
    ): String {
        val prompt = buildString {
            appendLine(coachGroundRules(style, language, availableMinutes))
            appendLine("\nTASK: Write today's Morning/Daily Study Briefing. Include:")
            appendLine("- Honest recognition of current streak/recent pace and any missed sessions (compassionate, constructive adjustment, never shaming)")
            appendLine("- Top 2-3 realistic priorities fitting within $availableMinutes min")
            appendLine("- 1 brief mindset tip")
            appendLine("\nVERIFIED TELEMETRY:")
            appendLine(telemetrySummary)
        }
        val res = withTimeout(40_000L) { generalTextModel.generateContent(prompt) }
        return res.text?.trim().orEmpty().ifBlank { "Let's focus on one high-priority chapter within your $availableMinutes min budget today." }
    }

    suspend fun generateCoachReflectionFeedback(
        style: CoachStyle,
        language: CoachLanguage,
        availableMinutes: Int,
        completedToday: String,
        feltDifficult: String,
        focusTomorrow: String,
        telemetrySummary: String
    ): String {
        val prompt = buildString {
            appendLine(coachGroundRules(style, language, availableMinutes))
            appendLine("\nTASK: Respond to the student's End-of-Day Reflection constructively.")
            appendLine("Student Reflection:")
            appendLine("- What went well / completed: ${completedToday.ifBlank { "Not specified" }}")
            appendLine("- What felt difficult: ${feltDifficult.ifBlank { "None noted" }}")
            appendLine("- Planned focus for tomorrow: ${focusTomorrow.ifBlank { "Not specified" }}")
            appendLine("\nVERIFIED TELEMETRY:")
            appendLine(telemetrySummary)
        }
        val res = withTimeout(40_000L) { generalTextModel.generateContent(prompt) }
        return res.text?.trim().orEmpty().ifBlank { "Solid reflection. Keep tomorrow's first study block short and well-defined." }
    }

    suspend fun generateCoachWeeklyReview(
        style: CoachStyle,
        language: CoachLanguage,
        availableMinutes: Int,
        telemetrySummary: String
    ): String {
        val prompt = buildString {
            appendLine(coachGroundRules(style, language, availableMinutes))
            appendLine("\nTASK: Provide a structured Weekly Study Review covering strictly:")
            appendLine("1. Verified Achievements (only numbers present in telemetry)")
            appendLine("2. Key Weak Areas / Bottlenecks needing attention")
            appendLine("3. Exactly 3 Concrete Priorities for Next Week")
            appendLine("\nVERIFIED TELEMETRY:")
            appendLine(telemetrySummary)
        }
        val res = withTimeout(40_000L) { generalTextModel.generateContent(prompt) }
        return res.text?.trim().orEmpty().ifBlank { "Focus next week on completing 1 short session daily and reviewing due flashcards." }
    }

    suspend fun generateVaultNoteStudyAid(
        action: VaultAiAction,
        subject: String,
        chapter: String,
        noteContent: String,
        bitmap: Bitmap?
    ): String {
        val prompt = buildString {
            appendLine("Help a student study from their saved Knowledge Vault note.")
            appendLine("Action requested: ${action.label} — ${action.instruction}")
            appendLine("Subject: $subject | Chapter: ${chapter.ifBlank { "General" }}")
            if (noteContent.isNotBlank()) {
                appendLine("Saved Note Content:")
                appendLine(noteContent.take(3500))
            }
            if (bitmap != null) {
                appendLine("Also analyze any equations, diagrams, or handwritten notes in the attached image.")
            }
        }
        val response = withTimeout(45_000L) {
            if (bitmap != null) {
                generalTextModel.generateContent(
                    content {
                        image(bitmap)
                        text(prompt)
                    }
                )
            } else {
                generalTextModel.generateContent(prompt)
            }
        }
        return response.text?.trim().orEmpty().ifBlank {
            "Could not extract study aid from this note. Add more detail and try again."
        }
    }

    fun streamTutorReply(
        persona: TutorPersona,
        historyMessages: List<ChatMessage>,
        latestPrompt: String,
        latestBitmap: Bitmap?
    ): Flow<String> = flow {
        val model = tutorModelFor(persona)
        val historyContent: List<Content> = historyMessages
            .takeLast(10)
            .filter { it.text.isNotBlank() }
            .map { msg ->
                content(role = if (msg.fromUser) "user" else "model") {
                    text(msg.text)
                }
            }

        val chat = model.startChat(history = historyContent)
        val userContent = content("user") {
            if (latestBitmap != null) image(latestBitmap)
            text(latestPrompt.ifBlank { "Please analyze and solve the problem shown in this image step by step." })
        }

        val buffer = StringBuilder()
        withTimeout(60_000L) {
            chat.sendMessageStream(userContent).collect { chunk ->
                val chunkText = chunk.text.orEmpty()
                if (chunkText.isNotEmpty()) {
                    buffer.append(chunkText)
                    emit(buffer.toString())
                }
            }
        }
        if (buffer.isBlank()) {
            throw IllegalStateException("AI Tutor returned an empty response.")
        }
    }
}
