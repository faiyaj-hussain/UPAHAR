/**
 * Centralized environment-driven backend configuration for UPAHAR Cloud Functions v2.
 *
 * Strictly avoids silently assuming a live Firestore database region or Storage bucket name:
 * staging and production environments MUST configure functions/.env.<env> explicitly after
 * inspecting the actual Firestore database locationId and Storage bucket.
 */

export const VALID_GCP_REGION_REGEX = /^[a-z]+-[a-z]+[0-9]$/;
export const VALID_BUCKET_NAME_REGEX = /^[a-z0-9][a-z0-9._-]{1,220}[a-z0-9]$/;

const MULTI_REGION_COMPATIBLE_FUNCTIONS_REGIONS: Record<string, ReadonlySet<string>> = {
  nam5: new Set(["us-central1", "us-east1", "us-east4", "us-west1", "us-west2", "us-west3", "us-west4"]),
  eur3: new Set(["europe-west1", "europe-west2", "europe-west3", "europe-west4", "europe-west6"]),
};

function isLocalEmulatorOrTestEnv(env: NodeJS.ProcessEnv): boolean {
  return Boolean(
    env.FIRESTORE_EMULATOR_HOST ||
      env.FUNCTIONS_EMULATOR === "true" ||
      env.NODE_ENV === "test"
  );
}

/**
 * Checks whether a Cloud Functions v2 region is Eventarc-compatible with a Firestore database locationId.
 * - Regional databases (e.g., asia-south1, asia-east1, us-central1) require an exact region match.
 * - Multi-region databases (nam5, eur3) require a compatible region within the same multi-region.
 */
export function isRegionCompatibleWithDatabaseLocation(
  databaseLocationId: string,
  functionsRegion: string
): boolean {
  const loc = databaseLocationId.trim().toLowerCase();
  const region = functionsRegion.trim().toLowerCase();
  if (!loc || !VALID_GCP_REGION_REGEX.test(region)) {
    return false;
  }
  if (loc in MULTI_REGION_COMPATIBLE_FUNCTIONS_REGIONS) {
    return MULTI_REGION_COMPATIBLE_FUNCTIONS_REGIONS[loc].has(region);
  }
  return loc === region;
}

export function assertCompatibleDatabaseAndRegion(
  databaseLocationId: string,
  functionsRegion: string
): void {
  if (!isRegionCompatibleWithDatabaseLocation(databaseLocationId, functionsRegion)) {
    throw new Error(
      `Incompatible Cloud Functions region "${functionsRegion}" for Firestore database location "${databaseLocationId}". ` +
        `Firestore v2 Eventarc triggers require an exact match for regional databases or a compatible region for multi-region databases (nam5/eur3).`
    );
  }
}

export function resolveDatabaseId(env: NodeJS.ProcessEnv = process.env): string {
  const configured = env.UPAHAR_FIRESTORE_DATABASE_ID?.trim();
  if (configured && configured.length > 0) {
    if (configured.includes("<") || configured.includes(">")) {
      throw new Error(
        `Invalid placeholder in UPAHAR_FIRESTORE_DATABASE_ID ("${configured}"). Set the actual Firestore database ID.`
      );
    }
    return configured;
  }
  if (isLocalEmulatorOrTestEnv(env)) {
    return "ai-studio-android-upahar-a63c4a16-88f2-4852-b51c-d6fd8d043dba";
  }
  throw new Error(
    "UPAHAR_FIRESTORE_DATABASE_ID is required in functions/.env.<env> for staging and production deployments."
  );
}

export function resolveFunctionsRegion(env: NodeJS.ProcessEnv = process.env): string {
  const configured = env.UPAHAR_FUNCTIONS_REGION?.trim();
  const dbLocation = env.UPAHAR_FIRESTORE_LOCATION_ID?.trim();

  if (configured && configured.length > 0) {
    if (!VALID_GCP_REGION_REGEX.test(configured)) {
      throw new Error(
        `Invalid UPAHAR_FUNCTIONS_REGION "${configured}". Expected a valid GCP region identifier (e.g. from your Firestore database location).`
      );
    }
    if (dbLocation && dbLocation.length > 0) {
      assertCompatibleDatabaseAndRegion(dbLocation, configured);
    }
    return configured;
  }

  if (isLocalEmulatorOrTestEnv(env)) {
    return "us-central1";
  }

  throw new Error(
    "UPAHAR_FUNCTIONS_REGION is required in functions/.env.<env>. Inspect your actual Firestore database locationId first and set a compatible canonical region."
  );
}

export function resolveStorageBucketName(env: NodeJS.ProcessEnv = process.env): string {
  const raw = env.UPAHAR_STORAGE_BUCKET?.trim();
  if (raw && raw.length > 0) {
    const normalized = raw.replace(/^gs:\/\//i, "").replace(/\/+$/, "");
    if (
      normalized.includes("<") ||
      normalized.includes(">") ||
      !VALID_BUCKET_NAME_REGEX.test(normalized)
    ) {
      throw new Error(
        `Invalid UPAHAR_STORAGE_BUCKET "${raw}". Provide a valid Firebase Storage bucket name (e.g. <project-id>.firebasestorage.app).`
      );
    }
    return normalized;
  }

  if (isLocalEmulatorOrTestEnv(env)) {
    return "demo-upahar.firebasestorage.app";
  }

  throw new Error(
    "UPAHAR_STORAGE_BUCKET is required in functions/.env.<env> so account deletion targets the exact configured Firebase Storage bucket."
  );
}

export function getReservationExpiryHours(env: NodeJS.ProcessEnv = process.env): number {
  const parsed = Number(env.UPAHAR_RESERVATION_EXPIRY_HOURS ?? "72");
  if (!Number.isFinite(parsed) || parsed <= 0 || parsed > 720) {
    return 72;
  }
  return parsed;
}

export const UPAHAR_DATABASE_ID: string = resolveDatabaseId();
export const UPAHAR_FUNCTIONS_REGION: string = resolveFunctionsRegion();
export const UPAHAR_STORAGE_BUCKET: string = resolveStorageBucketName();
