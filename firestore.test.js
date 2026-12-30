const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated user cannot read or write any FRIDAY AI collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("memories").doc("m1").set({
      userId: ALICE_UID,
      title: "Leak",
      content: "Should fail",
      category: "PREFERENCE",
      enabled: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Owner can manage UserSettings; invalid speed or cross-user access fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      activeProvider: "AUTO",
      dualBrainEnabled: false,
      highThinkingEnabled: true,
      voiceSpeed: 1.0,
      defaultVoiceProfileId: "",
      ttsEngine: "AUTO",
      languageCode: "en",
      memoryEnabled: true,
      holographicEffects: true,
      animationsEnabled: true,
      autoListenAfterSpeech: true,
      personalityTraits: ["Calm", "Intelligent"],
      customInstructions: "Be concise.",
      grokModel: "grok-3-latest",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      voiceSpeed: 1.4,
      languageCode: "hi",
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      voiceSpeed: 5.0,
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ languageCode: "hi", updatedAt: pastDate(500) }));
});

test("Owner CRUD works for memories, voices, skills, conversations, messages, and coding projects", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Memories
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      title: "Preferred language",
      content: "User likes concise Hindi and English replies.",
      category: "PREFERENCE",
      enabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").update({
      enabled: false,
      updatedAt: pastDate(1000),
    })
  );
  // Reject @DocumentId "id" key poisoning
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_2").set({
      id: "mem_2",
      userId: ALICE_UID,
      title: "Bad",
      content: "Contains id",
      category: "PREFERENCE",
      enabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_3").set({
      userId: ALICE_UID,
      title: "Future",
      content: "Tampered timestamp",
      category: "PREFERENCE",
      enabled: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: pastDate(1000),
    })
  );

  // Voices
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("voices").doc("voice_1").set({
      userId: ALICE_UID,
      name: "Nova Studio",
      fishVoiceId: "7f92f8afb8ec43bf81429cc1c9199cb1",
      notes: "Warm calm narration",
      defaultVoice: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Skills
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("skills").doc("skill_voice").set({
      userId: ALICE_UID,
      name: "Voice Assistant",
      slug: "voice_assistant",
      description: "Real-time STT and TTS",
      category: "Core",
      permissionNote: "Microphone",
      enabled: true,
      customSkill: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Conversations & immutable Messages
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Hello Friday",
      activeBrain: "GEMINI",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      role: "user",
      text: "Hello Friday",
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").collection("messages").doc("msg_1").update({
      text: "Tampered",
    })
  );

  // Coding Projects & Files
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      userId: ALICE_UID,
      name: "Neural Portfolio",
      language: "HTML",
      description: "Futuristic site",
      status: "GENERATED",
      plan: "1. Build layout\n2. Add styles",
      lastBuildLog: "Static verification passed",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").collection("files").doc("file_1").set({
      userId: ALICE_UID,
      path: "index.html",
      content: "<!DOCTYPE html><html><body><h1>Hi</h1></body></html>",
      language: "HTML",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").collection("files").get());
});
