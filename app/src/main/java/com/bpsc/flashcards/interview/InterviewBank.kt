package com.bpsc.flashcards.interview

import com.bpsc.flashcards.data.DeckMeta
import com.bpsc.flashcards.data.StoredQuestion
import org.json.JSONArray
import org.json.JSONObject

/**
 * Bridges the app's local question bank (bundled seed, Firestore-synced) to the
 * interview picker. Zero reads: it runs on the local snapshot the UI already
 * has, so an interview works fully offline apart from the Live API itself.
 */
object InterviewBank {

    /**
     * Deck tag mapping. The five canonical subjects keep their quotas; personal
     * panel questions mix in; Pakistan/Balochistan affairs count as GK.
     * "MOST ASKED" is excluded: it is a ranked *duplicate* of questions that
     * already live in their source decks, and including it would let the same
     * question appear twice in one interview.
     */
    fun deckTag(raw: String): DeckTag? = when (raw.trim().uppercase()) {
        "IT" -> DeckTag.IT
        "TEACHING" -> DeckTag.TEACHING
        "ISLAMIYAT" -> DeckTag.ISLAMIYAT
        "GK", "PAKISTAN", "BALOCHISTAN" -> DeckTag.GK
        "MIXED", "INTERVIEW" -> DeckTag.MIXED
        else -> null
    }

    fun toPoolDecks(
        decks: List<DeckMeta>,
        questions: List<StoredQuestion>,
    ): List<PoolDeck> {
        val byDeck = questions.groupBy { it.deckId }
        return decks.mapNotNull { meta ->
            val tag = deckTag(meta.tag) ?: return@mapNotNull null
            val cards = byDeck[meta.id] ?: return@mapNotNull null
            if (cards.isEmpty()) return@mapNotNull null
            PoolDeck(
                id = meta.id,
                title = meta.title,
                titleUr = meta.titleUr,
                tag = tag,
                questions = cards.map {
                    PoolQuestion(
                        n = it.n,
                        q = it.q,
                        a = it.a,
                        qUr = it.qUr,
                        aUr = it.aUr,
                    )
                },
            )
        }
    }

    /** Parses assets/repeated_questions.json (ranked, bilingual) into picker weights. */
    fun parseRepeated(json: String): List<RepeatedEntry> {
        val arr = JSONObject(json).getJSONArray("questions")
        return (0 until arr.length()).map { i ->
            val e = arr.getJSONObject(i)
            val variants = e.optJSONArray("variants") ?: JSONArray()
            RepeatedEntry(
                rank = e.optInt("rank", i + 1),
                question = e.getString("question"),
                timesAsked = e.optInt("times_asked"),
                variants = (0 until variants.length()).map { variants.getString(it) },
            )
        }
    }
}