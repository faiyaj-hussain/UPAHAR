import { Firestore } from "firebase-admin/firestore";
import { Messaging } from "firebase-admin/messaging";

export type NotificationCategory = "new_gift_requests" | "contact_consent_updates";

export type NotificationRoute =
  | "incoming_requests"
  | "contact_exchange"
  | "gift_detail"
  | "activity";

export interface NotificationPayload {
  targetUid: string;
  actorUid?: string | null;
  category: NotificationCategory;
  title: string;
  body: string;
  route: NotificationRoute;
  itemId: string;
  requestId?: string;
}

export interface MulticastSendResponse {
  responses: Array<{
    success: boolean;
    errorCode?: string;
  }>;
}

export interface FcmSender {
  sendMulticast(message: {
    tokens: string[];
    notification: { title: string; body: string };
    data: Record<string, string>;
  }): Promise<MulticastSendResponse>;
}

export function createFirebaseFcmSender(messaging: Messaging): FcmSender {
  return {
    async sendMulticast(message) {
      const res = await messaging.sendEachForMulticast({
        tokens: message.tokens,
        notification: message.notification,
        data: message.data,
        android: {
          priority: "high",
          notification: {
            channelId: "upahar_activity_updates",
          },
        },
      });
      return {
        responses: res.responses.map((r) => ({
          success: r.success,
          errorCode: r.error?.code,
        })),
      };
    },
  };
}

export interface SendNotificationResult {
  sent: number;
  pruned: number;
  skippedReason?: string;
}

const INVALID_TOKEN_CODES = new Set([
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token",
]);

/**
 * Strips any accidental phone-like digit sequences and truncates text cleanly so
 * push payloads NEVER leak private phone numbers, sensitive notes, or exact locations.
 */
export function sanitizeNotificationText(raw: string, maxLength: number): string {
  const scrubbed = raw
    .replace(/\+?[0-9][0-9\s\-().]{6,}[0-9]/g, "[redacted]")
    .replace(/\s+/g, " ")
    .trim();
  if (scrubbed.length <= maxLength) return scrubbed;
  return `${scrubbed.slice(0, Math.max(0, maxLength - 1)).trimEnd()}…`;
}

/**
 * Best-effort, zero-PII notification dispatcher:
 * - Skips self-notifications
 * - Verifies target account is active
 * - Verifies no bidirectional block with actorUid (when present)
 * - Respects users/{targetUid}/settings/notifications toggles (default true)
 * - Dispatches to all registered device tokens under users/{targetUid}/devices
 * - Prunes invalid/unregistered FCM tokens automatically
 */
export async function sendSafeNotification(
  db: Firestore,
  sender: FcmSender,
  payload: NotificationPayload
): Promise<SendNotificationResult> {
  if (!payload.targetUid) {
    return { sent: 0, pruned: 0, skippedReason: "missing_target" };
  }
  if (payload.actorUid && payload.actorUid === payload.targetUid) {
    return { sent: 0, pruned: 0, skippedReason: "self_notification" };
  }

  const targetUserRef = db.collection("users").doc(payload.targetUid);
  const prefsRef = targetUserRef.collection("settings").doc("notifications");
  const devicesQuery = targetUserRef.collection("devices").limit(20);

  const checks: Promise<unknown>[] = [
    targetUserRef.get(),
    prefsRef.get(),
    devicesQuery.get(),
  ];
  if (payload.actorUid) {
    checks.push(
      targetUserRef.collection("blocks").doc(payload.actorUid).get(),
      db.collection("users").doc(payload.actorUid).collection("blocks").doc(payload.targetUid).get()
    );
  }

  const results = await Promise.all(checks);
  const targetUserSnap = results[0] as FirebaseFirestore.DocumentSnapshot;
  const prefsSnap = results[1] as FirebaseFirestore.DocumentSnapshot;
  const devicesSnap = results[2] as FirebaseFirestore.QuerySnapshot;

  if (!targetUserSnap.exists || targetUserSnap.data()?.status !== "active") {
    return { sent: 0, pruned: 0, skippedReason: "inactive_user" };
  }

  if (payload.actorUid) {
    const blockAB = results[3] as FirebaseFirestore.DocumentSnapshot;
    const blockBA = results[4] as FirebaseFirestore.DocumentSnapshot;
    if (blockAB.exists || blockBA.exists) {
      return { sent: 0, pruned: 0, skippedReason: "blocked" };
    }
  }

  const prefs = prefsSnap.exists ? prefsSnap.data() : undefined;
  const newRequestsEnabled = prefs?.newGiftRequestsEnabled !== false;
  const contactUpdatesEnabled = prefs?.contactConsentUpdatesEnabled !== false;
  if (payload.category === "new_gift_requests" && !newRequestsEnabled) {
    return { sent: 0, pruned: 0, skippedReason: "preference_disabled" };
  }
  if (payload.category === "contact_consent_updates" && !contactUpdatesEnabled) {
    return { sent: 0, pruned: 0, skippedReason: "preference_disabled" };
  }

  const deviceEntries: Array<{ ref: FirebaseFirestore.DocumentReference; token: string }> = [];
  for (const doc of devicesSnap.docs) {
    const token = doc.data()?.fcmToken;
    if (typeof token === "string" && token.length >= 16) {
      deviceEntries.push({ ref: doc.ref, token });
    }
  }
  if (deviceEntries.length === 0) {
    return { sent: 0, pruned: 0, skippedReason: "no_tokens" };
  }

  const safeTitle = sanitizeNotificationText(payload.title, 80);
  const safeBody = sanitizeNotificationText(payload.body, 160);
  const dataPayload: Record<string, string> = {
    route: payload.route,
    itemId: payload.itemId,
    category: payload.category,
  };
  if (payload.requestId) {
    dataPayload.requestId = payload.requestId;
  }

  const sendResult = await sender.sendMulticast({
    tokens: deviceEntries.map((d) => d.token),
    notification: {
      title: safeTitle,
      body: safeBody,
    },
    data: dataPayload,
  });

  let sent = 0;
  const toDelete: FirebaseFirestore.DocumentReference[] = [];
  sendResult.responses.forEach((resp, idx) => {
    if (resp.success) {
      sent += 1;
    } else if (resp.errorCode && INVALID_TOKEN_CODES.has(resp.errorCode)) {
      const entry = deviceEntries[idx];
      if (entry) toDelete.push(entry.ref);
    }
  });

  if (toDelete.length > 0) {
    const batch = db.batch();
    toDelete.forEach((ref) => batch.delete(ref));
    await batch.commit();
  }

  return { sent, pruned: toDelete.length };
}
