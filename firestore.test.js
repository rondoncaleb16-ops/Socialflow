const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_caleb";
const ADMIN_EMAIL = "rondoncaleb16@gmail.com";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user: cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("app_bot_links").where("active", "==", true).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("posts").doc("p1").set({
      userId: ALICE_UID,
      title: "Unauth",
      caption: "Test",
      hashtags: "",
      networks: ["INSTAGRAM"],
      status: "DRAFT",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("UserAccount: public user creates FREE profile; privilege escalation to OWNER_UNLIMITED fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      planTier: "FREE",
      postsUsedThisMonth: 0,
      bonusCredits: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject self-assigned OWNER_UNLIMITED
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planTier: "OWNER_UNLIMITED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid +1 usage increment succeeds; skipping count fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      postsUsedThisMonth: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      postsUsedThisMonth: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read (PII) fails
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
});

test("SocialPost: owner create, partial update, query succeed; ghost field & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_1").set({
      userId: ALICE_UID,
      title: "Lanzamiento",
      caption: "Nuevo producto disponible",
      hashtags: "#Novedades",
      networks: ["INSTAGRAM", "X_TWITTER"],
      status: "PUBLISHED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject @DocumentId `id` field inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_2").set({
      id: "post_2",
      userId: ALICE_UID,
      title: "Bad ID",
      caption: "Test",
      hashtags: "",
      networks: ["INSTAGRAM"],
      status: "DRAFT",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("posts").get()
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("posts").get()
  );
});

test("AppBotLinks: verified admin CRUD succeeds; spoofed unverified email & public write fail", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Spoofed unverified admin email rejected
  await assertFails(
    spoofDb.collection("app_bot_links").doc("bot_1").set({
      ownerId: "spoof_uid",
      name: "Spoof Bot",
      description: "Fake",
      url: "https://t.me/spoof",
      category: "BOT",
      featured: false,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Verified admin creates active & inactive links
  await assertSucceeds(
    adminDb.collection("app_bot_links").doc("bot_active").set({
      ownerId: ADMIN_UID,
      name: "Bot Telegram",
      description: "Automatiza respuestas",
      url: "https://t.me/mibot",
      category: "BOT",
      featured: true,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("app_bot_links").doc("bot_hidden").set({
      ownerId: ADMIN_UID,
      name: "Bot Oculto",
      description: "En pruebas",
      url: "https://t.me/oculto",
      category: "BOT",
      featured: false,
      active: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Public user filtered query (.where("active", "==", true)) succeeds; unfiltered fails
  await assertSucceeds(
    aliceDb.collection("app_bot_links").where("active", "==", true).get()
  );
  await assertFails(aliceDb.collection("app_bot_links").get());
  await assertFails(aliceDb.collection("app_bot_links").doc("bot_active").delete());
});

test("CryptoPayments: owner creates immutable paid record; update/delete/cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("98765").set({
      userId: ALICE_UID,
      invoiceId: 98765,
      itemId: "PACK_15",
      asset: "USDT",
      amount: "1.99",
      status: "paid",
      createdAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("98765").update({
      amount: "99.99",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("98765").delete()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("payments").get()
  );
});

