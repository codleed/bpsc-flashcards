// Canonical content hashing for the FlashCards question bank.
// The Android app mirrors these exact functions (see data/Ids.kt) so both sides
// derive identical ids from identical text. Any change here is a breaking change
// for stored progress keys — do not "improve" the normalization.

import { createHash } from "node:crypto";

/** trim + lowercase + collapse inner whitespace to single spaces. */
export function normalize(text) {
  return String(text).trim().toLowerCase().replace(/\s+/g, " ");
}

/**
 * Permanent question id. Deck-scoped so the same question text legitimately
 * appearing in two decks (e.g. the "Most Repeated" deck repeats questions from
 * their source decks) gets two distinct ids. Editing q/a/ur text never changes
 * an id, because the id only depends on the question text itself.
 */
export function questionId(deckId, q) {
  return sha256hex(`${deckId}\n${normalize(q)}`);
}

/**
 * Hash of everything a reader sees, including placement (deck + index): changes
 * whenever any content field is edited OR a card moves within/between decks.
 * Drives change detection in the sync script; never part of the question id.
 */
export function contentHash({ q, a, q_ur, a_ur, deckId, n }) {
  return sha256hex(
    [
      normalize(q),
      normalize(a),
      normalize(q_ur ?? ""),
      normalize(a_ur ?? ""),
      String(deckId),
      String(n),
    ].join("\n"),
  );
}

function sha256hex(input) {
  return createHash("sha256").update(input, "utf8").digest("hex");
}