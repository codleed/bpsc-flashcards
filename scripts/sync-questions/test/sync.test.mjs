import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync, writeFileSync, readFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { runSync } from "../src/sync.mjs";
import { questionId, contentHash } from "../src/ids.mjs";
import { createFakeStore } from "./fake-firestore.mjs";

const DECKS = () => [
  {
    id: 1,
    title: "Deck One",
    desc: "first",
    tag: "T1",
    questions: [
      { n: 1, q: "What is RAM?", a: "Random Access Memory.", q_ur: "ریم کیا ہے؟", a_ur: "رینڈم ایکسس میموری۔" },
      { n: 2, q: "What is ROM?", a: "Read Only Memory.", q_ur: "روم کیا ہے؟", a_ur: "صرف پڑھنے والی میموری۔" },
    ],
  },
  {
    id: 2,
    title: "Deck Two",
    desc: "second",
    tag: "T2",
    titleUr: "دوسری ڈیک",
    questions: [
      { n: 1, q: "Capital of Pakistan?", a: "Islamabad.", q_ur: "پاکستان کا دارالحکومت؟", a_ur: "اسلام آباد۔" },
    ],
  },
];

function fixtureDir() {
  const dir = mkdtempSync(join(tmpdir(), "bpsc-sync-"));
  const file = join(dir, "questions.json");
  writeFileSync(file, JSON.stringify({ generated: "test", decks: DECKS() }, null, 1));
  return { dir, file };
}

function readFixture(file) {
  return JSON.parse(readFileSync(file, "utf8"));
}

function writeFixture(file, mutate) {
  const doc = readFixture(file);
  mutate(doc);
  writeFileSync(file, JSON.stringify(doc, null, 1));
}

const ids = (doc) => doc.decks.flatMap((d) => d.questions.map((q) => questionId(d.id, q.q)));

test("first run adds every question, creates meta content v1 and the manifest", async () => {
  const { file } = fixtureDir();
  const store = createFakeStore();
  const res = await runSync({ file, store });
  assert.equal(res.adds.length, 3);
  assert.equal(res.changes.length, 0);
  assert.equal(res.deletes.length, 0);
  assert.equal(res.version, 1);
  assert.ok(res.wrote);

  const meta = store.docs.get("meta/content");
  assert.equal(meta.version, 1);
  assert.equal(meta.questionCount, 3);
  assert.equal(meta.decks.length, 2);
  assert.equal(meta.decks[0].title, "Deck One");
  assert.equal(meta.decks[1].titleUr, "دوسری ڈیک");

  const manifest = store.docs.get("meta/manifest");
  for (const id of ids(readFixture(file))) {
    assert.ok(manifest.ids[id], `manifest missing ${id}`);
  }

  for (const [path, doc] of store.docs) {
    if (!path.startsWith("questions/")) continue;
    assert.deepEqual(
      Object.keys(doc).sort(),
      ["a", "a_ur", "contentHash", "deckId", "deleted", "n", "q", "q_ur", "updatedAt"].sort(),
    );
    assert.equal(doc.deleted, false);
    assert.ok(doc.updatedAt instanceof Date);
  }
});

test("second identical run writes nothing and does not bump the version (idempotent)", async () => {
  const { file } = fixtureDir();
  const store = createFakeStore();
  await runSync({ file, store });
  const before = [...store.docs.entries()].map(([k, v]) => [k, JSON.stringify(v)].join("|"));

  const writesBefore = store.log.writes;
  const res = await runSync({ file, store });
  assert.deepEqual([res.adds.length, res.changes.length, res.deletes.length], [0, 0, 0]);
  assert.equal(res.version, 1);
  assert.equal(res.wrote, false);
  assert.equal(store.log.writes, writesBefore, "no writes on the second run");

  const after = [...store.docs.entries()].map(([k, v]) => [k, JSON.stringify(v)].join("|"));
  assert.deepEqual(after, before, "Firestore state is byte-identical");
});

test("only the edited question is rewritten", async () => {
  const { file } = fixtureDir();
  const store = createFakeStore();
  await runSync({ file, store });

  writeFixture(file, (doc) => {
    doc.decks[0].questions[0].a = "Volatile, fast working memory.";
  });
  const res = await runSync({ file, store });
  assert.equal(res.changes.length, 1);
  assert.equal(res.adds.length, 0);
  assert.equal(res.deletes.length, 0);
  assert.equal(res.version, 2);
  assert.equal(store.docs.get("meta/content").questionCount, 3);
  const changedId = questionId(1, "What is RAM?");
  assert.equal(res.changes[0], changedId);
  assert.equal(store.docs.get(`questions/${changedId}`).a, "Volatile, fast working memory.");
});

test("reordering a deck rewrites the moved cards (n is content)", async () => {
  const { file } = fixtureDir();
  const store = createFakeStore();
  await runSync({ file, store });
  writeFixture(file, (doc) => {
    const [a, b] = doc.decks[0].questions;
    doc.decks[0].questions = [b, a];
    doc.decks[0].questions.forEach((q, i) => (q.n = i + 1));
  });
  const res = await runSync({ file, store });
  assert.equal(res.changes.length, 2);
  assert.equal(res.version, 2);
});

test("removal from the JSON is a soft delete, never a hard delete", async () => {
  const { file } = fixtureDir();
  const store = createFakeStore();
  await runSync({ file, store });
  writeFixture(file, (doc) => {
    doc.decks[0].questions = doc.decks[0].questions.filter((q) => q.q !== "What is ROM?");
  });
  const res = await runSync({ file, store });
  assert.equal(res.deletes.length, 1);
  assert.equal(res.adds.length, 0);
  assert.equal(res.changes.length, 0);

  const goneId = questionId(1, "What is ROM?");
  assert.equal(res.deletes[0], goneId);
  const doc = store.docs.get(`questions/${goneId}`);
  assert.ok(doc, "soft delete keeps the document");
  assert.equal(doc.deleted, true);
  assert.ok(doc.updatedAt instanceof Date);
  assert.ok(!store.docs.get("meta/manifest").ids[goneId], "manifest entry dropped");

  // ...and re-adding it later re-publishes it
  writeFixture(file, (d) => {
    d.decks[0].questions.push({ n: 3, q: "What is ROM?", a: "Read Only Memory.", q_ur: "روم کیا ہے؟", a_ur: "صرف پڑھنے والی میموری۔" });
  });
  const res2 = await runSync({ file, store });
  assert.equal(res2.adds.length, 1);
  assert.equal(store.docs.get(`questions/${goneId}`).deleted, false);
});

test("new questions without an id get one deterministically", async () => {
  const { file } = fixtureDir();
  const store = createFakeStore();
  await runSync({ file, store });
  writeFixture(file, (doc) => {
    doc.decks[1].questions.push({ n: 2, q: "  National   flower of Pakistan? ", a: "Jasmine." });
  });
  const res = await runSync({ file, store });
  assert.equal(res.adds.length, 1);
  const newId = questionId(2, "  National   flower of Pakistan? ");
  assert.equal(res.adds[0], newId);
  const doc = store.docs.get(`questions/${newId}`);
  assert.equal(doc.a_ur, null);
  assert.equal(doc.n, 2);
});

test("--dry-run computes the plan and writes nothing", async () => {
  const { file } = fixtureDir();
  const store = createFakeStore();
  await runSync({ file, store });
  const writesBefore = store.log.writes;
  const before = [...store.docs.entries()].map(([k, v]) => [k, JSON.stringify(v)].join("|"));

  writeFixture(file, (doc) => {
    doc.decks[0].questions.pop(); // remove one
    doc.decks[0].questions[0].a = "changed"; // edit one
  });
  const res = await runSync({ file, store, dryRun: true });
  assert.equal(res.adds.length, 0);
  assert.equal(res.changes.length, 1);
  assert.equal(res.deletes.length, 1);
  assert.equal(res.wrote, false);
  assert.equal(store.log.writes, writesBefore);
  const after = [...store.docs.entries()].map(([k, v]) => [k, JSON.stringify(v)].join("|"));
  assert.deepEqual(after, before);
});

test("read budget: 2 reads per steady-state sync, 2 + N when rebuilding the manifest", async () => {
  const { file } = fixtureDir();
  const store = createFakeStore();
  const first = await runSync({ file, store });
  assert.equal(first.reads, 2); // empty Firestore: manifest build reads nothing
  const again = await runSync({ file, store });
  assert.equal(again.reads, 2);

  const rebuilt = await runSync({ file, store, rebuildManifest: true });
  assert.equal(rebuilt.reads, 2 + 3); // meta + manifest + 3 question docs
});

test("a drifted manifest self-heals from the documents", async () => {
  const { file } = fixtureDir();
  const store = createFakeStore();
  await runSync({ file, store });
  // Simulate someone editing Firestore by hand: doc changed, manifest stale.
  const id = questionId(1, "What is RAM?");
  store.docs.set(`questions/${id}`, { ...store.docs.get(`questions/${id}`), a: "Hand-edited" });
  const res = await runSync({ file, store, rebuildManifest: true });
  // The JSON is unchanged, so the rebuilt manifest matches: nothing to do.
  assert.deepEqual([res.adds.length, res.changes.length, res.deletes.length], [0, 0, 0]);
});