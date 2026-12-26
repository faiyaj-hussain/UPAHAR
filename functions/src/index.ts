import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";
import { getStorage } from "firebase-admin/storage";
import { setGlobalOptions } from "firebase-functions/v2";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { onDocumentCreated, onDocumentUpdated } from "firebase-functions/v2/firestore";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { UPAHAR_DATABASE_ID, UPAHAR_FUNCTIONS_REGION } from "./config";
import {
  executeGetAuthorizedContact,
  executeUpdateContactConsent,
} from "./contactWorkflows";
import {
  NotificationPayload,
  createFirebaseFcmSender,
  sendSafeNotification,
} from "./notifications";
import {
  WorkflowError,
  closeRequestsForRemovedItem,
  executeCancelOrReleaseReservation,
  executeCompleteHandoff,
  executeDeclineRequest,
  executeExpireReservations,
  executeSelectRecipient,
  syncItemRequestCount,
} from "./requestWorkflows";
import {
  executeBlockUser,
  executeDeleteAccount,
} from "./safetyWorkflows";

setGlobalOptions({
  region: UPAHAR_FUNCTIONS_REGION,
  maxInstances: 20,
});

const app = initializeApp();
const db = getFirestore(app, UPAHAR_DATABASE_ID);
const authAdmin = getAuth(app);
const storageAdmin = getStorage(app);
const fcmSender = createFirebaseFcmSender(getMessaging(app));

async function deleteUserListingPhotos(uid: string): Promise<number> {
  try {
    const bucket = storageAdmin.bucket();
    const [files] = await bucket.getFiles({ prefix: `items/${uid}/` });
    if (files.length === 0) return 0;
    await Promise.allSettled(files.map((file) => file.delete({ ignoreNotFound: true })));
    return files.length;
  } catch (err) {
    console.warn(
      "Non-fatal Storage photo purge error during account deletion:",
      err instanceof Error ? err.message : "unknown"
    );
    return 0;
  }
}

function requireAuthUid(auth?: { uid?: string } | null): string {
  if (!auth?.uid) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  return auth.uid;
}

function toHttpsError(err: unknown): never {
  if (err instanceof HttpsError) {
    throw err;
  }
  if (err instanceof WorkflowError) {
    throw new HttpsError(err.code, err.message);
  }
  throw new HttpsError("internal", "Unable to complete request. Please try again.");
}

async function notifyBestEffort(payload: NotificationPayload): Promise<void> {
  try {
    await sendSafeNotification(db, fcmSender, payload);
  } catch (err) {
    console.warn("Non-fatal FCM notification dispatch error:", err instanceof Error ? err.message : "unknown");
  }
}

export const selectRecipient = onCall(async (request) => {
  try {
    const callerUid = requireAuthUid(request.auth);
    const data = (request.data ?? {}) as Record<string, unknown>;
    const result = await executeSelectRecipient(db, callerUid, data.itemId, data.requestId);

    await Promise.all([
      notifyBestEffort({
        targetUid: result.selectedRecipientId,
        actorUid: callerUid,
        category: "contact_consent_updates",
        title: "You were selected for a gift",
        body: `Open "${result.itemTitle}" to confirm contact sharing for pickup.`,
        route: "contact_exchange",
        itemId: result.itemId,
        requestId: result.selectedRequestId,
      }),
      ...result.declinedRequesterIds.map((uid) =>
        notifyBestEffort({
          targetUid: uid,
          actorUid: callerUid,
          category: "contact_consent_updates",
          title: "Gift request update",
          body: `Another neighbor was selected for "${result.itemTitle}".`,
          route: "activity",
          itemId: result.itemId,
        })
      ),
    ]);

    return result;
  } catch (err) {
    toHttpsError(err);
  }
});

export const declineRequest = onCall(async (request) => {
  try {
    const callerUid = requireAuthUid(request.auth);
    const data = (request.data ?? {}) as Record<string, unknown>;
    const result = await executeDeclineRequest(db, callerUid, data.requestId);

    await notifyBestEffort({
      targetUid: result.requesterId,
      actorUid: callerUid,
      category: "contact_consent_updates",
      title: "Gift request declined",
      body: `Your request for "${result.itemTitle}" was declined by the owner.`,
      route: "activity",
      itemId: result.itemId,
      requestId: result.requestId,
    });

    return result;
  } catch (err) {
    toHttpsError(err);
  }
});

export const cancelOrReleaseReservation = onCall(async (request) => {
  try {
    const callerUid = requireAuthUid(request.auth);
    const data = (request.data ?? {}) as Record<string, unknown>;
    const result = await executeCancelOrReleaseReservation(db, callerUid, data.itemId, data.requestId);

    const otherUid = result.releasedByOwner ? result.requesterId : result.ownerId;
    await notifyBestEffort({
      targetUid: otherUid,
      actorUid: callerUid,
      category: "contact_consent_updates",
      title: result.releasedByOwner ? "Reservation released" : "Selected request cancelled",
      body: result.releasedByOwner
        ? `The owner released the reservation for "${result.itemTitle}".`
        : `The selected recipient cancelled their request for "${result.itemTitle}". It is available again.`,
      route: "gift_detail",
      itemId: result.itemId,
      requestId: result.requestId,
    });

    return result;
  } catch (err) {
    toHttpsError(err);
  }
});

export const completeHandoff = onCall(async (request) => {
  try {
    const callerUid = requireAuthUid(request.auth);
    const data = (request.data ?? {}) as Record<string, unknown>;
    const result = await executeCompleteHandoff(db, callerUid, data.itemId, data.requestId);

    if (!result.alreadyCompleted) {
      await notifyBestEffort({
        targetUid: result.recipientId,
        actorUid: callerUid,
        category: "contact_consent_updates",
        title: "Gift handoff completed",
        body: `"${result.itemTitle}" has been marked as given. Thank you for being part of UPAHAR.`,
        route: "activity",
        itemId: result.itemId,
        requestId: result.requestId,
      });
    }

    return result;
  } catch (err) {
    toHttpsError(err);
  }
});

export const updateContactConsent = onCall(async (request) => {
  try {
    const callerUid = requireAuthUid(request.auth);
    const data = (request.data ?? {}) as Record<string, unknown>;
    const result = await executeUpdateContactConsent(
      db,
      callerUid,
      data.requestId,
      data.consent
    );

    const otherUid = callerUid === result.ownerId ? result.requesterId : result.ownerId;
    if (result.becameReady) {
      await Promise.all([
        notifyBestEffort({
          targetUid: otherUid,
          actorUid: callerUid,
          category: "contact_consent_updates",
          title: "Contact sharing is ready",
          body: `Both people consented for "${result.itemTitle}". Open UPAHAR to arrange pickup.`,
          route: "contact_exchange",
          itemId: result.itemId,
          requestId: result.requestId,
        }),
        notifyBestEffort({
          targetUid: callerUid,
          category: "contact_consent_updates",
          title: "Contact sharing is ready",
          body: `Both people consented for "${result.itemTitle}". Open UPAHAR to arrange pickup.`,
          route: "contact_exchange",
          itemId: result.itemId,
          requestId: result.requestId,
        }),
      ]);
    } else if (data.consent === true) {
      await notifyBestEffort({
        targetUid: otherUid,
        actorUid: callerUid,
        category: "contact_consent_updates",
        title: "Contact consent waiting for you",
        body: `Your neighbor consented to share contact details for "${result.itemTitle}".`,
        route: "contact_exchange",
        itemId: result.itemId,
        requestId: result.requestId,
      });
    }

    return result;
  } catch (err) {
    toHttpsError(err);
  }
});

export const getAuthorizedContact = onCall(async (request) => {
  try {
    const callerUid = requireAuthUid(request.auth);
    const data = (request.data ?? {}) as Record<string, unknown>;
    return await executeGetAuthorizedContact(db, callerUid, data.requestId);
  } catch (err) {
    toHttpsError(err);
  }
});

export const blockUser = onCall(async (request) => {
  try {
    const callerUid = requireAuthUid(request.auth);
    const data = (request.data ?? {}) as Record<string, unknown>;
    return await executeBlockUser(db, callerUid, data.targetUid, data.targetDisplayName);
  } catch (err) {
    toHttpsError(err);
  }
});

export const deleteMyAccount = onCall(
  { timeoutSeconds: 120 },
  async (request) => {
    try {
      const callerUid = requireAuthUid(request.auth);
      const data = (request.data ?? {}) as Record<string, unknown>;
      return await executeDeleteAccount(
        db,
        async (uid) => {
          await authAdmin.deleteUser(uid);
        },
        callerUid,
        data.confirmationText,
        deleteUserListingPhotos
      );
    } catch (err) {
      toHttpsError(err);
    }
  }
);

export const expireReservations = onSchedule(
  { schedule: "every 15 minutes", region: UPAHAR_FUNCTIONS_REGION, timeoutSeconds: 120 },
  async () => {
  const result = await executeExpireReservations(db);
  for (const expired of result.expiredReservations) {
    await Promise.all([
      notifyBestEffort({
        targetUid: expired.ownerId,
        category: "contact_consent_updates",
        title: "Reservation expired",
        body: `"${expired.itemTitle}" is available again because the reservation window ended.`,
        route: "gift_detail",
        itemId: expired.itemId,
      }),
      notifyBestEffort({
        targetUid: expired.requesterId,
        category: "contact_consent_updates",
        title: "Reservation expired",
        body: `The pickup window for "${expired.itemTitle}" expired.`,
        route: "activity",
        itemId: expired.itemId,
        requestId: expired.requestId,
      }),
    ]);
  }
});

export const onRequestCreated = onDocumentCreated(
  {
    document: "requests/{requestId}",
    database: UPAHAR_DATABASE_ID,
    region: UPAHAR_FUNCTIONS_REGION,
  },
  async (event) => {
    const data = event.data?.data();
    const itemId = data?.itemId;
    const ownerId = data?.ownerId;
    const requesterId = data?.requesterId;
    const itemTitle = typeof data?.itemTitle === "string" ? data.itemTitle : "your gift";
    if (typeof itemId === "string" && itemId.length > 0) {
      await syncItemRequestCount(db, itemId);
      if (typeof ownerId === "string" && ownerId.length > 0) {
        await notifyBestEffort({
          targetUid: ownerId,
          actorUid: typeof requesterId === "string" ? requesterId : null,
          category: "new_gift_requests",
          title: "New gift request received",
          body: `A nearby neighbor requested "${itemTitle}". Open UPAHAR to review.`,
          route: "incoming_requests",
          itemId,
          requestId: event.params.requestId,
        });
      }
    }
  }
);

export const onRequestUpdated = onDocumentUpdated(
  {
    document: "requests/{requestId}",
    database: UPAHAR_DATABASE_ID,
    region: UPAHAR_FUNCTIONS_REGION,
  },
  async (event) => {
    const beforeStatus = event.data?.before.data()?.status;
    const afterStatus = event.data?.after.data()?.status;
    const itemId = event.data?.after.data()?.itemId;
    if (beforeStatus !== afterStatus && typeof itemId === "string" && itemId.length > 0) {
      await syncItemRequestCount(db, itemId);
    }
  }
);

export const onItemUpdated = onDocumentUpdated(
  {
    document: "items/{itemId}",
    database: UPAHAR_DATABASE_ID,
    region: UPAHAR_FUNCTIONS_REGION,
  },
  async (event) => {
    const beforeStatus = event.data?.before.data()?.status;
    const afterStatus = event.data?.after.data()?.status;
    const itemId = event.params.itemId;
    if (beforeStatus !== "removed" && afterStatus === "removed") {
      await closeRequestsForRemovedItem(db, itemId);
    }
  }
);
