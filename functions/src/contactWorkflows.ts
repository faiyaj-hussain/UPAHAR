import { FieldValue, Firestore, Timestamp } from "firebase-admin/firestore";
import { WorkflowError } from "./requestWorkflows";

export interface UpdateContactConsentResult {
  status: "waiting_for_consent" | "ready";
  requestId: string;
  itemId: string;
  itemTitle: string;
  ownerId: string;
  requesterId: string;
  ownerConsent: boolean;
  requesterConsent: boolean;
  ownerHasContact: boolean;
  requesterHasContact: boolean;
  becameReady: boolean;
}

export interface AuthorizedContactResult {
  phoneE164: string;
  preferredMethod: "whatsapp" | "call" | "sms";
  participantName: string;
  participantRole: "owner" | "recipient";
}

function assertValidId(value: unknown, fieldName: string): string {
  if (typeof value !== "string" || !/^[a-zA-Z0-9_-]{1,128}$/.test(value)) {
    throw new WorkflowError("invalid-argument", `Invalid ${fieldName}.`);
  }
  return value;
}

function hasValidPhone(data: FirebaseFirestore.DocumentData | undefined): boolean {
  if (!data) return false;
  return (
    typeof data.phoneE164 === "string" &&
    /^\+[1-9][0-9]{6,14}$/.test(data.phoneE164) &&
    (data.preferredMethod === "whatsapp" ||
      data.preferredMethod === "call" ||
      data.preferredMethod === "sms")
  );
}

function isReservationExpired(
  item: FirebaseFirestore.DocumentData | undefined,
  nowMillis: number
): boolean {
  const expiresAt = item?.reservationExpiresAt as Timestamp | undefined;
  return Boolean(expiresAt && typeof expiresAt.toMillis === "function" && expiresAt.toMillis() <= nowMillis);
}

/**
 * Server-authoritative mutual consent mutation for contactShares/{requestId}.
 * - Only owner or selected requester can toggle their OWN consent boolean.
 * - Withdrawal (consent=false) is permitted ONLY while status == 'waiting_for_consent'
 *   (strictly monotonic once status == 'ready').
 * - Requires caller to have configured a valid privateContacts/{callerUid} before consenting.
 * - Rejects expired reservations even before the 15-minute expiry scheduler runs.
 * - Commits status -> 'revoked' when a block is detected, then throws permission-denied.
 */
export async function executeUpdateContactConsent(
  db: Firestore,
  callerUid: string,
  rawRequestId: unknown,
  rawConsent: unknown,
  nowMillis: number = Date.now()
): Promise<UpdateContactConsentResult> {
  const requestId = assertValidId(rawRequestId, "requestId");
  if (typeof rawConsent !== "boolean") {
    throw new WorkflowError("invalid-argument", "Consent must be a boolean.");
  }
  const consent = rawConsent;

  type TxOutcome =
    | { kind: "blocked" }
    | { kind: "ok"; result: UpdateContactConsentResult };

  const outcome: TxOutcome = await db.runTransaction(async (tx): Promise<TxOutcome> => {
    const shareRef = db.collection("contactShares").doc(requestId);
    const reqRef = db.collection("requests").doc(requestId);
    const [shareSnap, reqSnap] = await Promise.all([tx.get(shareRef), tx.get(reqRef)]);

    if (!reqSnap.exists) {
      throw new WorkflowError("not-found", "Selected request not found.");
    }
    const req = reqSnap.data()!;
    const itemId = assertValidId(req.itemId, "itemId");
    const ownerId = assertValidId(req.ownerId, "ownerId");
    const requesterId = assertValidId(req.requesterId, "requesterId");

    const isOwner = callerUid === ownerId;
    const isRequester = callerUid === requesterId;
    if (!isOwner && !isRequester) {
      throw new WorkflowError(
        "permission-denied",
        "Only the listing owner or selected recipient can update contact consent."
      );
    }

    const itemRef = db.collection("items").doc(itemId);
    const ownerUserRef = db.collection("users").doc(ownerId);
    const requesterUserRef = db.collection("users").doc(requesterId);
    const ownerContactRef = db.collection("privateContacts").doc(ownerId);
    const requesterContactRef = db.collection("privateContacts").doc(requesterId);
    const blockORRef = db.collection("users").doc(ownerId).collection("blocks").doc(requesterId);
    const blockRORef = db.collection("users").doc(requesterId).collection("blocks").doc(ownerId);

    const [
      itemSnap,
      ownerUserSnap,
      requesterUserSnap,
      ownerContactSnap,
      requesterContactSnap,
      blockORSnap,
      blockROSnap,
    ] = await Promise.all([
      tx.get(itemRef),
      tx.get(ownerUserRef),
      tx.get(requesterUserRef),
      tx.get(ownerContactRef),
      tx.get(requesterContactRef),
      tx.get(blockORRef),
      tx.get(blockRORef),
    ]);

    const serverNow = FieldValue.serverTimestamp();

    if (
      !ownerUserSnap.exists ||
      ownerUserSnap.data()?.status !== "active" ||
      !requesterUserSnap.exists ||
      requesterUserSnap.data()?.status !== "active"
    ) {
      throw new WorkflowError(
        "permission-denied",
        "Both accounts must be active to share contact details."
      );
    }

    if (blockORSnap.exists || blockROSnap.exists) {
      if (shareSnap.exists && shareSnap.data()?.status !== "closed" && shareSnap.data()?.status !== "revoked") {
        tx.update(shareRef, {
          status: "revoked",
          closedAt: serverNow,
          updatedAt: serverNow,
        });
      }
      // Return cleanly so the revocation write commits instead of rolling back.
      return { kind: "blocked" };
    }

    if (
      !itemSnap.exists ||
      itemSnap.data()?.status !== "reserved" ||
      itemSnap.data()?.selectedRequestId !== requestId ||
      req.status !== "selected"
    ) {
      throw new WorkflowError(
        "failed-precondition",
        "Contact sharing is only available for an actively reserved gift."
      );
    }

    const item = itemSnap.data()!;
    if (isReservationExpired(item, nowMillis)) {
      throw new WorkflowError(
        "failed-precondition",
        "Contact sharing is closed because this reservation has expired."
      );
    }

    const itemTitle = typeof item.title === "string" ? item.title : "Gift";
    const ownerName =
      typeof ownerUserSnap.data()?.displayName === "string"
        ? ownerUserSnap.data()!.displayName
        : typeof item.ownerName === "string"
          ? item.ownerName
          : "Neighbor";
    const requesterName =
      typeof requesterUserSnap.data()?.displayName === "string"
        ? requesterUserSnap.data()!.displayName
        : typeof req.requesterName === "string"
          ? req.requesterName
          : "Neighbor";

    const currentStatus = shareSnap.exists ? shareSnap.data()?.status : "waiting_for_consent";
    if (currentStatus === "closed" || currentStatus === "revoked") {
      throw new WorkflowError("failed-precondition", "This contact share has been closed.");
    }
    if (currentStatus === "ready" && !consent) {
      throw new WorkflowError(
        "failed-precondition",
        "Consent cannot be withdrawn once contact details are already ready."
      );
    }

    const ownerHasContact = hasValidPhone(ownerContactSnap.data());
    const requesterHasContact = hasValidPhone(requesterContactSnap.data());

    if (consent && ((isOwner && !ownerHasContact) || (isRequester && !requesterHasContact))) {
      throw new WorkflowError(
        "failed-precondition",
        "PRIVATE_CONTACT_REQUIRED: Please save a private phone number before consenting."
      );
    }

    const prevOwnerConsent = shareSnap.exists ? Boolean(shareSnap.data()?.ownerConsent) : false;
    const prevRequesterConsent = shareSnap.exists ? Boolean(shareSnap.data()?.requesterConsent) : false;

    const nextOwnerConsent = isOwner ? consent : prevOwnerConsent;
    const nextRequesterConsent = isRequester ? consent : prevRequesterConsent;

    const shouldBeReady =
      nextOwnerConsent && nextRequesterConsent && ownerHasContact && requesterHasContact;
    const nextStatus: "waiting_for_consent" | "ready" = shouldBeReady
      ? "ready"
      : "waiting_for_consent";
    const becameReady = currentStatus !== "ready" && nextStatus === "ready";

    const primaryPhoto =
      Array.isArray(item.photoUrls) && typeof item.photoUrls[0] === "string"
        ? item.photoUrls[0]
        : typeof req.itemPhotoUrl === "string"
          ? req.itemPhotoUrl
          : null;

    if (!shareSnap.exists) {
      const createdPayload: Record<string, unknown> = {
        requestId,
        itemId,
        itemTitle,
        ownerId,
        ownerName,
        requesterId,
        requesterName,
        ownerConsent: nextOwnerConsent,
        requesterConsent: nextRequesterConsent,
        ownerHasContact,
        requesterHasContact,
        status: nextStatus,
        createdAt: serverNow,
        updatedAt: serverNow,
      };
      if (primaryPhoto) createdPayload.itemPhotoUrl = primaryPhoto;
      if (shouldBeReady) createdPayload.readyAt = serverNow;
      tx.set(shareRef, createdPayload);
    } else {
      const updatePayload: Record<string, unknown> = {
        ownerConsent: nextOwnerConsent,
        requesterConsent: nextRequesterConsent,
        ownerHasContact,
        requesterHasContact,
        status: nextStatus,
        updatedAt: serverNow,
      };
      if (becameReady) {
        updatePayload.readyAt = serverNow;
      }
      tx.update(shareRef, updatePayload);
    }

    return {
      kind: "ok",
      result: {
        status: nextStatus,
        requestId,
        itemId,
        itemTitle,
        ownerId,
        requesterId,
        ownerConsent: nextOwnerConsent,
        requesterConsent: nextRequesterConsent,
        ownerHasContact,
        requesterHasContact,
        becameReady,
      },
    };
  });

  if (outcome.kind === "blocked") {
    throw new WorkflowError(
      "permission-denied",
      "Contact sharing is unavailable because a block exists between these accounts."
    );
  }

  return outcome.result;
}

/**
 * Strictly authorized, single-transaction delivery of the OTHER participant's private phone number
 * and preferred method. Eliminates TOCTOU read races and enforces expiry, active accounts,
 * mutual consent, and bidirectional block checks atomically.
 */
export async function executeGetAuthorizedContact(
  db: Firestore,
  callerUid: string,
  rawRequestId: unknown,
  nowMillis: number = Date.now()
): Promise<AuthorizedContactResult> {
  const requestId = assertValidId(rawRequestId, "requestId");

  return db.runTransaction(
    async (tx) => {
      const shareRef = db.collection("contactShares").doc(requestId);
      const reqRef = db.collection("requests").doc(requestId);
      const [shareSnap, reqSnap] = await Promise.all([tx.get(shareRef), tx.get(reqRef)]);

      if (!shareSnap.exists || !reqSnap.exists) {
        throw new WorkflowError("not-found", "Contact share not found.");
      }

      const share = shareSnap.data()!;
      const req = reqSnap.data()!;
      const ownerId = assertValidId(share.ownerId, "ownerId");
      const requesterId = assertValidId(share.requesterId, "requesterId");
      const itemId = assertValidId(share.itemId, "itemId");

      const isOwner = callerUid === ownerId;
      const isRequester = callerUid === requesterId;
      if (!isOwner && !isRequester) {
        throw new WorkflowError(
          "permission-denied",
          "Only participants of this selected request can view shared contact details."
        );
      }

      if (share.status !== "ready" || share.ownerConsent !== true || share.requesterConsent !== true) {
        throw new WorkflowError(
          "failed-precondition",
          "Both people must consent before contact details are shared."
        );
      }

      const otherUid = isOwner ? requesterId : ownerId;
      const [itemSnap, ownerSnap, requesterSnap, blockORSnap, blockROSnap, otherContactSnap] =
        await Promise.all([
          tx.get(db.collection("items").doc(itemId)),
          tx.get(db.collection("users").doc(ownerId)),
          tx.get(db.collection("users").doc(requesterId)),
          tx.get(db.collection("users").doc(ownerId).collection("blocks").doc(requesterId)),
          tx.get(db.collection("users").doc(requesterId).collection("blocks").doc(ownerId)),
          tx.get(db.collection("privateContacts").doc(otherUid)),
        ]);

      if (
        !ownerSnap.exists ||
        ownerSnap.data()?.status !== "active" ||
        !requesterSnap.exists ||
        requesterSnap.data()?.status !== "active"
      ) {
        throw new WorkflowError("permission-denied", "Accounts must be active to view contact details.");
      }

      if (blockORSnap.exists || blockROSnap.exists) {
        throw new WorkflowError(
          "permission-denied",
          "Contact details cannot be accessed because a block exists between these accounts."
        );
      }

      if (
        !itemSnap.exists ||
        itemSnap.data()?.status !== "reserved" ||
        itemSnap.data()?.selectedRequestId !== requestId ||
        req.status !== "selected"
      ) {
        throw new WorkflowError(
          "failed-precondition",
          "Contact sharing is closed because this reservation is no longer active."
        );
      }

      if (isReservationExpired(itemSnap.data(), nowMillis)) {
        throw new WorkflowError(
          "failed-precondition",
          "Contact sharing is closed because this reservation has expired."
        );
      }

      const otherContact = otherContactSnap.data();
      if (!hasValidPhone(otherContact)) {
        throw new WorkflowError(
          "failed-precondition",
          "The other neighbor has not configured a valid phone number."
        );
      }

      const otherUserSnap = isOwner ? requesterSnap : ownerSnap;
      const participantName =
        typeof otherUserSnap.data()?.displayName === "string"
          ? otherUserSnap.data()!.displayName
          : isOwner
            ? String(share.requesterName || "Neighbor")
            : String(share.ownerName || "Neighbor");

      return {
        phoneE164: otherContact!.phoneE164,
        preferredMethod: otherContact!.preferredMethod,
        participantName,
        participantRole: isOwner ? "recipient" : "owner",
      };
    },
    { readOnly: true }
  );
}
