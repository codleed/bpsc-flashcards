package com.bpsc.flashcards.data

import android.content.Context
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** State of the content updater. Never blocks the UI; failures leave the cache in place. */
sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Syncing : SyncStatus
    /** Content checked against Firestore. `changed` = new or removed cards were applied. */
    data class Synced(val changed: Boolean, val total: Int) : SyncStatus
    /** Neither Firestore nor the legacy fetch produced fresh content. */
    data class Stale(val reason: String) : SyncStatus
}

/** Same states, in the shape the deck-list UI already renders. */
internal fun SyncStatus.toCardsStatus(): CardsStatus = when (this) {
    SyncStatus.Idle -> CardsStatus.Idle
    SyncStatus.Syncing -> CardsStatus.Loading
    is SyncStatus.Synced -> CardsStatus.Updated(changed, total)
    is SyncStatus.Stale -> CardsStatus.Stale(reason)
}

/**
 * Offline-first content store. The local JSON cache is the database the UI reads;
 * Firestore is only ever consulted to compute a delta. The legacy hosted
 * questions.json fetch remains the fallback updater when Firestore is
 * unavailable (offline, no google-services.json, project not synced yet).
 */
class QuestionsStore(context: Context) {

    private val appContext = context.applicationContext
    private val cacheFile = File(appContext.filesDir, "questions-db.json")

    private var snapshot: Snapshot = loadLocalSnapshot()

    private val _decks = MutableStateFlow(assembleDecks(snapshot))
    val decks: StateFlow<List<Deck>> = _decks.asStateFlow()

    private val _status = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    // ---------------------------------------------------------------- lookups

    fun deck(id: Int): Deck = _decks.value.first { it.id == id }

    /** The interview picker's view of the local bank (no reads, fully offline). */
    fun interviewPool(): List<com.bpsc.flashcards.interview.PoolDeck> =
        com.bpsc.flashcards.interview.InterviewBank.toPoolDecks(snapshot.decks, snapshot.questions)

    /** Panel frequency weights from the bundled repeated-questions asset. */
    fun interviewRepeated(): List<com.bpsc.flashcards.interview.RepeatedEntry> = runCatching {
        com.bpsc.flashcards.interview.InterviewBank.parseRepeated(
            appContext.assets.open("repeated_questions.json").bufferedReader().use { it.readText() },
        )
    }.getOrElse { emptyList() }

    /**
     * Legacy progress key ("d<deck>-n<n>") -> current card id, for the one-time
     * migration in [ProgressStore]. Built from the local bank, zero reads.
     */
    fun legacyProgressIds(): Map<String, String> =
        snapshot.questions.associate { "d${it.deckId}-n${it.n}" to it.id }

    // ---------------------------------------------------------------- loading

    private fun loadLocalSnapshot(): Snapshot {
        val cached = readCache()
        if (cached != null) return cached
        // First run on this device: seed from the bundled assets. A fresh install
        // therefore costs zero content reads.
        val questionsText = appContext.assets.open("questions.json")
            .bufferedReader().use { it.readText() }
        val seedMetaText = runCatching {
            appContext.assets.open("seed-meta.json").bufferedReader().use { it.readText() }
        }.getOrNull()
        val seeded = parseSeedSnapshot(questionsText, seedMetaText)
        writeCache(seeded)
        return seeded
    }

    private fun readCache(): Snapshot? {
        if (!cacheFile.exists()) return null
        return runCatching {
            val json = JSONObject(cacheFile.readText())
            val decks = json.getJSONArray("decks")
            val deckMetas = (0 until decks.length()).map { i ->
                val d = decks.getJSONObject(i)
                DeckMeta(
                    id = d.getInt("id"),
                    title = d.getString("title"),
                    desc = d.getString("desc"),
                    tag = d.getString("tag"),
                    titleUr = if (d.isNull("titleUr")) null else d.optString("titleUr").ifBlank { null },
                    descUr = if (d.isNull("descUr")) null else d.optString("descUr").ifBlank { null },
                    tagUr = if (d.isNull("tagUr")) null else d.optString("tagUr").ifBlank { null },
                )
            }
            val questions = json.getJSONArray("questions")
            val stored = (0 until questions.length()).map { i ->
                val q = questions.getJSONObject(i)
                StoredQuestion(
                    id = q.getString("id"),
                    deckId = q.getInt("deckId"),
                    n = q.getInt("n"),
                    q = q.getString("q"),
                    a = q.getString("a"),
                    qUr = if (q.isNull("qUr")) null else q.optString("qUr").ifBlank { null },
                    aUr = if (q.isNull("aUr")) null else q.optString("aUr").ifBlank { null },
                    updatedAt = q.optLong("updatedAt"),
                )
            }
            Snapshot(
                version = if (json.isNull("version")) null else json.optInt("version"),
                lastSync = json.optLong("lastSync"),
                decks = deckMetas,
                questions = stored,
            )
        }.getOrNull()
    }

    private fun writeCache(snapshot: Snapshot) {
        val json = JSONObject().apply {
            if (snapshot.version == null) put("version", JSONObject.NULL) else put("version", snapshot.version)
            put("lastSync", snapshot.lastSync)
            put(
                "decks",
                JSONArray().apply {
                    for (d in snapshot.decks) {
                        put(
                            JSONObject().apply {
                                put("id", d.id)
                                put("title", d.title)
                                put("desc", d.desc)
                                put("tag", d.tag)
                                putNullable("titleUr", d.titleUr)
                                putNullable("descUr", d.descUr)
                                putNullable("tagUr", d.tagUr)
                            },
                        )
                    }
                },
            )
            put(
                "questions",
                JSONArray().apply {
                    for (q in snapshot.questions) {
                        put(
                            JSONObject().apply {
                                put("id", q.id)
                                put("deckId", q.deckId)
                                put("n", q.n)
                                put("q", q.q)
                                put("a", q.a)
                                putNullable("qUr", q.qUr)
                                putNullable("aUr", q.aUr)
                                put("updatedAt", q.updatedAt)
                            },
                        )
                    }
                },
            )
        }
        val tmp = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
        tmp.writeText(json.toString())
        if (!tmp.renameTo(cacheFile)) {
            cacheFile.writeText(tmp.readText())
            tmp.delete()
        }
    }

    private fun JSONObject.putNullable(key: String, value: String?) {
        if (value == null) put(key, JSONObject.NULL) else put(key, value)
    }

    // ---------------------------------------------------------------- sync

    suspend fun sync() {
        if (_status.value is SyncStatus.Syncing) return
        _status.value = SyncStatus.Syncing
        val firestoreOk = runCatching { syncFromFirestore() }
        if (!firestoreOk.getOrElse { false }) {
            legacyFallback(firestoreOk.exceptionOrNull())
        }
    }

    /**
     * Reads meta/content (1 read). If the version matches the local snapshot,
     * stop. Otherwise pull everything with updatedAt > lastSync and apply it.
     */
    private suspend fun syncFromFirestore(): Boolean {
        if (!firebaseAvailable()) return false
        val db = FirebaseFirestore.getInstance()
        val metaSnap = runCatching {
            db.collection("meta").document("content").get().await()
        }.getOrElse { return false }
        if (!metaSnap.exists()) return false

        val remoteVersion = metaSnap.getLong("version")?.toInt() ?: return false
        val remoteUpdatedAt = metaSnap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
        @Suppress("UNCHECKED_CAST")
        val remoteDecks = (metaSnap.get("decks") as? List<Map<String, Any?>>)?.mapNotNull { m ->
            val id = (m["id"] as? Number)?.toInt() ?: return@mapNotNull null
            DeckMeta(
                id = id,
                title = m["title"] as? String ?: return@mapNotNull null,
                desc = m["desc"] as? String ?: "",
                tag = m["tag"] as? String ?: "",
                titleUr = m["titleUr"] as? String,
                descUr = m["descUr"] as? String,
                tagUr = m["tagUr"] as? String,
            )
        } ?: emptyList()

        val current = snapshot
        if (current.version == remoteVersion && current.decks == remoteDecks) {
            // Nothing new. Advance the watermark past the meta we just read.
            if (current.lastSync < remoteUpdatedAt) {
                snapshot = current.copy(lastSync = remoteUpdatedAt)
                writeCache(snapshot)
            }
            _status.value = SyncStatus.Synced(changed = false, total = totalCards())
            return true
        }

        // Deck metadata changed with no question change: apply it too.
        val decksChanged = current.decks != remoteDecks
        var working = if (decksChanged) current.copy(decks = remoteDecks) else current

        val docs = queryDelta(db, working.lastSync)
        working = applyDelta(working, remoteVersion, docs, remoteUpdatedAt)
        snapshot = working
        writeCache(working)
        _decks.value = assembleDecks(working)
        _status.value = SyncStatus.Synced(
            changed = docs.isNotEmpty() || decksChanged,
            total = totalCards(),
        )
        return true
    }

    /** Every doc newer than the watermark, paginated; docs are few unless the cache is cold. */
    private suspend fun queryDelta(db: FirebaseFirestore, lastSync: Long): List<DeltaDoc> {
        val watermark = Timestamp(java.util.Date(lastSync))
        val out = mutableListOf<DeltaDoc>()
        var cursor: DocumentSnapshot? = null
        while (true) {
            var query = db.collection("questions")
                .whereGreaterThan("updatedAt", watermark)
                .orderBy("updatedAt")
                .limit(1500)
            if (cursor != null) query = query.startAfter(cursor)
            val snap = runCatching { query.get().await() }.getOrElse { return out }
            for (doc in snap.documents) doc.toDeltaDoc()?.let { out += it }
            if (snap.documents.size < 1500) break
            cursor = snap.documents.last()
        }
        return out
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.toDeltaDoc(): DeltaDoc? {
        val deckId = getLong("deckId")?.toInt() ?: return null
        val n = getLong("n")?.toInt() ?: return null
        val q = getString("q") ?: return null
        val a = getString("a") ?: return null
        return DeltaDoc(
            id = id,
            deckId = deckId,
            n = n,
            q = q,
            a = a,
            qUr = getString("q_ur"),
            aUr = getString("a_ur"),
            deleted = getBoolean("deleted") ?: false,
            updatedAt = getTimestamp("updatedAt")?.toDate()?.time ?: 0L,
        )
    }

    private fun firebaseAvailable(): Boolean = firebaseConfigured(appContext)

    // ---------------------------------------------------------------- fallback

    /**
     * The pre-Firestore path: fetch the hosted questions.json in full and import
     * it as a fresh local snapshot. Marks the version stale so the next
     * successful Firestore sync re-checks every card once.
     */
    private suspend fun legacyFallback(error: Throwable?) {
        val text = runCatching { withContext(Dispatchers.IO) { download() } }.getOrNull()
        if (text == null) {
            _status.value = SyncStatus.Stale(error?.message ?: "no connection")
            return
        }
        val imported = runCatching { parseSeedSnapshot(text, null) }.getOrNull()
        if (imported == null) {
            _status.value = SyncStatus.Stale("fallback file was not valid")
            return
        }
        snapshot = imported
        writeCache(imported)
        _decks.value = assembleDecks(imported)
        _status.value = SyncStatus.Synced(changed = true, total = totalCards())
    }

    private fun download(): String? = try {
        val connection = URL(REMOTE_CARDS_URL).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.requestMethod = "GET"
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            connection.disconnect()
        }
    } catch (e: Exception) {
        null
    }

    // ---------------------------------------------------------------- assembly

    private fun totalCards(): Int =
        snapshot.questions.size

    /** UI model: the synthetic mixed deck first, then the real decks in order. */
    private fun assembleDecks(snapshot: Snapshot): List<Deck> {
        val byDeck = snapshot.questions.groupBy { it.deckId }
        val decks = snapshot.decks.map { meta ->
            Deck(
                id = meta.id,
                title = meta.title,
                desc = meta.desc,
                tag = meta.tag,
                cards = (byDeck[meta.id] ?: emptyList()).map { q ->
                    Card(deckId = q.deckId, n = q.n, q = q.q, a = q.a, qUr = q.qUr, aUr = q.aUr)
                },
                titleUr = meta.titleUr,
                descUr = meta.descUr,
                tagUr = meta.tagUr,
            )
        }
        val total = decks.sumOf { it.cards.size }
        val mixed = Deck(
            MIXED_DECK_ID,
            "Mixed Practice",
            "All $total cards, shuffled",
            "ALL",
            decks.flatMap { it.cards },
            titleUr = "آمیخ مشق",
            descUr = "تمام $total کارڈز، بے ترتیب",
            tagUr = "سب",
        )
        return listOf(mixed) + decks
    }
}