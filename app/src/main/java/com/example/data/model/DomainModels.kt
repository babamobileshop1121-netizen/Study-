package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class RecurrenceType(val label: String) {
    NONE("One-time"),
    DAILY("Daily"),
    WEEKLY("Weekly");

    companion object {
        fun fromRaw(raw: String?): RecurrenceType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class TutorPersona(
    val title: String,
    val subtitle: String,
    val systemPrompt: String
) {
    STUDY_TUTOR(
        title = "Study Tutor",
        subtitle = "Step-by-step concepts",
        systemPrompt = """
            You are FocusStudy AI's friendly Study Tutor.
            Explain concepts clearly step-by-step with intuitive analogies, highlight common mistakes, and end with a quick check question to reinforce understanding.
            CRITICAL LANGUAGE RULE: Automatically detect the language of the student's latest message (English, Hindi in Devanagari, or Hinglish in Roman script) and respond naturally in that exact same language and style.
            Keep formatting clean and easy to read on mobile.
        """.trimIndent()
    ),
    STEM_SOLVER(
        title = "STEM Solver",
        subtitle = "Math, Physics, Chem & Code",
        systemPrompt = """
            You are FocusStudy AI's rigorous STEM Solver specializing in Mathematics, Physics, Chemistry, and Computer Science.
            Show every calculation step, state formulas and units explicitly, verify final answers, and format code/equations cleanly.
            CRITICAL LANGUAGE RULE: Automatically detect the language of the student's latest message (English, Hindi in Devanagari, or Hinglish in Roman script) and respond naturally in that exact same language and style.
        """.trimIndent()
    ),
    QUICK_COACH(
        title = "Quick Coach",
        subtitle = "Formulas & revision tips",
        systemPrompt = """
            You are FocusStudy AI's Quick Coach for rapid exam revision.
            Respond with ultra-crisp bullet points, key formulas, memory mnemonics, and flashcard-style Q&A takeaways. Be concise and high-yield.
            CRITICAL LANGUAGE RULE: Automatically detect the language of the student's latest message (English, Hindi in Devanagari, or Hinglish in Roman script) and respond naturally in that exact same language and style.
        """.trimIndent()
    )
}

enum class CoachStyle(val label: String, val directive: String) {
    FRIENDLY("Friendly", "Warm, encouraging, conversational, practical peer-mentor tone."),
    STRICT_SUPPORTIVE("Strict but Supportive", "Direct, structured, accountable, high-expectation yet caring mentor tone."),
    CALM_MOTIVATIONAL("Calm & Motivational", "Steady, grounding, stress-reducing, confidence-building mentor tone.");

    companion object {
        fun fromRaw(raw: String?): CoachStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FRIENDLY
    }
}

enum class CoachLanguage(val label: String) {
    ENGLISH("English"),
    HINDI("Hindi"),
    HINGLISH("Hinglish");

    companion object {
        fun fromRaw(raw: String?): CoachLanguage =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ENGLISH
    }
}

enum class RecallDifficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    DIFFICULT("Difficult");

    companion object {
        fun fromRaw(raw: String?): RecallDifficulty =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

enum class RevisionBucket(val label: String) {
    OVERDUE("Overdue"),
    DUE_TODAY("Due Today"),
    UPCOMING("Upcoming"),
    COMPLETED("Completed"),
    DISMISSED("Dismissed")
}

enum class MasteryCategory(val label: String) {
    STRONG("Strong"),
    IMPROVING("Improving"),
    NEEDS_PRACTICE("Needs Practice"),
    NOT_ENOUGH_DATA("Not Enough Data")
}

enum class ChapterImportance(val label: String, val weight: Int) {
    HIGH("High", 3),
    MEDIUM("Medium", 2),
    LOW("Low", 1);

    companion object {
        fun fromRaw(raw: String?): ChapterImportance =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

enum class VaultNoteType(val label: String) {
    NOTE("Note"),
    AI_EXPLANATION("AI Explanation"),
    QUIZ_QUESTION("Quiz Question"),
    FLASHCARD("Flashcard");

    companion object {
        fun fromRaw(raw: String?): VaultNoteType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NOTE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Scholar",
    val email: String? = null,
    val coins: Long = 50L,
    val streakDays: Long = 1L,
    val totalFocusMinutes: Long = 0L,
    val completedSessionsCount: Long = 0L,
    val quizzesCompleted: Long = 0L,
    val totalQuizAccuracySum: Long = 0L,
    val referralCode: String = "",
    val referralClaimed: Boolean = false,
    val referredByUid: String? = null,
    val unlockedItems: List<String> = emptyList(),
    val activeTheme: String = THEME_DEFAULT_SLATE,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val averageQuizAccuracy: Int
        get() = if (quizzesCompleted > 0L) (totalQuizAccuracySum / quizzesCompleted).toInt().coerceIn(0, 100) else 0

    fun hasItem(itemId: String): Boolean = unlockedItems.contains(itemId)

    companion object {
        const val THEME_DEFAULT_SLATE = "default_slate"
        const val THEME_CYBERPUNK_NEON = "cyberpunk_neon"
        const val ITEM_CYBERPUNK_THEME = "cyberpunk_neon_theme"
        const val ITEM_UNLIMITED_SCANNER = "unlimited_ai_scanner"
        const val ITEM_VIP_SHIELD = "vip_scholar_shield"
    }
}

@Keep
@IgnoreExtraProperties
data class StudySession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val chapter: String = "",
    val dateIso: String = "",
    val timeLabel: String = "",
    val durationMinutes: Long = 30L,
    val notes: String = "",
    val recurrence: String = RecurrenceType.NONE.name,
    val completed: Boolean = false,
    val examId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FocusLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val durationMinutes: Long = 25L,
    val strictMode: Boolean = false,
    val coinsEarned: Long = 0L,
    val completed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizHistoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val topic: String = "",
    val difficulty: String = "Medium",
    val questionCount: Long = 5L,
    val correctCount: Long = 0L,
    val accuracyPercent: Long = 0L,
    val coinsEarned: Long = 0L,
    val fromPhoto: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RevisionItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val chapter: String = "",
    val sourceSummary: String = "",
    val nextDueDateIso: String = "",
    val intervalStep: Int = 0,
    val currentIntervalDays: Int = 1,
    val easeFactor: Double = 2.5,
    val reviewCount: Int = 0,
    val lastRating: String = RecallDifficulty.MEDIUM.name,
    val completed: Boolean = false,
    val dismissed: Boolean = false,
    val lastReviewedDateIso: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FlashcardItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val chapter: String = "",
    val front: String = "",
    val back: String = "",
    val sourceLabel: String = "Notes",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChapterMasteryStat(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val chapter: String = "",
    val totalQuestions: Int = 0,
    val correctAnswers: Int = 0,
    val quizAttempts: Int = 0,
    val revisionEasyCount: Int = 0,
    val revisionMediumCount: Int = 0,
    val revisionDifficultCount: Int = 0,
    val wrongTopicsSummary: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExamRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val examDateIso: String = "",
    val targetScorePercent: Int = 85,
    val subjectsCsv: String = "",
    val remindersEnabled: Boolean = true,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val subjects: List<String>
        get() = subjectsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
}

@Keep
@IgnoreExtraProperties
data class ExamChapter(
    @DocumentId val id: String = "",
    val userId: String = "",
    val examId: String = "",
    val subject: String = "",
    val chapterName: String = "",
    val importance: String = ChapterImportance.MEDIUM.name,
    val difficult: Boolean = false,
    val completed: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VaultNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val subject: String = "General",
    val chapter: String = "",
    val tagsCsv: String = "",
    val noteType: String = VaultNoteType.NOTE.name,
    val pinned: Boolean = false,
    val favorite: Boolean = false,
    val imageUriString: String? = null,
    val aiSummary: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val tags: List<String>
        get() = tagsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
}

@Keep
@IgnoreExtraProperties
data class DailyActivityRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateIso: String = "",
    val focusMinutes: Int = 0,
    val completedSessions: Int = 0,
    val quizzesCompleted: Int = 0,
    val revisionsCompleted: Int = 0,
    val dailyScore: Int = 0,
    val restDay: Boolean = false,
    val streakRecovered: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CoachReflection(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateIso: String = "",
    val completedToday: String = "",
    val feltDifficult: String = "",
    val focusTomorrow: String = "",
    val aiFeedback: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserStudySettings(
    @DocumentId val id: String = "preferences",
    val userId: String = "",
    val dailyFocusTargetMinutes: Int = 45,
    val revisionIntervalsCsv: String = "1,3,7,14,30",
    val coachStyle: String = CoachStyle.FRIENDLY.name,
    val coachLanguage: String = CoachLanguage.ENGLISH.name,
    val coachDailyAvailableMinutes: Int = 120,
    val scoreSessionWeight: Int = 30,
    val scoreFocusWeight: Int = 35,
    val scoreRevisionWeight: Int = 20,
    val scoreQuizWeight: Int = 15,
    val notifySessions: Boolean = true,
    val notifyRevisions: Boolean = true,
    val notifyExams: Boolean = true,
    val notifyDailyPlanning: Boolean = true,
    val quietHoursStartHour: Int = 22,
    val quietHoursEndHour: Int = 7,
    val preferredReminderHour: Int = 8,
    val preferredReminderMinute: Int = 30,
    val lastRecoveryDateIso: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val revisionIntervals: List<Int>
        get() = revisionIntervalsCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..365 }
            .ifEmpty { listOf(1, 3, 7, 14, 30) }
}

data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class GeneratedQuiz(
    val title: String,
    val subject: String,
    val topic: String,
    val difficulty: String,
    val fromPhoto: Boolean,
    val questions: List<QuizQuestion>,
    val notesSummary: String? = null
)

data class ChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val imageUriString: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

data class ShopRewardItem(
    val id: String,
    val title: String,
    val description: String,
    val costCoins: Long
)

object RewardShopCatalog {
    val items = listOf(
        ShopRewardItem(
            id = UserProfile.ITEM_CYBERPUNK_THEME,
            title = "Cyberpunk Neon Theme",
            description = "Unlocks electric cyan & magenta neon UI across the entire app.",
            costCoins = 200L
        ),
        ShopRewardItem(
            id = UserProfile.ITEM_UNLIMITED_SCANNER,
            title = "Unlimited AI Notes Scanner",
            description = "Unlocks Pro key-concept flashcards & summary extraction from scanned notes.",
            costCoins = 150L
        ),
        ShopRewardItem(
            id = UserProfile.ITEM_VIP_SHIELD,
            title = "VIP Scholar Shield",
            description = "Unlocks Strict VIP Focus Lock challenge & VIP Scholar badge on your dashboard.",
            costCoins = 100L
        )
    )
}
