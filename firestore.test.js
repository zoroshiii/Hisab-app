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
const FOUNDER_EMAIL = "abhigyro360@gmail.com";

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

test("Unauthenticated users cannot read or write user profiles or backups", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
      email: "anon@example.com",
      accountTier: "FREE",
      cloudBackupEnabled: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("backups").get());
});

test("Owner can create and update FREE profile but cannot escalate tier or spoof founder", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Rider",
      email: "alice@example.com",
      accountTier: "FREE",
      cloudBackupEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update of allowed fields succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Pidge Rider",
      cloudBackupEnabled: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Self-escalation to PREMIUM or FOUNDER must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountTier: "PREMIUM",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field shadow update must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Founder token with verified founder email can create FOUNDER profile; spoofed unverified email fails", async () => {
  const spoofedDb = testEnv.authenticatedContext(BOB_UID, {
    email: FOUNDER_EMAIL,
    email_verified: false,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(
    spoofedDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Spoof",
      email: FOUNDER_EMAIL,
      accountTier: "FOUNDER",
      cloudBackupEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  const founderDb = testEnv.authenticatedContext(ALICE_UID, {
    email: FOUNDER_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    founderDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Founder",
      email: FOUNDER_EMAIL,
      accountTier: "FOUNDER",
      cloudBackupEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create, list, and delete cloud backup snapshots; cross-user access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("backup_1").set({
      userId: ALICE_UID,
      label: "Manual Cloud Backup",
      confirmedTotal: 1250.0,
      availableBalance: 900.0,
      remainingDebt: 5000.0,
      orders: [{ platform: "Pidge", orderId: "PDG-101", amount: 120.0 }],
      bills: [],
      debts: [],
      expenses: [],
      allocationRules: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").get()
  );

  // Cross-user read & write denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("backups").doc("backup_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("backups").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("backups").doc("backup_1").delete()
  );
});
