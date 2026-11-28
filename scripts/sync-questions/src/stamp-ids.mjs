// Writes the permanent content-derived id into every question of questions.json,
// as a minimal textual diff: each id lands on its own line right after "n", and
// nothing else in the file changes. Idempotent — running it again verifies the
// existing ids and rewrites nothing. The sync script tolerates missing ids on
// its own; this keeps the file readable and the app's one-time progress-key
// migration honest.
//
//   node scripts/sync-questions/src/stamp-ids.mjs [path/to/questions.json]

import { readFileSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { questionId } from "./ids.mjs";

const here = dirname(fileURLToPath(import.meta.url));
const file =
  process.argv[2] ?? join(here, "..", "..", "..", "app", "src", "main", "assets", "questions.json");

function fail(message) {
  console.error(`stamp-ids FAILED: ${message}`);
  process.exit(1);
}

const text = readFileSync(file, "utf8");
const eol = text.includes("\r\n") ? "\r\n" : "\n";
const lines = text.split(/\r?\n/);

// questions.json is 1-space-per-depth: deck ids at indent 3, question n/id/q at 5.
const DECK_ID = /^ {3}"id": (\d+),$/;
const Q_N = /^( {5})"n": (\d+),$/;
const Q_ID = /^ {5}"id": "([0-9a-f]{64})",$/;
const Q_Q = /^ {5}"q": "(.*)",$/;

let deckId = null;
const out = [];
let stamped = 0;

for (let i = 0; i < lines.length; i++) {
  const line = lines[i];
  const deck = DECK_ID.exec(line);
  if (deck) deckId = Number(deck[1]);
  out.push(line);

  const nLine = Q_N.exec(line);
  if (!nLine) continue;
  if (deckId === null) fail(`question before any deck id (line ${i + 1})`);

  const next = lines[i + 1] ?? "";
  const qLine = Q_Q.exec(next);
  if (qLine) {
    // No id yet — insert the computed one immediately after "n".
    const id = questionId(deckId, JSON.parse(`"${qLine[1]}"`));
    out.push(`${nLine[1]}"id": "${id}",`);
    stamped += 1;
  } else if (!Q_ID.test(next)) {
    fail(`line ${i + 1} ("n") is not followed by a question id or "q" line`);
  }
}

// Guard: when ids were inserted, dropping them again must reproduce the original.
if (stamped > 0) {
  const stripped = out.filter((l) => !Q_ID.test(l));
  if (stripped.join("\n") !== lines.join("\n")) fail("guard: original lines were modified");
}

// Guard: still parses and every id re-derives from its content.
const parsed = JSON.parse(out.join(eol));
let checked = 0;
for (const d of parsed.decks) {
  for (const q of d.questions) {
    const want = questionId(d.id, q.q);
    if (q.id !== want) fail(`parse check: deck ${d.id} n=${q.n} id ${q.id} != ${want}`);
    checked += 1;
  }
}

if (stamped === 0) {
  console.log(`stamp-ids: ${checked} questions already carry correct ids — nothing to do`);
} else {
  writeFileSync(file, out.join(eol), "utf8");
  console.log(`stamp-ids: wrote ${stamped} ids`);
}
console.log(`stamp-ids: verified ${checked} ids across ${parsed.decks.length} decks`);