package com.bpsc.flashcards.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Seeds from the real bundled assets. Unit tests run with the module directory
 * as the working directory, so the asset paths resolve relative to it.
 */
class SeedSnapshotTest {

    private fun asset(name: String): File = File("src/main/assets/$name")

    @Test
    fun `bundled questions json seeds the whole bank`() {
        val snapshot = parseSeedSnapshot(asset("questions.json").readText(), null)
        assertEquals(8, snapshot.decks.size)
        assertEquals(1164, snapshot.questions.size)
        assertTrue(snapshot.decks.all { it.title.isNotBlank() })
    }

    @Test
    fun `every seeded id re-derives from its content`() {
        val snapshot = parseSeedSnapshot(asset("questions.json").readText(), null)
        for (q in snapshot.questions) {
            assertEquals(questionId(q.deckId, q.q), q.id)
        }
    }

    @Test
    fun `ids are unique and the legacy d-deck-n progress keys map one-to-one`() {
        val snapshot = parseSeedSnapshot(asset("questions.json").readText(), null)
        val legacyKeys = snapshot.questions.map { "d${it.deckId}-n${it.n}" }
        assertEquals(snapshot.questions.size, snapshot.questions.map { it.id }.toSet().size)
        assertEquals(snapshot.questions.size, legacyKeys.toSet().size)
        // One legacy key per question gives the migration a total function.
        assertEquals(snapshot.questions.size, legacyKeys.zip(snapshot.questions.map { it.id }).toSet().size)
    }

    @Test
    fun `seed meta version and watermark are picked up`() {
        val meta = asset("seed-meta.json")
        assertTrue("seed-meta.json is bundled", meta.exists())
        val snapshot = parseSeedSnapshot(
            asset("questions.json").readText(),
            meta.readText(),
        )
        assertNotNull(snapshot.version)
        assertTrue(snapshot.version!! >= 1)
        assertTrue("watermark parsed from ISO-8601", snapshot.lastSync > 0)
        assertEquals(1164, snapshot.totalQuestions)
    }

    @Test
    fun `missing seed meta means never synced`() {
        val snapshot = parseSeedSnapshot(asset("questions.json").readText(), null)
        assertTrue(snapshot.version == null)
        assertEquals(0L, snapshot.lastSync)
        assertEquals(0L, snapshot.questions.first().updatedAt)
    }

    @Test
    fun `urdu fields survive seeding`() {
        val snapshot = parseSeedSnapshot(asset("questions.json").readText(), null)
        // The bank ships bilingual: 840 of 1164 cards carry both Urdu fields.
        val withUrdu = snapshot.questions.count { it.qUr != null && it.aUr != null }
        assertTrue("expected >= 700 bilingual cards, found $withUrdu", withUrdu >= 700)
    }
}