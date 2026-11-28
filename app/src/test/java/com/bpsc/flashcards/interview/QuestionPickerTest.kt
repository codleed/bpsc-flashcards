package com.bpsc.flashcards.interview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mirrors the prototype's questionPicker.test.ts on the real asset shape. */
class QuestionPickerTest {

    private fun deck(id: Int, tag: DeckTag, vararg questions: Triple<Int, String, String>) = PoolDeck(
        id = id,
        title = "Deck $id",
        titleUr = null,
        tag = tag,
        questions = questions.map { (n, q, a) ->
            PoolQuestion(n = n, q = q, a = a, qUr = null, aUr = null)
        },
    )

    private val decks = listOf(
        deck(1, DeckTag.IT,
            Triple(1, "What is RAM?", "Random Access Memory."),
            Triple(2, "What is an operating system?", "System software."),
            Triple(3, "What are the current trends in processor manufacturing today?", "stale."),
            Triple(4, "What is a compiler?", "Translates source to machine code."),
            Triple(5, "What is a database?", "Organized data store."),
        ),
        deck(2, DeckTag.ISLAMIYAT,
            Triple(1, "What are the Arkan of Islam?", "Five."),
            Triple(2, "Who is the current Chief Minister of Balochistan in 2026?", "stale."),
            Triple(3, "When was the Objectives Resolution passed?", "1949."),
        ),
        deck(3, DeckTag.GK,
            Triple(1, "Capital of Pakistan?", "Islamabad."),
            Triple(2, "Longest river of Pakistan?", "Indus."),
        ),
        deck(4, DeckTag.TEACHING,
            Triple(1, "What is a flipped classroom?", "Inverted instruction."),
            Triple(2, "What is formative assessment?", "Assessment during learning."),
        ),
        deck(5, DeckTag.MIXED,
            Triple(1, "Tell me about your hobbies.", "…"),
            Triple(2, "Why do you want to teach?", "To serve."),
        ),
    )

    @Test
    fun `time sensitive questions are excluded, historical ones kept`() {
        assertTrue(QuestionPicker.isTimeSensitive("What are the current trends in processor manufacturing today?"))
        assertTrue(QuestionPicker.isTimeSensitive("Who is the current Chief Minister of Balochistan in 2026?"))
        assertTrue(QuestionPicker.isTimeSensitive("What is the latest version of Windows?"))
        assertFalse(QuestionPicker.isTimeSensitive("When was the Objectives Resolution passed?"))
        assertFalse(QuestionPicker.isTimeSensitive("What is the difference between RAM and ROM?"))
    }

    @Test
    fun `repeated weights match by exact text and variants, case-insensitive`() {
        val repeated = listOf(
            RepeatedEntry(rank = 1, question = "WHAT IS RAM?", timesAsked = 5, variants = emptyList()),
            RepeatedEntry(rank = 2, question = " unseen ", timesAsked = 9, variants = listOf("Capital of Pakistan?")),
            RepeatedEntry(rank = 3, question = "What is RAM?", timesAsked = 3, variants = emptyList()),
        )
        val map = QuestionPicker.buildRepeatedWeightMap(decks, repeated)
        assertEquals(5, map["1-1"]) // max wins over the duplicate weaker entry
        assertEquals(9, map["3-1"]) // matched through the variant
    }

    @Test
    fun `pool skips time sensitive questions and weights by times asked`() {
        val repeated = listOf(RepeatedEntry(1, "What is RAM?", 4, emptyList()))
        val pool = QuestionPicker.buildQuestionPool(decks, repeated)
        assertTrue(pool.none { it.q.contains("current trends") })
        assertTrue(pool.none { it.q.contains("current Chief Minister") })
        assertEquals(12, pool.size)
        val ram = pool.first { it.id == "1-1" }
        assertEquals(4, ram.timesAsked)
        assertEquals(9, ram.weight) // 1 + 2 * 4
        val other = pool.first { it.id == "1-2" }
        assertEquals(1, other.weight)
    }

    @Test
    fun `tag quotas sum to the middle count and lead with IT`() {
        val quotas = QuestionPicker.computeTagQuotas(9)
        assertEquals(9, quotas.values.sum())
        assertEquals(4, quotas[DeckTag.IT]) // 0.4 * 9
        assertEquals(1, quotas[DeckTag.MIXED])
    }

    @Test
    fun `interview script has the scripted ends, quota mix, and unique questions`() {
        val picked = QuestionPicker.pickInterviewQuestions(decks, emptyList(), DurationMinutes.FIVE, rng = { 0.5 })
        assertEquals(7, picked.size)
        assertTrue(picked.first().isOpening)
        assertTrue(picked.last().isClosing)
        assertEquals(picked.size, picked.map { it.id }.toSet().size)
        val middle = picked.drop(1).dropLast(1)
        assertTrue(middle.any { it.tag == DeckTag.IT })
        // basics first: card numbers non-decreasing within the middle
        assertEquals(middle.sortedBy { it.n }.map { it.n }, middle.map { it.n })
    }

    @Test
    fun `selection is deterministic for a seeded rng`() {
        var seed = 42.0
        val rng = { seed = (seed * 48271.0) % 2147483647.0 / 2147483647.0; seed }
        val a = QuestionPicker.pickInterviewQuestions(decks, emptyList(), DurationMinutes.SEVEN, rng = rng)
        seed = 42.0
        val b = QuestionPicker.pickInterviewQuestions(decks, emptyList(), DurationMinutes.SEVEN, rng = rng)
        assertEquals(a.map { it.id }, b.map { it.id })
    }

    @Test
    fun `duration drives the question count`() {
        assertEquals(7, QuestionPicker.pickInterviewQuestions(decks, emptyList(), DurationMinutes.FIVE, rng = { 0.5 }).size)
        assertEquals(9, QuestionPicker.pickInterviewQuestions(decks, emptyList(), DurationMinutes.SEVEN, rng = { 0.5 }).size)
        assertEquals(12, QuestionPicker.pickInterviewQuestions(decks, emptyList(), DurationMinutes.TEN, rng = { 0.5 }).size)
    }

    @Test
    fun `weak retry includes the questions you scored worst on`() {
        // Weak questions are prioritized for inclusion; the script itself is
        // then ordered basics-first (same as the prototype).
        val weak = listOf("3-1", "5-1")
        val picked = QuestionPicker.pickWeakRetryQuestions(decks, emptyList(), weak, DurationMinutes.FIVE, rng = { 0.5 })
        assertEquals(7, picked.size)
        val middle = picked.drop(1).dropLast(1).map { it.id }
        assertTrue(middle.containsAll(weak))
        assertTrue(picked.first().isOpening)
        assertTrue(picked.last().isClosing)
    }
}