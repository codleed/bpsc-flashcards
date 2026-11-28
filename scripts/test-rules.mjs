// Security-rules tests for firestore.rules, run against the Firestore emulator:
//
//   npm run test:rules
//   (= firebase emulators:exec --only firestore --project demo-test "node scripts/test-rules.mjs")
//
// Uses @firebase/rules-unit-testing with real auth contexts, so what passes here
// is what a phone with a stolen session would actually get.

import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { initializeTestEnvironment, assertFails, assertSucceeds } from "@firebase/rules-unit-testing";

const PROJECT_ID = "demo-test";

const tests = [];
const test = (name, fn) => tests.push({ name, fn });

const env = await initializeTestEnvironment({
  projectId: PROJECT_ID,
  firestore: {
    rules: readFileSync("firestore.rules", "utf8"),
    host: "127.0.0.1",
    port: 8080,
  },
});

const unauthed = () => env.unauthenticatedContext().firestore();
const as = (uid) => env.authenticatedContext(uid, {}).firestore();

// Seed data the way the sync script would (rules disabled), so read tests hit
// real documents and permission failures are about rules, not existence.
await env.withSecurityRulesDisabled(async (ctx) => {
  const db = ctx.firestore();
  await db.doc("questions/abc123").set({ deckId: 1, n: 1, q: "What is RAM?", a: "…", contentHash: "h", deleted: false });
  await db.doc("meta/content").set({ version: 7, questionCount: 1164 });
  await db.doc("meta/manifest").set({ ids: { abc123: "h" } });
  await db.doc("users/alice").set({ mastered: ["abc123"], updatedAt: null });
  await db.doc("users/bob").set({ mastered: [], updatedAt: null });
  await db.doc("leaderboard/global").set({ cheaters: 0 });
});

// ---- public content ---------------------------------------------------------

test("anyone (signed out) can read a question", async () => {
  await assertSucceeds(unauthed().doc("questions/abc123").get());
});

test("anyone (signed out) can read meta/content", async () => {
  await assertSucceeds(unauthed().doc("meta/content").get());
});

test("anyone (signed out) can read meta/manifest", async () => {
  await assertSucceeds(unauthed().doc("meta/manifest").get());
});

// ---- no client writes to content --------------------------------------------

test("signed-out client cannot write a question", async () => {
  await assertFails(unauthed().doc("questions/evil").set({ q: "injected" }));
});

test("signed-in client cannot write a question", async () => {
  await assertFails(as("alice").doc("questions/abc123").set({ q: "injected" }));
});

test("signed-in client cannot update meta/content", async () => {
  await assertFails(as("alice").doc("meta/content").set({ version: 999 }));
});

// ---- users/{uid}: owner only -------------------------------------------------

test("alice can read and write her own doc", async () => {
  await assertSucceeds(as("alice").doc("users/alice").get());
  await assertSucceeds(as("alice").doc("users/alice").set({ mastered: ["abc123", "def456"] }));
  await assertSucceeds(as("alice").doc("users/alice").update({ updatedAt: null }));
});

test("alice cannot read or write bob's doc", async () => {
  await assertFails(as("alice").doc("users/bob").get());
  await assertFails(as("alice").doc("users/bob").set({ mastered: [] }));
});

test("signed-out client cannot read or write a user doc", async () => {
  await assertFails(unauthed().doc("users/alice").get());
  await assertFails(unauthed().doc("users/alice").set({ mastered: [] }));
});

test("anonymous user can read and write their own doc", async () => {
  await assertSucceeds(as("anon-uid").doc("users/anon-uid").set({ mastered: [] }));
  await assertSucceeds(as("anon-uid").doc("users/anon-uid").get());
});

// ---- everything else denied ----------------------------------------------------

test("unknown collections are denied to everyone", async () => {
  await assertFails(unauthed().doc("leaderboard/global").get());
  await assertFails(as("alice").doc("leaderboard/global").get());
  await assertFails(as("alice").doc("users/alice/private/secrets").set({ x: 1 }));
});

// ---- run ----------------------------------------------------------------------

let failed = 0;
for (const t of tests) {
  try {
    await t.fn();
    console.log(`PASS ${t.name}`);
  } catch (e) {
    failed += 1;
    console.error(`FAIL ${t.name}: ${e.message}`);
  }
}

await env.cleanup();
if (failed > 0) {
  console.error(`${failed} rules test(s) failed`);
  process.exit(1);
}
console.log(`ALL ${tests.length} RULES TESTS PASSED`);