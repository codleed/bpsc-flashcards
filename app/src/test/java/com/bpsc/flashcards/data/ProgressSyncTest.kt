package com.bpsc.flashcards.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressSyncTest {

    private val local = UserProgress(
        mastered = setOf("a", "b"),
        again = setOf("x"),
        lang = "en",
        theme = "dark",
        updatedAt = 100,
    )

    @Test
    fun `no remote copy keeps local progress`() {
        assertEquals(local, mergeProgress(local, null))
    }

    @Test
    fun `mastered and again ids union - nothing mastered is ever lost`() {
        val remote = UserProgress(mastered = setOf("b", "c"), again = setOf("y"), updatedAt = 200)
        val merged = mergeProgress(local, remote)
        assertEquals(setOf("a", "b", "c"), merged.mastered)
        assertEquals(setOf("x", "y"), merged.again)
        assertEquals(200L, merged.updatedAt)
    }

    @Test
    fun `scalars take the copy with the later updatedAt`() {
        val newerRemote = UserProgress(lang = "ur", theme = "light", updatedAt = 200)
        assertEquals("ur", mergeProgress(local, newerRemote).lang)
        assertEquals("light", mergeProgress(local, newerRemote).theme)

        val olderRemote = UserProgress(lang = "ur", theme = "light", updatedAt = 50)
        assertEquals("en", mergeProgress(local, olderRemote).lang)
        assertEquals("dark", mergeProgress(local, olderRemote).theme)
    }

    @Test
    fun `remote scalars that are null fall back to local`() {
        val remote = UserProgress(lang = null, theme = null, updatedAt = 200)
        val merged = mergeProgress(local, remote)
        assertEquals("en", merged.lang)
        assertEquals("dark", merged.theme)
    }

    @Test
    fun `a never-synced local copy adopts the remote scalars`() {
        val fresh = UserProgress(mastered = setOf("a"), updatedAt = 0)
        val remote = UserProgress(mastered = setOf("b"), lang = "ur", updatedAt = 500)
        val merged = mergeProgress(fresh, remote)
        assertEquals(setOf("a", "b"), merged.mastered)
        assertEquals("ur", merged.lang)
    }

    @Test
    fun `merging is idempotent for the same pair`() {
        val remote = UserProgress(mastered = setOf("c"), updatedAt = 200)
        val once = mergeProgress(local, remote)
        assertEquals(once, mergeProgress(once, remote.copy(updatedAt = 200)))
    }
}