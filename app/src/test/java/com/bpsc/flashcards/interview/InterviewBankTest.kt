package com.bpsc.flashcards.interview

import com.bpsc.flashcards.data.parseSeedSnapshot
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Exercises the adapter over the real bundled bank — the same data the app uses. */
class InterviewBankTest {

    private val snapshot = parseSeedSnapshot(
        File("src/main/assets/questions.json").readText(),
        null,
    )
    private val repeatedJson = File("src/main/assets/repeated_questions.json").readText()

    @Test
    fun `deck tags map, MOST ASKED is excluded as duplicates`() {
        assertEquals(DeckTag.IT, InterviewBank.deckTag("IT"))
        assertEquals(DeckTag.TEACHING, InterviewBank.deckTag("TEACHING"))
        assertEquals(DeckTag.ISLAMIYAT, InterviewBank.deckTag("ISLAMIYAT"))
        assertEquals(DeckTag.GK, InterviewBank.deckTag("GK"))
        assertEquals(DeckTag.GK, InterviewBank.deckTag("PAKISTAN"))
        assertEquals(DeckTag.GK, InterviewBank.deckTag("BALOCHISTAN"))
        assertEquals(DeckTag.MIXED, InterviewBank.deckTag("INTERVIEW"))
        assertEquals(null, InterviewBank.deckTag("MOST ASKED"))
        assertEquals(null, InterviewBank.deckTag("SOMETHING NEW"))
    }

    @Test
    fun `the whole bank becomes pool decks, minus the duplicate ranking deck`() {
        val pool = InterviewBank.toPoolDecks(snapshot.decks, snapshot.questions)
        assertEquals(7, pool.size) // 8 decks minus MOST ASKED
        val poolQuestions = pool.sumOf { it.questions.size }
        assertEquals(1164 - 51, poolQuestions)
        assertTrue(pool.none { it.title.contains("Most Repeated") })
        val withUrdu = pool.sumOf { d -> d.questions.count { it.qUr != null && it.aUr != null } }
        assertTrue("bilingual bank reaches the pool", withUrdu >= 790)
    }

    @Test
    fun `repeated entries parse with variants and weights`() {
        val repeated = InterviewBank.parseRepeated(repeatedJson)
        assertEquals(125, repeated.size)
        assertTrue(repeated.all { it.question.isNotBlank() })
        assertTrue(repeated.any { it.variants.isNotEmpty() })
        assertEquals(1, repeated.first().rank)
        val top = repeated.maxBy { it.timesAsked }
        assertTrue(top.timesAsked >= 5)
    }

    @Test
    fun `a full interview script comes out of the real bank, weighted`() {
        val repeated = InterviewBank.parseRepeated(repeatedJson)
        val pool = InterviewBank.toPoolDecks(snapshot.decks, snapshot.questions)
        val picked = QuestionPicker.pickInterviewQuestions(pool, repeated, DurationMinutes.TEN, rng = { 0.42 })
        assertEquals(12, picked.size)
        assertTrue(picked.first().isOpening)
        assertTrue(picked.last().isClosing)
        val middle = picked.drop(1).dropLast(1)
        assertEquals(10, middle.size)
        assertEquals(middle.size, middle.map { it.id }.toSet().size)
        // Panel-realistic mix: IT leads, teaching and islamiyat present.
        assertTrue(middle.count { it.tag == DeckTag.IT } >= 3)
        assertTrue(middle.any { it.tag == DeckTag.TEACHING })
        assertTrue(middle.any { it.tag == DeckTag.ISLAMIYAT })
        // Repeated weighting means at least one often-asked question tends to appear;
        // assert the mechanism, not the luck: weights exist in the pool.
        val weighted = QuestionPicker.buildQuestionPool(pool, repeated).filter { it.timesAsked > 0 }
        assertTrue(weighted.size >= 50)
    }

    @Test
    fun `urdu reference answers ride along for bilingual panels`() {
        val pool = InterviewBank.toPoolDecks(snapshot.decks, snapshot.questions)
        val arkan = pool.flatMap { it.questions }
            .first { it.qUr != null && it.q.contains("Arkan-e-Islam") }
        assertNotNull(arkan.qUr)
        assertNotNull(arkan.aUr)
        assertFalse(arkan.aUr.isNullOrBlank())
    }
}