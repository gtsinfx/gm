const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validScanPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    target: "1.1.1.1",
    targetType: "IP",
    resolvedIp: "1.1.1.1",
    asn: "AS13335",
    prefix: "1.1.1.0/24",
    organization: "CLOUDFLARENET",
    rpkiStatus: "VALID",
    countryCode: "AU",
    city: "Sydney",
    latitude: -33.8688,
    longitude: 151.2093,
    announcedV4: 2800,
    announcedV6: 1900,
    peersCount: 420,
    riskLevel: "LOW",
    pinned: false,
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

test("Unauthenticated user cannot list, read, or write scans", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("scans").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("scans")
      .doc("scan_1")
      .set(validScanPayload(ALICE_UID))
  );
});

test("Owner can list empty collection, create valid scan, and partially update pinned/notes/aiSummary", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const scansCol = aliceDb.collection("users").doc(ALICE_UID).collection("scans");

  await assertSucceeds(scansCol.get());

  await assertSucceeds(scansCol.doc("scan_1").set(validScanPayload(ALICE_UID)));

  await assertSucceeds(
    scansCol.doc("scan_1").update({
      pinned: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    scansCol.doc("scan_1").update({
      aiSummary: "สรุปผล GIS: พิกัดอยู่ที่ซิดนีย์ ออสเตรเลีย (RPKI VALID)",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(scansCol.doc("scan_1").delete());
});

test("Rejects @DocumentId id key, ghost fields, future timestamps, and immutable createdAt/userId updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const scansCol = aliceDb.collection("users").doc(ALICE_UID).collection("scans");

  await assertFails(
    scansCol.doc("scan_with_id").set(validScanPayload(ALICE_UID, { id: "scan_with_id" }))
  );

  await assertFails(
    scansCol.doc("scan_ghost").set(validScanPayload(ALICE_UID, { isAdmin: true }))
  );

  await assertFails(
    scansCol
      .doc("scan_future")
      .set(validScanPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  await assertSucceeds(scansCol.doc("scan_valid").set(validScanPayload(ALICE_UID)));

  await assertFails(
    scansCol.doc("scan_valid").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertFails(
    scansCol.doc("scan_valid").update({
      target: "8.8.8.8",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("scans")
      .doc("bob_scan")
      .set(validScanPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobScans = aliceDb.collection("users").doc(BOB_UID).collection("scans");

  await assertFails(bobScans.get());
  await assertFails(bobScans.doc("bob_scan").get());
  await assertFails(
    bobScans.doc("bob_scan").update({ pinned: true, updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(bobScans.doc("bob_scan").delete());
  await assertFails(bobScans.doc("alice_inject").set(validScanPayload(ALICE_UID)));
});

test("Verified gtsinfx@gmail.com has admin read access while unverified email is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("scans")
      .doc("bob_scan")
      .set(validScanPayload(BOB_UID));
  });

  const verifiedAdminDb = testEnv
    .authenticatedContext("admin_uid", {
      email: "gtsinfx@gmail.com",
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(
    verifiedAdminDb.collection("users").doc(BOB_UID).collection("scans").doc("bob_scan").get()
  );

  const unverifiedDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: "gtsinfx@gmail.com",
      email_verified: false,
    })
    .firestore();
  await assertFails(
    unverifiedDb.collection("users").doc(BOB_UID).collection("scans").doc("bob_scan").get()
  );
});

test("Verified admin can query collectionGroup('scans') across users while non-admin and unverified users are denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminCtxDb = context.firestore();
    await adminCtxDb.collection("users").doc(ALICE_UID).collection("scans").doc("alice_scan").set(validScanPayload(ALICE_UID));
    await adminCtxDb.collection("users").doc(BOB_UID).collection("scans").doc("bob_scan").set(validScanPayload(BOB_UID, { target: "8.8.8.8" }));
  });

  const verifiedAdminDb = testEnv
    .authenticatedContext("admin_uid", {
      email: "gtsinfx@gmail.com",
      email_verified: true,
    })
    .firestore();
  const snap = await assertSucceeds(verifiedAdminDb.collectionGroup("scans").get());
  if (snap.size !== 2) {
    throw new Error(`Expected 2 docs in collectionGroup('scans'), got ${snap.size}`);
  }

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collectionGroup("scans").get());

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collectionGroup("scans").get());

  const unverifiedDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: "gtsinfx@gmail.com",
      email_verified: false,
    })
    .firestore();
  await assertFails(unverifiedDb.collectionGroup("scans").get());
});
