/**
 * Centralized backend configuration for UPAHAR Cloud Functions.
 * Keeps database ID and reservation expiry hours configurable without code changes.
 */
export const UPAHAR_DATABASE_ID: string =
  process.env.UPAHAR_FIRESTORE_DATABASE_ID ||
  "ai-studio-android-upahar-a63c4a16-88f2-4852-b51c-d6fd8d043dba";

export const UPAHAR_FUNCTIONS_REGION: string =
  process.env.UPAHAR_FUNCTIONS_REGION || "us-central1";

export function getReservationExpiryHours(): number {
  const parsed = Number(process.env.UPAHAR_RESERVATION_EXPIRY_HOURS ?? "72");
  if (!Number.isFinite(parsed) || parsed <= 0 || parsed > 720) {
    return 72;
  }
  return parsed;
}
