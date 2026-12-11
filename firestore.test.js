const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_gym_owner";
const BOB_UID = "bob_gym_owner";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

function buildMemberPayload(uid, overrides = {}) {
  const now = Date.now();
  const ts = new Date(now - 2000);
  return {
    userId: uid,
    memberCode: "FL-1042",
    fullName: "Aarav Sharma",
    phone: "+919876543210",
    planType: "MONTHLY",
    planDays: 30,
    startDateEpochMs: now,
    expiryDateEpochMs: now + 30 * 86400000,
    totalFee: 1500.5,
    amountPaid: 1000.0,
    pendingBalance: 500.5,
    lastPaymentMode: "UPI",
    lastCheckInEpochMs: 0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test("Unauthenticated user cannot read or write members, payments, or attendance", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("members").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("members")
      .doc("mem_1")
      .set(buildMemberPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("payments").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("attendance").get()
  );
});

test("Owner can create, list, update (check-in and renewal), and delete members with Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const membersCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("members");

  // Create member (mirrors FitLedgerRepository.addMemberWithInitialPayment)
  const createdTs = new Date(Date.now() - 5000);
  await assertSucceeds(
    membersCol.doc("mem_1").set(
      buildMemberPayload(ALICE_UID, {
        createdAt: createdTs,
        updatedAt: createdTs,
      })
    )
  );

  // List subcollection (empty or populated)
  await assertSucceeds(membersCol.get());

  // Action 1: Check-in partial update
  await assertSucceeds(
    membersCol.doc("mem_1").update({
      lastCheckInEpochMs: Date.now() - 1000,
      lastCheckInDate: "2026-12-10",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action 2: Renewal partial update
  await assertSucceeds(
    membersCol.doc("mem_1").update({
      planType: "QUARTERLY",
      planDays: 90,
      totalFee: 4000.0,
      amountPaid: 4000.0,
      pendingBalance: 0.0,
      lastPaymentMode: "CASH",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    membersCol.doc("mem_1").update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject @DocumentId 'id' inside create payload
  await assertFails(
    membersCol.doc("mem_2").set({
      id: "mem_2",
      ...buildMemberPayload(ALICE_UID),
    })
  );

  // Reject future timestamp
  await assertFails(
    membersCol.doc("mem_3").set(
      buildMemberPayload(ALICE_UID, {
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
    )
  );

  // Owner delete
  await assertSucceeds(membersCol.doc("mem_1").delete());
});

test("Cross-user isolation prevents Bob from reading or modifying Alice's gym data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("members")
      .doc("alice_mem")
      .set(buildMemberPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("members")
      .doc("alice_mem")
      .get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("members").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("members")
      .doc("alice_mem")
      .update({
        fullName: "Hijacked",
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});

test("Owner can create and list payments and attendance logs, while updates are blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const paymentsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("payments");
  const attendanceCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("attendance");

  const ts = new Date(Date.now() - 1000);
  await assertSucceeds(
    paymentsCol.doc("pay_1").set({
      userId: ALICE_UID,
      memberId: "mem_1",
      memberName: "Aarav Sharma",
      memberPhone: "+919876543210",
      planType: "MONTHLY",
      planDays: 30,
      totalFee: 1500.0,
      amountPaid: 1500.0,
      pendingBalance: 0.0,
      paymentMode: "UPI",
      newExpiryDateEpochMs: Date.now() + 30 * 86400000,
      note: "Initial membership registration",
      createdAt: ts,
    })
  );
  await assertSucceeds(paymentsCol.get());
  await assertFails(paymentsCol.doc("pay_1").update({ amountPaid: 9999.0 }));

  await assertSucceeds(
    attendanceCol.doc("att_1").set({
      userId: ALICE_UID,
      memberId: "mem_1",
      memberCode: "FL-1042",
      memberName: "Aarav Sharma",
      memberPhone: "+919876543210",
      checkInDate: "2026-12-10",
      checkInTimeLabel: "07:30 AM",
      checkInMethod: "QR_SCAN",
      membershipStatus: "ACTIVE",
      checkInEpochMs: Date.now() - 1000,
      createdAt: ts,
    })
  );
  await assertSucceeds(attendanceCol.get());
  await assertFails(
    attendanceCol.doc("att_1").update({ membershipStatus: "EXPIRED" })
  );
});
