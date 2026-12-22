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

test("Unauthenticated user cannot read or write user profiles or accounting records", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("accounting_records").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("accounting_records").doc("JOURNAL_JV-00001").set({
      userId: ALICE_UID,
      recordType: "JOURNAL",
      payload: { id: "JV-00001" },
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create and partially update profile and accounting records", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      displayName: "Alice",
      nextJournalSeq: 3,
      nextTicketSeq: 3,
      nextInvoiceSeq: 10022,
      nextPurchaseSeq: 4013,
      nextClosingSeq: 1,
      nextPrintSeq: 1001,
      nextAuditSeq: 1,
      shopSettings: { shopName: "الأصيل فون", managerPassword: "1234" },
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      nextJournalSeq: 4,
      nextPrintSeq: 1002,
      shopSettings: { shopName: "الأصيل فون برو", managerPassword: "1234" },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounting_records").doc("JOURNAL_JV-00001").set({
      userId: ALICE_UID,
      recordType: "JOURNAL",
      payload: { id: "JV-00001", description: "Opening entry" },
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounting_records").doc("PRINT_OP_PRT-1001").set({
      userId: ALICE_UID,
      recordType: "PRINT_OP",
      payload: { id: "PRT-1001", printType: "طباعة ملون", quantity: 5, unitPrice: 200 },
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounting_records").doc("AUDIT_LOG_AUD-1").set({
      userId: ALICE_UID,
      recordType: "AUDIT_LOG",
      payload: { id: "AUD-1", entityType: "INVOICE", entityId: "INV-10021", action: "EDIT" },
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounting_records").doc("JOURNAL_JV-00001").update({
      payload: { id: "JV-00001", description: "Updated entry", isReversed: true },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounting_records").get()
  );

  // Reject immutable createdAt mutation and extra fields
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounting_records").doc("JOURNAL_JV-00002").set({
      userId: ALICE_UID,
      recordType: "INVALID_TYPE",
      payload: {},
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const bobDb = context.firestore();
    await bobDb.collection("users").doc(BOB_UID).collection("accounting_records").doc("JOURNAL_JV-00001").set({
      userId: BOB_UID,
      recordType: "JOURNAL",
      payload: { id: "JV-00001" },
      createdAt: new Date(Date.now() - 10000),
      updatedAt: new Date(Date.now() - 10000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("accounting_records").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("accounting_records").doc("JOURNAL_JV-00001").update({
      payload: { hacked: true },
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
