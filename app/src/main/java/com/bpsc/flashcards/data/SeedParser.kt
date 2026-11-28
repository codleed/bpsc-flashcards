package com.bpsc.flashcards.data

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Parses the bundled/hosted questions.json (plus the optional seed-meta.json the
 * sync script regenerates) into a [Snapshot]. Ids are recomputed from content,
 * never read from the file, so the local database always agrees with Firestore
 * even if the JSON was hand-edited.
 *
 * `seedMetaJson` carries the version + updatedAt watermark the sync script last
 * wrote. A fresh install therefore starts its delta query at the seed's
 * watermark: zero content reads when the bundle is already current.
 */
fun parseSeedSnapshot(questionsJson: String, seedMetaJson: String?): Snapshot {
    val doc = JSONObject(questionsJson)
    val decksOut = mutableListOf<DeckMeta>()
    val questionsOut = mutableListOf<StoredQuestion>()
    val decks = doc.getJSONArray("decks")
    for (i in 0 until decks.length()) {
        val d = decks.getJSONObject(i)
        val deckId = d.getInt("id")
        decksOut += DeckMeta(
            id = deckId,
            title = d.getString("title"),
            desc = d.getString("desc"),
            tag = d.getString("tag"),
            titleUr = d.optStringOrNull("titleUr"),
            descUr = d.optStringOrNull("descUr"),
            tagUr = d.optStringOrNull("tagUr"),
        )
        val qs = d.getJSONArray("questions")
        for (j in 0 until qs.length()) {
            val q = qs.getJSONObject(j)
            val text = q.getString("q")
            val answer = q.getString("a")
            val qUr = q.optStringOrNull("q_ur")
            val aUr = q.optStringOrNull("a_ur")
            questionsOut += StoredQuestion(
                id = questionId(deckId, text),
                deckId = deckId,
                n = q.getInt("n"),
                q = text,
                a = answer,
                qUr = qUr,
                aUr = aUr,
                updatedAt = 0L,
            )
        }
    }
    var version: Int? = null
    var lastSync = 0L
    if (!seedMetaJson.isNullOrBlank()) {
        val meta = JSONObject(seedMetaJson)
        version = meta.optInt("version", 0).takeIf { it > 0 }
        lastSync = parseIso(meta.optString("updatedAt"))
    }
    return Snapshot(
        version = version,
        lastSync = lastSync,
        decks = decksOut,
        questions = questionsOut.sortedWith(compareBy({ it.deckId }, { it.n })),
    )
}

private fun org.json.JSONObject.optStringOrNull(key: String): String? =
    if (isNull(key)) null else optString(key).ifBlank { null }

private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("UTC")
}

/** Seed-meta timestamps are UTC ISO-8601 ("2026-11-28T15:16:45.583Z"). */
fun parseIso(value: String?): Long {
    if (value.isNullOrBlank()) return 0L
    return try {
        isoFormat.parse(value)?.time ?: 0L
    } catch (_: Exception) {
        0L
    }
}