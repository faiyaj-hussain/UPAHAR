const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const admin = require("firebase-admin");
const { Timestamp } = require("firebase-admin/firestore");

const {
  WorkflowError,
  executeSelectRecipient,
  executeDeclineRequest,
  executeCancelOrReleaseReservation,
  executeCompleteHandoff,
  executeExpireReservations,
  syncItemRequestCount,
  closeRequestsForRemovedItem,
} = require("../lib/requestWorkflows");

process.env.FIRESTORE_EMULATOR_HOST = process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085";
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";

let db;

async function clearCollection(name) {
  const snap = await db.collection(name).get();
  const batch = db.batch();
  for (const doc of snap.docs) {
    batch.delete(doc.ref);
  }
  await batch.commit();
}

async function seedBaseline() {
  const now = Timestamp.now();
  await Promise.all([
    db.collection("users").doc("owner_1").set({
      uid: "owner_1",
      displayName: "Ananya Sharma",
      areaLabel: "Hetauda Ward 4",
      givenCount: 0,
      receivedCount: 0,
      status: "active",
      createdAt: now,
      updatedAt: now,
    }),
    db.collection("users").doc("req_1").set({
      uid: "req_1",
      displayName: "Rohan K.",
      areaLabel: "Hetauda Ward 5",
      givenCount: 0,
      receivedCount: 0,
      status: "active",
      createdAt: now,
      updatedAt: now,
    }),
    db.collection("users").doc("req_2").set({
      uid: "req_2",
      displayName: "Meera N.",
      areaLabel: "Hetauda Ward 2",
      givenCount: 0,
      receivedCount: 0,
      status: "active",
      createdAt: now,
      updatedAt: now,
    }),
    db.collection("items").doc("item_1").set({
      ownerId: "owner_1",
      ownerName: "Ananya Sharma",
      title: "Wooden study desk lamp",
      titleLower: "wooden study desk lamp",
      searchTokens: ["wooden", "study", "desk", "lamp"],
      description: "Sturdy study lamp with warm LED bulb.",
      categoryId: "home_kitchen",
      condition: "good",
      areaLabel: "Hetauda Ward 4",
      latitudeApprox: 27.428,
      longitudeApprox: 85.032,
      geohash: "tuuz5k8",
      photoUrls: ["https://example.com/lamp.jpg"],
      status: "available",
      requestCount: 2,
      createdAt: now,
      updatedAt: now,
    }),
    db.collection("requests").doc("item_1_req_1").set({
      itemId: "item_1",
      itemTitle: "Wooden study desk lamp",
      ownerId: "owner_1",
      requesterId: "req_1",
      requesterName: "Rohan K.",
      message: "Need this for my CSIT semester desk. Can pick up tomorrow.",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    }),
    db.collection("requests").doc("item_1_req_2").set({
      itemId: "item_1",
      itemTitle: "Wooden study desk lamp",
      ownerId: "owner_1",
      requesterId: "req_2",
      requesterName: "Meera N.",
      message: "Would love this lamp for my hostel room. Free this evening.",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    }),
  ]);
}

before(() => {
  if (admin.apps.length === 0) {
    admin.initializeApp({ projectId: PROJECT_ID });
  }
  db = admin.firestore();
});

beforeEach(async () => {
  // Clean blocks subcollections first
  for (const uid of ["owner_1", "req_1", "req_2"]) {
    const blocks = await db.collection("users").doc(uid).collection("blocks").get();
    for (const doc of blocks.docs) {
      await doc.ref.delete();
    }
  }
  await clearCollection("contactShares");
  await clearCollection("requests");
  await clearCollection("items");
  await clearCollection("users");
  await seedBaseline();
});

after(async () => {
  await Promise.all(admin.apps.map((app) => app.delete()));
});

test("selectRecipient atomically reserves item for 72h, selects winner, auto-declines other pending requests, and blocks concurrent double-selection", async () => {
  const fixedNow = Date.UTC(2026, 11, 25, 12, 0, 0);

  // Fire two concurrent selections for different requesters on the same item
  const results = await Promise.allSettled([
    executeSelectRecipient(db, "owner_1", "item_1", "item_1_req_1", fixedNow, 72),
    executeSelectRecipient(db, "owner_1", "item_1", "item_1_req_2", fixedNow, 72),
  ]);

  const fulfilled = results.filter((r) => r.status === "fulfilled");
  const rejected = results.filter((r) => r.status === "rejected");

  assert.equal(fulfilled.length, 1, "Exactly one concurrent selection must succeed");
  assert.equal(rejected.length, 1, "Second concurrent selection must fail atomically");

  const winner = fulfilled[0].value;
  assert.equal(winner.status, "reserved");
  assert.equal(winner.declinedCount, 1);
  assert.equal(
    winner.reservationExpiresAtMillis,
    fixedNow + 72 * 60 * 60 * 1000
  );

  const itemData = (await db.collection("items").doc("item_1").get()).data();
  assert.equal(itemData.status, "reserved");
  assert.equal(itemData.selectedRequestId, winner.selectedRequestId);

  const loserId =
    winner.selectedRequestId === "item_1_req_1" ? "item_1_req_2" : "item_1_req_1";
  const winnerReq = (await db.collection("requests").doc(winner.selectedRequestId).get()).data();
  const loserReq = (await db.collection("requests").doc(loserId).get()).data();
  assert.equal(winnerReq.status, "selected");
  assert.equal(loserReq.status, "declined");
});

test("selectRecipient denies non-owners and blocked pairs", async () => {
  await assert.rejects(
    () => executeSelectRecipient(db, "req_1", "item_1", "item_1_req_1"),
    (err) => err instanceof WorkflowError && err.code === "permission-denied"
  );

  await db
    .collection("users")
    .doc("req_1")
    .collection("blocks")
    .doc("owner_1")
    .set({ blockedUid: "owner_1", createdAt: Timestamp.now() });

  await assert.rejects(
    () => executeSelectRecipient(db, "owner_1", "item_1", "item_1_req_1"),
    (err) => err instanceof WorkflowError && err.code === "permission-denied"
  );
});

test("completeHandoff is strictly owner-only, atomic, and idempotent (retries never double-count)", async () => {
  await executeSelectRecipient(db, "owner_1", "item_1", "item_1_req_1");

  // Non-owner cannot confirm handoff
  await assert.rejects(
    () => executeCompleteHandoff(db, "req_1", "item_1", "item_1_req_1"),
    (err) => err instanceof WorkflowError && err.code === "permission-denied"
  );

  // First owner confirmation succeeds and increments counters once
  const first = await executeCompleteHandoff(db, "owner_1", "item_1", "item_1_req_1");
  assert.equal(first.status, "given");
  assert.equal(first.alreadyCompleted, false);

  // Retry is idempotent and does NOT increment counters again
  const retry = await executeCompleteHandoff(db, "owner_1", "item_1", "item_1_req_1");
  assert.equal(retry.status, "given");
  assert.equal(retry.alreadyCompleted, true);

  const itemData = (await db.collection("items").doc("item_1").get()).data();
  const reqData = (await db.collection("requests").doc("item_1_req_1").get()).data();
  const ownerData = (await db.collection("users").doc("owner_1").get()).data();
  const recipientData = (await db.collection("users").doc("req_1").get()).data();

  assert.equal(itemData.status, "given");
  assert.equal(reqData.status, "completed");
  assert.equal(ownerData.givenCount, 1);
  assert.equal(recipientData.receivedCount, 1);
});

test("completeHandoff rejects expired reservations and bidirectional blocks", async () => {
  const start = Date.UTC(2026, 11, 20, 10, 0, 0);
  await executeSelectRecipient(db, "owner_1", "item_1", "item_1_req_1", start, 72);

  // After 72h expiry window -> rejected before scheduler runs
  await assert.rejects(
    () => executeCompleteHandoff(db, "owner_1", "item_1", "item_1_req_1", start + 72 * 3600 * 1000 + 1000),
    (err) => err instanceof WorkflowError && err.code === "failed-precondition"
  );

  // Within window, but blocked -> rejected with permission-denied
  await db
    .collection("users")
    .doc("req_1")
    .collection("blocks")
    .doc("owner_1")
    .set({ blockedUid: "owner_1", createdAt: Timestamp.now() });

  await assert.rejects(
    () => executeCompleteHandoff(db, "owner_1", "item_1", "item_1_req_1", start + 3600 * 1000),
    (err) => err instanceof WorkflowError && err.code === "permission-denied"
  );
});

test("cancelOrReleaseReservation releases item to available and never reverts selected request to pending", async () => {
  await executeSelectRecipient(db, "owner_1", "item_1", "item_1_req_1");

  // Unrelated user cannot release
  await assert.rejects(
    () => executeCancelOrReleaseReservation(db, "req_2", "item_1", "item_1_req_1"),
    (err) => err instanceof WorkflowError && err.code === "permission-denied"
  );

  // Selected requester cancels -> item returns to available, request becomes cancelled
  const res = await executeCancelOrReleaseReservation(db, "req_1", "item_1", "item_1_req_1");
  assert.equal(res.status, "available");

  const itemData = (await db.collection("items").doc("item_1").get()).data();
  const reqData = (await db.collection("requests").doc("item_1_req_1").get()).data();
  assert.equal(itemData.status, "available");
  assert.equal(itemData.selectedRequestId, undefined);
  assert.equal(itemData.reservationExpiresAt, undefined);
  assert.equal(reqData.status, "cancelled");
});

test("expireReservations idempotently expires overdue reservations and returns items to available", async () => {
  const start = Date.UTC(2026, 11, 20, 10, 0, 0);
  await executeSelectRecipient(db, "owner_1", "item_1", "item_1_req_1", start, 72);

  // Before 72h -> nothing expires
  const beforeExpiry = await executeExpireReservations(db, start + 71 * 3600 * 1000);
  assert.equal(beforeExpiry.expiredCount, 0);

  // After 72h -> expires cleanly
  const afterExpiry = await executeExpireReservations(db, start + 73 * 3600 * 1000);
  assert.equal(afterExpiry.expiredCount, 1);

  // Running again is idempotent (0 expired)
  const repeat = await executeExpireReservations(db, start + 74 * 3600 * 1000);
  assert.equal(repeat.expiredCount, 0);

  const itemData = (await db.collection("items").doc("item_1").get()).data();
  const reqData = (await db.collection("requests").doc("item_1_req_1").get()).data();
  assert.equal(itemData.status, "available");
  assert.equal(reqData.status, "expired");
});

test("declineRequest, syncItemRequestCount, and closeRequestsForRemovedItem maintain accurate counts and clean state", async () => {
  await executeDeclineRequest(db, "owner_1", "item_1_req_2");
  const declined = (await db.collection("requests").doc("item_1_req_2").get()).data();
  assert.equal(declined.status, "declined");

  await syncItemRequestCount(db, "item_1");
  let itemData = (await db.collection("items").doc("item_1").get()).data();
  assert.equal(itemData.requestCount, 1);

  await closeRequestsForRemovedItem(db, "item_1");
  const req1 = (await db.collection("requests").doc("item_1_req_1").get()).data();
  itemData = (await db.collection("items").doc("item_1").get()).data();
  assert.equal(req1.status, "cancelled");
  assert.equal(itemData.requestCount, 0);
});
