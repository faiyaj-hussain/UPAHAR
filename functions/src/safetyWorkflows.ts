import { FieldValue, Firestore } from "firebase-admin/firestore";
import { BatchOp, WorkflowError, commitInChunks, syncItemRequestCount } from "./requestWorkflows";
import { StorageCleanupError, StorageCleanupResult } from "./storageCleanup";

export interface BlockUserResult {
  blockedUid: string;
  cancelledRequestsCount: number;
  revokedSharesCount: number;
}

export interface DeleteAccountResult {
  status: "deleted";
  removedItemsCount: number;
  cancelledRequestsCount: number;
  closedContactSharesCount: number;
  deletedStorageFilesCount: number;
  storageBucket?: string;
  authDeleted: boolean;
}

export type AuthUserDeleter = (uid: string) => Promise<void>;
export type StoragePrefixCleaner = (uid: string) => Promise<StorageCleanupResult | number>;

function assertValidId(value: unknown, fieldName: string): string {
  if (typeof value !== "string" || !/^[a-zA-Z0-9_-]{1,128}$/.test(value)) {
    throw new WorkflowError("invalid-argument", `Invalid ${fieldName}.`);
  }
  return value;
}

/**
 * Releases a single reserved item back to available strictly inside a Firestore transaction,
 * avoiding races with concurrent completeHandoff or re-selection.
 */
async function releaseReservedItemTransactionally(
  db: Firestore,
  itemId: string,
  expectedRequestId: string
): Promise<boolean> {
  const itemRef = db.collection("items").doc(itemId);
  return db.runTransaction(async (tx) => {
    const itemSnap = await tx.get(itemRef);
    if (
      !itemSnap.exists ||
      itemSnap.data()?.status !== "reserved" ||
      itemSnap.data()?.selectedRequestId !== expectedRequestId
    ) {
      return false;
    }
    tx.update(itemRef, {
      status: "available",
      selectedRequestId: FieldValue.delete(),
      selectedRecipientId: FieldValue.delete(),
      reservationExpiresAt: FieldValue.delete(),
      requestCount: 0,
      updatedAt: FieldValue.serverTimestamp(),
    });
    return true;
  });
}

/**
 * Atomically blocks another user, revokes any active contactShares between the pair,
 * cancels active pending/selected requests in either direction (chunked <= 450 ops),
 * and transactionally releases any item reserved between them back to available.
 */
export async function executeBlockUser(
  db: Firestore,
  callerUid: string,
  rawTargetUid: unknown,
  rawTargetDisplayName?: unknown
): Promise<BlockUserResult> {
  const targetUid = assertValidId(rawTargetUid, "targetUid");
  if (targetUid === callerUid) {
    throw new WorkflowError("invalid-argument", "You cannot block yourself.");
  }

  const callerSnap = await db.collection("users").doc(callerUid).get();
  if (!callerSnap.exists || callerSnap.data()?.status !== "active") {
    throw new WorkflowError("permission-denied", "Account must be active.");
  }

  const targetSnap = await db.collection("users").doc(targetUid).get();
  const fallbackName =
    typeof targetSnap.data()?.displayName === "string"
      ? String(targetSnap.data()!.displayName).trim().slice(0, 60)
      : "";
  const suppliedName =
    typeof rawTargetDisplayName === "string"
      ? rawTargetDisplayName.trim().slice(0, 60)
      : "";
  const safeDisplayName = suppliedName || fallbackName;

  const serverNow = FieldValue.serverTimestamp();
  const blockPayload: Record<string, unknown> = {
    blockedUid: targetUid,
    createdAt: serverNow,
  };
  if (safeDisplayName.length > 0) {
    blockPayload.blockedDisplayName = safeDisplayName;
  }

  await db
    .collection("users")
    .doc(callerUid)
    .collection("blocks")
    .doc(targetUid)
    .set(blockPayload);

  // Query all requests and contactShares involving both users in either direction
  const [ownerToTargetSnap, targetToOwnerSnap, sharesOwnerSnap, sharesRequesterSnap] =
    await Promise.all([
      db
        .collection("requests")
        .where("ownerId", "==", callerUid)
        .where("requesterId", "==", targetUid)
        .get(),
      db
        .collection("requests")
        .where("ownerId", "==", targetUid)
        .where("requesterId", "==", callerUid)
        .get(),
      db
        .collection("contactShares")
        .where("ownerId", "==", callerUid)
        .where("requesterId", "==", targetUid)
        .get(),
      db
        .collection("contactShares")
        .where("ownerId", "==", targetUid)
        .where("requesterId", "==", callerUid)
        .get(),
    ]);

  const affectedItemIds = new Set<string>();
  const reservedItemsToRelease: Array<{ itemId: string; requestId: string }> = [];
  const ops: BatchOp[] = [];
  let cancelledRequestsCount = 0;
  let revokedSharesCount = 0;

  const allRequests = [...ownerToTargetSnap.docs, ...targetToOwnerSnap.docs];
  for (const reqDoc of allRequests) {
    const req = reqDoc.data();
    if (req.status === "pending" || req.status === "selected") {
      ops.push({
        type: "update",
        ref: reqDoc.ref,
        data: {
          status: "cancelled",
          updatedAt: serverNow,
        },
      });
      cancelledRequestsCount += 1;

      if (typeof req.itemId === "string" && req.itemId.length > 0) {
        affectedItemIds.add(req.itemId);
        if (req.status === "selected") {
          reservedItemsToRelease.push({ itemId: req.itemId, requestId: reqDoc.id });
        }
      }
    }
  }

  const allShares = [...sharesOwnerSnap.docs, ...sharesRequesterSnap.docs];
  for (const shareDoc of allShares) {
    const shareStatus = shareDoc.data()?.status;
    if (shareStatus !== "closed" && shareStatus !== "revoked") {
      ops.push({
        type: "update",
        ref: shareDoc.ref,
        data: {
          status: "revoked",
          closedAt: serverNow,
          updatedAt: serverNow,
        },
      });
      revokedSharesCount += 1;
    }
  }

  if (ops.length > 0) {
    await commitInChunks(db, ops);
  }

  // Release any reserved items strictly inside per-item transactions
  for (const entry of reservedItemsToRelease) {
    await releaseReservedItemTransactionally(db, entry.itemId, entry.requestId);
  }

  for (const itemId of affectedItemIds) {
    await syncItemRequestCount(db, itemId);
  }

  return {
    blockedUid: targetUid,
    cancelledRequestsCount,
    revokedSharesCount,
  };
}

/**
 * Deletes private PII, device tokens, settings, block entries, and uploaded Storage photos
 * for the authenticated user; soft-removes active listings and scrubs personal fields from
 * historical items/requests/contactShares; transactionally releases third-party reservations;
 * writes a non-PII deletion audit record; and deletes the Firebase Auth account.
 * All writes are chunked (<= 450 ops/batch) and idempotent if retried.
 */
export async function executeDeleteAccount(
  db: Firestore,
  authDeleter: AuthUserDeleter,
  callerUid: string,
  rawConfirmationText: unknown,
  storageCleaner?: StoragePrefixCleaner
): Promise<DeleteAccountResult> {
  if (typeof rawConfirmationText !== "string" || rawConfirmationText.trim() !== "DELETE") {
    throw new WorkflowError(
      "invalid-argument",
      "Please type DELETE in capital letters to confirm permanent account deletion."
    );
  }

  const serverNow = FieldValue.serverTimestamp();
  const userRef = db.collection("users").doc(callerUid);

  // 1. Delete isolated private contact and user subcollections (devices, settings, blocks)
  const [devicesSnap, settingsSnap, blocksSnap, userSnap] = await Promise.all([
    userRef.collection("devices").get(),
    userRef.collection("settings").get(),
    userRef.collection("blocks").get(),
    userRef.get(),
  ]);

  const purgeOps: BatchOp[] = [
    { type: "delete", ref: db.collection("privateContacts").doc(callerUid) },
  ];
  for (const doc of [...devicesSnap.docs, ...settingsSnap.docs, ...blocksSnap.docs]) {
    purgeOps.push({ type: "delete", ref: doc.ref });
  }

  // Anonymize public profile & mark deletion_pending immediately so client writes stop
  if (userSnap.exists) {
    purgeOps.push({
      type: "update",
      ref: userRef,
      data: {
        displayName: "Deleted member",
        areaLabel: "",
        photoUrl: FieldValue.delete(),
        status: "deletion_pending",
        updatedAt: serverNow,
      },
    });
  }
  await commitInChunks(db, purgeOps);

  // 2. Soft-remove active listings & scrub personal data (ownerName, photos, location) from all own listings
  const ownItemsSnap = await db.collection("items").where("ownerId", "==", callerUid).get();
  let removedItemsCount = 0;
  const itemOps: BatchOp[] = [];
  for (const itemDoc of ownItemsSnap.docs) {
    const status = itemDoc.data()?.status;
    if (status === "available" || status === "reserved") {
      itemOps.push({
        type: "update",
        ref: itemDoc.ref,
        data: {
          status: "removed",
          ownerName: "Deleted member",
          description: "",
          areaLabel: "",
          photoUrls: [],
          searchTokens: [],
          titleLower: "",
          latitudeApprox: FieldValue.delete(),
          longitudeApprox: FieldValue.delete(),
          geohash: FieldValue.delete(),
          selectedRequestId: FieldValue.delete(),
          selectedRecipientId: FieldValue.delete(),
          reservationExpiresAt: FieldValue.delete(),
          requestCount: 0,
          updatedAt: serverNow,
        },
      });
      removedItemsCount += 1;
    } else {
      // Scrub personal identifiers and photos from historical given/removed listings
      itemOps.push({
        type: "update",
        ref: itemDoc.ref,
        data: {
          ownerName: "Deleted member",
          areaLabel: "",
          photoUrls: [],
          latitudeApprox: FieldValue.delete(),
          longitudeApprox: FieldValue.delete(),
          geohash: FieldValue.delete(),
          updatedAt: serverNow,
        },
      });
    }
  }
  if (itemOps.length > 0) {
    await commitInChunks(db, itemOps);
  }

  // 3. Cancel active requests, scrub personal names/messages, close active contactShares
  const [ownerReqsSnap, requesterReqsSnap, ownerSharesSnap, requesterSharesSnap] =
    await Promise.all([
      db.collection("requests").where("ownerId", "==", callerUid).get(),
      db.collection("requests").where("requesterId", "==", callerUid).get(),
      db.collection("contactShares").where("ownerId", "==", callerUid).get(),
      db.collection("contactShares").where("requesterId", "==", callerUid).get(),
    ]);

  const seenReqIds = new Set<string>();
  const affectedThirdPartyItemIds = new Set<string>();
  const thirdPartyReservationsToRelease: Array<{ itemId: string; requestId: string }> = [];
  let cancelledRequestsCount = 0;
  let closedContactSharesCount = 0;

  const cleanupOps: BatchOp[] = [];

  for (const reqDoc of [...ownerReqsSnap.docs, ...requesterReqsSnap.docs]) {
    if (seenReqIds.has(reqDoc.id)) continue;
    seenReqIds.add(reqDoc.id);

    const req = reqDoc.data();
    const updateData: FirebaseFirestore.UpdateData<FirebaseFirestore.DocumentData> = {};
    let needsUpdate = false;

    if (req.status === "pending" || req.status === "selected") {
      updateData.status = "cancelled";
      needsUpdate = true;
      cancelledRequestsCount += 1;

      if (typeof req.itemId === "string" && req.itemId.length > 0 && req.ownerId !== callerUid) {
        affectedThirdPartyItemIds.add(req.itemId);
        if (req.status === "selected") {
          thirdPartyReservationsToRelease.push({ itemId: req.itemId, requestId: reqDoc.id });
        }
      }
    }

    if (req.requesterId === callerUid) {
      updateData.requesterName = "Deleted member";
      updateData.message = "";
      needsUpdate = true;
    }
    if (req.ownerId === callerUid) {
      updateData.itemPhotoUrl = FieldValue.delete();
      needsUpdate = true;
    }

    if (needsUpdate) {
      updateData.updatedAt = serverNow;
      cleanupOps.push({ type: "update", ref: reqDoc.ref, data: updateData });
    }
  }

  const seenShareIds = new Set<string>();
  for (const shareDoc of [...ownerSharesSnap.docs, ...requesterSharesSnap.docs]) {
    if (seenShareIds.has(shareDoc.id)) continue;
    seenShareIds.add(shareDoc.id);

    const share = shareDoc.data();
    const updateData: FirebaseFirestore.UpdateData<FirebaseFirestore.DocumentData> = {};
    let needsUpdate = false;

    if (share.status !== "closed" && share.status !== "revoked") {
      updateData.status = "closed";
      updateData.closedAt = serverNow;
      needsUpdate = true;
      closedContactSharesCount += 1;
    }
    if (share.ownerId === callerUid) {
      updateData.ownerName = "Deleted member";
      updateData.itemPhotoUrl = FieldValue.delete();
      needsUpdate = true;
    }
    if (share.requesterId === callerUid) {
      updateData.requesterName = "Deleted member";
      needsUpdate = true;
    }

    if (needsUpdate) {
      updateData.updatedAt = serverNow;
      cleanupOps.push({ type: "update", ref: shareDoc.ref, data: updateData });
    }
  }

  if (cleanupOps.length > 0) {
    await commitInChunks(db, cleanupOps);
  }

  // Release third-party reservations transactionally
  for (const entry of thirdPartyReservationsToRelease) {
    await releaseReservedItemTransactionally(db, entry.itemId, entry.requestId);
  }

  for (const itemId of affectedThirdPartyItemIds) {
    await syncItemRequestCount(db, itemId);
  }

  // 4. Delete uploaded listing photos from the explicitly configured Firebase Storage bucket
  //    BEFORE deleting Firebase Auth so partial failures can be safely retried while authenticated.
  let deletedStorageFilesCount = 0;
  let storageBucket: string | undefined;
  const auditRef = db.collection("accountDeletionLogs").doc(callerUid);

  if (storageCleaner) {
    try {
      const cleanupOut = await storageCleaner(callerUid);
      if (typeof cleanupOut === "number") {
        deletedStorageFilesCount = cleanupOut;
      } else {
        deletedStorageFilesCount = cleanupOut.deletedCount;
        storageBucket = cleanupOut.bucketName;
      }
    } catch (err: unknown) {
      const isStructured = err instanceof StorageCleanupError;
      const partialDeleted = isStructured ? err.deletedCount : 0;
      const failedCount = isStructured ? err.failedPaths.length : 1;
      const failedBucket = isStructured ? err.bucketName : undefined;
      console.error("Account deletion storage photo cleanup failed (retryable):", {
        uid: callerUid,
        bucketName: failedBucket ?? "unknown",
        deletedCount: partialDeleted,
        failedCount,
        message: err instanceof Error ? err.message : "unknown",
      });
      await auditRef.set(
        {
          uid: callerUid,
          removedItemsCount: FieldValue.increment(removedItemsCount),
          cancelledRequestsCount: FieldValue.increment(cancelledRequestsCount),
          closedContactSharesCount: FieldValue.increment(closedContactSharesCount),
          deletedStorageFilesCount: FieldValue.increment(partialDeleted),
          storageCleanupStatus: "partial_failure",
          storageCleanupFailedCount: failedCount,
          ...(failedBucket ? { storageCleanupBucket: failedBucket } : {}),
          lastAttemptAt: serverNow,
        },
        { merge: true }
      );
      throw new WorkflowError(
        "unavailable",
        "Unable to finish removing uploaded photos right now. Please retry account deletion."
      );
    }
  }

  // Non-PII audit log (merge + increment preserves cumulative counts across safe retries)
  await auditRef.set(
    {
      uid: callerUid,
      removedItemsCount: FieldValue.increment(removedItemsCount),
      cancelledRequestsCount: FieldValue.increment(cancelledRequestsCount),
      closedContactSharesCount: FieldValue.increment(closedContactSharesCount),
      deletedStorageFilesCount: FieldValue.increment(deletedStorageFilesCount),
      storageCleanupStatus: "completed",
      storageCleanupFailedCount: 0,
      ...(storageBucket ? { storageCleanupBucket: storageBucket } : {}),
      completedAt: serverNow,
    },
    { merge: true }
  );

  // 5. Delete Firebase Auth account & revoke refresh tokens (idempotent on auth/user-not-found)
  let authDeleted = false;
  try {
    await authDeleter(callerUid);
    authDeleted = true;
  } catch (err: unknown) {
    const code = (err as { code?: string })?.code ?? "";
    if (code === "auth/user-not-found") {
      authDeleted = true;
    } else {
      throw err;
    }
  }

  return {
    status: "deleted",
    removedItemsCount,
    cancelledRequestsCount,
    closedContactSharesCount,
    deletedStorageFilesCount,
    ...(storageBucket ? { storageBucket } : {}),
    authDeleted,
  };
}
