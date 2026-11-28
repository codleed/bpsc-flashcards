// The sync itself: questions.json in, Firestore out.
//
// Design for the free tier: the meta/manifest doc mirrors each live question's
// contentHash, so a steady-state run costs 2 reads no matter how large the bank
// is, and writes only ever touch documents that actually changed. Removals are
// soft deletes (deleted: true + new updatedAt) so clients learn about them
// through the same delta query and nothing is ever lost.

import { SERVER_TIME } from "./firestore.mjs";
import { loadQuestions } from "./questions.mjs";

/**
 * @param {object} args
 * @param {string} args.file          path to questions.json
 * @param {object} args.store         store interface (see firestore.mjs)
 * @param {boolean} [args.dryRun]     compute the plan, write nothing
 * @param {boolean} [args.rebuildManifest] force a full collection read to rebuild the manifest
 */
export async function runSync({ file, store, dryRun = false, rebuildManifest = false }) {
  const { decks, questions } = loadQuestions(file);
  const localIds = new Set(questions.map((q) => q.id));
  const readsBefore = store.reads;
  const writesBefore = store.writes;

  const meta = await store.readMeta();
  let manifestIds =
    meta.manifest && typeof meta.manifest.ids === "object" ? { ...meta.manifest.ids } : null;

  if (manifestIds === null || rebuildManifest) {
    // One-time (or forced): learn the live doc set and hashes from Firestore itself.
    const docs = await store.listQuestions();
    manifestIds = {};
    for (const d of docs) manifestIds[d.id] = d.contentHash ?? null;
  }

  const adds = [];
  const changes = [];
  const deletes = [];
  const ops = [];

  for (const q of questions) {
    const prev = Object.prototype.hasOwnProperty.call(manifestIds, q.id)
      ? manifestIds[q.id]
      : undefined;
    if (prev === q.contentHash) continue; // unchanged — no read, no write
    (prev === undefined ? adds : changes).push(q.id);
    ops.push({
      kind: "setQuestion",
      id: q.id,
      data: {
        deckId: q.deckId,
        n: q.n,
        q: q.q,
        a: q.a,
        q_ur: q.qUr,
        a_ur: q.aUr,
        contentHash: q.contentHash,
        updatedAt: SERVER_TIME,
        deleted: false,
      },
    });
    manifestIds[q.id] = q.contentHash;
  }

  for (const id of Object.keys(manifestIds)) {
    if (localIds.has(id)) continue;
    deletes.push(id);
    ops.push({ kind: "softDelete", id });
    delete manifestIds[id];
  }

  let version = meta.content?.version ?? 0;
  let writeTimeISO = null;
  if (ops.length > 0) {
    version += 1;
    ops.push({
      kind: "setContent",
      data: {
        version,
        updatedAt: SERVER_TIME,
        questionCount: questions.length,
        decks,
      },
    });
    ops.push({ kind: "setManifest", data: { ids: manifestIds } });
    if (!dryRun) {
      const res = await store.commitOps(ops);
      writeTimeISO = res.writeTimeISO;
    }
  }

  return {
    adds,
    changes,
    deletes,
    version,
    questionCount: questions.length,
    wrote: !dryRun && ops.length > 0,
    reads: store.reads - readsBefore,
    writes: store.writes - writesBefore,
    writeTimeISO,
    metaUpdatedAt: toISO(meta.content?.updatedAt ?? null),
  };
}

function toISO(value) {
  if (!value) return null;
  if (value instanceof Date) return value.toISOString();
  if (typeof value.toDate === "function") return value.toDate().toISOString();
  if (typeof value === "string") return value;
  return null;
}