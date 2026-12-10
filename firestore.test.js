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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validSnapshotData() {
  return {
    folders: [{ id: 1, name: "Physics", colorArgb: -16027782, updatedAt: 1700000000000 }],
    notebooks: [],
    drawings: [],
    studySessions: [],
    documentVersions: [],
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("cloud_backups").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("ai_study_notes").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Unauth",
      totalBackedUpItems: 0,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("UserProfile: owner create, get, partial update succeed; cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      lastSyncSummary: "Initial sync",
      totalBackedUpItems: 4,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      lastSyncSummary: "Synced 12 items",
      totalBackedUpItems: 12,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject listing root /users collection
  await assertFails(aliceDb.collection("users").get());

  // Reject cross-user read & write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field injection & immutable field change
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("CloudBackupRecord: owner CRUD & ordered list succeed; cross-user & invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cloud_backups").doc("backup_1").set({
      userId: ALICE_UID,
      title: "Evening Study Sync",
      summary: "1 folder • 0 boards",
      drawingsCount: 0,
      notebooksCount: 0,
      foldersCount: 1,
      sessionsCount: 0,
      schemaVersion: 4,
      snapshotData: validSnapshotData(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Ordered subcollection query matching Kotlin repository
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cloud_backups")
      .orderBy("updatedAt", "desc")
      .get()
  );

  // Empty subcollection list for Bob on his own path succeeds cleanly (no existing() trap)
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("cloud_backups").get()
  );

  // Cross-user access fails
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("cloud_backups").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("cloud_backups").doc("backup_1").delete()
  );

  // Reject extra @DocumentId `id` field in body
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cloud_backups").doc("backup_2").set({
      id: "backup_2",
      userId: ALICE_UID,
      title: "Bad Doc",
      summary: "x",
      drawingsCount: 0,
      notebooksCount: 0,
      foldersCount: 0,
      sessionsCount: 0,
      schemaVersion: 4,
      snapshotData: validSnapshotData(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future client timestamp tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cloud_backups").doc("backup_future").set({
      userId: ALICE_UID,
      title: "Future Doc",
      summary: "x",
      drawingsCount: 0,
      notebooksCount: 0,
      foldersCount: 0,
      sessionsCount: 0,
      schemaVersion: 4,
      snapshotData: validSnapshotData(),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cloud_backups").doc("backup_1").delete()
  );
});

test("AiStudyNote: owner CRUD & enum bounds enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 8000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_study_notes").doc("note_1").set({
      userId: ALICE_UID,
      mode: "MATH_SOLVER",
      prompt: "Solve 2x + 6 = 14",
      headline: "Linear Equation Solution",
      body: "2x = 8, so x = 4.",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("ai_study_notes")
      .orderBy("updatedAt", "desc")
      .get()
  );

  // Reject invalid mode enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_study_notes").doc("note_bad").set({
      userId: ALICE_UID,
      mode: "UNKNOWN_MODE",
      prompt: "test",
      headline: "test",
      body: "test",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("ai_study_notes").doc("note_1").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_study_notes").doc("note_1").delete()
  );
});
