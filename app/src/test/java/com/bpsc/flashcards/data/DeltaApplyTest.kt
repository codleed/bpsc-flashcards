package com.bpsc.flashcards.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DeltaApplyTest {

    private fun q(id: String, deckId: Int = 1, n: Int = 1, q: String = "Q-$id", updatedAt: Long = 100) =
        StoredQuestion(id, deckId, n, q, "A-$id", null, null, updatedAt)

    private fun snapshot(
        version: Int? = null,
        lastSync: Long = 0L,
        decks: List<DeckMeta> = listOf(meta(1)),
        questions: List<StoredQuestion> = listOf(q("a"), q("b")),
    ) = Snapshot(version, lastSync, decks, questions)

    private fun meta(id: Int) = DeckMeta(id, "Deck $id", "d$id", "T", null, null, null)

    private fun doc(
        id: String,
        deckId: Int = 1,
        n: Int = 1,
        q: String = "Q-$id",
        deleted: Boolean = false,
        updatedAt: Long = 500,
    ) = DeltaDoc(id, deckId, n, q, "A-$id", null, null, deleted, updatedAt)

    @Test
    fun `upsert appends new cards and updates the version and watermark`() {
        val next = applyDelta(snapshot(), 3, listOf(doc("c")), 500)
        assertEquals(3, next.version)
        assertEquals(500L, next.lastSync)
        assertEquals(3, next.questions.size)
    }

    @Test
    fun `upsert replaces the card with the same id in place`() {
        val next = applyDelta(snapshot(), 2, listOf(doc("a", q = "edited")), 500)
        val replaced = next.questions.first { it.id == "a" }
        assertEquals("edited", replaced.q)
        assertEquals(2, next.questions.size)
    }

    @Test
    fun `soft delete removes the card from the local database`() {
        val next = applyDelta(snapshot(), 4, listOf(doc("b", deleted = true)), 500)
        assertEquals(listOf("a"), next.questions.map { it.id })
    }

    @Test
    fun `a tombstone for an unknown id is harmless`() {
        val next = applyDelta(snapshot(), 5, listOf(doc("ghost", deleted = true)), 500)
        assertEquals(2, next.questions.size)
        assertEquals(5, next.version)
    }

    @Test
    fun `applying the same delta twice is idempotent`() {
        val once = applyDelta(snapshot(), 6, listOf(doc("c"), doc("a", q = "edited"), doc("b", deleted = true)), 500)
        val twice = applyDelta(once, 6, listOf(doc("c"), doc("a", q = "edited"), doc("b", deleted = true)), 500)
        assertEquals(once, twice)
    }

    @Test
    fun `questions stay ordered by deck then n`() {
        val next = applyDelta(
            snapshot(questions = listOf(q("z1", deckId = 2, n = 1), q("z2", deckId = 1, n = 9))),
            7,
            listOf(doc("mid", deckId = 1, n = 5)),
            700,
        )
        // deck 1 first, in n order (5 before 9), then deck 2.
        assertEquals(listOf("mid", "z2", "z1"), next.questions.map { it.id })
    }

    @Test
    fun `first sync stamps a version where there was none`() {
        val next = applyDelta(snapshot(version = null), 1, listOf(doc("c")), 500)
        assertEquals(1, next.version)
    }
}