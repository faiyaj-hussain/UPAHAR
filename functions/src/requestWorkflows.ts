import { FieldValue, Firestore, Timestamp } from "firebase-admin/firestore";
import { getReservationExpiryHours } from "./config";

export class WorkflowError extends Error {
  constructor(
    public readonly code:
      | "unauthenticated"
      | "permission-denied"
      | "invalid-argument"
      | "not-found"
      | "failed-precondition"
      | "unavailable",
    message: string
  ) {
    super(message);
    this.name = "WorkflowError";
  }
}

export interface SelectRecipientResult {
  status: "reserved";
  itemId: string;
  itemTitle: string;
  selectedRequestId: string;
  selectedRecipientId: string;
  reservationExpiresAtMillis: number;
  declinedCount: number;
  declinedRequesterIds: string[];
}

export interface DeclineRequestResult {
  status: "declined";
  requestId: string;
  itemId: string;
  itemTitle: string;
  requesterId: string;
}

export interface ReleaseReservationResult {
  status: "available";
  itemId: string;
  itemTitle: string;
  requestId: string;
  ownerId: string;
  requesterId: string;
  releasedByOwner: boolean;
}

export interface CompleteHandoffResult {
  status: "given";
  itemId: string;
  itemTitle: string;
  requestId: string;
  recipientId: string;
  alreadyCompleted: boolean;
}

export interface ExpiredReservationInfo {
  itemId: string;
  itemTitle: string;
  requestId: string;
  ownerId: string;
  requesterId: string;
}

export interface ExpireReservationsResult {
  expiredCount: number;
  expiredReservations: ExpiredReservationInfo[];
}

function assertValidId(value: unknown, fieldName: string): string {
  if (typeof value !== "string" || !/^[a-zA-Z0-9_-]{1,128}$/.test(value)) {
    throw new WorkflowError("invalid-argument", `Invalid ${fieldName}.`);
  }
  return value;
}

async function assertNotBlockedEitherWay(
  tx: FirebaseFirestore.Transaction,
  db: Firestore,
  uidA: string,
  uidB: string
): Promise<void> {
  const blockABRef = db.collection("users").doc(uidA).collection("blocks").doc(uidB);
  const blockBARef = db.collection("users").doc(uidB).collection("blocks").doc(uidA);
  const [blockAB, blockBA] = await Promise.all([tx.get(blockABRef), tx.get(blockBARef)]);
  if (blockAB.exists || blockBA.exists) {
    throw new WorkflowError(
      "permission-denied",
      "Action is not allowed because a block exists between these accounts."
    );
  }
}

export type BatchOp =
  | { type: "set"; ref: FirebaseFirestore.DocumentReference; data: FirebaseFirestore.DocumentData }
  | { type: "update"; ref: FirebaseFirestore.DocumentReference; data: FirebaseFirestore.UpdateData<FirebaseFirestore.DocumentData> }
  | { type: "delete"; ref: FirebaseFirestore.DocumentReference };

const MAX_BATCH_OPS = 450;
const TX_DECLINE_LIMIT = 400;
const EXPIRY_PAGE_SIZE = 50;
const MAX_EXPIRY_PER_RUN = 500;

/**
 * Commits an arbitrary number of Firestore write operations in safe chunks (<= 450 ops/batch)
 * so workflows never fail Firestore's 500-write batch limit.
 */
export async function commitInChunks(db: Firestore, ops: BatchOp[]): Promise<void> {
  for (let i = 0; i < ops.length; i += MAX_BATCH_OPS) {
    const slice = ops.slice(i, i + MAX_BATCH_OPS);
    const batch = db.batch();
    for (const op of slice) {
      if (op.type === "set") {
        batch.set(op.ref, op.data);
      } else if (op.type === "update") {
        batch.update(op.ref, op.data);
      } else {
        batch.delete(op.ref);
      }
    }
    await batch.commit();
  }
}

/**
 * Atomically selects one pending requester for an available gift:
 * - Verifies active owner, active requester, no bidirectional block, item available, request pending
 * - Reserves item with configurable expiry (default 72 hours)
 * - Marks chosen request as selected
 * - Initializes contactShares/{requestId} in waiting_for_consent (zero phone numbers stored)
 * - Automatically declines all other pending requests (in-transaction up to 400, then chunked drain)
 */
export async function executeSelectRecipient(
  db: Firestore,
  callerUid: string,
  rawItemId: unknown,
  rawRequestId: unknown,
  nowMillis: number = Date.now(),
  expiryHours: number = getReservationExpiryHours()
): Promise<SelectRecipientResult> {
  const itemId = assertValidId(rawItemId, "itemId");
  const requestId = assertValidId(rawRequestId, "requestId");

  const txResult = await db.runTransaction(async (tx) => {
    const itemRef = db.collection("items").doc(itemId);
    const reqRef = db.collection("requests").doc(requestId);
    const ownerUserRef = db.collection("users").doc(callerUid);
    const ownerContactRef = db.collection("privateContacts").doc(callerUid);
    const pendingQuery = db
      .collection("requests")
      .where("itemId", "==", itemId)
      .where("status", "==", "pending")
      .limit(TX_DECLINE_LIMIT);

    const [itemSnap, reqSnap, ownerSnap, ownerContactSnap, pendingSnap] = await Promise.all([
      tx.get(itemRef),
      tx.get(reqRef),
      tx.get(ownerUserRef),
      tx.get(ownerContactRef),
      tx.get(pendingQuery),
    ]);

    if (!ownerSnap.exists || ownerSnap.data()?.status !== "active") {
      throw new WorkflowError("permission-denied", "Account must be active.");
    }
    if (!itemSnap.exists) {
      throw new WorkflowError("not-found", "Gift listing not found.");
    }
    const item = itemSnap.data()!;
    if (item.ownerId !== callerUid) {
      throw new WorkflowError("permission-denied", "Only the listing owner can select a recipient.");
    }
    if (item.status !== "available") {
      throw new WorkflowError(
        "failed-precondition",
        "This gift is no longer available for selection."
      );
    }

    if (!reqSnap.exists) {
      throw new WorkflowError("not-found", "Request not found.");
    }
    const targetReq = reqSnap.data()!;
    if (targetReq.itemId !== itemId || targetReq.ownerId !== callerUid) {
      throw new WorkflowError("invalid-argument", "Request does not match this listing.");
    }
    if (targetReq.status !== "pending") {
      throw new WorkflowError(
        "failed-precondition",
        "Only a pending request can be selected."
      );
    }

    const requesterId = assertValidId(targetReq.requesterId, "requesterId");
    const requesterUserRef = db.collection("users").doc(requesterId);
    const requesterContactRef = db.collection("privateContacts").doc(requesterId);
    const [requesterSnap, requesterContactSnap] = await Promise.all([
      tx.get(requesterUserRef),
      tx.get(requesterContactRef),
    ]);
    if (!requesterSnap.exists || requesterSnap.data()?.status !== "active") {
      throw new WorkflowError(
        "failed-precondition",
        "The selected requester is no longer eligible."
      );
    }

    await assertNotBlockedEitherWay(tx, db, callerUid, requesterId);

    const reservationExpiresAtMillis = nowMillis + expiryHours * 60 * 60 * 1000;
    const reservationExpiresAt = Timestamp.fromMillis(reservationExpiresAtMillis);
    const serverNow = FieldValue.serverTimestamp();
    const itemTitle = typeof item.title === "string" ? item.title : "Gift";
    const ownerName =
      typeof ownerSnap.data()?.displayName === "string"
        ? ownerSnap.data()!.displayName
        : typeof item.ownerName === "string"
          ? item.ownerName
          : "Neighbor";
    const requesterName =
      typeof requesterSnap.data()?.displayName === "string"
        ? requesterSnap.data()!.displayName
        : typeof targetReq.requesterName === "string"
          ? targetReq.requesterName
          : "Neighbor";

    const ownerHasContact =
      ownerContactSnap.exists && typeof ownerContactSnap.data()?.phoneE164 === "string" && ownerContactSnap.data()!.phoneE164.length >= 8;
    const requesterHasContact =
      requesterContactSnap.exists && typeof requesterContactSnap.data()?.phoneE164 === "string" && requesterContactSnap.data()!.phoneE164.length >= 8;

    const primaryPhoto =
      Array.isArray(item.photoUrls) && typeof item.photoUrls[0] === "string"
        ? item.photoUrls[0]
        : typeof targetReq.itemPhotoUrl === "string"
          ? targetReq.itemPhotoUrl
          : null;

    tx.update(itemRef, {
      status: "reserved",
      selectedRequestId: requestId,
      selectedRecipientId: requesterId,
      reservationExpiresAt,
      requestCount: 1,
      updatedAt: serverNow,
    });

    tx.update(reqRef, {
      status: "selected",
      updatedAt: serverNow,
    });

    const sharePayload: Record<string, unknown> = {
      requestId,
      itemId,
      itemTitle,
      ownerId: callerUid,
      ownerName,
      requesterId,
      requesterName,
      ownerConsent: false,
      requesterConsent: false,
      ownerHasContact,
      requesterHasContact,
      status: "waiting_for_consent",
      createdAt: serverNow,
      updatedAt: serverNow,
    };
    if (primaryPhoto) {
      sharePayload.itemPhotoUrl = primaryPhoto;
    }
    tx.set(db.collection("contactShares").doc(requestId), sharePayload);

    let declinedCount = 0;
    const declinedRequesterIds: string[] = [];
    for (const doc of pendingSnap.docs) {
      if (doc.id !== requestId) {
        tx.update(doc.ref, {
          status: "declined",
          updatedAt: serverNow,
        });
        declinedCount += 1;
        const otherReqUid = doc.data()?.requesterId;
        if (typeof otherReqUid === "string" && otherReqUid.length > 0) {
          declinedRequesterIds.push(otherReqUid);
        }
      }
    }

    return {
      result: {
        status: "reserved" as const,
        itemId,
        itemTitle,
        selectedRequestId: requestId,
        selectedRecipientId: requesterId,
        reservationExpiresAtMillis,
        declinedCount,
        declinedRequesterIds,
      },
      mayHaveOverflowPending: pendingSnap.size >= TX_DECLINE_LIMIT,
    };
  });

  // Drain any overflow pending requests (>400) in safe chunked batches
  if (txResult.mayHaveOverflowPending) {
    while (true) {
      const remainingSnap = await db
        .collection("requests")
        .where("itemId", "==", itemId)
        .where("status", "==", "pending")
        .limit(MAX_BATCH_OPS)
        .get();
      if (remainingSnap.empty) break;

      const serverNow = FieldValue.serverTimestamp();
      const ops: BatchOp[] = [];
      for (const doc of remainingSnap.docs) {
        if (doc.id === requestId) continue;
        ops.push({
          type: "update",
          ref: doc.ref,
          data: { status: "declined", updatedAt: serverNow },
        });
        txResult.result.declinedCount += 1;
        const otherReqUid = doc.data()?.requesterId;
        if (typeof otherReqUid === "string" && otherReqUid.length > 0) {
          txResult.result.declinedRequesterIds.push(otherReqUid);
        }
      }
      if (ops.length === 0) break;
      await commitInChunks(db, ops);
      if (remainingSnap.size < MAX_BATCH_OPS) break;
    }
  }

  return txResult.result;
}

/**
 * Owner declines a pending request without reserving or removing the gift.
 */
export async function executeDeclineRequest(
  db: Firestore,
  callerUid: string,
  rawRequestId: unknown
): Promise<DeclineRequestResult> {
  const requestId = assertValidId(rawRequestId, "requestId");

  return db.runTransaction(async (tx) => {
    const reqRef = db.collection("requests").doc(requestId);
    const ownerRef = db.collection("users").doc(callerUid);
    const [reqSnap, ownerSnap] = await Promise.all([tx.get(reqRef), tx.get(ownerRef)]);

    if (!ownerSnap.exists || ownerSnap.data()?.status !== "active") {
      throw new WorkflowError("permission-denied", "Account must be active.");
    }
    if (!reqSnap.exists) {
      throw new WorkflowError("not-found", "Request not found.");
    }
    const req = reqSnap.data()!;
    if (req.ownerId !== callerUid) {
      throw new WorkflowError("permission-denied", "Only the listing owner can decline requests.");
    }
    if (req.status !== "pending") {
      throw new WorkflowError("failed-precondition", "Only a pending request can be declined.");
    }

    const itemRef = db.collection("items").doc(req.itemId);
    const remainingPending = await tx.get(
      db
        .collection("requests")
        .where("itemId", "==", req.itemId)
        .where("status", "==", "pending")
    );
    const nextCount = Math.max(0, remainingPending.docs.filter((d) => d.id !== requestId).length);

    const serverNow = FieldValue.serverTimestamp();
    tx.update(reqRef, {
      status: "declined",
      updatedAt: serverNow,
    });
    tx.update(itemRef, {
      requestCount: nextCount,
      updatedAt: serverNow,
    });

    const itemTitle =
      typeof req.itemTitle === "string" && req.itemTitle.trim().length > 0
        ? req.itemTitle.trim()
        : "Gift";
    return {
      status: "declined",
      requestId,
      itemId: String(req.itemId),
      itemTitle,
      requesterId: String(req.requesterId),
    };
  });
}

/**
 * Releases a selected reservation (owner release OR selected requester cancellation).
 * Atomically sets request -> cancelled (never back to pending), item -> available,
 * clears reservation fields, and closes any contactShares document if present.
 */
export async function executeCancelOrReleaseReservation(
  db: Firestore,
  callerUid: string,
  rawItemId: unknown,
  rawRequestId: unknown
): Promise<ReleaseReservationResult> {
  const itemId = assertValidId(rawItemId, "itemId");
  const requestId = assertValidId(rawRequestId, "requestId");

  return db.runTransaction(async (tx) => {
    const itemRef = db.collection("items").doc(itemId);
    const reqRef = db.collection("requests").doc(requestId);
    const callerRef = db.collection("users").doc(callerUid);
    const shareRef = db.collection("contactShares").doc(requestId);

    const [itemSnap, reqSnap, callerSnap, shareSnap] = await Promise.all([
      tx.get(itemRef),
      tx.get(reqRef),
      tx.get(callerRef),
      tx.get(shareRef),
    ]);

    if (!callerSnap.exists || callerSnap.data()?.status !== "active") {
      throw new WorkflowError("permission-denied", "Account must be active.");
    }
    if (!itemSnap.exists || !reqSnap.exists) {
      throw new WorkflowError("not-found", "Listing or request not found.");
    }

    const item = itemSnap.data()!;
    const req = reqSnap.data()!;
    const isOwner = item.ownerId === callerUid;
    const isSelectedRequester = req.requesterId === callerUid;
    if (!isOwner && !isSelectedRequester) {
      throw new WorkflowError(
        "permission-denied",
        "Only the owner or selected recipient can release this reservation."
      );
    }
    if (
      item.status !== "reserved" ||
      item.selectedRequestId !== requestId ||
      req.status !== "selected" ||
      req.itemId !== itemId
    ) {
      throw new WorkflowError(
        "failed-precondition",
        "This reservation is no longer active."
      );
    }

    const serverNow = FieldValue.serverTimestamp();
    tx.update(reqRef, {
      status: "cancelled",
      updatedAt: serverNow,
    });
    tx.update(itemRef, {
      status: "available",
      selectedRequestId: FieldValue.delete(),
      selectedRecipientId: FieldValue.delete(),
      reservationExpiresAt: FieldValue.delete(),
      requestCount: 0,
      updatedAt: serverNow,
    });
    if (shareSnap.exists && shareSnap.data()?.status !== "closed") {
      tx.update(shareRef, {
        status: "closed",
        closedAt: serverNow,
        updatedAt: serverNow,
      });
    }

    const itemTitle =
      typeof item.title === "string" && item.title.trim().length > 0
        ? item.title.trim()
        : "Gift";
    return {
      status: "available",
      itemId,
      itemTitle,
      requestId,
      ownerId: String(item.ownerId),
      requesterId: String(req.requesterId),
      releasedByOwner: isOwner,
    };
  });
}

/**
 * Owner-only atomic & idempotent handoff confirmation.
 * Verifies active owner, no bidirectional block, non-expired reservation,
 * transitions item -> given, selected request -> completed, closes any contactShare,
 * and increments owner.givenCount and recipient.receivedCount exactly once.
 */
export async function executeCompleteHandoff(
  db: Firestore,
  callerUid: string,
  rawItemId: unknown,
  rawRequestId: unknown,
  nowMillis: number = Date.now()
): Promise<CompleteHandoffResult> {
  const itemId = assertValidId(rawItemId, "itemId");
  const requestId = assertValidId(rawRequestId, "requestId");

  return db.runTransaction(async (tx) => {
    const itemRef = db.collection("items").doc(itemId);
    const reqRef = db.collection("requests").doc(requestId);
    const ownerRef = db.collection("users").doc(callerUid);
    const shareRef = db.collection("contactShares").doc(requestId);

    const [itemSnap, reqSnap, ownerSnap, shareSnap] = await Promise.all([
      tx.get(itemRef),
      tx.get(reqRef),
      tx.get(ownerRef),
      tx.get(shareRef),
    ]);

    if (!ownerSnap.exists || ownerSnap.data()?.status !== "active") {
      throw new WorkflowError("permission-denied", "Account must be active.");
    }
    if (!itemSnap.exists || !reqSnap.exists) {
      throw new WorkflowError("not-found", "Listing or request not found.");
    }

    const item = itemSnap.data()!;
    const req = reqSnap.data()!;

    if (item.ownerId !== callerUid) {
      throw new WorkflowError(
        "permission-denied",
        "Only the listing owner can confirm handoff."
      );
    }

    const itemTitle =
      typeof item.title === "string" && item.title.trim().length > 0
        ? item.title.trim()
        : "Gift";

    // Idempotent retry: already completed for this exact request -> never double-count!
    if (
      item.status === "given" &&
      item.selectedRequestId === requestId &&
      req.status === "completed"
    ) {
      return {
        status: "given",
        itemId,
        itemTitle,
        requestId,
        recipientId: String(req.requesterId ?? ""),
        alreadyCompleted: true,
      };
    }

    if (
      item.status !== "reserved" ||
      item.selectedRequestId !== requestId ||
      req.status !== "selected" ||
      req.itemId !== itemId
    ) {
      throw new WorkflowError(
        "failed-precondition",
        "Only an actively reserved gift with a selected request can be marked as given."
      );
    }

    const expiresAt = item.reservationExpiresAt as Timestamp | undefined;
    if (expiresAt && typeof expiresAt.toMillis === "function" && expiresAt.toMillis() <= nowMillis) {
      throw new WorkflowError(
        "failed-precondition",
        "This reservation has expired and can no longer be confirmed."
      );
    }

    const recipientId = assertValidId(req.requesterId, "requesterId");
    const recipientRef = db.collection("users").doc(recipientId);
    const [recipientSnap] = await Promise.all([
      tx.get(recipientRef),
      assertNotBlockedEitherWay(tx, db, callerUid, recipientId),
    ]);

    const serverNow = FieldValue.serverTimestamp();
    tx.update(itemRef, {
      status: "given",
      updatedAt: serverNow,
    });
    tx.update(reqRef, {
      status: "completed",
      updatedAt: serverNow,
    });
    tx.update(ownerRef, {
      givenCount: FieldValue.increment(1),
      updatedAt: serverNow,
    });
    if (recipientSnap.exists && recipientSnap.data()?.status === "active") {
      tx.update(recipientRef, {
        receivedCount: FieldValue.increment(1),
        updatedAt: serverNow,
      });
    }
    if (shareSnap.exists && shareSnap.data()?.status !== "closed") {
      tx.update(shareRef, {
        status: "closed",
        closedAt: serverNow,
        updatedAt: serverNow,
      });
    }

    return {
      status: "given",
      itemId,
      itemTitle,
      requestId,
      recipientId,
      alreadyCompleted: false,
    };
  });
}

/**
 * Scheduled idempotent expiry job: drains reserved listings past reservationExpiresAt
 * in pages of 50 (up to 500 per run), marks each selected request expired, returns the item
 * to available, and closes contactShare atomically.
 */
export async function executeExpireReservations(
  db: Firestore,
  nowMillis: number = Date.now(),
  maxToProcess: number = MAX_EXPIRY_PER_RUN
): Promise<ExpireReservationsResult> {
  const nowTs = Timestamp.fromMillis(nowMillis);
  const expiredReservations: ExpiredReservationInfo[] = [];
  const cap = Math.max(1, Math.min(maxToProcess, MAX_EXPIRY_PER_RUN));

  while (expiredReservations.length < cap) {
    const pageLimit = Math.min(EXPIRY_PAGE_SIZE, cap - expiredReservations.length);
    const expiredItemsSnap = await db
      .collection("items")
      .where("status", "==", "reserved")
      .where("reservationExpiresAt", "<=", nowTs)
      .limit(pageLimit)
      .get();

    if (expiredItemsSnap.empty) break;

    let pageExpiredCount = 0;

    for (const itemDoc of expiredItemsSnap.docs) {
      const expiredInfo = await db.runTransaction(async (tx) => {
        const freshItemSnap = await tx.get(itemDoc.ref);
        if (!freshItemSnap.exists) return null;
        const item = freshItemSnap.data()!;
        const expiresAt = item.reservationExpiresAt as Timestamp | undefined;
        if (item.status !== "reserved" || !expiresAt || expiresAt.toMillis() > nowMillis) {
          return null;
        }

        const selectedRequestId =
          typeof item.selectedRequestId === "string" ? item.selectedRequestId : null;
        const serverNow = FieldValue.serverTimestamp();
        let requesterId =
          typeof item.selectedRecipientId === "string" ? item.selectedRecipientId : "";

        if (selectedRequestId) {
          const reqRef = db.collection("requests").doc(selectedRequestId);
          const shareRef = db.collection("contactShares").doc(selectedRequestId);
          const [reqSnap, shareSnap] = await Promise.all([tx.get(reqRef), tx.get(shareRef)]);
          if (reqSnap.exists) {
            if (!requesterId && typeof reqSnap.data()?.requesterId === "string") {
              requesterId = reqSnap.data()!.requesterId;
            }
            if (reqSnap.data()?.status === "selected") {
              tx.update(reqRef, {
                status: "expired",
                updatedAt: serverNow,
              });
            }
          }
          if (shareSnap.exists && shareSnap.data()?.status !== "closed") {
            tx.update(shareRef, {
              status: "closed",
              closedAt: serverNow,
              updatedAt: serverNow,
            });
          }
        }

        tx.update(itemDoc.ref, {
          status: "available",
          selectedRequestId: FieldValue.delete(),
          selectedRecipientId: FieldValue.delete(),
          reservationExpiresAt: FieldValue.delete(),
          requestCount: 0,
          updatedAt: serverNow,
        });

        const itemTitle =
          typeof item.title === "string" && item.title.trim().length > 0
            ? item.title.trim()
            : "Gift";
        return {
          itemId: itemDoc.id,
          itemTitle,
          requestId: selectedRequestId ?? "",
          ownerId: String(item.ownerId ?? ""),
          requesterId,
        } satisfies ExpiredReservationInfo;
      });

      if (expiredInfo) {
        expiredReservations.push(expiredInfo);
        pageExpiredCount += 1;
      }
    }

    // Stop if the page was not full or no progress was made (avoids infinite loop)
    if (expiredItemsSnap.size < pageLimit || pageExpiredCount === 0) {
      break;
    }
  }

  return {
    expiredCount: expiredReservations.length,
    expiredReservations,
  };
}

/**
 * Idempotently reconciles items/{itemId}.requestCount from authoritative request documents.
 */
export async function syncItemRequestCount(db: Firestore, itemId: string): Promise<void> {
  const itemRef = db.collection("items").doc(itemId);
  await db.runTransaction(async (tx) => {
    const [itemSnap, reqsSnap] = await Promise.all([
      tx.get(itemRef),
      tx.get(db.collection("requests").where("itemId", "==", itemId)),
    ]);
    if (!itemSnap.exists) return;
    const activeCount = reqsSnap.docs.filter((doc) => {
      const status = doc.data().status;
      return status === "pending" || status === "selected";
    }).length;
    if (itemSnap.data()?.requestCount !== activeCount) {
      tx.update(itemRef, {
        requestCount: activeCount,
        updatedAt: FieldValue.serverTimestamp(),
      });
    }
  });
}

/**
 * Cleans up active pending/selected requests & contactShares when an owner soft-removes a listing,
 * using chunked batches and parallel share lookups so popular items never hit Firestore limits.
 */
export async function closeRequestsForRemovedItem(db: Firestore, itemId: string): Promise<void> {
  const reqsSnap = await db.collection("requests").where("itemId", "==", itemId).get();
  const activeDocs = reqsSnap.docs.filter((doc) => {
    const status = doc.data().status;
    return status === "pending" || status === "selected";
  });
  if (activeDocs.length === 0) return;

  const serverNow = FieldValue.serverTimestamp();
  const ops: BatchOp[] = [];
  const shareRefs = activeDocs.map((doc) => db.collection("contactShares").doc(doc.id));

  for (const doc of activeDocs) {
    ops.push({
      type: "update",
      ref: doc.ref,
      data: {
        status: "cancelled",
        updatedAt: serverNow,
      },
    });
  }

  for (let i = 0; i < shareRefs.length; i += 200) {
    const slice = shareRefs.slice(i, i + 200);
    const shareSnaps = await db.getAll(...slice);
    for (const shareSnap of shareSnaps) {
      if (shareSnap.exists && shareSnap.data()?.status !== "closed") {
        ops.push({
          type: "update",
          ref: shareSnap.ref,
          data: {
            status: "closed",
            closedAt: serverNow,
            updatedAt: serverNow,
          },
        });
      }
    }
  }

  ops.push({
    type: "update",
    ref: db.collection("items").doc(itemId),
    data: {
      selectedRequestId: FieldValue.delete(),
      selectedRecipientId: FieldValue.delete(),
      reservationExpiresAt: FieldValue.delete(),
      requestCount: 0,
      updatedAt: serverNow,
    },
  });

  await commitInChunks(db, ops);
}
