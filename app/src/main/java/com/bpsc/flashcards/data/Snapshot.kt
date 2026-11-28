package com.bpsc.flashcards.data

/**
 * The local database. One JSON file (filesDir/questions-db.json) holds the whole
 * bank: deck metadata plus every live question. Seeded from the bundled
 * questions.json asset (+ seed-meta.json, which carries the seed's version and
 * updatedAt watermark), then kept current by delta sync from Firestore — so the
 * UI never reads Firestore and the app works fully offline.
 */
data class DeckMeta(
    val id: Int,
    val title: String,
    val desc: String,
    val tag: String,
    val titleUr: String?,
    val descUr: String?,
    val tagUr: String?,
)

data class StoredQuestion(
    val id: String,
    val deckId: Int,
    val n: Int,
    val q: String,
    val a: String,
    val qUr: String?,
    val aUr: String?,
    /** Server timestamp of the version we hold; 0 for bundled/imported cards. */
    val updatedAt: Long,
)

data class Snapshot(
    /** meta/content version this snapshot matches; null = never delta-synced. */
    val version: Int?,
    /** Watermark for the next delta query: only docs newer than this come down. */
    val lastSync: Long,
    val decks: List<DeckMeta>,
    val questions: List<StoredQuestion>,
) {
    val totalQuestions: Int get() = questions.size
}

/** A question document as it arrives in a delta query (see firestore.rules). */
data class DeltaDoc(
    val id: String,
    val deckId: Int,
    val n: Int,
    val q: String,
    val a: String,
    val qUr: String?,
    val aUr: String?,
    val deleted: Boolean,
    val updatedAt: Long,
)

/**
 * Applies a delta (upserts + soft deletes) to the snapshot. Pure and total:
 * soft deletes drop the card locally, upserts replace by id or append, and the
 * new watermark/version come from meta/content. Idempotent: applying the same
 * delta twice yields the same snapshot.
 */
fun applyDelta(
    snapshot: Snapshot,
    newVersion: Int,
    docs: List<DeltaDoc>,
    syncedAt: Long,
): Snapshot {
    val byId = LinkedHashMap<String, StoredQuestion>()
    for (q in snapshot.questions) byId[q.id] = q
    for (d in docs) {
        if (d.deleted) {
            byId.remove(d.id)
        } else {
            byId[d.id] = StoredQuestion(
                id = d.id,
                deckId = d.deckId,
                n = d.n,
                q = d.q,
                a = d.a,
                qUr = d.qUr,
                aUr = d.aUr,
                updatedAt = d.updatedAt,
            )
        }
    }
    return snapshot.copy(
        version = newVersion,
        lastSync = syncedAt,
        questions = byId.values.sortedWith(compareBy({ it.deckId }, { it.n })),
    )
}