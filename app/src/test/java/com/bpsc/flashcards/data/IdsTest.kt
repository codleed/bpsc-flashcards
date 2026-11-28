package com.bpsc.flashcards.data

import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The app derives the same ids and hashes as scripts/sync-questions/src/ids.mjs.
 * The canonical vectors live in src/test/resources/hash-vectors.json, generated
 * by that Node implementation from the real questions.json — so the two sides
 * are checked against the same bytes (hand-copying the Urdu would risk
 * normalization drift).
 */
class IdsTest {

    private val vectors: List<JSONObject> =
        JSONObject(File("src/test/resources/hash-vectors.json").readText())
            .getJSONArray("vectors")
            .let { arr -> (0 until arr.length()).map { arr.getJSONObject(it) } }

    @Test
    fun `normalize trims lowercases and collapses whitespace`() {
        assertEquals("what is ram?", normalizeText("  What is   RAM? "))
        assertEquals("mixed case text", normalizeText("MiXeD\t\tCase \n Text"))
    }

    @Test
    fun `question id canonical vectors`() {
        assertEquals(
            "0e3a9a0707c93c315b07e04536de6109a95630bbc2cc40b1e3f040d91297d550",
            questionId(5, "  What is   RAM? "),
        )
        assertEquals(
            "836926699e66e5a62c6e522bdcc507a76faa5c36c3dcec22921861ec67d1c12c",
            questionId(5, "what is RAM"),
        )
        assertEquals(
            "933ee31c58e0a8ec28d408d830b53213c8d8dfa3e9b8c8d98954f2b0fb8b1220",
            questionId(3, "what is RAM"),
        )
    }

    @Test
    fun `all generated vectors match the node implementation`() {
        for (v in vectors) {
            val desc = v.getString("description")
            val qUr = if (v.isNull("q_ur")) null else v.getString("q_ur")
            val aUr = if (v.isNull("a_ur")) null else v.getString("a_ur")
            assertEquals(
                "id of $desc",
                v.getString("expectedId"),
                questionId(v.getInt("deckId"), v.getString("q")),
            )
            assertEquals(
                "contentHash of $desc",
                v.getString("expectedContentHash"),
                contentHash(v.getString("q"), v.getString("a"), qUr, aUr, v.getInt("deckId"), v.getInt("n")),
            )
        }
    }

    @Test
    fun `ids are deck scoped and stable across whitespace edits`() {
        assertEquals(
            questionId(5, "What is an operating system?"),
            questionId(5, "what  is   an operating system?"),
        )
        assert(questionId(5, "What is an operating system?") != questionId(3, "What is an operating system?"))
    }

    @Test
    fun `content hash reacts to content and placement only`() {
        fun hash(n: Int = 10, deckId: Int = 5, aUr: String? = null, qUr: String? = "ریم کیا ہے؟", a: String = "Random Access Memory.", q: String = "What is RAM?") =
            contentHash(q, a, qUr, aUr, deckId, n)

        assertEquals(hash(), hash())
        assertNotEquals(hash(), hash(a = "Volatile, fast memory."))
        assertNotEquals(hash(), hash(n = 11))
        assertNotEquals(hash(), hash(deckId = 6))
        // Whitespace/case edits of the question do not change the hash.
        assertEquals(hash(), hash(q = "  what is ram? "))
    }

    private fun assertNotEquals(a: Any?, b: Any?) = assert(a != b) { "$a should not equal $b" }
}