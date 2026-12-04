const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_nur_01";
const BOB_UID = "bob_nur_02";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function validProfilePayload(uid, ts) {
  return {
    userId: uid,
    displayName: "Abdullah",
    email: "abdullah@example.com",
    role: "user",
    language: "ar",
    themeMode: "dark",
    preferredReciterId: "ar.alafasy",
    calculationMethod: "UMM_AL_QURA",
    khatmahPage: 12,
    dailyKhatmahGoalPages: 4,
    totalTasbihCount: 330,
    quranPagesRead: 25,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated requests to any collection fail", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, past)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("bookmarks").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("hifz").get());
});

test("Owner profile create, partial update, and security guards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );

  // Partial update of mutable settings succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      khatmahPage: 24,
      dailyKhatmahGoalPages: 6,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject role escalation, createdAt mutation, or future timestamp tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      khatmahPage: 9999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      khatmahPage: 25,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  // Reject top-level profile listing
  await assertFails(aliceDb.collection("users").get());
});

test("Owner subcollections (bookmarks, worship_logs, favorite_cities, hifz) succeed while cross-user access fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_2_255").set({
      userId: ALICE_UID,
      surahNumber: 2,
      ayahNumber: 255,
      surahName: "البقرة",
      ayahText: "اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ",
      note: "آية الكرسي",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("worship_logs").doc("2026-12-04").set({
      userId: ALICE_UID,
      dateKey: "2026-12-04",
      fajr: true,
      dhuhr: true,
      asr: false,
      maghrib: false,
      isha: false,
      morningAdhkar: true,
      eveningAdhkar: false,
      fasting: false,
      quranPagesRead: 4,
      tasbihCount: 99,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorite_cities").doc("makkah").set({
      userId: ALICE_UID,
      cityId: "makkah",
      cityName: "Makkah",
      country: "Saudi Arabia",
      zoneId: "Asia/Riyadh",
      latitude: 21.4225,
      longitude: 39.8262,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("hifz").doc("surah_67").set({
      userId: ALICE_UID,
      surahNumber: 67,
      memorizedAyahs: 15,
      totalAyahs: 30,
      revisionCount: 3,
      masteryPercent: 50,
      notes: "Revision completed",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // List queries scoped to owner succeed (even without orderBy/where)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("worship_logs").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("favorite_cities").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("hifz").get());

  // Cross-user read & write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("bookmarks").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_hack").set({
      userId: BOB_UID,
      surahNumber: 1,
      ayahNumber: 1,
      surahName: "الفاتحة",
      ayahText: "بسم الله",
      note: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Extra @DocumentId 'id' key rejected on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1_1").set({
      id: "bm_1_1",
      userId: ALICE_UID,
      surahNumber: 1,
      ayahNumber: 1,
      surahName: "الفاتحة",
      ayahText: "بسم الله",
      note: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
