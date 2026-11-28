// Runs the full sync against a REAL Firestore emulator (not a unit test).
//   firebase emulators:exec --only firestore --project demo-sync \
//     "node scripts/sync-questions/test/emulator.mjs"      # from the repo root
// Exits 0 and prints PASS lines on success, 1 on any failure.

import assert from "node:assert/strict";
import { generateKeyPairSync } from "node:crypto";
import { mkdtempSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { getFirestore } from "firebase-admin/firestore";
import { initializeApp, cert } from "firebase-admin/app";
import { createStoreFromApp } from "../src/firestore.mjs";
import { runSync } from "../src/sync.mjs";
import { questionId } from "../src/ids.mjs";

if (!process.env.FIRESTORE_EMULATOR_HOST) {
  console.error("FIRESTORE_EMULATOR_HOST is not set — run me via `firebase emulators:exec`");
  process.exit(1);
}

// The emulator ignores credentials, but admin still requires a real credential
// SHAPE — so mint a throwaway key and hand it to cert().
const { privateKey } = generateKeyPairSync("rsa", {
  modulusLength: 2048,
  privateKeyEncoding: { type: "pkcs8", format: "pem" },
  publicKeyEncoding: { type: "spki", format: "pem" },
});
const app = initializeApp(
  {
    credential: cert({
      projectId: "demo-sync",
      clientEmail: "emulator@demo-sync.iam.gserviceaccount.com",
      privateKey,
    }),
  },
  "emulator-test",
);
const store = createStoreFromApp(app);
const db = getFirestore(app);

const dir = mkdtempSync(join(tmpdir(), "bpsc-emu-"));
const file = join(dir, "questions.json");
let current = { generated: "emulator", decks: null };
const write = (mutate) => {
  if (!current.decks) {
    current = {
      generated: "emulator",
      decks: [
        {
          id: 1,
          title: "Deck One",
          desc: "first",
          tag: "T1",
          questions: [
            { n: 1, q: "What is RAM?", a: "Random Access Memory.", q_ur: "ریم کیا ہے؟", a_ur: "رینڈم ایکسس میموری۔" },
            { n: 2, q: "What is ROM?", a: "Read Only Memory." },
          ],
        },
        {
          id: 2,
          title: "Deck Two",
          desc: "second",
          tag: "T2",
          questions: [{ n: 1, q: "Capital of Pakistan?", a: "Islamabad." }],
        },
      ],
    };
  }
  mutate?.(current);
  writeFileSync(file, `${JSON.stringify(current, null, 1)}\n`);
};

try {
  // Clean slate (emulator data persists between runs within one emulators:exec).
  for (const coll of ["questions", "meta"]) {
    const snap = await db.collection(coll).get();
    for (const d of snap.docs) await d.ref.delete();
  }

  write();
  const first = await runSync({ file, store });
  assert.equal(first.adds.length, 3);
  assert.equal(first.version, 1);
  const contentDoc = await db.doc("meta/content").get();
  assert.equal(contentDoc.data().questionCount, 3);
  const qDoc = await db.doc(`questions/${questionId(1, "What is RAM?")}`).get();
  assert.equal(qDoc.data().deleted, false);
  assert.ok(qDoc.data().updatedAt, "updatedAt is a server timestamp");
  console.log("PASS first sync created 3 question docs + meta v1");

  const second = await runSync({ file, store });
  assert.deepEqual([second.adds.length, second.changes.length, second.deletes.length], [0, 0, 0]);
  assert.equal(second.version, 1);
  console.log("PASS second run is a no-op (idempotent)");

  write((doc) => {
    doc.decks[0].questions[0].a = "Volatile working memory.";
  });
  const changed = await runSync({ file, store });
  assert.equal(changed.changes.length, 1);
  assert.equal(changed.version, 2);
  console.log("PASS edited question detected and re-written once");

  write((doc) => {
    doc.decks[0].questions = doc.decks[0].questions.filter((q) => q.q !== "What is ROM?");
  });
  const removed = await runSync({ file, store });
  assert.equal(removed.deletes.length, 1);
  const romStillThere = await db.doc(`questions/${questionId(1, "What is ROM?")}`).get();
  assert.ok(romStillThere.exists, "soft delete keeps the doc");
  assert.equal(romStillThere.data().deleted, true);
  console.log("PASS removal is a soft delete");

  write((doc) => {
    doc.decks[0].questions.push({ n: 3, q: "What is a CPU?", a: "Central Processing Unit." });
  });
  const added = await runSync({ file, store });
  assert.equal(added.adds.length, 1);
  assert.equal(added.version, 4);
  console.log("PASS new question added without an id");

  console.log("ALL EMULATOR TESTS PASSED");
} catch (e) {
  console.error("EMULATOR TEST FAILED:", e.message);
  process.exit(1);
}