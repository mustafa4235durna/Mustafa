const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, describe, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

let testEnv;

function validRecordingPayload(userId, overrides = {}) {
  const pastTime = new Date(Date.now() - 1000);
  return {
    userId,
    title: "Ahmet Yılmaz",
    phoneNumber: "+905551112233",
    direction: "INCOMING",
    durationMs: 45000,
    fileSizeBytes: 128000,
    recordedAtMs: 1700000000000,
    favorite: false,
    notes: "Toplantı yarın saat 10:00'da.",
    audioSourceKey: "voice_communication",
    createdAt: pastTime,
    updatedAt: pastTime,
    ...overrides,
  };
}

describe("Mumu Kaydedici Firestore Security Rules", () => {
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

  test("unauthenticated user cannot read, list, create, update, or delete recordings", async () => {
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      await ctx
        .firestore()
        .doc("users/alice/recordings/rec_1700000000000")
        .set(validRecordingPayload("alice"));
    });

    const unauthDb = testEnv.unauthenticatedContext().firestore();
    await assertFails(
      unauthDb.doc("users/alice/recordings/rec_1700000000000").get()
    );
    await assertFails(unauthDb.collection("users/alice/recordings").get());
    await assertFails(
      unauthDb
        .doc("users/alice/recordings/rec_2")
        .set(validRecordingPayload("alice"))
    );
    await assertFails(
      unauthDb
        .doc("users/alice/recordings/rec_1700000000000")
        .update({ favorite: true, updatedAt: new Date(Date.now() - 500) })
    );
    await assertFails(
      unauthDb.doc("users/alice/recordings/rec_1700000000000").delete()
    );
  });

  test("owner can create, get, list, update metadata, toggle favorite, and delete own recording", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const docRef = aliceDb.doc("users/alice/recordings/rec_1700000000000");

    // Create with optional phoneNumber omitted (mirrors Kotlin .filterValues { it != null })
    const payloadWithoutPhone = validRecordingPayload("alice");
    delete payloadWithoutPhone.phoneNumber;
    await assertSucceeds(docRef.set(payloadWithoutPhone));

    // Get & List
    await assertSucceeds(docRef.get());
    await assertSucceeds(aliceDb.collection("users/alice/recordings").get());

    // Update metadata (title + notes + updatedAt)
    await assertSucceeds(
      docRef.update({
        title: "Müşteri Görüşmesi",
        notes: "AI Özeti: Teklif onaylandı.",
        updatedAt: new Date(Date.now() - 500),
      })
    );

    // Toggle favorite (favorite + updatedAt)
    await assertSucceeds(
      docRef.update({
        favorite: true,
        updatedAt: new Date(Date.now() - 200),
      })
    );

    // Full local sync update preserving immutable userId & createdAt
    await assertSucceeds(
      docRef.update({
        title: "Müşteri Görüşmesi (Güncel)",
        phoneNumber: "+905559998877",
        direction: "OUTGOING",
        durationMs: 60000,
        fileSizeBytes: 256000,
        recordedAtMs: 1700000000000,
        favorite: false,
        notes: "Notlar güncellendi.",
        audioSourceKey: "mic",
        updatedAt: new Date(Date.now() - 100),
      })
    );

    // Delete
    await assertSucceeds(docRef.delete());
  });

  test("cross-user access is strictly denied (read, list, create, update, delete)", async () => {
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      await ctx
        .firestore()
        .doc("users/alice/recordings/rec_1700000000000")
        .set(validRecordingPayload("alice"));
    });

    const bobDb = testEnv.authenticatedContext("bob").firestore();
    await assertFails(
      bobDb.doc("users/alice/recordings/rec_1700000000000").get()
    );
    await assertFails(bobDb.collection("users/alice/recordings").get());
    await assertFails(
      bobDb
        .doc("users/alice/recordings/rec_999")
        .set(validRecordingPayload("bob"))
    );
    await assertFails(
      bobDb
        .doc("users/alice/recordings/rec_1700000000000")
        .update({ favorite: true, updatedAt: new Date(Date.now() - 500) })
    );
    await assertFails(
      bobDb.doc("users/alice/recordings/rec_1700000000000").delete()
    );
  });

  test("rejects spoofing userId, redundant id shadow field, or extra unexpected fields", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();

    // Spoofed userId
    await assertFails(
      aliceDb
        .doc("users/alice/recordings/rec_spoof")
        .set(validRecordingPayload("bob"))
    );

    // Redundant 'id' field (must be excluded when using @DocumentId)
    await assertFails(
      aliceDb
        .doc("users/alice/recordings/rec_with_id")
        .set(validRecordingPayload("alice", { id: "rec_with_id" }))
    );

    // Arbitrary injected field
    await assertFails(
      aliceDb
        .doc("users/alice/recordings/rec_extra")
        .set(validRecordingPayload("alice", { role: "admin" }))
    );
  });

  test("rejects future timestamps, invalid enum direction, oversized strings, and negative counters", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const futureTime = new Date(Date.now() + 60000);

    // Future createdAt
    await assertFails(
      aliceDb
        .doc("users/alice/recordings/rec_future")
        .set(validRecordingPayload("alice", { createdAt: futureTime }))
    );

    // Invalid direction enum
    await assertFails(
      aliceDb
        .doc("users/alice/recordings/rec_dir")
        .set(validRecordingPayload("alice", { direction: "UNKNOWN" }))
    );

    // Oversized title (>120 chars)
    await assertFails(
      aliceDb
        .doc("users/alice/recordings/rec_long_title")
        .set(validRecordingPayload("alice", { title: "a".repeat(121) }))
    );

    // Oversized notes (>5000 chars)
    await assertFails(
      aliceDb
        .doc("users/alice/recordings/rec_long_notes")
        .set(validRecordingPayload("alice", { notes: "n".repeat(5001) }))
    );

    // Explicit null phoneNumber (optional field must be omitted, not null)
    await assertFails(
      aliceDb
        .doc("users/alice/recordings/rec_null_phone")
        .set(validRecordingPayload("alice", { phoneNumber: null }))
    );

    // Negative duration
    await assertFails(
      aliceDb
        .doc("users/alice/recordings/rec_neg")
        .set(validRecordingPayload("alice", { durationMs: -1 }))
    );

    // Invalid document ID format (contains space/punctuation)
    await assertFails(
      aliceDb
        .doc("users/alice/recordings/bad id!")
        .set(validRecordingPayload("alice"))
    );
  });

  test("enforces immutability of userId and createdAt on update", async () => {
    const initialTime = new Date(Date.now() - 10000);
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      await ctx
        .firestore()
        .doc("users/alice/recordings/rec_immut")
        .set(
          validRecordingPayload("alice", {
            createdAt: initialTime,
            updatedAt: initialTime,
          })
        );
    });

    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const docRef = aliceDb.doc("users/alice/recordings/rec_immut");

    // Mutating createdAt must fail
    await assertFails(
      docRef.update({
        createdAt: new Date(Date.now() - 500),
        updatedAt: new Date(Date.now() - 500),
      })
    );

    // Mutating userId must fail
    await assertFails(
      docRef.update({
        userId: "bob",
        updatedAt: new Date(Date.now() - 500),
      })
    );
  });

  test("default deny blocks unmatched top-level collections", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    await assertFails(aliceDb.doc("admin/config").get());
    await assertFails(aliceDb.doc("recordings/rec_1").set({ hello: "world" }));
  });
});
