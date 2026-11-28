// Loads the bundled questions.json into the flat shape the sync script works with.
// Tolerates missing "id" (recomputed — see ids.mjs) and missing Urdu fields.

import { readFileSync } from "node:fs";
import { contentHash, questionId } from "./ids.mjs";

/**
 * @returns {{ decks: DeckMeta[], questions: QuestionRow[] }}
 * DeckMeta  = { id, title, desc, tag, titleUr, descUr, tagUr }
 * QuestionRow = { id, deckId, n, q, a, qUr, aUr, contentHash }
 */
export function loadQuestions(file) {
  let raw;
  try {
    raw = readFileSync(file, "utf8");
  } catch (e) {
    throw new Error(`cannot read questions file ${file}: ${e.message}`);
  }
  let doc;
  try {
    doc = JSON.parse(raw);
  } catch (e) {
    throw new Error(`questions file is not valid JSON: ${e.message}`);
  }
  if (!Array.isArray(doc?.decks)) throw new Error("questions file has no decks array");

  const decks = [];
  const questions = [];
  for (const d of doc.decks) {
    const id = Number(d.id);
    if (!Number.isInteger(id)) throw new Error(`deck with invalid id: ${JSON.stringify(d.id)}`);
    decks.push({
      id,
      title: req(d.title, `deck ${id} title`),
      desc: req(d.desc, `deck ${id} desc`),
      tag: req(d.tag, `deck ${id} tag`),
      titleUr: opt(d.titleUr),
      descUr: opt(d.descUr),
      tagUr: opt(d.tagUr),
    });
    if (!Array.isArray(d.questions)) throw new Error(`deck ${id} has no questions array`);
    for (const q of d.questions) {
      const row = {
        id: typeof q.id === "string" && q.id ? q.id : questionId(id, q.q),
        deckId: id,
        n: Number(q.n),
        q: req(q.q, `deck ${id} question n=${q.n} q`),
        a: req(q.a, `deck ${id} question n=${q.n} a`),
        qUr: opt(q.q_ur),
        aUr: opt(q.a_ur),
      };
      row.contentHash = contentHash({
        q: row.q,
        a: row.a,
        q_ur: row.qUr,
        a_ur: row.aUr,
        deckId: row.deckId,
        n: row.n,
      });
      questions.push(row);
    }
  }
  return { decks, questions };
}

function req(value, what) {
  if (typeof value !== "string" || !value) throw new Error(`missing ${what}`);
  return value;
}

function opt(value) {
  return typeof value === "string" && value.length > 0 ? value : null;
}