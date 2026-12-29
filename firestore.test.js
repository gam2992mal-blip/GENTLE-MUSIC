const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid";
const BOB = "bob_uid";
const OWNER_EMAIL = "gam2992mal@gmail.com";

const [host, portStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const port = parseInt(portStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host, port },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

const past = (ms = 2000) => new Date(Date.now() - ms);

test("Unauthenticated users cannot read or write protected collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE).get());
  await assertFails(db.collection("tracks").where("published", "==", true).get());
  await assertFails(db.collection("conversations").where("memberUids", "array-contains", ALICE).get());
});

test("User account isolation & anti-escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      userId: ALICE,
      email: "alice@example.com",
      role: "user",
      premiumActive: false,
      suspended: false,
      preferredLanguage: "ar",
      darkMode: true,
      themePreset: "royal_violet",
      audioQuality: "normal",
      createdAt: past(),
      updatedAt: past(),
    })
  );

  // Cannot escalate own role or premiumActive
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      role: "admin",
      updatedAt: past(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      premiumActive: true,
      updatedAt: past(500),
    })
  );

  // Can update own theme/language
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      darkMode: false,
      updatedAt: past(500),
    })
  );

  // Bob cannot read Alice's private PII doc
  await assertFails(bobDb.collection("users").doc(ALICE).get());
});

test("Verified owner email gets admin access; unverified spoof denied", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: OWNER_EMAIL,
    email_verified: false,
  }).firestore();
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();

  const track = {
    title: "Nile Echo",
    artistName: "Gentle Studio",
    mediaType: "song",
    audioUrl: "local://synth/nile",
    rightsHolder: "Gentle Music",
    licenseStatus: "demo_synth",
    downloadAllowed: true,
    published: true,
    playCount: 0,
    trendScore: 10,
    createdAt: past(),
    updatedAt: past(),
  };

  await assertFails(spoofDb.collection("tracks").doc("t1").set(track));
  await assertSucceeds(ownerDb.collection("tracks").doc("t1").set(track));
});

test("Tracks query alignment & play count increment", async () => {
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();

  await assertSucceeds(
    ownerDb.collection("tracks").doc("track_1").set({
      title: "Midnight Velvet",
      artistName: "Gentle Collective",
      mediaType: "song",
      audioUrl: "local://synth/midnight",
      rightsHolder: "Gentle Music",
      licenseStatus: "creative_commons",
      downloadAllowed: true,
      published: true,
      playCount: 5,
      trendScore: 20,
      createdAt: past(),
      updatedAt: past(),
    })
  );

  // Aligned query succeeds; unfiltered query fails
  await assertSucceeds(aliceDb.collection("tracks").where("published", "==", true).get());
  await assertFails(aliceDb.collection("tracks").get());

  // Valid +1 playCount succeeds; jump by +50 fails
  await assertSucceeds(
    aliceDb.collection("tracks").doc("track_1").update({
      playCount: 6,
      trendScore: 21,
      updatedAt: past(500),
    })
  );
  await assertFails(
    aliceDb.collection("tracks").doc("track_1").update({
      playCount: 50,
      updatedAt: past(500),
    })
  );
});

test("Private chat privacy & denormalized memberUids enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid").firestore();

  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").set({
      memberUids: [ALICE, BOB],
      groupChat: false,
      adminUids: [ALICE],
      createdBy: ALICE,
      requestStatus: "pending",
      lastMessageText: "Hello",
      lastSenderId: ALICE,
      createdAt: past(),
      updatedAt: past(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").collection("messages").doc("m1").set({
      senderId: ALICE,
      senderName: "Alice",
      memberUids: [ALICE, BOB],
      messageType: "text",
      text: "Check out this track!",
      createdAt: past(),
      updatedAt: past(),
    })
  );

  // Member can read aligned query; outsider cannot read m1 or query Alice's messages
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_1").collection("messages")
      .where("memberUids", "array-contains", BOB).get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc("conv_1").collection("messages").doc("m1").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc("conv_1").collection("messages")
      .where("memberUids", "array-contains", ALICE).get()
  );
  const charlieSnap = await assertSucceeds(
    charlieDb.collection("conversations").doc("conv_1").collection("messages")
      .where("memberUids", "array-contains", "charlie_uid").get()
  );
  if (charlieSnap.size !== 0) throw new Error("Outsider saw private messages!");
});

test("Manual payment order starts pending and prevents user self-approval", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("payment_orders").doc("ord_1").set({
      userId: ALICE,
      orderNumber: "GM-10001",
      planType: "monthly",
      amountEgp: 79,
      paymentMethod: "instapay",
      referenceNumber: "IP-99887766",
      status: "pending",
      createdAt: past(),
      updatedAt: past(),
    })
  );

  // User cannot approve own order
  await assertFails(
    aliceDb.collection("payment_orders").doc("ord_1").update({
      status: "approved",
      updatedAt: past(500),
    })
  );

  // Admin can approve
  await assertSucceeds(
    ownerDb.collection("payment_orders").doc("ord_1").update({
      status: "approved",
      adminNote: "Verified transfer",
      updatedAt: past(500),
    })
  );
});

test("Unlicensed pending tracks and insecure HTTP audio URLs cannot be published", async () => {
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();

  const pendingTrack = {
    title: "Pending Demo",
    artistName: "Artist",
    mediaType: "song",
    audioUrl: "https://example.com/song.mp3",
    rightsHolder: "Unknown",
    licenseStatus: "pending",
    downloadAllowed: false,
    published: true,
    playCount: 0,
    trendScore: 0,
    createdAt: past(),
    updatedAt: past(),
  };

  // Publishing while pending must fail even for owner/admin
  await assertFails(ownerDb.collection("tracks").doc("t_pending_pub").set(pendingTrack));

  // Saving pending track as unpublished draft succeeds
  await assertSucceeds(
    ownerDb.collection("tracks").doc("t_pending_draft").set({
      ...pendingTrack,
      published: false,
    })
  );

  // Cleartext http:// audio URL must fail
  await assertFails(
    ownerDb.collection("tracks").doc("t_http").set({
      ...pendingTrack,
      audioUrl: "http://example.com/song.mp3",
      licenseStatus: "licensed",
      published: true,
    })
  );
});

test("Copyright reports are private to reporter & admin, and admin_stats is admin-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("reports").doc("cpy_1").set({
      reporterId: ALICE,
      targetType: "copyright",
      targetId: "track_1",
      trackTitle: "Sample Song",
      rightsOwnerName: "Original Artist LLC",
      reason: "Uploaded without commercial streaming license.",
      evidenceUrl: "https://example.com/proof",
      contactInfo: "legal@example.com",
      goodFaithConfirmed: true,
      status: "open",
      createdAt: past(),
      updatedAt: past(),
    })
  );

  // Reporter can read own report; Bob cannot
  await assertSucceeds(aliceDb.collection("reports").doc("cpy_1").get());
  await assertFails(bobDb.collection("reports").doc("cpy_1").get());

  // Admin can read and resolve
  await assertSucceeds(ownerDb.collection("reports").doc("cpy_1").get());
  await assertSucceeds(
    ownerDb.collection("reports").doc("cpy_1").update({
      status: "resolved",
      updatedAt: past(500),
    })
  );

  // Non-admin cannot modify admin_stats or probe another user's payment_refs
  await assertFails(
    aliceDb.collection("admin_stats").doc("summary").set({
      totalPlaysCount: 999999,
    })
  );
  await assertSucceeds(
    aliceDb.collection("payment_refs").doc("ref_alice").set({
      userId: ALICE,
      orderId: "ord_1",
      createdAt: past(),
    })
  );
  await assertFails(bobDb.collection("payment_refs").doc("ref_alice").get());
});

test("Music import logs are admin-only and immutable; tracks/playlists enforce HTTPS sourceUrl", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();

  // Admin can create and read import_logs
  await assertSucceeds(
    ownerDb.collection("import_logs").doc("imp_1").set({
      adminId: "owner_uid",
      sourceUrl: "https://open.spotify.com/track/123456",
      sourcePlatform: "spotify",
      contentType: "track",
      status: "success",
      addedCount: 1,
      skippedDuplicates: 0,
      title: "Sample Spotify Track",
      message: "Imported metadata only pending license.",
      createdAt: past(),
    })
  );
  await assertSucceeds(ownerDb.collection("import_logs").doc("imp_1").get());

  // Import logs are immutable (cannot update or delete)
  await assertFails(
    ownerDb.collection("import_logs").doc("imp_1").update({
      status: "failed",
    })
  );
  await assertFails(ownerDb.collection("import_logs").doc("imp_1").delete());

  // Non-admin cannot read or create import_logs
  await assertFails(aliceDb.collection("import_logs").doc("imp_1").get());
  await assertFails(
    aliceDb.collection("import_logs").doc("imp_2").set({
      adminId: ALICE,
      sourceUrl: "https://archive.org/details/sample",
      sourcePlatform: "internet_archive",
      contentType: "album",
      status: "success",
      addedCount: 2,
      skippedDuplicates: 0,
      createdAt: past(),
    })
  );

  // Track with cleartext http:// sourceUrl is rejected
  await assertFails(
    ownerDb.collection("tracks").doc("t_bad_src").set({
      title: "Bad Source",
      artistName: "Artist",
      mediaType: "song",
      audioUrl: "https://example.com/song.mp3",
      sourceUrl: "http://insecure.example.com/song",
      sourcePlatform: "direct_audio",
      playbackAllowed: false,
      rightsHolder: "Artist",
      licenseStatus: "pending",
      published: false,
      playCount: 0,
      trendScore: 0,
      createdAt: past(),
      updatedAt: past(),
    })
  );

  // Track with HTTPS sourceUrl and playbackAllowed: false is allowed as unpublished pending draft
  await assertSucceeds(
    ownerDb.collection("tracks").doc("t_good_src").set({
      title: "Spotify Metadata",
      artistName: "Artist",
      mediaType: "song",
      audioUrl: "https://open.spotify.com/track/123456",
      sourceUrl: "https://open.spotify.com/track/123456",
      sourcePlatform: "spotify",
      externalId: "spotify:track:123456",
      playbackAllowed: false,
      rightsHolder: "Spotify Rights Holder",
      licenseStatus: "pending",
      published: false,
      playCount: 0,
      trendScore: 0,
      createdAt: past(),
      updatedAt: past(),
    })
  );

  // Playlist with HTTPS sourceUrl succeeds; HTTP sourceUrl fails
  await assertSucceeds(
    ownerDb.collection("playlists").doc("pl_imp_ok").set({
      title: "Imported Playlist",
      ownerId: "owner_uid",
      memberUids: ["owner_uid"],
      official: true,
      sourceUrl: "https://archive.org/details/sample",
      sourcePlatform: "internet_archive",
      trackIds: [],
      createdAt: past(),
      updatedAt: past(),
    })
  );
  await assertFails(
    ownerDb.collection("playlists").doc("pl_imp_bad").set({
      title: "Bad Imported Playlist",
      ownerId: "owner_uid",
      memberUids: ["owner_uid"],
      official: true,
      sourceUrl: "http://archive.org/details/sample",
      sourcePlatform: "internet_archive",
      trackIds: [],
      createdAt: past(),
      updatedAt: past(),
    })
  );
});

test("Granular RBAC roles (owner, content_mod, support_mod) and promo_codes", async () => {
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  const contentDb = testEnv.authenticatedContext("content_uid").firestore();
  const supportDb = testEnv.authenticatedContext("support_uid").firestore();

  // Owner assigns content_mod and support_mod
  await assertSucceeds(
    ownerDb.collection("admins").doc("content_uid").set({
      uid: "content_uid",
      role: "content_mod",
      createdAt: past(),
    })
  );
  await assertSucceeds(
    ownerDb.collection("admins").doc("support_uid").set({
      uid: "support_uid",
      role: "support_mod",
      createdAt: past(),
    })
  );

  // content_mod can create tracks but CANNOT read users list or write promo_codes/admins
  await assertSucceeds(
    contentDb.collection("tracks").doc("t_mod_ok").set({
      title: "Licensed Track",
      artistName: "Artist",
      mediaType: "song",
      audioUrl: "https://example.com/ok.mp3",
      rightsHolder: "Artist",
      licenseStatus: "licensed",
      published: true,
      featured: true,
      sortOrder: 1,
      playCount: 0,
      trendScore: 0,
      createdAt: past(),
      updatedAt: past(),
    })
  );
  await assertFails(contentDb.collection("users").get());
  await assertFails(
    contentDb.collection("admins").doc("evil_uid").set({
      uid: "evil_uid",
      role: "owner",
      createdAt: past(),
    })
  );
  await assertFails(
    contentDb.collection("promo_codes").doc("GENTLE20").set({
      code: "GENTLE20",
      discountPercent: 20,
      active: true,
      createdAt: past(),
      updatedAt: past(),
    })
  );

  // support_mod can read users list and create notifications, CANNOT delete tracks or write app_config
  await assertSucceeds(supportDb.collection("users").get());
  await assertSucceeds(
    supportDb.collection("users").doc(ALICE).collection("notifications").doc("n1").set({
      title: "Support Update",
      body: "Your request was reviewed.",
      read: false,
      createdAt: past(),
    })
  );
  await assertFails(supportDb.collection("tracks").doc("t_mod_ok").delete());
  await assertFails(
    supportDb.collection("app_config").doc("settings").set({
      maintenanceMode: true,
    })
  );

  // Owner can manage promo_codes
  await assertSucceeds(
    ownerDb.collection("promo_codes").doc("GENTLE20").set({
      code: "GENTLE20",
      discountPercent: 20,
      active: true,
      maxUses: 100,
      usedCount: 0,
      planScope: "all",
      expiresDate: "2027-12-31",
      createdAt: past(),
      updatedAt: past(),
    })
  );
});

test("Public app release is readable without login, non-listable, HTTPS-only, and owner-writable", async () => {
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const ownerDb = testEnv.authenticatedContext("owner_uid", {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();

  // Reject cleartext http:// APK URL even for owner
  await assertFails(
    ownerDb.collection("public_release").doc("latest").set({
      appName: "GENTLE MUSIC",
      appVersion: "1.1",
      apkUrl: "http://example.com/app.apk",
      published: true,
      updatedAt: past(),
    })
  );

  // Owner can publish valid HTTPS release
  await assertSucceeds(
    ownerDb.collection("public_release").doc("latest").set({
      appName: "GENTLE MUSIC",
      appVersion: "1.1",
      apkUrl: "https://example.com/gentle-music-v1.1.apk",
      apkSizeText: "33 MB",
      apkUpdatedDate: "2026-12-29",
      releaseNotes: "تحسينات عامة وإضافة استيراد الروابط",
      appScreenshots: ["https://example.com/shot1.jpg"],
      published: true,
      updatedAt: past(),
    })
  );

  // Unauthenticated visitor can read latest release doc directly (no login required), cannot list or write
  await assertSucceeds(anonDb.collection("public_release").doc("latest").get());
  await assertFails(anonDb.collection("public_release").get());
  await assertFails(
    aliceDb.collection("public_release").doc("latest").update({
      apkUrl: "https://evil.example.com/fake.apk",
      updatedAt: past(500),
    })
  );
});


