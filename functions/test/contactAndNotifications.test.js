const { test, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const { initializeApp, getApps } = require("firebase-admin/app");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");

const {
  executeSelectRecipient,
  executeCancelOrReleaseReservation,
  executeCompleteHandoff,
  executeExpireReservations,
} = require("../lib/requestWorkflows");
const {
  executeUpdateContactConsent,
  executeGetAuthorizedContact,
} = require("../lib/contactWorkflows");
const {
  sendSafeNotification,
  sanitizeNotificationText,
} = require("../lib/notifications");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const app = getApps().length ? getApps()[0] : initializeApp({ projectId: PROJECT_ID });
const db = getFirestore(app);

async function clearCollection(name) {
  const snap = await db.collection(name).get();
  for (const doc of snap.docs) {
    if (name === "users") {
      for (const sub of ["blocks", "devices", "settings"]) {
        const subSnap = await doc.ref.collection(sub).get();
        await Promise.all(subSnap.docs.map((d) => d.ref.delete()));
      }
    }
    await doc.ref.delete();
  }
}

async function seedBaseScenario({
  ownerHasContact = true,
  recipientHasContact = true,
} = {}) {
  const now = Timestamp.now();
  await db.collection("users").doc("owner1").set({
    uid: "owner1",
    displayName: "Ananya Sharma",
    areaLabel: "Hetauda Ward 4",
    givenCount: 0,
    receivedCount: 0,
    status: "active",
    createdAt: now,
    updatedAt: now,
  });
  await db.collection("users").doc("req1").set({
    uid: "req1",
    displayName: "Rohan Kulkarni",
    areaLabel: "Hetauda Ward 5",
    givenCount: 0,
    receivedCount: 0,
    status: "active",
    createdAt: now,
    updatedAt: now,
  });
  await db.collection("users").doc("outsider").set({
    uid: "outsider",
    displayName: "Outsider User",
    areaLabel: "Hetauda Ward 2",
    givenCount: 0,
    receivedCount: 0,
    status: "active",
    createdAt: now,
    updatedAt: now,
  });
  if (ownerHasContact) {
    await db.collection("privateContacts").doc("owner1").set({
      uid: "owner1",
      phoneE164: "+9779841000001",
      preferredMethod: "whatsapp",
      updatedAt: now,
    });
  }
  if (recipientHasContact) {
    await db.collection("privateContacts").doc("req1").set({
      uid: "req1",
      phoneE164: "+9779841000002",
      preferredMethod: "call",
      updatedAt: now,
    });
  }
  await db.collection("items").doc("item1").set({
    ownerId: "owner1",
    ownerName: "Ananya Sharma",
    title: "Story books (set of 5)",
    titleLower: "story books (set of 5)",
    searchTokens: ["story", "books", "set"],
    description: "Clean illustrated story books ready for pickup.",
    categoryId: "books",
    condition: "good",
    areaLabel: "Hetauda Ward 4",
    latitudeApprox: 27.428,
    longitudeApprox: 85.032,
    geohash: "tuuz5k8",
    photoUrls: ["https://example.com/books.jpg"],
    status: "available",
    requestCount: 1,
    createdAt: now,
    updatedAt: now,
  });
  await db.collection("requests").doc("item1_req1").set({
    itemId: "item1",
    itemTitle: "Story books (set of 5)",
    ownerId: "owner1",
    requesterId: "req1",
    requesterName: "Rohan Kulkarni",
    message: "Would love these for my younger sister, can pick up tomorrow.",
    status: "pending",
    createdAt: now,
    updatedAt: now,
  });
}

async function clearEmulatorDb() {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  if (host) {
    const res = await fetch(
      `http://${host}/emulator/v1/projects/${PROJECT_ID}/databases/(default)/documents`,
      { method: "DELETE" }
    );
    if (res.ok) return;
  }
  await Promise.all([
    clearCollection("users"),
    clearCollection("privateContacts"),
    clearCollection("items"),
    clearCollection("requests"),
    clearCollection("contactShares"),
  ]);
}

beforeEach(async () => {
  await clearEmulatorDb();
});

test("selectRecipient initializes contactShares in waiting_for_consent; one consent cannot unlock contact; mutual consent unlocks getAuthorizedContact for participants only", async () => {
  await seedBaseScenario();
  const sel = await executeSelectRecipient(db, "owner1", "item1", "item1_req1");
  assert.equal(sel.status, "reserved");

  const shareSnap = await db.collection("contactShares").doc("item1_req1").get();
  assert.equal(shareSnap.exists, true);
  assert.equal(shareSnap.data().status, "waiting_for_consent");
  assert.equal(shareSnap.data().ownerConsent, false);
  assert.equal(shareSnap.data().requesterConsent, false);
  // Zero raw phone numbers in contactShares doc
  assert.equal("phoneE164" in shareSnap.data(), false);

  // One consent alone keeps status waiting_for_consent and blocks getAuthorizedContact
  const ownerConsented = await executeUpdateContactConsent(db, "owner1", "item1_req1", true);
  assert.equal(ownerConsented.status, "waiting_for_consent");
  assert.equal(ownerConsented.becameReady, false);

  await assert.rejects(
    () => executeGetAuthorizedContact(db, "owner1", "item1_req1"),
    (err) => err.code === "failed-precondition"
  );
  await assert.rejects(
    () => executeGetAuthorizedContact(db, "req1", "item1_req1"),
    (err) => err.code === "failed-precondition"
  );

  // Owner can withdraw consent BEFORE ready
  const withdrawn = await executeUpdateContactConsent(db, "owner1", "item1_req1", false);
  assert.equal(withdrawn.ownerConsent, false);
  assert.equal(withdrawn.status, "waiting_for_consent");

  // Both consent -> becomes ready
  await executeUpdateContactConsent(db, "owner1", "item1_req1", true);
  const readyRes = await executeUpdateContactConsent(db, "req1", "item1_req1", true);
  assert.equal(readyRes.status, "ready");
  assert.equal(readyRes.becameReady, true);

  // Once ready, withdrawal is strictly denied (monotonic)
  await assert.rejects(
    () => executeUpdateContactConsent(db, "owner1", "item1_req1", false),
    (err) => err.code === "failed-precondition"
  );

  // Owner gets recipient's contact; recipient gets owner's contact
  const forOwner = await executeGetAuthorizedContact(db, "owner1", "item1_req1");
  assert.equal(forOwner.phoneE164, "+9779841000002");
  assert.equal(forOwner.preferredMethod, "call");
  assert.equal(forOwner.participantRole, "recipient");

  const forRecipient = await executeGetAuthorizedContact(db, "req1", "item1_req1");
  assert.equal(forRecipient.phoneE164, "+9779841000001");
  assert.equal(forRecipient.preferredMethod, "whatsapp");
  assert.equal(forRecipient.participantRole, "owner");

  // Non-participant is strictly denied
  await assert.rejects(
    () => executeGetAuthorizedContact(db, "outsider", "item1_req1"),
    (err) => err.code === "permission-denied"
  );
});

test("Missing private contact blocks consenting until configured, and closing/blocking immediately cuts off getAuthorizedContact", async () => {
  await seedBaseScenario({ ownerHasContact: true, recipientHasContact: false });
  await executeSelectRecipient(db, "owner1", "item1", "item1_req1");

  // Recipient without private contact cannot consent yet
  await assert.rejects(
    () => executeUpdateContactConsent(db, "req1", "item1_req1", true),
    (err) => err.code === "failed-precondition" && err.message.includes("PRIVATE_CONTACT_REQUIRED")
  );

  // Once recipient configures private contact, mutual consent succeeds
  await db.collection("privateContacts").doc("req1").set({
    uid: "req1",
    phoneE164: "+9779841000002",
    preferredMethod: "sms",
    updatedAt: Timestamp.now(),
  });
  await executeUpdateContactConsent(db, "owner1", "item1_req1", true);
  const ready = await executeUpdateContactConsent(db, "req1", "item1_req1", true);
  assert.equal(ready.status, "ready");

  // Adding a block immediately revokes future getAuthorizedContact access
  await db.collection("users").doc("owner1").collection("blocks").doc("req1").set({
    blockedUid: "req1",
    createdAt: Timestamp.now(),
  });
  await assert.rejects(
    () => executeGetAuthorizedContact(db, "req1", "item1_req1"),
    (err) => err.code === "permission-denied"
  );

  // Removing block and releasing reservation closes contactShare and blocks access
  await db.collection("users").doc("owner1").collection("blocks").doc("req1").delete();
  await executeCancelOrReleaseReservation(db, "owner1", "item1", "item1_req1");
  const closedShare = await db.collection("contactShares").doc("item1_req1").get();
  assert.equal(closedShare.data().status, "closed");
  await assert.rejects(
    () => executeGetAuthorizedContact(db, "owner1", "item1_req1"),
    (err) => err.code === "failed-precondition"
  );
});

test("Handoff completion and reservation expiry both close contactShares and prevent further contact reads", async () => {
  await seedBaseScenario();
  await executeSelectRecipient(db, "owner1", "item1", "item1_req1");
  await executeUpdateContactConsent(db, "owner1", "item1_req1", true);
  await executeUpdateContactConsent(db, "req1", "item1_req1", true);

  await executeCompleteHandoff(db, "owner1", "item1", "item1_req1");
  const shareAfterHandoff = await db.collection("contactShares").doc("item1_req1").get();
  assert.equal(shareAfterHandoff.data().status, "closed");
  await assert.rejects(
    () => executeGetAuthorizedContact(db, "req1", "item1_req1"),
    (err) => err.code === "failed-precondition"
  );

  // Also test expiry closes contactShare and reports expired reservation metadata
  await db.collection("items").doc("item2").set({
    ownerId: "owner1",
    ownerName: "Ananya Sharma",
    title: "Desk lamp",
    titleLower: "desk lamp",
    searchTokens: ["desk", "lamp"],
    description: "Working study desk lamp.",
    categoryId: "home_kitchen",
    condition: "good",
    areaLabel: "Hetauda Ward 4",
    latitudeApprox: 27.428,
    longitudeApprox: 85.032,
    geohash: "tuuz5k8",
    photoUrls: ["https://example.com/lamp.jpg"],
    status: "available",
    requestCount: 1,
    createdAt: Timestamp.now(),
    updatedAt: Timestamp.now(),
  });
  await db.collection("requests").doc("item2_req1").set({
    itemId: "item2",
    itemTitle: "Desk lamp",
    ownerId: "owner1",
    requesterId: "req1",
    requesterName: "Rohan Kulkarni",
    message: "Need a lamp for evening study sessions.",
    status: "pending",
    createdAt: Timestamp.now(),
    updatedAt: Timestamp.now(),
  });
  const pastNow = Date.now() - 80 * 3600 * 1000;
  await executeSelectRecipient(db, "owner1", "item2", "item2_req1", pastNow, 72);
  const expRes = await executeExpireReservations(db, Date.now());
  assert.equal(expRes.expiredCount, 1);
  assert.equal(expRes.expiredReservations.length, 1);
  assert.equal(expRes.expiredReservations[0].itemId, "item2");
  const shareAfterExpiry = await db.collection("contactShares").doc("item2_req1").get();
  assert.equal(shareAfterExpiry.data().status, "closed");
});

test("sendSafeNotification respects preference toggles, bidirectional blocks, redacts phone-like PII, and prunes invalid tokens", async () => {
  await seedBaseScenario();
  const now = Timestamp.now();
  await db.collection("users").doc("owner1").collection("devices").doc("dev_valid").set({
    deviceId: "dev_valid",
    fcmToken: "valid_fcm_token_1234567890abcdef",
    platform: "android",
    updatedAt: now,
  });
  await db.collection("users").doc("owner1").collection("devices").doc("dev_stale").set({
    deviceId: "dev_stale",
    fcmToken: "stale_fcm_token_1234567890abcdef",
    platform: "android",
    updatedAt: now,
  });

  const sentMessages = [];
  const fakeSender = {
    async sendMulticast(msg) {
      sentMessages.push(msg);
      return {
        responses: msg.tokens.map((tok) =>
          tok.startsWith("stale_")
            ? { success: false, errorCode: "messaging/registration-token-not-registered" }
            : { success: true }
        ),
      };
    },
  };

  // Send succeeds, strips any phone-like digits, and prunes stale token
  const res1 = await sendSafeNotification(db, fakeSender, {
    targetUid: "owner1",
    actorUid: "req1",
    category: "new_gift_requests",
    title: "New gift request",
    body: "Call +977 9841234567 about Story books",
    route: "incoming_requests",
    itemId: "item1",
    requestId: "item1_req1",
  });
  assert.equal(res1.sent, 1);
  assert.equal(res1.pruned, 1);
  assert.equal(sentMessages[0].notification.body.includes("9841234567"), false);
  assert.equal(sanitizeNotificationText("Reach me at +9779841234567", 80).includes("9841"), false);

  const staleDoc = await db.collection("users").doc("owner1").collection("devices").doc("dev_stale").get();
  assert.equal(staleDoc.exists, false);

  // Respect user opt-out toggle
  await db.collection("users").doc("owner1").collection("settings").doc("notifications").set({
    newGiftRequestsEnabled: false,
    contactConsentUpdatesEnabled: true,
    updatedAt: now,
  });
  const resOptOut = await sendSafeNotification(db, fakeSender, {
    targetUid: "owner1",
    actorUid: "req1",
    category: "new_gift_requests",
    title: "New gift request",
    body: "Should be skipped",
    route: "incoming_requests",
    itemId: "item1",
  });
  assert.equal(resOptOut.sent, 0);
  assert.equal(resOptOut.skippedReason, "preference_disabled");

  // Respect bidirectional block
  await db.collection("users").doc("owner1").collection("blocks").doc("req1").set({
    blockedUid: "req1",
    createdAt: now,
  });
  const resBlocked = await sendSafeNotification(db, fakeSender, {
    targetUid: "owner1",
    actorUid: "req1",
    category: "contact_consent_updates",
    title: "Consent update",
    body: "Should be skipped due to block",
    route: "contact_exchange",
    itemId: "item1",
  });
  assert.equal(resBlocked.sent, 0);
  assert.equal(resBlocked.skippedReason, "blocked");
});

test("updateContactConsent persists status=revoked when blocked, and consent/contact reads reject expired reservations", async () => {
  await seedBaseScenario();
  const start = Date.UTC(2026, 11, 20, 10, 0, 0);
  await executeSelectRecipient(db, "owner1", "item1", "item1_req1", start, 72);

  // Expired reservation (72h + 1s) rejected BEFORE scheduler runs
  const expiredNow = start + 72 * 3600 * 1000 + 1000;
  await assert.rejects(
    () => executeUpdateContactConsent(db, "owner1", "item1_req1", true, expiredNow),
    (err) => err.code === "failed-precondition"
  );

  // Within window: both consent -> ready, then expiredNow blocks getAuthorizedContact
  const validNow = start + 2 * 3600 * 1000;
  await executeUpdateContactConsent(db, "owner1", "item1_req1", true, validNow);
  await executeUpdateContactConsent(db, "req1", "item1_req1", true, validNow);
  await assert.rejects(
    () => executeGetAuthorizedContact(db, "req1", "item1_req1", expiredNow),
    (err) => err.code === "failed-precondition"
  );

  // Block exists -> updateContactConsent rejects with permission-denied AND persists status="revoked"
  await db.collection("users").doc("owner1").collection("blocks").doc("req1").set({
    blockedUid: "req1",
    createdAt: Timestamp.now(),
  });
  await assert.rejects(
    () => executeUpdateContactConsent(db, "req1", "item1_req1", true, validNow),
    (err) => err.code === "permission-denied"
  );
  const revokedShare = await db.collection("contactShares").doc("item1_req1").get();
  assert.equal(revokedShare.data().status, "revoked");
});
