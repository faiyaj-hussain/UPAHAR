const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const ITEM_ID = "item_lamp_001";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    uid,
    displayName: "Aarav Shrestha",
    areaLabel: "Hetauda Ward 4",
    givenCount: 0,
    receivedCount: 0,
    status: "active",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validPrivateContactPayload(uid, overrides = {}) {
  return {
    uid,
    phoneE164: "+9779841234567",
    preferredMethod: "whatsapp",
    updatedAt: new Date(Date.now() - 1000),
    ...overrides,
  };
}

function validItemPayload(ownerId, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    ownerId,
    ownerName: "Aarav Shrestha",
    title: "Wooden study desk lamp",
    titleLower: "wooden study desk lamp",
    searchTokens: ["wooden", "study", "desk", "lamp"],
    description: "Sturdy study lamp with warm LED bulb included. Works great for students.",
    categoryId: "home_kitchen",
    condition: "good",
    areaLabel: "Hetauda Ward 4",
    latitudeApprox: 27.428,
    longitudeApprox: 85.032,
    geohash: "tuuz5k8",
    photoUrls: ["https://firebasestorage.googleapis.com/v0/b/demo/o/lamp.jpg"],
    status: "available",
    requestCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

// --- 1. Unauthenticated access denial ---

test("Unauthenticated users cannot read or write users, privateContacts, items, or categories", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection("privateContacts").doc(ALICE_UID).get());
  await assertFails(
    unauthDb
      .collection("privateContacts")
      .doc(ALICE_UID)
      .set(validPrivateContactPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection("items").doc(ITEM_ID).get());
  await assertFails(unauthDb.collection("items").get());
  await assertFails(
    unauthDb.collection("items").doc(ITEM_ID).set(validItemPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection("categories").get());
});

// --- 2. Public profile creation, reading, updating & immutability ---

test("Owner can create and update safe public profile fields, and another signed-in user can read public profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );

  await assertSucceeds(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Aarav S.",
      areaLabel: "Hetauda Ward 5",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(aliceDb.collection("users").doc(ALICE_UID).delete());
});

test("Client cannot forge counters, status, PII ghost fields, or future timestamps on users/{uid}", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID, { givenCount: 5 }))
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID, { phoneE164: "+9779841234567" }))
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      givenCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      receivedCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Suspended user cannot update profile, self-unsuspend, write private contact, or create listings", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID, { status: "suspended" }));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "New Name",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      status: "active",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb
      .collection("privateContacts")
      .doc(ALICE_UID)
      .set(validPrivateContactPayload(ALICE_UID))
  );

  await assertFails(
    aliceDb
      .collection("items")
      .doc(ITEM_ID)
      .set(validItemPayload(ALICE_UID))
  );
});

// --- 3. Strict privateContacts/{uid} isolation ---

test("Private contact is strictly isolated to its active owner and unreadable by other users", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );

  await assertSucceeds(
    aliceDb
      .collection("privateContacts")
      .doc(ALICE_UID)
      .set(validPrivateContactPayload(ALICE_UID))
  );

  await assertSucceeds(aliceDb.collection("privateContacts").doc(ALICE_UID).get());

  await assertFails(bobDb.collection("privateContacts").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("privateContacts").get());
  await assertFails(
    bobDb.collection("privateContacts").doc(ALICE_UID).update({
      phoneE164: "+9779800000000",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("privateContacts").doc(ALICE_UID).delete());

  await assertFails(
    aliceDb.collection("privateContacts").doc(ALICE_UID).update({
      phoneE164: "not-a-phone",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("privateContacts").doc(ALICE_UID).update({
      preferredMethod: "telegram",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("privateContacts").doc(ALICE_UID).update({
      preferredMethod: "call",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(aliceDb.collection("privateContacts").doc(ALICE_UID).delete());
});

// --- 4. M2 Gift Listings (/items/{itemId}) & Categories (/categories/{categoryId}) ---

test("Active owner can create, edit, and soft-remove listings; other users can read/query but cannot modify", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, { displayName: "Bikash" }))
  );

  // Active owner creates valid listing
  await assertSucceeds(
    aliceDb.collection("items").doc(ITEM_ID).set(validItemPayload(ALICE_UID))
  );

  // Another signed-in user can read item and run geohash range query
  await assertSucceeds(bobDb.collection("items").doc(ITEM_ID).get());
  await assertSucceeds(
    bobDb.collection("items").orderBy("geohash").startAt("tuuz5").endAt("tuuz5~").get()
  );

  // Non-owner CANNOT edit or soft-remove Alice's item
  await assertFails(
    bobDb.collection("items").doc(ITEM_ID).update({
      title: "Hijacked Lamp",
      titleLower: "hijacked lamp",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("items").doc(ITEM_ID).update({
      status: "removed",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner can edit safe content fields
  await assertSucceeds(
    aliceDb.collection("items").doc(ITEM_ID).update({
      title: "Wooden study desk lamp with LED",
      titleLower: "wooden study desk lamp with led",
      searchTokens: ["wooden", "study", "desk", "lamp", "led"],
      condition: "like_new",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner CANNOT hard-delete listing
  await assertFails(aliceDb.collection("items").doc(ITEM_ID).delete());

  // Owner CAN soft-remove listing
  await assertSucceeds(
    aliceDb.collection("items").doc(ITEM_ID).update({
      status: "removed",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Removed listing cannot be moved back to available by client
  await assertFails(
    aliceDb.collection("items").doc(ITEM_ID).update({
      status: "available",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Client cannot forge listing status, requestCount, selection fields, invalid enums, or PII on items/{itemId}", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );

  // Cannot create with non-available status
  await assertFails(
    aliceDb.collection("items").doc("bad_status").set(validItemPayload(ALICE_UID, { status: "reserved" }))
  );

  // Cannot create with non-zero requestCount
  await assertFails(
    aliceDb.collection("items").doc("bad_count").set(validItemPayload(ALICE_UID, { requestCount: 3 }))
  );

  // Cannot create with PII ghost fields (phoneE164 / exactAddress)
  await assertFails(
    aliceDb
      .collection("items")
      .doc("bad_pii")
      .set(validItemPayload(ALICE_UID, { phoneE164: "+9779841234567" }))
  );

  // Cannot create with empty photos or >5 photos
  await assertFails(
    aliceDb.collection("items").doc("no_photos").set(validItemPayload(ALICE_UID, { photoUrls: [] }))
  );
  await assertFails(
    aliceDb
      .collection("items")
      .doc("too_many_photos")
      .set(
        validItemPayload(ALICE_UID, {
          photoUrls: [
            "https://example.com/1.jpg",
            "https://example.com/2.jpg",
            "https://example.com/3.jpg",
            "https://example.com/4.jpg",
            "https://example.com/5.jpg",
            "https://example.com/6.jpg",
          ],
        })
      )
  );

  // Cannot create with invalid condition or category
  await assertFails(
    aliceDb.collection("items").doc("bad_cond").set(validItemPayload(ALICE_UID, { condition: "usable" }))
  );
  await assertFails(
    aliceDb.collection("items").doc("bad_cat").set(validItemPayload(ALICE_UID, { categoryId: "cars" }))
  );

  // Valid creation
  await assertSucceeds(
    aliceDb.collection("items").doc(ITEM_ID).set(validItemPayload(ALICE_UID))
  );

  // Owner CANNOT self-transition to reserved or given or increment requestCount
  await assertFails(
    aliceDb.collection("items").doc(ITEM_ID).update({
      status: "reserved",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("items").doc(ITEM_ID).update({
      status: "given",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("items").doc(ITEM_ID).update({
      requestCount: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal 'given' item cannot be edited or reverted by owner
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("items").doc("given_item_1").set(
      validItemPayload(ALICE_UID, { status: "given" })
    );
  });
  await assertFails(
    aliceDb.collection("items").doc("given_item_1").update({
      status: "available",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("items").doc("given_item_1").update({
      title: "Edited given item",
      titleLower: "edited given item",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Signed-in users can read categories catalog but cannot write to it", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("categories").doc("books").set({
      name: "Books & Study",
      iconKey: "books",
      sortOrder: 1,
      active: true,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("categories").get());
  await assertSucceeds(aliceDb.collection("categories").doc("books").get());
  await assertFails(
    aliceDb.collection("categories").doc("custom").set({
      name: "Custom",
      iconKey: "other",
      sortOrder: 99,
      active: true,
    })
  );
});

// --- 5. M3 Gift Requests (/requests/{itemId_requesterId}) ---

const CHARLIE_UID = "charlie_uid_789";

function validRequestPayload(itemId, ownerId, requesterId, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    itemId,
    itemTitle: "Wooden study desk lamp",
    itemPhotoUrl: "https://firebasestorage.googleapis.com/v0/b/demo/o/lamp.jpg",
    ownerId,
    requesterId,
    requesterName: "Bikash Tamang",
    message: "I am a CSIT student nearby and can pick up this lamp tomorrow evening.",
    status: "pending",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Active non-owner can probe own deterministic slot, create pending request, read/list as participant, and cancel pending request", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, { displayName: "Bikash Tamang" }))
  );
  await assertSucceeds(
    charlieDb.collection("users").doc(CHARLIE_UID).set(validProfilePayload(CHARLIE_UID, { displayName: "Chandra Rai" }))
  );
  await assertSucceeds(
    aliceDb.collection("items").doc(ITEM_ID).set(validItemPayload(ALICE_UID))
  );

  const reqId = `${ITEM_ID}_${BOB_UID}`;

  // Bob can probe his own non-existent deterministic request slot cleanly
  await assertSucceeds(bobDb.collection("requests").doc(reqId).get());
  // Charlie cannot probe Bob's non-existent request slot
  await assertFails(charlieDb.collection("requests").doc(reqId).get());

  // Bob creates a valid pending request
  await assertSucceeds(
    bobDb
      .collection("requests")
      .doc(reqId)
      .set(validRequestPayload(ITEM_ID, ALICE_UID, BOB_UID))
  );

  // Owner (Alice) and requester (Bob) can read and run participant-scoped queries
  await assertSucceeds(aliceDb.collection("requests").doc(reqId).get());
  await assertSucceeds(bobDb.collection("requests").doc(reqId).get());
  await assertSucceeds(
    aliceDb.collection("requests").where("ownerId", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("requests").where("requesterId", "==", BOB_UID).get()
  );

  // Non-participant (Charlie) and unauthenticated user cannot read or list
  await assertFails(charlieDb.collection("requests").doc(reqId).get());
  await assertFails(charlieDb.collection("requests").get());
  await assertFails(
    testEnv.unauthenticatedContext().firestore().collection("requests").doc(reqId).get()
  );

  // Bob can cancel his own pending request
  await assertSucceeds(
    bobDb.collection("requests").doc(reqId).update({
      status: "cancelled",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Hard deletion is strictly denied
  await assertFails(bobDb.collection("requests").doc(reqId).delete());
  await assertFails(aliceDb.collection("requests").doc(reqId).delete());
});

test("Request creation denies self-request, wrong deterministic ID, non-available items, invalid note length, PII, blocks, and suspended users", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, { displayName: "Bikash Tamang" }))
  );
  await assertSucceeds(
    aliceDb.collection("items").doc(ITEM_ID).set(validItemPayload(ALICE_UID))
  );

  // Owner cannot request own listing
  await assertFails(
    aliceDb
      .collection("requests")
      .doc(`${ITEM_ID}_${ALICE_UID}`)
      .set(validRequestPayload(ITEM_ID, ALICE_UID, ALICE_UID))
  );

  // Wrong deterministic document ID denied
  await assertFails(
    bobDb
      .collection("requests")
      .doc("random_request_id")
      .set(validRequestPayload(ITEM_ID, ALICE_UID, BOB_UID))
  );

  // Note too short (< 10 chars) or too long (> 300 chars) denied
  await assertFails(
    bobDb
      .collection("requests")
      .doc(`${ITEM_ID}_${BOB_UID}`)
      .set(validRequestPayload(ITEM_ID, ALICE_UID, BOB_UID, { message: "Too short" }))
  );
  await assertFails(
    bobDb
      .collection("requests")
      .doc(`${ITEM_ID}_${BOB_UID}`)
      .set(validRequestPayload(ITEM_ID, ALICE_UID, BOB_UID, { message: "a".repeat(301) }))
  );

  // Cannot create with non-pending status or private phone PII field
  await assertFails(
    bobDb
      .collection("requests")
      .doc(`${ITEM_ID}_${BOB_UID}`)
      .set(validRequestPayload(ITEM_ID, ALICE_UID, BOB_UID, { status: "selected" }))
  );
  await assertFails(
    bobDb
      .collection("requests")
      .doc(`${ITEM_ID}_${BOB_UID}`)
      .set(validRequestPayload(ITEM_ID, ALICE_UID, BOB_UID, { phoneE164: "+9779841234567" }))
  );

  // Cannot request a reserved, given, or removed item
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("items")
      .doc("reserved_item")
      .set(validItemPayload(ALICE_UID, { status: "reserved" }));
  });
  await assertFails(
    bobDb
      .collection("requests")
      .doc(`reserved_item_${BOB_UID}`)
      .set(validRequestPayload("reserved_item", ALICE_UID, BOB_UID))
  );

  // Bidirectional block prevents request creation (owner blocked requester)
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("blocks")
      .doc(BOB_UID)
      .set({ blockedUid: BOB_UID, createdAt: new Date() });
  });
  await assertFails(
    bobDb
      .collection("requests")
      .doc(`${ITEM_ID}_${BOB_UID}`)
      .set(validRequestPayload(ITEM_ID, ALICE_UID, BOB_UID))
  );
});

test("Clients cannot bypass atomic invariants on requests (no self-select, no isolated select/release/complete, no message edit); owner can decline pending request", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, { displayName: "Bikash Tamang" }))
  );
  await assertSucceeds(
    charlieDb.collection("users").doc(CHARLIE_UID).set(validProfilePayload(CHARLIE_UID, { displayName: "Chandra Rai" }))
  );
  await assertSucceeds(
    aliceDb.collection("items").doc(ITEM_ID).set(validItemPayload(ALICE_UID))
  );

  const reqId = `${ITEM_ID}_${BOB_UID}`;
  await assertSucceeds(
    bobDb
      .collection("requests")
      .doc(reqId)
      .set(validRequestPayload(ITEM_ID, ALICE_UID, BOB_UID))
  );

  // Requester cannot edit message, self-select, or decline
  await assertFails(
    bobDb.collection("requests").doc(reqId).update({
      message: "Edited note after submission attempt.",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    bobDb.collection("requests").doc(reqId).update({
      status: "selected",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    bobDb.collection("requests").doc(reqId).update({
      status: "declined",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  // Non-owner (Charlie) cannot decline Alice's incoming request
  await assertFails(
    charlieDb.collection("requests").doc(reqId).update({
      status: "declined",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Owner cannot directly set selected in isolation without atomically reserving the item & creating contactShare
  await assertFails(
    aliceDb.collection("requests").doc(reqId).update({
      status: "selected",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Owner CAN decline a pending request on their own listing
  await assertSucceeds(
    aliceDb.collection("requests").doc(reqId).update({
      status: "declined",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Seed a selected request + reserved item: neither requester nor owner can mutate request in isolation
  const selectedReqId = `item_sel_${BOB_UID}`;
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.collection("items").doc("item_sel").set(
      validItemPayload(ALICE_UID, {
        status: "reserved",
        selectedRequestId: selectedReqId,
        selectedRecipientId: BOB_UID,
        requestCount: 1,
      })
    );
    await adminDb
      .collection("requests")
      .doc(selectedReqId)
      .set(validRequestPayload("item_sel", ALICE_UID, BOB_UID, { status: "selected" }));
  });
  await assertFails(
    bobDb.collection("requests").doc(selectedReqId).update({
      status: "cancelled",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    aliceDb.collection("requests").doc(selectedReqId).update({
      status: "completed",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Atomic Spark workflows: owner selects recipient (declining others), mutual consent unlocks sharedContacts only when ready, and handoff completes with verified counter increment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, { displayName: "Bikash Tamang" }))
  );
  await assertSucceeds(
    charlieDb.collection("users").doc(CHARLIE_UID).set(validProfilePayload(CHARLIE_UID, { displayName: "Chandra Rai" }))
  );
  await assertSucceeds(
    aliceDb.collection("privateContacts").doc(ALICE_UID).set(validPrivateContactPayload(ALICE_UID))
  );
  await assertSucceeds(
    bobDb
      .collection("privateContacts")
      .doc(BOB_UID)
      .set(validPrivateContactPayload(BOB_UID, { phoneE164: "+9779851234567" }))
  );
  await assertSucceeds(aliceDb.collection("items").doc(ITEM_ID).set(validItemPayload(ALICE_UID)));

  const bobReqId = `${ITEM_ID}_${BOB_UID}`;
  const charlieReqId = `${ITEM_ID}_${CHARLIE_UID}`;
  await assertSucceeds(
    bobDb.collection("requests").doc(bobReqId).set(validRequestPayload(ITEM_ID, ALICE_UID, BOB_UID))
  );
  await assertSucceeds(
    charlieDb
      .collection("requests")
      .doc(charlieReqId)
      .set(validRequestPayload(ITEM_ID, ALICE_UID, CHARLIE_UID, { requesterName: "Chandra Rai" }))
  );

  const now = new Date(Date.now() - 500);
  const expiresAt = new Date(Date.now() + 72 * 60 * 60 * 1000);

  // 1. Atomic selectRecipient: reserve item, select Bob, create waiting_for_consent contactShare, decline Charlie
  const selectBatch = aliceDb.batch();
  selectBatch.update(aliceDb.collection("items").doc(ITEM_ID), {
    status: "reserved",
    selectedRequestId: bobReqId,
    selectedRecipientId: BOB_UID,
    reservationExpiresAt: expiresAt,
    requestCount: 1,
    updatedAt: now,
  });
  selectBatch.update(aliceDb.collection("requests").doc(bobReqId), {
    status: "selected",
    updatedAt: now,
  });
  selectBatch.set(aliceDb.collection("contactShares").doc(bobReqId), {
    requestId: bobReqId,
    itemId: ITEM_ID,
    itemTitle: "Wooden study desk lamp",
    ownerId: ALICE_UID,
    ownerName: "Aarav Shrestha",
    requesterId: BOB_UID,
    requesterName: "Bikash Tamang",
    ownerConsent: false,
    requesterConsent: false,
    ownerHasContact: true,
    requesterHasContact: false,
    status: "waiting_for_consent",
    createdAt: now,
    updatedAt: now,
  });
  selectBatch.update(aliceDb.collection("requests").doc(charlieReqId), {
    status: "declined",
    updatedAt: now,
  });
  await assertSucceeds(selectBatch.commit());

  // 2. Owner consents + writes own sharedContacts/{ALICE_UID}; status stays waiting_for_consent
  const aliceConsentBatch = aliceDb.batch();
  aliceConsentBatch.set(
    aliceDb.collection("contactShares").doc(bobReqId).collection("sharedContacts").doc(ALICE_UID),
    {
      uid: ALICE_UID,
      phoneE164: "+9779841234567",
      preferredMethod: "whatsapp",
      participantName: "Aarav Shrestha",
      participantRole: "owner",
      updatedAt: new Date(Date.now() - 400),
    }
  );
  aliceConsentBatch.update(aliceDb.collection("contactShares").doc(bobReqId), {
    ownerConsent: true,
    ownerHasContact: true,
    status: "waiting_for_consent",
    updatedAt: new Date(Date.now() - 400),
  });
  await assertSucceeds(aliceConsentBatch.commit());

  // Before Bob consents, Bob CANNOT read Alice's sharedContact or privateContact
  await assertFails(
    bobDb.collection("contactShares").doc(bobReqId).collection("sharedContacts").doc(ALICE_UID).get()
  );
  await assertFails(bobDb.collection("privateContacts").doc(ALICE_UID).get());
  // Neither participant can list sharedContacts
  await assertFails(
    aliceDb.collection("contactShares").doc(bobReqId).collection("sharedContacts").get()
  );
  // Owner cannot forge requesterConsent or skip directly to ready
  await assertFails(
    aliceDb.collection("contactShares").doc(bobReqId).update({
      requesterConsent: true,
      requesterHasContact: true,
      status: "ready",
      readyAt: new Date(Date.now() - 300),
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // 3. Requester consents + writes own sharedContacts/{BOB_UID} -> status transitions to ready
  const bobConsentBatch = bobDb.batch();
  bobConsentBatch.set(
    bobDb.collection("contactShares").doc(bobReqId).collection("sharedContacts").doc(BOB_UID),
    {
      uid: BOB_UID,
      phoneE164: "+9779851234567",
      preferredMethod: "whatsapp",
      participantName: "Bikash Tamang",
      participantRole: "recipient",
      updatedAt: new Date(Date.now() - 300),
    }
  );
  bobConsentBatch.update(bobDb.collection("contactShares").doc(bobReqId), {
    requesterConsent: true,
    requesterHasContact: true,
    status: "ready",
    readyAt: new Date(Date.now() - 300),
    updatedAt: new Date(Date.now() - 300),
  });
  await assertSucceeds(bobConsentBatch.commit());

  // Once ready, BOTH participants can read the other's sharedContact; Charlie still denied; privateContacts still owner-only!
  await assertSucceeds(
    bobDb.collection("contactShares").doc(bobReqId).collection("sharedContacts").doc(ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("contactShares").doc(bobReqId).collection("sharedContacts").doc(BOB_UID).get()
  );
  await assertFails(
    charlieDb.collection("contactShares").doc(bobReqId).collection("sharedContacts").doc(ALICE_UID).get()
  );
  await assertFails(bobDb.collection("privateContacts").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("privateContacts").doc(BOB_UID).get());

  // Monotonicity: cannot withdraw consent once status == ready
  await assertFails(
    aliceDb.collection("contactShares").doc(bobReqId).update({
      ownerConsent: false,
      status: "waiting_for_consent",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // 4. Atomic completeHandoff: item -> given, request -> completed, contactShare -> closed, verified +1 counters
  const handoffNow = new Date(Date.now() - 100);
  const handoffBatch = aliceDb.batch();
  handoffBatch.update(aliceDb.collection("items").doc(ITEM_ID), {
    status: "given",
    updatedAt: handoffNow,
  });
  handoffBatch.update(aliceDb.collection("requests").doc(bobReqId), {
    status: "completed",
    updatedAt: handoffNow,
  });
  handoffBatch.update(aliceDb.collection("contactShares").doc(bobReqId), {
    status: "closed",
    closedAt: handoffNow,
    updatedAt: handoffNow,
  });
  handoffBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    givenCount: 1,
    lastHandoffItemId: ITEM_ID,
    updatedAt: handoffNow,
  });
  handoffBatch.update(aliceDb.collection("users").doc(BOB_UID), {
    receivedCount: 1,
    lastHandoffItemId: ITEM_ID,
    updatedAt: handoffNow,
  });
  await assertSucceeds(handoffBatch.commit());

  // After handoff completes, cross-party read of sharedContacts is immediately revoked
  await assertFails(
    bobDb.collection("contactShares").doc(bobReqId).collection("sharedContacts").doc(ALICE_UID).get()
  );
  await assertFails(
    aliceDb.collection("contactShares").doc(bobReqId).collection("sharedContacts").doc(BOB_UID).get()
  );
  // Counter replay on already-given item is strictly denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      givenCount: 2,
      lastHandoffItemId: ITEM_ID,
      updatedAt: new Date(Date.now() - 50),
    })
  );
});

test("Atomic Spark workflow: selected recipient can release reservation back to available and close contactShare", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const bobReqId = `${ITEM_ID}_${BOB_UID}`;
  const now = new Date(Date.now() - 1000);
  const expiresAt = new Date(Date.now() + 72 * 60 * 60 * 1000);

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID));
    await adminDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, { displayName: "Bikash Tamang" }));
    await adminDb.collection("users").doc(CHARLIE_UID).set(validProfilePayload(CHARLIE_UID, { displayName: "Chandra Rai" }));
    await adminDb.collection("items").doc(ITEM_ID).set(
      validItemPayload(ALICE_UID, {
        status: "reserved",
        selectedRequestId: bobReqId,
        selectedRecipientId: BOB_UID,
        reservationExpiresAt: expiresAt,
        requestCount: 1,
      })
    );
    await adminDb.collection("requests").doc(bobReqId).set(
      validRequestPayload(ITEM_ID, ALICE_UID, BOB_UID, { status: "selected" })
    );
    await adminDb.collection("contactShares").doc(bobReqId).set(
      validContactSharePayload(ITEM_ID, ALICE_UID, BOB_UID, { status: "waiting_for_consent" })
    );
  });

  // Non-participant (Charlie) cannot release reservation
  const charlieRelease = charlieDb.batch();
  charlieRelease.update(charlieDb.collection("requests").doc(bobReqId), {
    status: "cancelled",
    updatedAt: now,
  });
  await assertFails(charlieRelease.commit());

  // Selected recipient (Bob) releases reservation atomically and returns item to available
  // Note: .set() on an existing document evaluates `allow update` with deleted selection fields,
  // matching Android's FieldValue.delete() update payload 1:1.
  const existingItemSnap = await aliceDb.collection("items").doc(ITEM_ID).get();
  const releasedItemPayload = { ...existingItemSnap.data() };
  delete releasedItemPayload.selectedRequestId;
  delete releasedItemPayload.selectedRecipientId;
  delete releasedItemPayload.reservationExpiresAt;
  releasedItemPayload.status = "available";
  releasedItemPayload.requestCount = 0;
  releasedItemPayload.updatedAt = new Date(Date.now() - 200);

  const freshNow = new Date(Date.now() - 200);
  const bobRelease = bobDb.batch();
  bobRelease.update(bobDb.collection("requests").doc(bobReqId), {
    status: "cancelled",
    updatedAt: freshNow,
  });
  bobRelease.set(bobDb.collection("items").doc(ITEM_ID), releasedItemPayload);
  bobRelease.update(bobDb.collection("contactShares").doc(bobReqId), {
    status: "closed",
    closedAt: freshNow,
    updatedAt: freshNow,
  });
  await assertSucceeds(bobRelease.commit());

  const releasedItem = await aliceDb.collection("items").doc(ITEM_ID).get();
  if (releasedItem.data()?.status !== "available" || releasedItem.data()?.selectedRequestId !== undefined) {
    throw new Error("Expected released item to be available with cleared selection fields");
  }
});

test("Consent withdrawal before ready deletes own sharedContact; blocks immediately revoke sharedContact reads even if ready", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const bobReqId = `${ITEM_ID}_${BOB_UID}`;
  const expiresAt = new Date(Date.now() + 72 * 60 * 60 * 1000);

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID));
    await adminDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, { displayName: "Bikash Tamang" }));
    await adminDb.collection("privateContacts").doc(ALICE_UID).set(validPrivateContactPayload(ALICE_UID));
    await adminDb.collection("privateContacts").doc(BOB_UID).set(validPrivateContactPayload(BOB_UID, { phoneE164: "+9779851234567" }));
    await adminDb.collection("items").doc(ITEM_ID).set(
      validItemPayload(ALICE_UID, {
        status: "reserved",
        selectedRequestId: bobReqId,
        selectedRecipientId: BOB_UID,
        reservationExpiresAt: expiresAt,
        requestCount: 1,
      })
    );
    await adminDb.collection("requests").doc(bobReqId).set(
      validRequestPayload(ITEM_ID, ALICE_UID, BOB_UID, { status: "selected" })
    );
    await adminDb.collection("contactShares").doc(bobReqId).set(
      validContactSharePayload(ITEM_ID, ALICE_UID, BOB_UID, {
        ownerConsent: false,
        requesterConsent: false,
        ownerHasContact: true,
        requesterHasContact: false,
        status: "waiting_for_consent",
      })
    );
  });

  // Alice consents then withdraws while waiting_for_consent
  const consentBatch = aliceDb.batch();
  consentBatch.set(
    aliceDb.collection("contactShares").doc(bobReqId).collection("sharedContacts").doc(ALICE_UID),
    {
      uid: ALICE_UID,
      phoneE164: "+9779841234567",
      preferredMethod: "whatsapp",
      participantName: "Aarav Shrestha",
      participantRole: "owner",
      updatedAt: new Date(Date.now() - 400),
    }
  );
  consentBatch.update(aliceDb.collection("contactShares").doc(bobReqId), {
    ownerConsent: true,
    ownerHasContact: true,
    status: "waiting_for_consent",
    updatedAt: new Date(Date.now() - 400),
  });
  await assertSucceeds(consentBatch.commit());

  const withdrawBatch = aliceDb.batch();
  withdrawBatch.delete(
    aliceDb.collection("contactShares").doc(bobReqId).collection("sharedContacts").doc(ALICE_UID)
  );
  withdrawBatch.update(aliceDb.collection("contactShares").doc(bobReqId), {
    ownerConsent: false,
    ownerHasContact: true,
    status: "waiting_for_consent",
    updatedAt: new Date(Date.now() - 300),
  });
  await assertSucceeds(withdrawBatch.commit());

  // Seed ready state + block: cross-party sharedContact read must be DENIED
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.collection("contactShares").doc(bobReqId).update({
      ownerConsent: true,
      requesterConsent: true,
      ownerHasContact: true,
      requesterHasContact: true,
      status: "ready",
      readyAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    });
    await adminDb
      .collection("contactShares")
      .doc(bobReqId)
      .collection("sharedContacts")
      .doc(ALICE_UID)
      .set({
        uid: ALICE_UID,
        phoneE164: "+9779841234567",
        preferredMethod: "whatsapp",
        participantName: "Aarav Shrestha",
        participantRole: "owner",
        updatedAt: new Date(Date.now() - 200),
      });
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("blocks")
      .doc(BOB_UID)
      .set({ blockedUid: BOB_UID, createdAt: new Date(Date.now() - 100) });
  });

  await assertFails(
    bobDb.collection("contactShares").doc(bobReqId).collection("sharedContacts").doc(ALICE_UID).get()
  );
});

// --- 6. M4 Contact Shares, Private Contact Isolation, FCM Devices & Notification Preferences ---

function validContactSharePayload(itemId, ownerId, requesterId, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    requestId: `${itemId}_${requesterId}`,
    itemId,
    itemTitle: "Wooden study desk lamp",
    ownerId,
    ownerName: "Aarav Shrestha",
    requesterId,
    requesterName: "Bikash Tamang",
    ownerConsent: false,
    requesterConsent: false,
    ownerHasContact: true,
    requesterHasContact: true,
    status: "waiting_for_consent",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("contactShares allows only participants to read, denies all client writes/forgeries, and keeps privateContacts strictly owner-only even when ready", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const reqId = `${ITEM_ID}_${BOB_UID}`;
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID));
    await adminDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, { displayName: "Bikash Tamang" }));
    await adminDb.collection("users").doc(CHARLIE_UID).set(validProfilePayload(CHARLIE_UID, { displayName: "Chandra Rai" }));
    await adminDb.collection("privateContacts").doc(ALICE_UID).set(validPrivateContactPayload(ALICE_UID));
    await adminDb.collection("privateContacts").doc(BOB_UID).set(validPrivateContactPayload(BOB_UID, { phoneE164: "+9779851234567" }));
    await adminDb.collection("requests").doc(reqId).set(validRequestPayload(ITEM_ID, ALICE_UID, BOB_UID, { status: "selected" }));
    await adminDb.collection("contactShares").doc(reqId).set(
      validContactSharePayload(ITEM_ID, ALICE_UID, BOB_UID, {
        ownerConsent: true,
        requesterConsent: true,
        status: "ready",
      })
    );
  });

  // Participants (Alice & Bob) can read and run participant-scoped queries
  await assertSucceeds(aliceDb.collection("contactShares").doc(reqId).get());
  await assertSucceeds(bobDb.collection("contactShares").doc(reqId).get());
  await assertSucceeds(aliceDb.collection("contactShares").where("ownerId", "==", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("contactShares").where("requesterId", "==", BOB_UID).get());

  // Non-participant (Charlie) and unauthenticated user cannot read or list
  await assertFails(charlieDb.collection("contactShares").doc(reqId).get());
  await assertFails(charlieDb.collection("contactShares").get());
  await assertFails(unauthDb.collection("contactShares").doc(reqId).get());

  // Even when contactShare is ready, privateContacts remains strictly owner-only (callable-only delivery)
  await assertFails(bobDb.collection("privateContacts").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("privateContacts").doc(BOB_UID).get());
  await assertFails(charlieDb.collection("privateContacts").doc(ALICE_UID).get());

  // Clients CANNOT create, update, forge status: 'ready', flip consents, or delete contactShares
  await assertFails(
    aliceDb.collection("contactShares").doc("forged_share").set(validContactSharePayload("forged", ALICE_UID, BOB_UID))
  );
  await assertFails(
    aliceDb.collection("contactShares").doc(reqId).update({ status: "ready", updatedAt: new Date(Date.now() - 400) })
  );
  await assertFails(
    bobDb.collection("contactShares").doc(reqId).update({ ownerConsent: true, updatedAt: new Date(Date.now() - 400) })
  );
  await assertFails(aliceDb.collection("contactShares").doc(reqId).delete());
});

test("FCM device tokens under users/{uid}/devices/{deviceId} are strictly owner-only and schema-validated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));

  const deviceId = "android_inst_001";
  const validDevice = {
    deviceId,
    fcmToken: "fcm_token_example_abcdef1234567890",
    platform: "android",
    updatedAt: new Date(Date.now() - 1000),
  };

  // Owner can register, read, update, and delete own device token
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc(deviceId).set(validDevice)
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc(deviceId).get()
  );

  // Invalid platform or short token denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("bad_plat").set({
      ...validDevice,
      deviceId: "bad_plat",
      platform: "ios",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("short_tok").set({
      ...validDevice,
      deviceId: "short_tok",
      fcmToken: "tiny",
    })
  );

  // Another user cannot read, list, write, or delete Alice's device tokens
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("devices").doc(deviceId).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("devices").doc(deviceId).set(validDevice)
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("devices").doc(deviceId).delete()
  );

  // Owner can cleanly delete device token on sign-out
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc(deviceId).delete()
  );
});

test("Notification preferences under users/{uid}/settings/notifications are strictly owner-only and typed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));

  const prefsRef = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("notifications");
  await assertSucceeds(
    prefsRef.set({
      newGiftRequestsEnabled: true,
      contactConsentUpdatesEnabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(prefsRef.get());

  // Extra ghost fields or wrong doc name denied
  await assertFails(
    prefsRef.set({
      newGiftRequestsEnabled: true,
      contactConsentUpdatesEnabled: true,
      phoneE164: "+9779841234567",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("other").set({
      newGiftRequestsEnabled: true,
      contactConsentUpdatesEnabled: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Another user cannot read or write Alice's notification preferences
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("notifications").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("notifications").set({
      newGiftRequestsEnabled: false,
      contactConsentUpdatesEnabled: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

// --- 7. M5 Moderation Reports, User Blocks, and Account Suspension/Deletion Lockout ---

test("User blocks under users/{uid}/blocks/{blockedUid} deny direct client create/update and allow owner-only read and unblock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, { displayName: "Bikash Tamang" })));

  const blockRef = aliceDb.collection("users").doc(ALICE_UID).collection("blocks").doc(BOB_UID);

  // Direct client creation (including self-block) is strictly denied — must go through blockUser Cloud Function
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocks").doc(ALICE_UID).set({
      blockedUid: ALICE_UID,
      blockedDisplayName: "Aarav Shrestha",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    blockRef.set({
      blockedUid: BOB_UID,
      blockedDisplayName: "Bikash Tamang",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Seed block via server Admin SDK (simulating blockUser Cloud Function)
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("blocks")
      .doc(BOB_UID)
      .set({
        blockedUid: BOB_UID,
        blockedDisplayName: "Bikash Tamang",
        createdAt: new Date(Date.now() - 1000),
      });
  });

  // Owner can read and list their own block entries
  await assertSucceeds(blockRef.get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("blocks").get());

  // Block entry is immutable on update (must delete to unblock)
  await assertFails(blockRef.update({ blockedDisplayName: "Tampered" }));

  // Another user cannot read, list, create, or delete Alice's blocks
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("blocks").doc(BOB_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("blocks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("blocks").doc(BOB_UID).delete());

  // Owner can cleanly unblock
  await assertSucceeds(blockRef.delete());
});

test("Moderation reports under /reports/{reportId} are strictly create-only by active users with schema validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, { displayName: "Bikash Tamang" })));

  const validReport = {
    reporterId: BOB_UID,
    targetType: "item",
    targetId: ITEM_ID,
    targetOwnerId: ALICE_UID,
    targetTitle: "Wooden study desk lamp",
    reason: "money_or_selling",
    details: "User asked for cash payment in the listing description.",
    status: "open",
    createdAt: new Date(Date.now() - 1000),
  };

  // Active signed-in user can submit valid report
  await assertSucceeds(bobDb.collection("reports").doc("rep_001").set(validReport));

  // Nobody on client can read, list, update, or delete reports (even the reporter!)
  await assertFails(bobDb.collection("reports").doc("rep_001").get());
  await assertFails(bobDb.collection("reports").get());
  await assertFails(aliceDb.collection("reports").doc("rep_001").get());
  await assertFails(bobDb.collection("reports").doc("rep_001").update({ status: "resolved" }));
  await assertFails(bobDb.collection("reports").doc("rep_001").delete());
  await assertFails(unauthDb.collection("reports").doc("rep_unauth").set(validReport));

  // Spoofed reporterId, invalid reason, pre-resolved status, and self-user-report denied
  await assertFails(
    bobDb.collection("reports").doc("rep_spoof").set({ ...validReport, reporterId: ALICE_UID })
  );
  await assertFails(
    bobDb.collection("reports").doc("rep_bad_reason").set({ ...validReport, reason: "made_up_reason" })
  );
  await assertFails(
    bobDb.collection("reports").doc("rep_resolved").set({ ...validReport, status: "resolved" })
  );
  await assertFails(
    bobDb.collection("reports").doc("rep_self").set({
      reporterId: BOB_UID,
      targetType: "user",
      targetId: BOB_UID,
      reason: "harassment_or_safety",
      status: "open",
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Suspended and deletion_pending accounts are blocked from creating items, requests, reports, and blocks", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID));
    await adminDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, { status: "deletion_pending" }));
    await adminDb.collection("items").doc(ITEM_ID).set(validItemPayload(ALICE_UID));
  });

  await assertFails(bobDb.collection("items").doc("new_item").set(validItemPayload(BOB_UID)));
  await assertFails(
    bobDb.collection("requests").doc(`${ITEM_ID}_${BOB_UID}`).set(validRequestPayload(ITEM_ID, ALICE_UID, BOB_UID))
  );
  await assertFails(
    bobDb.collection("reports").doc("rep_inactive").set({
      reporterId: BOB_UID,
      targetType: "item",
      targetId: ITEM_ID,
      reason: "spam_or_fake",
      status: "open",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("blocks").doc(ALICE_UID).set({
      blockedUid: ALICE_UID,
      createdAt: new Date(Date.now() - 1000),
    })
  );
  // Client also cannot read/write server-only accountDeletionLogs
  await assertFails(bobDb.collection("accountDeletionLogs").doc(BOB_UID).get());
  await assertFails(bobDb.collection("accountDeletionLogs").doc(BOB_UID).set({ uid: BOB_UID }));
});


