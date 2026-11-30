package com.example.domain.logic

import com.example.data.model.ChapterMasteryStat
import com.example.data.model.MasteryCategory
import kotlin.math.roundToInt

data class ChapterMasteryReport(
    val statId: String,
    val subject: String,
    val chapter: String,
    val masteryPercent: Int?,
    val category: MasteryCategory,
    val totalQuestions: Int,
    val quizAttempts: Int,
    val revisionCount: Int,
    val wrongTopicsSummary: String,
    val stat: ChapterMasteryStat = ChapterMasteryStat(id = statId, subject = subject, chapter = chapter),
    val reason: String = ""
)

typealias ChapterMasteryEvaluation = ChapterMasteryReport

data class SubjectMasterySummary(
    val subject: String,
    val masteryPercent: Int?,
    val category: MasteryCategory,
    val chapterCount: Int,
    val weakChapterCount: Int,
    val evaluatedChaptersCount: Int = if (masteryPercent != null) chapterCount else 0
) {
    val averageMasteryPercent: Int
        get() = masteryPercent ?: 0
}

object WeakChapterAnalyzer {

    const val MIN_QUESTIONS_FOR_CLASSIFICATION = 5
    const val MIN_ATTEMPTS_FOR_CLASSIFICATION = 2

    fun evaluateChapter(stat: ChapterMasteryStat): ChapterMasteryReport {
        val revisionCount = stat.revisionEasyCount + stat.revisionMediumCount + stat.revisionDifficultCount
        val hasEnoughQuizData = stat.totalQuestions >= MIN_QUESTIONS_FOR_CLASSIFICATION ||
            stat.quizAttempts >= MIN_ATTEMPTS_FOR_CLASSIFICATION
        val hasEnoughCombinedData = hasEnoughQuizData || (stat.totalQuestions >= 3 && revisionCount >= 1)

        if (!hasEnoughCombinedData) {
            return ChapterMasteryReport(
                statId = stat.id,
                subject = stat.subject,
                chapter = stat.chapter,
                masteryPercent = if (stat.totalQuestions > 0) {
                    ((stat.correctAnswers.toDouble() / stat.totalQuestions) * 100.0).roundToInt().coerceIn(0, 100)
                } else null,
                category = MasteryCategory.NOT_ENOUGH_DATA,
                totalQuestions = stat.totalQuestions,
                quizAttempts = stat.quizAttempts,
                revisionCount = revisionCount,
                wrongTopicsSummary = stat.wrongTopicsSummary,
                stat = stat,
                reason = "Attempt at least $MIN_QUESTIONS_FOR_CLASSIFICATION questions or $MIN_ATTEMPTS_FOR_CLASSIFICATION quizzes to classify mastery"
            )
        }

        val quizScore = if (stat.totalQuestions > 0) {
            (stat.correctAnswers.toDouble() / stat.totalQuestions) * 100.0
        } else 70.0

        val revisionScore = if (revisionCount > 0) {
            val weighted = (stat.revisionEasyCount * 100.0 + stat.revisionMediumCount * 72.0 + stat.revisionDifficultCount * 35.0)
            weighted / revisionCount
        } else quizScore

        val combined = if (stat.totalQuestions > 0 && revisionCount > 0) {
            (quizScore * 0.72 + revisionScore * 0.28).roundToInt().coerceIn(0, 100)
        } else {
            quizScore.roundToInt().coerceIn(0, 100)
        }

        val category = when {
            combined >= 80 -> MasteryCategory.STRONG
            combined >= 60 -> MasteryCategory.IMPROVING
            else -> MasteryCategory.NEEDS_PRACTICE
        }

        val reasonText = "${stat.correctAnswers}/${stat.totalQuestions} quiz correct (${stat.quizAttempts} attempts) • $revisionCount revisions"

        return ChapterMasteryReport(
            statId = stat.id,
            subject = stat.subject,
            chapter = stat.chapter,
            masteryPercent = combined,
            category = category,
            totalQuestions = stat.totalQuestions,
            quizAttempts = stat.quizAttempts,
            revisionCount = revisionCount,
            wrongTopicsSummary = stat.wrongTopicsSummary,
            stat = stat,
            reason = reasonText
        )
    }

    fun summarizeBySubject(chapters: List<ChapterMasteryStat>): List<SubjectMasterySummary> {
        return summarizeBySubject(chapters.map { evaluateChapter(it) })
    }

    @JvmName("summarizeEvaluationsBySubject")
    fun summarizeBySubject(reports: List<ChapterMasteryReport>): List<SubjectMasterySummary> {
        return reports
            .groupBy { it.subject.ifBlank { "General" } }
            .map { (subject, evals) ->
                val classified = evals.filter { it.category != MasteryCategory.NOT_ENOUGH_DATA && it.masteryPercent != null }
                val avg = if (classified.isEmpty()) null else classified.mapNotNull { it.masteryPercent }.average().roundToInt()
                val category = when {
                    avg == null -> MasteryCategory.NOT_ENOUGH_DATA
                    avg >= 80 -> MasteryCategory.STRONG
                    avg >= 60 -> MasteryCategory.IMPROVING
                    else -> MasteryCategory.NEEDS_PRACTICE
                }
                SubjectMasterySummary(
                    subject = subject,
                    masteryPercent = avg,
                    category = category,
                    chapterCount = evals.size,
                    weakChapterCount = evals.count { it.category == MasteryCategory.NEEDS_PRACTICE },
                    evaluatedChaptersCount = classified.size
                )
            }
            .sortedBy { it.masteryPercent ?: 999 }
    }
}
