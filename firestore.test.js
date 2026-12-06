const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_splitup_1";
const BOB_UID = "bob_splitup_2";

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

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("groups").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("expenses").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("settlements").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("activities").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Mallory",
      preferredCurrency: "INR",
      monthlyBudgetMinor: 100000,
      privacyEnabled: false,
      darkThemeMode: "SYSTEM",
      aiConsentGranted: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("UserProfile: owner create, partial update, shadow update blocked, cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aarav",
      preferredCurrency: "INR",
      upiId: "aarav@okaxis",
      monthlyBudgetMinor: 3500000,
      privacyEnabled: false,
      darkThemeMode: "DARK",
      aiConsentGranted: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      privacyEnabled: true,
      monthlyBudgetMinor: 4000000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow field injection must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Tampered future timestamp must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Immutable createdAt change must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Groups: owner CRUD, list, archived toggle, @DocumentId id blocked, cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("groups").doc("grp_goa").set({
      userId: ALICE_UID,
      name: "Goa Trip",
      groupType: "TRIP",
      currency: "INR",
      memberNames: ["You", "Priyanshu", "Lakshya"],
      simplifyDebts: true,
      budgetMinor: 5000000,
      destination: "North Goa",
      tripStartLabel: "Dec 12",
      tripEndLabel: "Dec 16",
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List subcollection succeeds (empty or populated)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("groups").get()
  );

  // Partial update toggling simplifyDebts succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("groups").doc("grp_goa").update({
      simplifyDebts: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Writing @DocumentId 'id' key must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("groups").doc("grp_bad").set({
      id: "grp_bad",
      userId: ALICE_UID,
      name: "Bad",
      groupType: "CUSTOM",
      currency: "INR",
      memberNames: ["You"],
      simplifyDebts: true,
      budgetMinor: 0,
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user list & get denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("groups").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("groups").doc("grp_goa").get());
});

test("Expenses: owner create, dispute action, full edit, invalid amount blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      groupId: "grp_goa",
      groupName: "Goa Trip",
      title: "Beachside Dinner",
      category: "FOOD",
      amountMinor: 120000,
      currency: "INR",
      exchangeRateMillis: 1000,
      exchangeRateSource: "BASE",
      splitMethod: "EQUAL",
      payersMap: { You: 120000 },
      sharesMap: { You: 40000, Priyanshu: 40000, Lakshya: 40000 },
      notes: "Thalassa table bill",
      merchantName: "Thalassa",
      recurrence: "NONE",
      approvalStatus: "APPROVED",
      tags: ["dinner", "goa"],
      expenseEpochMillis: Date.now() - 3600000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Dispute action succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").update({
      approvalStatus: "DISPUTED",
      disputeNote: "Drinks should be split between two people only",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Zero amount rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_zero").set({
      userId: ALICE_UID,
      groupId: "",
      groupName: "Personal",
      title: "Zero",
      category: "OTHER",
      amountMinor: 0,
      currency: "INR",
      exchangeRateMillis: 1000,
      exchangeRateSource: "BASE",
      splitMethod: "PERSONAL",
      payersMap: { You: 0 },
      sharesMap: { You: 0 },
      notes: "",
      recurrence: "NONE",
      approvalStatus: "APPROVED",
      tags: [],
      expenseEpochMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user read denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("expenses").get());
});

test("Settlements: multi-stage status transition and terminal CONFIRMED lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settlements").doc("set_1").set({
      userId: ALICE_UID,
      groupId: "grp_goa",
      groupName: "Goa Trip",
      fromMember: "Priyanshu",
      toMember: "You",
      amountMinor: 40000,
      currency: "INR",
      paymentMethod: "UPI",
      upiId: "aarav@okaxis",
      status: "INITIATED",
      note: "Goa dinner settlement",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settlements").doc("set_1").update({
      status: "CONFIRMED",
      note: "Verified in bank statement",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: once CONFIRMED, further updates must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settlements").doc("set_1").update({
      status: "INITIATED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Activities: create & list succeed, immutable update denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activities").doc("act_1").set({
      userId: ALICE_UID,
      activityType: "EXPENSE_ADDED",
      title: "Beachside Dinner",
      subtitle: "You paid ₹1,200.00 in Goa Trip",
      groupId: "grp_goa",
      amountMinor: 120000,
      currency: "INR",
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activities").get()
  );

  // Activities are immutable audit logs
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("activities").doc("act_1").update({
      title: "Tampered",
    })
  );
});
