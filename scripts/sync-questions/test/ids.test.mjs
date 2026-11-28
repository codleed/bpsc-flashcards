import { test } from "node:test";
import assert from "node:assert/strict";
import { normalize, questionId, contentHash } from "../src/ids.mjs";

test("normalize: trim, lowercase, collapse whitespace", () => {
  assert.equal(normalize("  What is   RAM? "), "what is ram?");
  assert.equal(normalize("MiXeD\t\tCase \n Text"), "mixed case text");
});

test("questionId: canonical vectors", () => {
  assert.equal(
    questionId(5, "  What is   RAM? "),
    "0e3a9a0707c93c315b07e04536de6109a95630bbc2cc40b1e3f040d91297d550",
  );
  assert.equal(
    questionId(5, "what is RAM"),
    "836926699e66e5a62c6e522bdcc507a76faa5c36c3dcec22921861ec67d1c12c",
  );
  assert.equal(
    questionId(3, "what is RAM"),
    "933ee31c58e0a8ec28d408d830b53213c8d8dfa3e9b8c8d98954f2b0fb8b1220",
  );
});

test("questionId: stable under whitespace/case edits of the question, deck-scoped", () => {
  const base = questionId(5, "What is an operating system?");
  assert.equal(base, questionId(5, "what  is   an operating system?"));
  assert.notEqual(base, questionId(3, "What is an operating system?"));
});

test("contentHash: canonical vector", () => {
  assert.equal(
    contentHash({
      q: "What are the Arkan of Islam?",
      a: "Five: Shahadah, Salah, Zakah, Sawm (fasting), Hajj.",
      q_ur: "ارکانِ اسلام کیا ہیں؟",
      a_ur: "پانچ: شہادت (کلمہ)، نماز، زکوٰۃ، روزہ، حج۔",
      deckId: 1,
      n: 1,
    }),
    "46a7a0e6e495fb3d6475931c8a46a6a928d5fd7f803b5e6b29c9a4664867d627",
  );
});

test("contentHash: changes when any content field changes, not when unrelated", () => {
  const base = {
    q: "What is RAM?",
    a: "Random Access Memory.",
    q_ur: "ریم کیا ہے؟",
    a_ur: "رینڈم ایکسس میموری۔",
    deckId: 5,
    n: 10,
  };
  const h = contentHash(base);
  assert.notEqual(h, contentHash({ ...base, a: "Volatile working memory." }));
  assert.notEqual(h, contentHash({ ...base, q_ur: "ریم (RAM) کیا ہے؟" }));
  assert.notEqual(h, contentHash({ ...base, a_ur: null }));
  assert.notEqual(h, contentHash({ ...base, n: 11 }));
  assert.notEqual(h, contentHash({ ...base, deckId: 6 }));
  assert.equal(h, contentHash({ ...base, q: "  what is ram? " }));
});