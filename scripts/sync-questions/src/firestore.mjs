// Firestore access for the sync script, behind a tiny store interface so the
// unit tests can swap in an in-memory fake (test/fake-firestore.mjs) and the
// emulator test can use the real admin SDK against the emulator.
//
// Read accounting (free tier: 50K doc reads/day):
//   steady-state run  = 2 reads  (meta/content + meta/manifest)
//   first run / --rebuild-manifest = 2 + one full read of the questions collection
//   (listDocuments is a metadata call, not a document read)
// Writes only ever touch changed documents; unchanged content is never rewritten.

import { getFirestore } from "firebase-admin/firestore";
import { FieldValue } from "firebase-admin/firestore";

/** Put this in `updatedAt` to mean "the server stamps it". */
export const SERVER_TIME = Symbol("serverTimestamp");

const META_CONTENT = "meta/content";
const META_MANIFEST = "meta/manifest";

/** @param {import("firebase-admin/app").App} app an initialized admin app */
export function createStoreFromApp(app) {
  const db = getFirestore(app);
  let reads = 0;
  let writes = 0;

  return {
    async readMeta() {
      const content = await db.doc(META_CONTENT).get();
      reads += 1;
      const manifest = await db.doc(META_MANIFEST).get();
      reads += 1;
      return {
        content: content.exists ? content.data() : null,
        manifest: manifest.exists ? manifest.data() : null,
      };
    },

    async listQuestionIds() {
      const snap = await db.collection("questions").listDocuments();
      return snap.map((ref) => ref.id);
    },

    async listQuestions() {
      const snap = await db.collection("questions").select("contentHash", "deleted").get();
      reads += snap.size;
      return snap.docs.map((d) => ({ id: d.id, ...d.data() }));
    },

    async commitOps(ops) {
      let lastWriteTime = null;
      for (let i = 0; i < ops.length; i += 500) {
        const batch = db.batch();
        for (const op of ops.slice(i, i + 500)) {
          writes += 1;
          switch (op.kind) {
            case "setQuestion":
              batch.set(questionRef(db, op.id), stamp(op.data));
              break;
            case "softDelete":
              // merge-set, not update: a manifest entry whose doc was removed by
              // hand would fail the whole batch on update; set-merge just leaves
              // a harmless tombstone.
              batch.set(questionRef(db, op.id), {
                deleted: true,
                updatedAt: FieldValue.serverTimestamp(),
              }, { merge: true });
              break;
            case "setContent":
              batch.set(db.doc(META_CONTENT), stamp(op.data));
              break;
            case "setManifest":
              batch.set(db.doc(META_MANIFEST), op.data);
              break;
            default:
              throw new Error(`unknown op kind: ${op.kind}`);
          }
        }
        const results = await batch.commit();
        const t = results[results.length - 1]?.writeTime;
        if (t) lastWriteTime = t;
      }
      return { writes, writeTimeISO: lastWriteTime ? lastWriteTime.toDate().toISOString() : null };
    },

    get reads() {
      return reads;
    },
    get writes() {
      return writes;
    },
  };
}

function questionRef(db, id) {
  return db.collection("questions").doc(id);
}

/** Replaces SERVER_TIME sentinels with a real server timestamp. */
function stamp(data) {
  const out = {};
  for (const [k, v] of Object.entries(data)) {
    out[k] = v === SERVER_TIME ? FieldValue.serverTimestamp() : v;
  }
  return out;
}