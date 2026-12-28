const { test } = require("node:test");
const assert = require("node:assert/strict");

const {
  resolveDatabaseId,
  resolveFunctionsRegion,
  resolveStorageBucketName,
  isRegionCompatibleWithDatabaseLocation,
  assertCompatibleDatabaseAndRegion,
} = require("../lib/config");
const {
  StorageCleanupError,
  createExplicitBucketPhotoCleaner,
} = require("../lib/storageCleanup");

test("config requires explicit UPAHAR_FUNCTIONS_REGION, UPAHAR_FIRESTORE_DATABASE_ID, and UPAHAR_STORAGE_BUCKET outside emulator/test mode", () => {
  const prodEnvEmpty = {};

  assert.throws(() => resolveDatabaseId(prodEnvEmpty), /UPAHAR_FIRESTORE_DATABASE_ID is required/);
  assert.throws(() => resolveFunctionsRegion(prodEnvEmpty), /UPAHAR_FUNCTIONS_REGION is required/);
  assert.throws(() => resolveStorageBucketName(prodEnvEmpty), /UPAHAR_STORAGE_BUCKET is required/);

  // Placeholders are strictly rejected
  assert.throws(
    () => resolveFunctionsRegion({ UPAHAR_FUNCTIONS_REGION: "<YOUR_REGION>" }),
    /Invalid UPAHAR_FUNCTIONS_REGION/
  );
  assert.throws(
    () => resolveStorageBucketName({ UPAHAR_STORAGE_BUCKET: "<PROJECT_ID>.firebasestorage.app" }),
    /Invalid UPAHAR_STORAGE_BUCKET/
  );
  assert.throws(
    () => resolveDatabaseId({ UPAHAR_FIRESTORE_DATABASE_ID: "<DB_ID>" }),
    /Invalid placeholder/
  );

  // Explicit valid configuration succeeds (normalizing gs:// prefix on bucket)
  assert.equal(resolveDatabaseId({ UPAHAR_FIRESTORE_DATABASE_ID: "upahar-staging-db" }), "upahar-staging-db");
  assert.equal(
    resolveFunctionsRegion({
      UPAHAR_FUNCTIONS_REGION: "asia-south1",
      UPAHAR_FIRESTORE_LOCATION_ID: "asia-south1",
    }),
    "asia-south1"
  );
  assert.equal(
    resolveStorageBucketName({ UPAHAR_STORAGE_BUCKET: "gs://example-staging.firebasestorage.app/" }),
    "example-staging.firebasestorage.app"
  );
});

test("database location and Cloud Functions region compatibility checks catch mismatches", () => {
  assert.equal(isRegionCompatibleWithDatabaseLocation("asia-south1", "asia-south1"), true);
  assert.equal(isRegionCompatibleWithDatabaseLocation("asia-south1", "us-central1"), false);
  assert.equal(isRegionCompatibleWithDatabaseLocation("nam5", "us-central1"), true);
  assert.equal(isRegionCompatibleWithDatabaseLocation("nam5", "asia-south1"), false);
  assert.equal(isRegionCompatibleWithDatabaseLocation("eur3", "europe-west1"), true);

  assert.throws(
    () => assertCompatibleDatabaseAndRegion("asia-south1", "us-central1"),
    /Incompatible Cloud Functions region/
  );
  assert.throws(
    () =>
      resolveFunctionsRegion({
        UPAHAR_FIRESTORE_LOCATION_ID: "asia-east1",
        UPAHAR_FUNCTIONS_REGION: "us-central1",
      }),
    /Incompatible Cloud Functions region/
  );
});

test("createExplicitBucketPhotoCleaner selects the explicitly configured bucket and deletes all user files", async () => {
  const requestedBuckets = [];
  const requestedPrefixes = [];
  const deletedFiles = [];

  const fakeStorage = {
    bucket(name) {
      requestedBuckets.push(name);
      return {
        async getFiles({ prefix }) {
          requestedPrefixes.push(prefix);
          return [
            [
              {
                name: `${prefix}item1/a.jpg`,
                async delete(opts) {
                  assert.equal(opts.ignoreNotFound, true);
                  deletedFiles.push(`${prefix}item1/a.jpg`);
                },
              },
              {
                name: `${prefix}item2/b.jpg`,
                async delete(opts) {
                  assert.equal(opts.ignoreNotFound, true);
                  deletedFiles.push(`${prefix}item2/b.jpg`);
                },
              },
            ],
          ];
        },
      };
    },
  };

  const cleaner = createExplicitBucketPhotoCleaner(fakeStorage, "gs://my-explicit-bucket.firebasestorage.app");
  const result = await cleaner("user_42");

  assert.deepEqual(requestedBuckets, ["my-explicit-bucket.firebasestorage.app"]);
  assert.deepEqual(requestedPrefixes, ["items/user_42/"]);
  assert.deepEqual(deletedFiles, ["items/user_42/item1/a.jpg", "items/user_42/item2/b.jpg"]);
  assert.deepEqual(result, {
    bucketName: "my-explicit-bucket.firebasestorage.app",
    deletedCount: 2,
  });
});

test("createExplicitBucketPhotoCleaner does not swallow list or partial delete errors", async () => {
  const failingListStorage = {
    bucket(name) {
      return {
        async getFiles() {
          throw new Error(`Bucket ${name} not found`);
        },
      };
    },
  };

  const listCleaner = createExplicitBucketPhotoCleaner(failingListStorage, "wrong-bucket.firebasestorage.app");
  await assert.rejects(
    () => listCleaner("user_99"),
    (err) => {
      assert.ok(err instanceof StorageCleanupError);
      assert.equal(err.bucketName, "wrong-bucket.firebasestorage.app");
      assert.equal(err.deletedCount, 0);
      assert.deepEqual(err.failedPaths, ["items/user_99/"]);
      return true;
    }
  );

  const partialFailureStorage = {
    bucket() {
      return {
        async getFiles({ prefix }) {
          return [
            [
              { name: `${prefix}item1/ok.jpg`, async delete() {} },
              {
                name: `${prefix}item1/transient-fail.jpg`,
                async delete() {
                  throw new Error("503 backend unavailable");
                },
              },
            ],
          ];
        },
      };
    },
  };

  const partialCleaner = createExplicitBucketPhotoCleaner(partialFailureStorage, "target.firebasestorage.app");
  await assert.rejects(
    () => partialCleaner("user_99"),
    (err) => {
      assert.ok(err instanceof StorageCleanupError);
      assert.equal(err.bucketName, "target.firebasestorage.app");
      assert.equal(err.deletedCount, 1);
      assert.deepEqual(err.failedPaths, ["items/user_99/item1/transient-fail.jpg"]);
      return true;
    }
  );
});
