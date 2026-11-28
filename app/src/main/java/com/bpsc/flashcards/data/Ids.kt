package com.bpsc.flashcards.data

import java.security.MessageDigest

/**
 * Content-derived question identity. Mirrors scripts/sync-questions/src/ids.mjs
 * byte for byte (same normalization, same sha256 inputs) so the app, the sync
 * script and Firestore all agree on an id. Any change here invalidates every
 * stored progress key — do not "improve" the normalization.
 */
fun normalizeText(text: String): String =
    text.trim().lowercase().replace(Regex("\\s+"), " ")

/** Permanent question id: deck-scoped so the same text in two decks stays two cards. */
fun questionId(deckId: Int, q: String): String =
    sha256Hex("$deckId\n${normalizeText(q)}")

/** Hash of everything a reader sees, including placement; drives sync change detection. */
fun contentHash(
    q: String,
    a: String,
    qUr: String?,
    aUr: String?,
    deckId: Int,
    n: Int,
): String = sha256Hex(
    listOf(
        normalizeText(q),
        normalizeText(a),
        normalizeText(qUr ?: ""),
        normalizeText(aUr ?: ""),
        deckId.toString(),
        n.toString(),
    ).joinToString("\n"),
)

private fun sha256Hex(input: String): String =
    MessageDigest.getInstance("SHA-256")
        .digest(input.toByteArray(Charsets.UTF_8))
        .joinToString("") { byte -> "%02x".format(byte) }