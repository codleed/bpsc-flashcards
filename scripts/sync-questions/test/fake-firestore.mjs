// In-memory stand-in for the real store (see ../src/firestore.mjs). Records every
// read and write so tests can assert the read/write budget, not just the outcome.

import { SERVER_TIME } from "../src/firestore.mjs";

export function createFakeStore(initial = {}) {
  const docs = new Map(Object.entries(initial.docs ?? {}));
  for (const [path, data] of Object.entries(docs)) {
    docs.set(path, resolveServerTime(data, 1000 + docs.size));
  }
  const deletedIds = new Set(initial.deletedIds ?? []);
  let clock = 1;
  const log = { reads: 0, writes: 0, writeLog: [] };

  function resolveServerTime(data, t) {
    const out = {};
    for (const [k, v] of Object.entries(data)) {
      out[k] = v === SERVER_TIME ? new Date(t) : v;
    }
    return out;
  }

  return {
    docs,
    log,
    async readMeta() {
      log.reads += 1;
      const content = docs.get("meta/content") ?? null;
      log.reads += 1;
      const manifest = docs.get("meta/manifest") ?? null;
      return {
        content: content ? { ...content } : null,
        manifest: manifest ? { ids: { ...manifest.ids } } : null,
      };
    },
    async listQuestionIds() {
      return [...docs.keys()]
        .filter((p) => p.startsWith("questions/"))
        .map((p) => p.slice("questions/".length));
    },
    async listQuestions() {
      log.reads += [...docs.keys()].filter((p) => p.startsWith("questions/")).length;
      return [...docs.entries()]
        .filter(([p]) => p.startsWith("questions/"))
        .map(([p, d]) => ({ id: p.slice("questions/".length), contentHash: d.contentHash ?? null, deleted: d.deleted ?? false }));
    },
    async commitOps(ops) {
      let last = null;
      for (const op of ops) {
        clock += 1;
        log.writes += 1;
        log.writeLog.push(op.kind);
        const t = 1_700_000_000_000 + clock * 1000;
        switch (op.kind) {
          case "setQuestion":
            docs.set(`questions/${op.id}`, resolveServerTime(op.data, t));
            deletedIds.delete(op.id);
            break;
          case "softDelete":
            docs.set(
              `questions/${op.id}`,
              resolveServerTime({ ...(docs.get(`questions/${op.id}`) ?? {}), deleted: true }, t),
            );
            deletedIds.add(op.id);
            break;
          case "setContent":
            docs.set("meta/content", resolveServerTime(op.data, t));
            break;
          case "setManifest":
            docs.set("meta/manifest", { ...op.data });
            break;
          default:
            throw new Error(`unknown op kind: ${op.kind}`);
        }
        last = new Date(t).toISOString();
      }
      return { writes: ops.length, writeTimeISO: last };
    },
    get reads() {
      return log.reads;
    },
    get writes() {
      return log.writes;
    },
  };
}