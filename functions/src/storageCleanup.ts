/**
 * Explicit-bucket Firebase Storage photo cleanup for account deletion.
 *
 * Always targets the explicitly configured UPAHAR_STORAGE_BUCKET, never silently swallows
 * list or delete failures, and surfaces structured partial-failure details so account
 * deletion can be retried idempotently without leaving orphaned user photos behind.
 */

export interface StorageFileLike {
  name: string;
  delete(options?: { ignoreNotFound?: boolean }): Promise<unknown>;
}

export interface StorageBucketLike {
  name?: string;
  getFiles(options: { prefix: string }): Promise<[StorageFileLike[], ...unknown[]]>;
}

export interface StorageAdminLike {
  bucket(name: string): StorageBucketLike;
}

export interface StorageCleanupResult {
  bucketName: string;
  deletedCount: number;
}

export class StorageCleanupError extends Error {
  constructor(
    message: string,
    public readonly bucketName: string,
    public readonly deletedCount: number,
    public readonly failedPaths: string[]
  ) {
    super(message);
    this.name = "StorageCleanupError";
  }
}

export function createExplicitBucketPhotoCleaner(
  storageAdmin: StorageAdminLike,
  bucketName: string
): (uid: string) => Promise<StorageCleanupResult> {
  const normalizedBucket = bucketName.trim().replace(/^gs:\/\//i, "").replace(/\/+$/, "");
  if (!normalizedBucket) {
    throw new Error("UPAHAR_STORAGE_BUCKET must be a non-empty bucket name.");
  }

  return async (uid: string): Promise<StorageCleanupResult> => {
    const prefix = `items/${uid}/`;
    const bucket = storageAdmin.bucket(normalizedBucket);

    let files: StorageFileLike[];
    try {
      const [listed] = await bucket.getFiles({ prefix });
      files = listed;
    } catch (err: unknown) {
      const detail = err instanceof Error ? err.message : "unknown storage list error";
      throw new StorageCleanupError(
        `Failed to list listing photos in bucket "${normalizedBucket}" for prefix "${prefix}": ${detail}`,
        normalizedBucket,
        0,
        [prefix]
      );
    }

    if (files.length === 0) {
      return { bucketName: normalizedBucket, deletedCount: 0 };
    }

    const settlements = await Promise.allSettled(
      files.map((file) => file.delete({ ignoreNotFound: true }))
    );

    let deletedCount = 0;
    const failedPaths: string[] = [];

    settlements.forEach((result, idx) => {
      if (result.status === "fulfilled") {
        deletedCount += 1;
      } else {
        const failedFile = files[idx]?.name ?? `${prefix}[${idx}]`;
        failedPaths.push(failedFile);
      }
    });

    if (failedPaths.length > 0) {
      throw new StorageCleanupError(
        `Partial storage cleanup failure in bucket "${normalizedBucket}": deleted ${deletedCount}/${files.length}, failed ${failedPaths.length} file(s).`,
        normalizedBucket,
        deletedCount,
        failedPaths
      );
    }

    return { bucketName: normalizedBucket, deletedCount };
  };
}
