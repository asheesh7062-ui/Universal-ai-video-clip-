const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_1";
const BOB_UID = "bob_creator_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProjectPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Gaming Montage 4K",
    mode: "GAMING",
    aspectRatio: "9:16",
    resolution: "1080p",
    durationMs: 45000,
    trimStartMs: 0,
    trimEndMs: 45000,
    filterPreset: "Cyber Neon",
    transitionPreset: "Zoom Glitch",
    brightness: 0.1,
    contrast: 1.15,
    saturation: 1.2,
    overlayText: "CLUTCH WIN!",
    musicTrackName: "Synthwave Pulse",
    subtitleCount: 12,
    chapterCount: 3,
    notes: "Highlight reel",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validBackupPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    label: "Auto Cloud Backup",
    projectCount: 4,
    totalDurationMs: 180000,
    deviceName: "Pixel Studio",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validPublishPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    projectId: "proj_001",
    platform: "YOUTUBE_SHORTS",
    title: "Insane Clutch Highlights",
    description: "Edited with Universal AI Clip Maker",
    hashtags: ["#gaming", "#shorts", "#clutch"],
    visibility: "PUBLIC",
    publishStatus: "DRAFT",
    createdAt: now,
    updatedAt: now,
    ...overrides,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set(validProjectPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("backups").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("publishRecords").get());
});

test("Owner can create, list, partial update, and delete own projects", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_001");

  await assertSucceeds(ref.set(validProjectPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertSucceeds(
    ref.update({
      title: "Updated Gaming Montage",
      brightness: 0.25,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(ref.delete());
});

test("Rejects shadow fields, @DocumentId 'id' field, future timestamps, and immutable createdAt change", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("projects");

  await assertFails(col.doc("proj_ghost").set(validProjectPayload(ALICE_UID, { isAdmin: true })));
  await assertFails(col.doc("proj_id").set(validProjectPayload(ALICE_UID, { id: "proj_id" })));
  await assertFails(
    col.doc("proj_future").set(validProjectPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  await assertSucceeds(col.doc("proj_imm").set(validProjectPayload(ALICE_UID)));
  await assertFails(
    col.doc("proj_imm").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user access to projects, backups, and publish records is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).collection("projects").doc("bob_p1").set(validProjectPayload(BOB_UID));
    await db.collection("users").doc(BOB_UID).collection("backups").doc("bob_b1").set(validBackupPayload(BOB_UID));
    await db.collection("users").doc(BOB_UID).collection("publishRecords").doc("bob_r1").set(validPublishPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("projects").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("projects").doc("bob_p1").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("backups").doc("bob_b1").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("publishRecords").doc("bob_r1").get());
});

test("Owner can manage cloud backups and publish records with terminal SHARED lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  const backupRef = aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("bkp_1");
  await assertSucceeds(backupRef.set(validBackupPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("backups").get());

  const pubRef = aliceDb.collection("users").doc(ALICE_UID).collection("publishRecords").doc("pub_1");
  await assertSucceeds(pubRef.set(validPublishPayload(ALICE_UID)));
  await assertSucceeds(
    pubRef.update({
      publishStatus: "SHARED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Terminal SHARED state cannot be modified afterwards
  await assertFails(
    pubRef.update({
      title: "Tampered After Share",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
