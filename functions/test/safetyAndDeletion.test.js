const { test, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const { initializeApp, getApps } = require("firebase-admin/app");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");

const { executeSelectRecipient } = require("../lib/requestWorkflows");
const {
  executeUpdateContactConsent,
  executeGetAuthorizedContact,
} = require("../lib/contactWorkflows");
const {
  executeBlockUser,
  executeDeleteAccount,
} = require("../lib/safetyWorkflows");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const app = getApps().length ? getApps()[0] : initializeApp({ projectId: PROJECT_ID });
const db = getFirestore(app);

async function clearEmulatorDb() {
  const host = process.env.FIRESTORE_EMULATOR_HOST;
  if (host) {
    const res = await fetch(
      `http://${host}/emulator/v1/projects/${PROJECT_ID}/databases/(default)/documents`,
      { method: "DELETE" }
    );
    if (res.ok) return;
  }
}

async function seedSafetyScenario() {
  const now = Timestamp.now();
  await db.collection("users").doc("owner1").set({
    uid: "owner1",
    displayName: "Ananya Sharma",
    photoUrl: "https://example.com/ananya.jpg",
    areaLabel: "Hetauda Ward 4",
    givenCount: 2,
    receivedCount: 1,
    status: "active",
    createdAt: now,
    updatedAt: now,
  });
  await db.collection("users").doc("req1").set({
    uid: "req1",
    displayName: "Rohan Kulkarni",
    photoUrl: "https://example.com/rohan.jpg",
    areaLabel: "Hetauda Ward 5",
    givenCount: 0,
    receivedCount: 1,
    status: "active",
    createdAt: now,
    updatedAt: now,
  });
  await db.collection("privateContacts").doc("owner1").set({
    uid: "owner1",
    phoneE164: "+9779841000001",
    preferredMethod: "whatsapp",
    updatedAt: now,
  });
  await db.collection("privateContacts").doc("req1").set({
    uid: "req1",
    phoneE164: "+9779841000002",
    preferredMethod: "call",
    updatedAt: now,
  });
  await db.collection("users").doc("req1").collection("devices").doc("dev_1").set({
    deviceId: "dev_1",
    fcmToken: "token_example_1234567890abcdef",
    platform: "android",
    updatedAt: now,
  });
  await db.collection("users").doc("req1").collection("settings").doc("notifications").set({
    newGiftRequestsEnabled: true,
    contactConsentUpdatesEnabled: true,
    updatedAt: now,
  });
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
  await db.collection("items").doc("item_rohan").set({
    ownerId: "req1",
    ownerName: "Rohan Kulkarni",
    title: "Metal desk lamp",
    titleLower: "metal desk lamp",
    searchTokens: ["metal", "desk", "lamp"],
    description: "Working study lamp for a neighbor.",
    categoryId: "home_kitchen",
    condition: "good",
    areaLabel: "Hetauda Ward 5",
    latitudeApprox: 27.425,
    longitudeApprox: 85.039,
    geohash: "tuuz5k9",
    photoUrls: ["https://example.com/lamp.jpg"],
    status: "available",
    requestCount: 0,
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

beforeEach(async () => {
  await clearEmulatorDb();
});

test("blockUser creates block, cancels active request, releases reserved item, revokes contactShare, and cuts off getAuthorizedContact", async () => {
  await seedSafetyScenario();
  await executeSelectRecipient(db, "owner1", "item1", "item1_req1");
  await executeUpdateContactConsent(db, "owner1", "item1_req1", true);
  await executeUpdateContactConsent(db, "req1", "item1_req1", true);

  // Confirm contact is readable before block
  const contactBefore = await executeGetAuthorizedContact(db, "req1", "item1_req1");
  assert.equal(contactBefore.phoneE164, "+9779841000001");

  // Self-block rejected
  await assert.rejects(
    () => executeBlockUser(db, "owner1", "owner1"),
    (err) => err.code === "invalid-argument"
  );

  // Owner blocks req1
  const blockResult = await executeBlockUser(db, "owner1", "req1", "Rohan Kulkarni");
  assert.equal(blockResult.blockedUid, "req1");
  assert.equal(blockResult.cancelledRequestsCount, 1);
  assert.equal(blockResult.revokedSharesCount, 1);

  // Block document persisted
  const blockDoc = await db.collection("users").doc("owner1").collection("blocks").doc("req1").get();
  assert.equal(blockDoc.exists, true);
  assert.equal(blockDoc.data().blockedDisplayName, "Rohan Kulkarni");

  // Request cancelled, item released to available, contactShare revoked
  const reqSnap = await db.collection("requests").doc("item1_req1").get();
  assert.equal(reqSnap.data().status, "cancelled");

  const itemSnap = await db.collection("items").doc("item1").get();
  assert.equal(itemSnap.data().status, "available");
  assert.equal(itemSnap.data().selectedRequestId, undefined);
  assert.equal(itemSnap.data().requestCount, 0);

  const shareSnap = await db.collection("contactShares").doc("item1_req1").get();
  assert.equal(shareSnap.data().status, "revoked");

  // getAuthorizedContact is immediately denied for both sides
  await assert.rejects(
    () => executeGetAuthorizedContact(db, "req1", "item1_req1"),
    (err) => err.code === "permission-denied" || err.code === "failed-precondition"
  );
  await assert.rejects(
    () => executeGetAuthorizedContact(db, "owner1", "item1_req1"),
    (err) => err.code === "permission-denied" || err.code === "failed-precondition"
  );
});

test("deleteMyAccount requires DELETE confirmation, purges PII & tokens, removes active items, releases reservations, closes shares, anonymizes profile, and deletes auth", async () => {
  await seedSafetyScenario();
  await executeSelectRecipient(db, "owner1", "item1", "item1_req1");
  await executeUpdateContactConsent(db, "owner1", "item1_req1", true);

  const deletedAuthUids = [];
  const mockAuthDeleter = async (uid) => {
    deletedAuthUids.push(uid);
  };
  const cleanedStorageUids = [];
  const mockStorageCleaner = async (uid) => {
    cleanedStorageUids.push(uid);
    return 2;
  };

  // Wrong or lowercase confirmation text rejected
  await assert.rejects(
    () => executeDeleteAccount(db, mockAuthDeleter, "req1", "wrong", mockStorageCleaner),
    (err) => err.code === "invalid-argument"
  );
  await assert.rejects(
    () => executeDeleteAccount(db, mockAuthDeleter, "req1", "delete", mockStorageCleaner),
    (err) => err.code === "invalid-argument"
  );
  assert.equal(deletedAuthUids.length, 0);
  assert.equal(cleanedStorageUids.length, 0);

  // Valid confirmation executes full deletion for req1
  const res = await executeDeleteAccount(db, mockAuthDeleter, "req1", "DELETE", mockStorageCleaner);
  assert.equal(res.status, "deleted");
  assert.equal(res.removedItemsCount, 1);
  assert.equal(res.cancelledRequestsCount, 1);
  assert.equal(res.closedContactSharesCount, 1);
  assert.equal(res.deletedStorageFilesCount, 2);
  assert.equal(res.authDeleted, true);
  assert.deepEqual(deletedAuthUids, ["req1"]);
  assert.deepEqual(cleanedStorageUids, ["req1"]);

  // Private contact, devices, and settings purged
  assert.equal((await db.collection("privateContacts").doc("req1").get()).exists, false);
  assert.equal((await db.collection("users").doc("req1").collection("devices").get()).size, 0);
  assert.equal((await db.collection("users").doc("req1").collection("settings").get()).size, 0);

  // Profile anonymized and locked as deletion_pending
  const userSnap = await db.collection("users").doc("req1").get();
  assert.equal(userSnap.data().status, "deletion_pending");
  assert.equal(userSnap.data().displayName, "Deleted member");
  assert.equal(userSnap.data().areaLabel, "");
  assert.equal(userSnap.data().photoUrl, undefined);

  // Rohan's own listing soft-removed and scrubbed of personal name/photos/location
  const ownItem = await db.collection("items").doc("item_rohan").get();
  assert.equal(ownItem.data().status, "removed");
  assert.equal(ownItem.data().ownerName, "Deleted member");
  assert.deepEqual(ownItem.data().photoUrls, []);
  assert.equal(ownItem.data().geohash, undefined);
  assert.equal(ownItem.data().latitudeApprox, undefined);

  // Owner1's item that was reserved for Rohan is released back to available
  const ownerItem = await db.collection("items").doc("item1").get();
  assert.equal(ownerItem.data().status, "available");
  assert.equal(ownerItem.data().selectedRequestId, undefined);

  // Request cancelled and scrubbed; contactShare closed and scrubbed
  const reqAfter = (await db.collection("requests").doc("item1_req1").get()).data();
  assert.equal(reqAfter.status, "cancelled");
  assert.equal(reqAfter.requesterName, "Deleted member");
  assert.equal(reqAfter.message, "");

  const shareAfter = (await db.collection("contactShares").doc("item1_req1").get()).data();
  assert.equal(shareAfter.status, "closed");
  assert.equal(shareAfter.requesterName, "Deleted member");

  // Non-PII audit log written
  const auditSnap = await db.collection("accountDeletionLogs").doc("req1").get();
  assert.equal(auditSnap.exists, true);
  assert.equal(auditSnap.data().removedItemsCount, 1);
  assert.equal(auditSnap.data().deletedStorageFilesCount, 2);
  assert.equal(auditSnap.data().storageCleanupStatus, "completed");
  assert.equal(auditSnap.data().storageCleanupFailedCount, 0);
});

test("deleteMyAccount does not swallow partial Storage failure, keeps Auth intact for retry, and succeeds idempotently on retry", async () => {
  await seedSafetyScenario();
  const { createExplicitBucketPhotoCleaner } = require("../lib/storageCleanup");

  const remainingFiles = new Set([
    "items/req1/item_rohan/photo_1.jpg",
    "items/req1/item_rohan/photo_2.jpg",
  ]);
  let failSecondFileOnce = true;
  const accessedBuckets = [];

  const fakeStorage = {
    bucket(name) {
      accessedBuckets.push(name);
      return {
        async getFiles({ prefix }) {
          const matched = [...remainingFiles]
            .filter((p) => p.startsWith(prefix))
            .map((filePath) => ({
              name: filePath,
              async delete() {
                if (filePath.endsWith("photo_2.jpg") && failSecondFileOnce) {
                  failSecondFileOnce = false;
                  throw new Error("Simulated transient storage error");
                }
                remainingFiles.delete(filePath);
              },
            }));
          return [matched];
        },
      };
    },
  };

  const cleaner = createExplicitBucketPhotoCleaner(fakeStorage, "explicit-staging.firebasestorage.app");
  const deletedAuthUids = [];
  const authDeleter = async (uid) => {
    deletedAuthUids.push(uid);
  };

  // Attempt 1: photo_1 succeeds, photo_2 fails transiently -> throws unavailable, Auth NOT deleted
  await assert.rejects(
    () => executeDeleteAccount(db, authDeleter, "req1", "DELETE", cleaner),
    (err) => err.code === "unavailable"
  );
  assert.deepEqual(accessedBuckets, ["explicit-staging.firebasestorage.app"]);
  assert.equal(deletedAuthUids.length, 0, "Auth must NOT be deleted when Storage cleanup partially fails");
  assert.equal(remainingFiles.size, 1);

  const partialAudit = (await db.collection("accountDeletionLogs").doc("req1").get()).data();
  assert.equal(partialAudit.storageCleanupStatus, "partial_failure");
  assert.equal(partialAudit.storageCleanupBucket, "explicit-staging.firebasestorage.app");
  assert.equal(partialAudit.storageCleanupFailedCount, 1);
  assert.equal(partialAudit.deletedStorageFilesCount, 1);

  // Attempt 2 (retry): deletes remaining photo_2, marks audit completed with cumulative count = 2, deletes Auth
  const retryRes = await executeDeleteAccount(db, authDeleter, "req1", "DELETE", cleaner);
  assert.equal(retryRes.status, "deleted");
  assert.equal(retryRes.deletedStorageFilesCount, 1);
  assert.equal(retryRes.storageBucket, "explicit-staging.firebasestorage.app");
  assert.equal(retryRes.authDeleted, true);
  assert.equal(remainingFiles.size, 0);
  assert.deepEqual(deletedAuthUids, ["req1"]);

  const finalAudit = (await db.collection("accountDeletionLogs").doc("req1").get()).data();
  assert.equal(finalAudit.storageCleanupStatus, "completed");
  assert.equal(finalAudit.storageCleanupFailedCount, 0);
  assert.equal(finalAudit.deletedStorageFilesCount, 2);

  // Attempt 3 (idempotent repeat even if Auth already deleted): succeeds cleanly
  const authAlreadyDeleted = async () => {
    const err = new Error("not found");
    err.code = "auth/user-not-found";
    throw err;
  };
  const repeatRes = await executeDeleteAccount(db, authAlreadyDeleted, "req1", "DELETE", cleaner);
  assert.equal(repeatRes.status, "deleted");
  assert.equal(repeatRes.deletedStorageFilesCount, 0);
  assert.equal(repeatRes.authDeleted, true);
});

