// Usage:
//   FIREBASE_SERVICE_ACCOUNT='<json>'        node src/cli.mjs [--dry-run]
//   FIREBASE_SERVICE_ACCOUNT_FILE=./sa.json  node src/cli.mjs [--dry-run]
//   (falling back to ./serviceAccount.json next to this package, gitignored)
//
// Flags: --dry-run    print the plan, write nothing
//        --rebuild-manifest  force a full collection read to rebuild the manifest
//        --file       path to questions.json (default: the bundled app asset)
//
// Exits 0 on success (including "nothing to do"), 1 with a loud message on failure.

import { existsSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { cert, initializeApp } from "firebase-admin/app";
import { createStoreFromApp } from "./firestore.mjs";
import { runSync } from "./sync.mjs";

const here = dirname(fileURLToPath(import.meta.url));
const repoRoot = join(here, "..", "..", "..");
const defaultQuestionsFile = join(repoRoot, "app", "src", "main", "assets", "questions.json");
const seedMetaFile = join(repoRoot, "app", "src", "main", "assets", "seed-meta.json");

const args = process.argv.slice(2);
if (args.includes("--help")) {
  console.log(readFileSync(new URL("./cli.mjs", import.meta.url), "utf8").split("\n").slice(0, 12).join("\n"));
  process.exit(0);
}
const flag = (name) => args.includes(name);
const optionValue = (name) => {
  const i = args.indexOf(name);
  return i >= 0 ? args[i + 1] : undefined;
};

function fail(message) {
  console.error(`SYNC FAILED: ${message}`);
  process.exit(1);
}

function loadServiceAccount() {
  if (process.env.FIREBASE_SERVICE_ACCOUNT) {
    try {
      return JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT);
    } catch (e) {
      fail(`FIREBASE_SERVICE_ACCOUNT is not valid JSON: ${e.message}`);
    }
  }
  const candidates = [
    process.env.FIREBASE_SERVICE_ACCOUNT_FILE,
    join(here, "..", "serviceAccount.json"),
  ].filter(Boolean);
  for (const path of candidates) {
    if (existsSync(path)) return JSON.parse(readFileSync(path, "utf8"));
  }
  fail(
    "no credentials: set FIREBASE_SERVICE_ACCOUNT (JSON string), " +
      "FIREBASE_SERVICE_ACCOUNT_FILE (path), or place serviceAccount.json in scripts/sync-questions/",
  );
}

function summarize(res) {
  const line = (label, ids) => `  ${label}: ${ids.length}${ids.length ? ` (${ids.slice(0, 20).join(", ")}${ids.length > 20 ? ", …" : ""})` : ""}`;
  return [
    `plan:`,
    line("add", res.adds),
    line("change", res.changes),
    line("delete (soft)", res.deletes),
    `  version: ${res.version}${res.wrote ? " (bumped)" : " (unchanged)"}`,
    `  budget: ${res.reads} reads, ${res.writes} writes`,
  ].join("\n");
}

async function main() {
  const file = optionValue("--file") ?? defaultQuestionsFile;
  const dryRun = flag("--dry-run");
  const rebuild = flag("--rebuild-manifest");

  const serviceAccount = loadServiceAccount(); // fails loudly without it
  const app = initializeApp({ credential: cert(serviceAccount) }, "sync-questions");
  const store = createStoreFromApp(app);
  let res;
  try {
    res = await runSync({ file, store, dryRun, rebuildManifest: rebuild });
  } catch (e) {
    fail(e.stack ?? e.message);
  }

  console.log(summarize(res));
  if (dryRun) {
    console.log("dry run: nothing written");
    return;
  }

  if (res.wrote) {
    const seed = {
      version: res.version,
      updatedAt: res.writeTimeISO ?? new Date().toISOString(),
      questionCount: res.questionCount,
    };
    writeIfChanged(seedMetaFile, seed);
    console.log(`synced: meta/content version ${res.version}`);
  } else {
    console.log("nothing to do — Firestore already matches questions.json");
    // Keep seed-meta.json honest even on no-op runs.
    if (res.metaUpdatedAt) {
      writeIfChanged(seedMetaFile, {
        version: res.version,
        updatedAt: res.metaUpdatedAt,
        questionCount: res.questionCount,
      });
    }
  }
}

function writeIfChanged(path, data) {
  const text = `${JSON.stringify(data, null, 2)}\n`;
  if (existsSync(path) && readFileSync(path, "utf8") === text) return;
  writeFileSync(path, text, "utf8");
  console.log(`wrote ${path.replace(`${repoRoot}\\`, "").replace(`${repoRoot}/`, "")}`);
}

main().catch((e) => fail(e.stack ?? e.message));