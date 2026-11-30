const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const ALICE_CODE = "FSALICE1";
const BOB_CODE = "FSBOB456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserProfile(uid, code, now) {
  return {
    userId: uid,
    displayName: "Scholar",
    email: "scholar@example.com",
    coins: 50,
    streakDays: 1,
    totalFocusMinutes: 0,
    completedSessionsCount: 0,
    quizzesCompleted: 0,
    totalQuizAccuracySum: 0,
    referralCode: code,
    referralClaimed: false,
    unlockedItems: [],
    activeTheme: "default_slate",
    createdAt: now,
    updatedAt: now,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, ALICE_CODE, now)));
  await assertFails(unauthDb.collection("referralCodes").doc(ALICE_CODE).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("studySessions").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("revisionItems").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("vaultNotes").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("exams").get());
});

test("Owner profile create, shop unlock update, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, ALICE_CODE, now))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 150,
      unlockedItems: ["vip_scholar_shield"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      unlockedItems: ["invalid_item"],
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ coins: 9999 }));
});

test("Study sessions (with optional examId), focus logs, and quiz history CRUD & immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const sessionRef = aliceDb.collection("users").doc(ALICE_UID).collection("studySessions").doc("sess_1");
  await assertSucceeds(
    sessionRef.set({
      userId: ALICE_UID,
      subject: "Physics",
      chapter: "Electromagnetism",
      dateIso: "2026-11-30",
      timeLabel: "16:00",
      durationMinutes: 45,
      notes: "Solve Gauss law problems",
      recurrence: "DAILY",
      completed: false,
      examId: "exam_1",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    sessionRef.update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("studySessions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("studySessions").get());

  const focusRef = aliceDb.collection("users").doc(ALICE_UID).collection("focusLogs").doc("focus_1");
  await assertSucceeds(
    focusRef.set({
      userId: ALICE_UID,
      subject: "Physics",
      durationMinutes: 25,
      strictMode: true,
      coinsEarned: 60,
      completed: true,
      createdAt: now,
    })
  );
  await assertFails(focusRef.update({ coinsEarned: 500 }));

  const quizRef = aliceDb.collection("users").doc(ALICE_UID).collection("quizHistory").doc("quiz_1");
  await assertSucceeds(
    quizRef.set({
      userId: ALICE_UID,
      subject: "Math",
      topic: "Calculus",
      difficulty: "Medium",
      questionCount: 5,
      correctCount: 4,
      accuracyPercent: 80,
      coinsEarned: 55,
      fromPhoto: true,
      createdAt: now,
    })
  );
  await assertFails(quizRef.update({ correctCount: 5 }));
});

test("Smart Revision, Flashcards, and Chapter Stats CRUD & schema validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const revRef = aliceDb.collection("users").doc(ALICE_UID).collection("revisionItems").doc("rev_1");
  await assertSucceeds(
    revRef.set({
      userId: ALICE_UID,
      subject: "Biology",
      chapter: "Cell Division",
      sourceSummary: "Mitosis & Meiosis stages",
      nextDueDateIso: "2026-12-01",
      intervalStep: 0,
      currentIntervalDays: 1,
      easeFactor: 2.5,
      reviewCount: 0,
      lastRating: "MEDIUM",
      completed: false,
      dismissed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    revRef.set({
      userId: ALICE_UID,
      subject: "Biology",
      chapter: "Cell Division",
      sourceSummary: "Mitosis & Meiosis stages",
      nextDueDateIso: "2026-12-04",
      intervalStep: 1,
      currentIntervalDays: 3,
      easeFactor: 2.65,
      reviewCount: 1,
      lastRating: "EASY",
      completed: false,
      dismissed: false,
      lastReviewedDateIso: "2026-11-30",
      createdAt: now,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid easeFactor fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("revisionItems").doc("rev_bad").set({
      userId: ALICE_UID,
      subject: "Biology",
      chapter: "Genetics",
      sourceSummary: "",
      nextDueDateIso: "2026-12-01",
      intervalStep: 0,
      currentIntervalDays: 1,
      easeFactor: 9.0,
      reviewCount: 0,
      lastRating: "MEDIUM",
      completed: false,
      dismissed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Flashcards
  const cardRef = aliceDb.collection("users").doc(ALICE_UID).collection("flashcards").doc("card_1");
  await assertSucceeds(
    cardRef.set({
      userId: ALICE_UID,
      subject: "Biology",
      chapter: "Cell Division",
      front: "What happens in Anaphase?",
      back: "Sister chromatids separate toward opposite poles.",
      sourceLabel: "Notes",
      createdAt: now,
    })
  );

  // Chapter Stats
  const statRef = aliceDb.collection("users").doc(ALICE_UID).collection("chapterStats").doc("biology_cell_division");
  await assertSucceeds(
    statRef.set({
      userId: ALICE_UID,
      subject: "Biology",
      chapter: "Cell Division",
      totalQuestions: 10,
      correctAnswers: 8,
      quizAttempts: 2,
      revisionEasyCount: 1,
      revisionMediumCount: 0,
      revisionDifficultCount: 0,
      wrongTopicsSummary: "Prophase II alignment",
      updatedAt: now,
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("revisionItems").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("chapterStats").doc("biology_cell_division").get());
});

test("Exams, Exam Chapters, Knowledge Vault, Daily Activities, Reflections, and Settings", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Exam & Chapter
  const examRef = aliceDb.collection("users").doc(ALICE_UID).collection("exams").doc("exam_1");
  await assertSucceeds(
    examRef.set({
      userId: ALICE_UID,
      name: "Finals 2026",
      examDateIso: "2026-12-20",
      targetScorePercent: 90,
      subjectsCsv: "Physics, Math",
      remindersEnabled: true,
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  const chapRef = aliceDb.collection("users").doc(ALICE_UID).collection("examChapters").doc("chap_1");
  await assertSucceeds(
    chapRef.set({
      userId: ALICE_UID,
      examId: "exam_1",
      subject: "Physics",
      chapterName: "Optics",
      importance: "HIGH",
      difficult: true,
      completed: false,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("examChapters").doc("chap_bad").set({
      userId: ALICE_UID,
      examId: "exam_1",
      subject: "Physics",
      chapterName: "Optics",
      importance: "ULTRA",
      difficult: true,
      completed: false,
      updatedAt: now,
    })
  );

  // Vault Notes
  const noteRef = aliceDb.collection("users").doc(ALICE_UID).collection("vaultNotes").doc("note_1");
  await assertSucceeds(
    noteRef.set({
      userId: ALICE_UID,
      title: "Snell Law Summary",
      content: "n1 sin(theta1) = n2 sin(theta2)",
      subject: "Physics",
      chapter: "Optics",
      tagsCsv: "refraction, formula",
      noteType: "NOTE",
      pinned: true,
      favorite: true,
      aiSummary: "Core refraction equation",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Daily Activities (doc ID must match dateIso)
  const actRef = aliceDb.collection("users").doc(ALICE_UID).collection("dailyActivities").doc("2026-11-30");
  await assertSucceeds(
    actRef.set({
      userId: ALICE_UID,
      dateIso: "2026-11-30",
      focusMinutes: 45,
      completedSessions: 2,
      quizzesCompleted: 1,
      revisionsCompleted: 1,
      dailyScore: 84,
      restDay: false,
      streakRecovered: false,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailyActivities").doc("bad-id").set({
      userId: ALICE_UID,
      dateIso: "2026-11-30",
      focusMinutes: 10,
      completedSessions: 0,
      quizzesCompleted: 0,
      revisionsCompleted: 0,
      dailyScore: 20,
      restDay: false,
      streakRecovered: false,
      updatedAt: now,
    })
  );

  // Coach Reflections
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("coachReflections").doc("ref_1").set({
      userId: ALICE_UID,
      dateIso: "2026-11-30",
      completedToday: "2 Physics sessions",
      feltDifficult: "Wave interference derivations",
      focusTomorrow: "Practice 5 optics numericals",
      aiFeedback: "Strong focus today; start with 15 mins on wavefront diagrams tomorrow.",
      createdAt: now,
    })
  );

  // Settings (only settingId == preferences allowed)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").set({
      userId: ALICE_UID,
      dailyFocusTargetMinutes: 60,
      revisionIntervalsCsv: "1,3,7,14,30",
      coachStyle: "FRIENDLY",
      coachLanguage: "ENGLISH",
      coachDailyAvailableMinutes: 120,
      scoreSessionWeight: 30,
      scoreFocusWeight: 35,
      scoreRevisionWeight: 20,
      scoreQuizWeight: 15,
      notifySessions: true,
      notifyRevisions: true,
      notifyExams: true,
      notifyDailyPlanning: true,
      quietHoursStartHour: 22,
      quietHoursEndHour: 7,
      preferredReminderHour: 8,
      preferredReminderMinute: 30,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("other_doc").set({
      userId: ALICE_UID,
      dailyFocusTargetMinutes: 60,
      revisionIntervalsCsv: "1,3,7,14,30",
      coachStyle: "FRIENDLY",
      coachLanguage: "ENGLISH",
      coachDailyAvailableMinutes: 120,
      scoreSessionWeight: 30,
      scoreFocusWeight: 35,
      scoreRevisionWeight: 20,
      scoreQuizWeight: 15,
      notifySessions: true,
      notifyRevisions: true,
      notifyExams: true,
      notifyDailyPlanning: true,
      quietHoursStartHour: 22,
      quietHoursEndHour: 7,
      preferredReminderHour: 8,
      preferredReminderMinute: 30,
      updatedAt: now,
    })
  );

  // Cross-user denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vaultNotes").get());
});

test("Referral system: blocks self-referral, allows atomic single claim, blocks second claim", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, ALICE_CODE, now)));
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).set(validUserProfile(BOB_UID, BOB_CODE, now)));

  await assertSucceeds(
    aliceDb.collection("referralCodes").doc(ALICE_CODE).set({
      code: ALICE_CODE,
      ownerUid: ALICE_UID,
      ownerName: "Alice",
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("referralCodes").doc(BOB_CODE).set({
      code: BOB_CODE,
      ownerUid: BOB_UID,
      ownerName: "Bob",
      createdAt: now,
    })
  );

  await assertFails(bobDb.collection("referralCodes").get());

  const selfBatch = aliceDb.batch();
  selfBatch.set(aliceDb.collection("referralClaims").doc(ALICE_UID), {
    claimantUid: ALICE_UID,
    referrerUid: ALICE_UID,
    code: ALICE_CODE,
    bonusCoins: 100,
    createdAt: new Date(Date.now() - 1000),
  });
  selfBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    referralClaimed: true,
    referredByUid: ALICE_UID,
    coins: 150,
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertFails(selfBatch.commit());

  const claimTime = new Date(Date.now() - 1000);
  const validBatch = bobDb.batch();
  validBatch.set(bobDb.collection("referralClaims").doc(BOB_UID), {
    claimantUid: BOB_UID,
    referrerUid: ALICE_UID,
    code: ALICE_CODE,
    bonusCoins: 100,
    createdAt: claimTime,
  });
  validBatch.update(bobDb.collection("users").doc(BOB_UID), {
    referralClaimed: true,
    referredByUid: ALICE_UID,
    coins: 150,
    updatedAt: claimTime,
  });
  await assertSucceeds(validBatch.commit());

  await assertFails(
    bobDb.collection("referralClaims").doc(BOB_UID).set({
      claimantUid: BOB_UID,
      referrerUid: ALICE_UID,
      code: ALICE_CODE,
      bonusCoins: 100,
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      referralClaimed: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
