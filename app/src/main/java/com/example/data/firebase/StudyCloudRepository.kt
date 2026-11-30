package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.ChapterMasteryStat
import com.example.data.model.CoachReflection
import com.example.data.model.DailyActivityRecord
import com.example.data.model.ExamChapter
import com.example.data.model.ExamRecord
import com.example.data.model.FlashcardItem
import com.example.data.model.FocusLog
import com.example.data.model.QuizHistoryItem
import com.example.data.model.RecallDifficulty
import com.example.data.model.RevisionItem
import com.example.data.model.StudySession
import com.example.data.model.UserProfile
import com.example.data.model.UserStudySettings
import com.example.data.model.VaultNote
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StudyCloudRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun generateReferralCode(uid: String): String {
        val cleaned = uid.filter { it.isLetterOrDigit() }.uppercase()
        val suffix = (cleaned + "FOCUS99").take(6)
        return "FS$suffix"
    }

    private inline fun <T> Flow<T>.handleFirestoreErrors(
        uid: String,
        op: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, op, path)
        }
        throw error
    }

    suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        email: String?
    ): Result<UserProfile> {
        val userPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val safeName = displayName.trim().ifBlank { "Scholar" }.take(80)
            val code = generateReferralCode(uid)

            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email?.take(120),
                    "coins" to 50L,
                    "streakDays" to 1L,
                    "totalFocusMinutes" to 0L,
                    "completedSessionsCount" to 0L,
                    "quizzesCompleted" to 0L,
                    "totalQuizAccuracySum" to 0L,
                    "referralCode" to code,
                    "referralClaimed" to false,
                    "unlockedItems" to emptyList<String>(),
                    "activeTheme" to UserProfile.THEME_DEFAULT_SLATE,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                userRef.set(payload).await()
                registerReferralCodeIfNeeded(uid, code, safeName)
                val created = userRef.get().await()
                    .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid, displayName = safeName, email = email, referralCode = code)
                Result.success(created)
            } else {
                val existingProfile = snap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(id = uid, userId = uid, displayName = safeName, email = email, referralCode = code)
                val existingCode = existingProfile.referralCode.ifBlank { code }
                registerReferralCodeIfNeeded(uid, existingCode, existingProfile.displayName.ifBlank { safeName })
                Result.success(existingProfile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    private suspend fun registerReferralCodeIfNeeded(uid: String, code: String, ownerName: String) {
        val codeRef = db.collection("referralCodes").document(code)
        try {
            val codeSnap = codeRef.get().await()
            if (!codeSnap.exists()) {
                codeRef.set(
                    mapOf(
                        "code" to code,
                        "ownerUid" to uid,
                        "ownerName" to ownerName.take(80).ifBlank { "Scholar" },
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, codeRef.path)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .handleFirestoreErrors(uid, OperationType.GET, docRef.path)
        )
    }

    fun observeStudySessions(userId: String): Flow<List<StudySession>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val colRef = db.collection("users").document(uid).collection("studySessions")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(StudySession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<StudySession> { it.dateIso }.thenBy { it.timeLabel })
                }
                .handleFirestoreErrors(uid, OperationType.LIST, colRef.path)
        )
    }

    fun observeFocusLogs(userId: String): Flow<List<FocusLog>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val colRef = db.collection("users").document(uid).collection("focusLogs")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FocusLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreErrors(uid, OperationType.LIST, colRef.path)
        )
    }

    fun observeQuizHistory(userId: String): Flow<List<QuizHistoryItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val colRef = db.collection("users").document(uid).collection("quizHistory")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(QuizHistoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreErrors(uid, OperationType.LIST, colRef.path)
        )
    }

    fun observeRevisionItems(userId: String): Flow<List<RevisionItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val colRef = db.collection("users").document(uid).collection("revisionItems")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RevisionItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.nextDueDateIso }
                }
                .handleFirestoreErrors(uid, OperationType.LIST, colRef.path)
        )
    }

    fun observeFlashcards(userId: String): Flow<List<FlashcardItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val colRef = db.collection("users").document(uid).collection("flashcards")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FlashcardItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreErrors(uid, OperationType.LIST, colRef.path)
        )
    }

    fun observeChapterStats(userId: String): Flow<List<ChapterMasteryStat>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val colRef = db.collection("users").document(uid).collection("chapterStats")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChapterMasteryStat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreErrors(uid, OperationType.LIST, colRef.path)
        )
    }

    fun observeExams(userId: String): Flow<List<ExamRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val colRef = db.collection("users").document(uid).collection("exams")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ExamRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.examDateIso }
                }
                .handleFirestoreErrors(uid, OperationType.LIST, colRef.path)
        )
    }

    fun observeExamChapters(userId: String): Flow<List<ExamChapter>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val colRef = db.collection("users").document(uid).collection("examChapters")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ExamChapter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreErrors(uid, OperationType.LIST, colRef.path)
        )
    }

    fun observeVaultNotes(userId: String): Flow<List<VaultNote>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val colRef = db.collection("users").document(uid).collection("vaultNotes")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VaultNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreErrors(uid, OperationType.LIST, colRef.path)
        )
    }

    fun observeDailyActivities(userId: String): Flow<List<DailyActivityRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val colRef = db.collection("users").document(uid).collection("dailyActivities")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DailyActivityRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateIso }
                }
                .handleFirestoreErrors(uid, OperationType.LIST, colRef.path)
        )
    }

    fun observeCoachReflections(userId: String): Flow<List<CoachReflection>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val colRef = db.collection("users").document(uid).collection("coachReflections")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CoachReflection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleFirestoreErrors(uid, OperationType.LIST, colRef.path)
        )
    }

    fun observeUserSettings(userId: String): Flow<UserStudySettings?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val docRef = db.collection("users").document(uid).collection("settings").document("preferences")
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserStudySettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .handleFirestoreErrors(uid, OperationType.GET, docRef.path)
        )
    }

    suspend fun saveStudySession(session: StudySession): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studySessions"
        return try {
            val uid = requireUserId()
            val subject = session.subject.trim().take(60)
            require(subject.isNotBlank()) { "Subject cannot be empty." }
            val chapter = session.chapter.trim().take(100)
            val dateIso = session.dateIso.trim().take(10)
            require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateIso)) { "Date must be YYYY-MM-DD." }
            val timeLabel = session.timeLabel.trim().take(20).ifBlank { "09:00" }
            val duration = session.durationMinutes.coerceIn(5L, 360L)
            val notes = session.notes.trim().take(500)
            val recurrence = session.recurrence
            val safeExamId = session.examId?.trim()?.take(80)?.ifBlank { null }

            val colRef = db.collection("users").document(uid).collection("studySessions")
            if (session.id.isBlank()) {
                val docRef = colRef.document()
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "subject" to subject,
                    "chapter" to chapter,
                    "dateIso" to dateIso,
                    "timeLabel" to timeLabel,
                    "durationMinutes" to duration,
                    "notes" to notes,
                    "recurrence" to recurrence,
                    "completed" to session.completed,
                    "examId" to safeExamId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = colRef.document(session.id)
                docPath = docRef.path
                val updates = mutableMapOf<String, Any>(
                    "subject" to subject,
                    "chapter" to chapter,
                    "dateIso" to dateIso,
                    "timeLabel" to timeLabel,
                    "durationMinutes" to duration,
                    "notes" to notes,
                    "recurrence" to recurrence,
                    "completed" to session.completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeExamId != null) {
                    updates["examId"] = safeExamId
                }
                docRef.update(updates).await()
                Result.success(session.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleStudySessionCompleted(sessionId: String, completed: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studySessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Session ID is required." }
            val userRef = db.collection("users").document(uid)
            val sessionRef = userRef.collection("studySessions").document(sessionId)
            val date = todayIso()
            val activityRef = userRef.collection("dailyActivities").document(date)
            docPath = sessionRef.path

            db.runTransaction { tx ->
                val sessionSnap = tx.get(sessionRef)
                val wasCompleted = sessionSnap.getBoolean("completed") ?: false
                val actSnap = tx.get(activityRef)
                tx.update(
                    sessionRef,
                    mapOf(
                        "completed" to completed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (!wasCompleted && completed) {
                    tx.update(
                        userRef,
                        mapOf(
                            "completedSessionsCount" to FieldValue.increment(1L),
                            "coins" to FieldValue.increment(10L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val curCompleted = (actSnap.getLong("completedSessions") ?: 0L).toInt()
                    tx.set(
                        activityRef,
                        mapOf(
                            "userId" to uid,
                            "dateIso" to date,
                            "focusMinutes" to (actSnap.getLong("focusMinutes") ?: 0L).toInt(),
                            "completedSessions" to curCompleted + 1,
                            "quizzesCompleted" to (actSnap.getLong("quizzesCompleted") ?: 0L).toInt(),
                            "revisionsCompleted" to (actSnap.getLong("revisionsCompleted") ?: 0L).toInt(),
                            "dailyScore" to (actSnap.getLong("dailyScore") ?: 0L).toInt(),
                            "restDay" to (actSnap.getBoolean("restDay") ?: false),
                            "streakRecovered" to (actSnap.getBoolean("streakRecovered") ?: false),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStudySession(sessionId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studySessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Session ID is required." }
            val docRef = db.collection("users").document(uid).collection("studySessions").document(sessionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Idempotent focus completion using [sessionId] as the Firestore document ID so
     * network retries, service restarts, or crash recovery can never duplicate coins or minutes.
     * Returns true if reward was newly granted, false if already granted.
     */
    suspend fun recordFocusCompletion(
        sessionId: String,
        subject: String,
        durationMinutes: Int,
        strictMode: Boolean,
        coinsEarned: Long
    ): Result<Boolean> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/focusLogs/$sessionId"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val safeId = sessionId.trim().take(80).ifBlank { userRef.collection("focusLogs").document().id }
            val logRef = userRef.collection("focusLogs").document(safeId)
            val date = todayIso()
            val activityRef = userRef.collection("dailyActivities").document(date)
            docPath = logRef.path

            val safeSubject = subject.trim().take(60).ifBlank { "Deep Study" }
            val safeMinutes = durationMinutes.coerceIn(1, 360).toLong()
            val safeCoins = coinsEarned.coerceIn(0L, 1000L)

            val newlyGranted = db.runTransaction { tx ->
                val existingLog = tx.get(logRef)
                if (existingLog.exists()) {
                    return@runTransaction false
                }
                val actSnap = tx.get(activityRef)
                tx.set(
                    logRef,
                    mapOf(
                        "userId" to uid,
                        "subject" to safeSubject,
                        "durationMinutes" to safeMinutes,
                        "strictMode" to strictMode,
                        "coinsEarned" to safeCoins,
                        "completed" to true,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    userRef,
                    mapOf(
                        "totalFocusMinutes" to FieldValue.increment(safeMinutes),
                        "coins" to FieldValue.increment(safeCoins),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val curMin = (actSnap.getLong("focusMinutes") ?: 0L).toInt()
                tx.set(
                    activityRef,
                    mapOf(
                        "userId" to uid,
                        "dateIso" to date,
                        "focusMinutes" to curMin + safeMinutes.toInt(),
                        "completedSessions" to (actSnap.getLong("completedSessions") ?: 0L).toInt(),
                        "quizzesCompleted" to (actSnap.getLong("quizzesCompleted") ?: 0L).toInt(),
                        "revisionsCompleted" to (actSnap.getLong("revisionsCompleted") ?: 0L).toInt(),
                        "dailyScore" to (actSnap.getLong("dailyScore") ?: 0L).toInt(),
                        "restDay" to (actSnap.getBoolean("restDay") ?: false),
                        "streakRecovered" to (actSnap.getBoolean("streakRecovered") ?: false),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                true
            }.await()

            Result.success(newlyGranted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordQuizCompletion(
        subject: String,
        topic: String,
        difficulty: String,
        questionCount: Int,
        correctCount: Int,
        fromPhoto: Boolean,
        coinsEarned: Long,
        wrongTopicsSummary: String = ""
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/quizHistory"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val quizRef = userRef.collection("quizHistory").document()
            val date = todayIso()
            val activityRef = userRef.collection("dailyActivities").document(date)
            docPath = quizRef.path

            val safeSubject = subject.trim().take(60).ifBlank { "General" }
            val safeTopic = topic.trim().take(120).ifBlank { "Study Notes" }
            val safeQCount = questionCount.coerceIn(1, 20).toLong()
            val safeCorrect = correctCount.coerceIn(0, safeQCount.toInt()).toLong()
            val accuracy = ((safeCorrect * 100L) / safeQCount).coerceIn(0L, 100L)
            val safeCoins = coinsEarned.coerceIn(0L, 300L)

            val statDocId = "${safeSubject.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_${safeTopic.lowercase().replace(Regex("[^a-z0-9]+"), "_")}".take(80)
            val statRef = userRef.collection("chapterStats").document(statDocId)

            db.runTransaction { tx ->
                val actSnap = tx.get(activityRef)
                val statSnap = tx.get(statRef)

                tx.set(
                    quizRef,
                    mapOf(
                        "userId" to uid,
                        "subject" to safeSubject,
                        "topic" to safeTopic,
                        "difficulty" to difficulty,
                        "questionCount" to safeQCount,
                        "correctCount" to safeCorrect,
                        "accuracyPercent" to accuracy,
                        "coinsEarned" to safeCoins,
                        "fromPhoto" to fromPhoto,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    userRef,
                    mapOf(
                        "quizzesCompleted" to FieldValue.increment(1L),
                        "totalQuizAccuracySum" to FieldValue.increment(accuracy),
                        "coins" to FieldValue.increment(safeCoins),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    activityRef,
                    mapOf(
                        "userId" to uid,
                        "dateIso" to date,
                        "focusMinutes" to (actSnap.getLong("focusMinutes") ?: 0L).toInt(),
                        "completedSessions" to (actSnap.getLong("completedSessions") ?: 0L).toInt(),
                        "quizzesCompleted" to ((actSnap.getLong("quizzesCompleted") ?: 0L).toInt() + 1),
                        "revisionsCompleted" to (actSnap.getLong("revisionsCompleted") ?: 0L).toInt(),
                        "dailyScore" to (actSnap.getLong("dailyScore") ?: 0L).toInt(),
                        "restDay" to (actSnap.getBoolean("restDay") ?: false),
                        "streakRecovered" to (actSnap.getBoolean("streakRecovered") ?: false),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val prevTotalQ = (statSnap.getLong("totalQuestions") ?: 0L).toInt()
                val prevCorrect = (statSnap.getLong("correctAnswers") ?: 0L).toInt()
                val prevAttempts = (statSnap.getLong("quizAttempts") ?: 0L).toInt()
                val prevWrong = statSnap.getString("wrongTopicsSummary") ?: ""
                val combinedWrong = listOf(prevWrong, wrongTopicsSummary)
                    .filter { it.isNotBlank() }
                    .joinToString("; ")
                    .take(500)

                tx.set(
                    statRef,
                    mapOf(
                        "userId" to uid,
                        "subject" to safeSubject,
                        "chapter" to safeTopic,
                        "totalQuestions" to prevTotalQ + safeQCount.toInt(),
                        "correctAnswers" to prevCorrect + safeCorrect.toInt(),
                        "quizAttempts" to prevAttempts + 1,
                        "revisionEasyCount" to (statSnap.getLong("revisionEasyCount") ?: 0L).toInt(),
                        "revisionMediumCount" to (statSnap.getLong("revisionMediumCount") ?: 0L).toInt(),
                        "revisionDifficultCount" to (statSnap.getLong("revisionDifficultCount") ?: 0L).toInt(),
                        "wrongTopicsSummary" to combinedWrong,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveRevisionItem(item: RevisionItem): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/revisionItems"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("revisionItems")
            val docRef = if (item.id.isBlank()) colRef.document() else colRef.document(item.id)
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "subject" to item.subject.trim().take(60).ifBlank { "General" },
                "chapter" to item.chapter.trim().take(120).ifBlank { "Chapter Review" },
                "sourceSummary" to item.sourceSummary.trim().take(500),
                "nextDueDateIso" to item.nextDueDateIso.trim().take(10),
                "intervalStep" to item.intervalStep.coerceIn(0, 20),
                "currentIntervalDays" to item.currentIntervalDays.coerceIn(1, 365),
                "easeFactor" to item.easeFactor.coerceIn(1.3, 3.5),
                "reviewCount" to item.reviewCount.coerceAtLeast(0),
                "lastRating" to item.lastRating,
                "completed" to item.completed,
                "dismissed" to item.dismissed,
                "createdAt" to (item.createdAt ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            item.lastReviewedDateIso?.takeIf { it.isNotBlank() }?.let {
                payload["lastReviewedDateIso"] = it.take(10)
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordRevisionReview(
        updatedItem: RevisionItem,
        rating: RecallDifficulty
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/revisionItems/${updatedItem.id}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val revRef = userRef.collection("revisionItems").document(updatedItem.id)
            val date = todayIso()
            val activityRef = userRef.collection("dailyActivities").document(date)
            val statId = "${updatedItem.subject.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_${updatedItem.chapter.lowercase().replace(Regex("[^a-z0-9]+"), "_")}".take(80)
            val statRef = userRef.collection("chapterStats").document(statId)
            docPath = revRef.path

            db.runTransaction { tx ->
                val actSnap = tx.get(activityRef)
                val statSnap = tx.get(statRef)

                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "subject" to updatedItem.subject.trim().take(60),
                    "chapter" to updatedItem.chapter.trim().take(120),
                    "sourceSummary" to updatedItem.sourceSummary.trim().take(500),
                    "nextDueDateIso" to updatedItem.nextDueDateIso.trim().take(10),
                    "intervalStep" to updatedItem.intervalStep,
                    "currentIntervalDays" to updatedItem.currentIntervalDays,
                    "easeFactor" to updatedItem.easeFactor,
                    "reviewCount" to updatedItem.reviewCount,
                    "lastRating" to rating.name,
                    "completed" to updatedItem.completed,
                    "dismissed" to updatedItem.dismissed,
                    "lastReviewedDateIso" to date,
                    "createdAt" to (updatedItem.createdAt ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.set(revRef, payload)

                tx.set(
                    activityRef,
                    mapOf(
                        "userId" to uid,
                        "dateIso" to date,
                        "focusMinutes" to (actSnap.getLong("focusMinutes") ?: 0L).toInt(),
                        "completedSessions" to (actSnap.getLong("completedSessions") ?: 0L).toInt(),
                        "quizzesCompleted" to (actSnap.getLong("quizzesCompleted") ?: 0L).toInt(),
                        "revisionsCompleted" to ((actSnap.getLong("revisionsCompleted") ?: 0L).toInt() + 1),
                        "dailyScore" to (actSnap.getLong("dailyScore") ?: 0L).toInt(),
                        "restDay" to (actSnap.getBoolean("restDay") ?: false),
                        "streakRecovered" to (actSnap.getBoolean("streakRecovered") ?: false),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val easy = (statSnap.getLong("revisionEasyCount") ?: 0L).toInt() + if (rating == RecallDifficulty.EASY) 1 else 0
                val med = (statSnap.getLong("revisionMediumCount") ?: 0L).toInt() + if (rating == RecallDifficulty.MEDIUM) 1 else 0
                val diff = (statSnap.getLong("revisionDifficultCount") ?: 0L).toInt() + if (rating == RecallDifficulty.DIFFICULT) 1 else 0
                tx.set(
                    statRef,
                    mapOf(
                        "userId" to uid,
                        "subject" to updatedItem.subject.trim().take(60),
                        "chapter" to updatedItem.chapter.trim().take(120),
                        "totalQuestions" to (statSnap.getLong("totalQuestions") ?: 0L).toInt(),
                        "correctAnswers" to (statSnap.getLong("correctAnswers") ?: 0L).toInt(),
                        "quizAttempts" to (statSnap.getLong("quizAttempts") ?: 0L).toInt(),
                        "revisionEasyCount" to easy,
                        "revisionMediumCount" to med,
                        "revisionDifficultCount" to diff,
                        "wrongTopicsSummary" to (statSnap.getString("wrongTopicsSummary") ?: ""),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRevisionItem(itemId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/revisionItems/$itemId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("revisionItems").document(itemId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveFlashcards(cards: List<FlashcardItem>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/flashcards"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("flashcards")
            val batch = db.batch()
            cards.forEach { card ->
                val docRef = if (card.id.isBlank()) colRef.document() else colRef.document(card.id)
                docPath = docRef.path
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to uid,
                        "subject" to card.subject.trim().take(60).ifBlank { "General" },
                        "chapter" to card.chapter.trim().take(120).ifBlank { "Core Concept" },
                        "front" to card.front.trim().take(300),
                        "back" to card.back.trim().take(600),
                        "sourceLabel" to card.sourceLabel.trim().take(60).ifBlank { "Notes" },
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteFlashcard(cardId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/flashcards/$cardId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("flashcards").document(cardId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveExam(exam: ExamRecord): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/exams"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("exams")
            val docRef = if (exam.id.isBlank()) colRef.document() else colRef.document(exam.id)
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to exam.name.trim().take(80),
                    "examDateIso" to exam.examDateIso.trim().take(10),
                    "targetScorePercent" to exam.targetScorePercent.coerceIn(1, 100),
                    "subjectsCsv" to exam.subjectsCsv.trim().take(300),
                    "remindersEnabled" to exam.remindersEnabled,
                    "completed" to exam.completed,
                    "createdAt" to (exam.createdAt ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExamAndChapters(examId: String, chapterIds: List<String>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/exams/$examId"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val batch = db.batch()
            batch.delete(userRef.collection("exams").document(examId))
            chapterIds.forEach { chId ->
                batch.delete(userRef.collection("examChapters").document(chId))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveExamChapter(chapter: ExamChapter): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/examChapters"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("examChapters")
            val docRef = if (chapter.id.isBlank()) colRef.document() else colRef.document(chapter.id)
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "examId" to chapter.examId.trim().take(80),
                    "subject" to chapter.subject.trim().take(60),
                    "chapterName" to chapter.chapterName.trim().take(120),
                    "importance" to chapter.importance,
                    "difficult" to chapter.difficult,
                    "completed" to chapter.completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExamChapter(chapterId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/examChapters/$chapterId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("examChapters").document(chapterId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveVaultNote(note: VaultNote): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/vaultNotes"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("vaultNotes")
            val docRef = if (note.id.isBlank()) colRef.document() else colRef.document(note.id)
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "title" to note.title.trim().take(120).ifBlank { "Study Note" },
                "content" to note.content.trim().take(5000),
                "subject" to note.subject.trim().take(60).ifBlank { "General" },
                "chapter" to note.chapter.trim().take(120),
                "tagsCsv" to note.tagsCsv.trim().take(200),
                "noteType" to note.noteType,
                "pinned" to note.pinned,
                "favorite" to note.favorite,
                "createdAt" to (note.createdAt ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            note.imageUriString?.takeIf { it.isNotBlank() }?.let { payload["imageUriString"] = it.take(400) }
            note.aiSummary?.takeIf { it.isNotBlank() }?.let { payload["aiSummary"] = it.take(2500) }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVaultNote(noteId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/vaultNotes/$noteId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("vaultNotes").document(noteId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertDailyActivity(record: DailyActivityRecord): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/dailyActivities/${record.dateIso}"
        return try {
            val uid = requireUserId()
            val docId = record.dateIso.trim().take(10)
            val ref = db.collection("users").document(uid).collection("dailyActivities").document(docId)
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "dateIso" to docId,
                    "focusMinutes" to record.focusMinutes.coerceAtLeast(0),
                    "completedSessions" to record.completedSessions.coerceAtLeast(0),
                    "quizzesCompleted" to record.quizzesCompleted.coerceAtLeast(0),
                    "revisionsCompleted" to record.revisionsCompleted.coerceAtLeast(0),
                    "dailyScore" to record.dailyScore.coerceIn(0, 100),
                    "restDay" to record.restDay,
                    "streakRecovered" to record.streakRecovered,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCoachReflection(reflection: CoachReflection): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/coachReflections"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("coachReflections")
            val docRef = if (reflection.id.isBlank()) colRef.document() else colRef.document(reflection.id)
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "dateIso" to reflection.dateIso.trim().take(10),
                    "completedToday" to reflection.completedToday.trim().take(500),
                    "feltDifficult" to reflection.feltDifficult.trim().take(500),
                    "focusTomorrow" to reflection.focusTomorrow.trim().take(500),
                    "aiFeedback" to reflection.aiFeedback.trim().take(2000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveUserSettings(settings: UserStudySettings): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/preferences"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("settings").document("preferences")
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "dailyFocusTargetMinutes" to settings.dailyFocusTargetMinutes.coerceIn(10, 300),
                "revisionIntervalsCsv" to settings.revisionIntervalsCsv.trim().take(60),
                "coachStyle" to settings.coachStyle,
                "coachLanguage" to settings.coachLanguage,
                "coachDailyAvailableMinutes" to settings.coachDailyAvailableMinutes.coerceIn(15, 600),
                "scoreSessionWeight" to settings.scoreSessionWeight.coerceIn(0, 100),
                "scoreFocusWeight" to settings.scoreFocusWeight.coerceIn(0, 100),
                "scoreRevisionWeight" to settings.scoreRevisionWeight.coerceIn(0, 100),
                "scoreQuizWeight" to settings.scoreQuizWeight.coerceIn(0, 100),
                "notifySessions" to settings.notifySessions,
                "notifyRevisions" to settings.notifyRevisions,
                "notifyExams" to settings.notifyExams,
                "notifyDailyPlanning" to settings.notifyDailyPlanning,
                "quietHoursStartHour" to settings.quietHoursStartHour.coerceIn(0, 23),
                "quietHoursEndHour" to settings.quietHoursEndHour.coerceIn(0, 23),
                "preferredReminderHour" to settings.preferredReminderHour.coerceIn(0, 23),
                "preferredReminderMinute" to settings.preferredReminderMinute.coerceIn(0, 59),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            settings.lastRecoveryDateIso?.takeIf { it.isNotBlank() }?.let {
                payload["lastRecoveryDateIso"] = it.take(10)
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserStreakCount(streakDays: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.update(
                mapOf(
                    "streakDays" to streakDays.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun purchaseShopItem(itemId: String, costCoins: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path

            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val currentCoins = snap.getLong("coins") ?: 0L
                val existingUnlocked = (snap.get("unlockedItems") as? List<*>)
                    ?.filterIsInstance<String>()
                    ?: emptyList()
                if (existingUnlocked.contains(itemId)) {
                    throw IllegalStateException("Item already unlocked.")
                }
                if (currentCoins < costCoins) {
                    throw IllegalStateException("Not enough Focus Coins. Need $costCoins coins.")
                }
                val nextUnlocked = (existingUnlocked + itemId).distinct()
                val updates = mutableMapOf<String, Any>(
                    "coins" to (currentCoins - costCoins),
                    "unlockedItems" to nextUnlocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (itemId == UserProfile.ITEM_CYBERPUNK_THEME) {
                    updates["activeTheme"] = UserProfile.THEME_CYBERPUNK_NEON
                }
                tx.update(userRef, updates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setActiveTheme(themeId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.update(
                mapOf(
                    "activeTheme" to themeId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun claimReferralCode(rawCode: String): Result<Long> {
        var docPath = "referralClaims/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val normalizedCode = rawCode.trim().uppercase()
            if (!Regex("^[A-Z0-9]{6,16}$").matches(normalizedCode)) {
                return Result.failure(IllegalArgumentException("Enter a valid 6–16 character alphanumeric referral code."))
            }

            val codeRef = db.collection("referralCodes").document(normalizedCode)
            val claimRef = db.collection("referralClaims").document(uid)
            val userRef = db.collection("users").document(uid)
            docPath = claimRef.path

            val bonus = db.runTransaction { tx ->
                val codeSnap = tx.get(codeRef)
                if (!codeSnap.exists()) {
                    throw IllegalArgumentException("Referral code not found. Check the code and try again.")
                }
                val referrerUid = codeSnap.getString("ownerUid")
                    ?: throw IllegalStateException("Invalid referral record.")
                if (referrerUid == uid) {
                    throw IllegalArgumentException("You cannot redeem your own referral code.")
                }

                val claimSnap = tx.get(claimRef)
                val userSnap = tx.get(userRef)
                val alreadyClaimed = (userSnap.getBoolean("referralClaimed") == true) || claimSnap.exists()
                if (alreadyClaimed) {
                    throw IllegalStateException("Referral bonus can only be claimed once per account.")
                }

                tx.set(
                    claimRef,
                    mapOf(
                        "claimantUid" to uid,
                        "referrerUid" to referrerUid,
                        "code" to normalizedCode,
                        "bonusCoins" to 100L,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    userRef,
                    mapOf(
                        "referralClaimed" to true,
                        "referredByUid" to referrerUid,
                        "coins" to FieldValue.increment(100L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                100L
            }.await()

            Result.success(bonus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
