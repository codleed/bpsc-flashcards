package com.bpsc.flashcards.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CardStatus { KNOWN, AGAIN }

/**
 * Local working copy of study progress. Keys are card ids — content-derived
 * since phase 3; pre-phase-3 installs used "d<deck>-n<n>", migrated once at
 * startup via [legacyIds].
 */
class ProgressStore(
    context: Context,
    legacyIds: Map<String, String> = emptyMap(),
) {

    private val prefs = context.applicationContext.getSharedPreferences("bpsc_progress", Context.MODE_PRIVATE)

    private val _states = MutableStateFlow(read(legacyIds))
    val states: StateFlow<Map<String, CardStatus>> = _states.asStateFlow()

    private fun read(legacyIds: Map<String, String>): Map<String, CardStatus> {
        val raw = prefs.getStringSet(KEY, emptySet()) ?: emptySet()
        val parsed = raw.mapNotNull { entry ->
            val idx = entry.indexOf(':')
            if (idx <= 0) return@mapNotNull null
            val status = runCatching { CardStatus.valueOf(entry.substring(0, idx)) }.getOrNull()
                ?: return@mapNotNull null
            entry.substring(idx + 1) to status
        }.toMap()
        // One-time migration to content-derived card ids: runs only while legacy
        // keys are present, and is a no-op afterwards.
        val migrated = parsed.mapKeys { (id, _) -> legacyIds[id] ?: id }
        if (migrated != parsed) write(migrated)
        return migrated
    }

    private fun write(map: Map<String, CardStatus>) {
        prefs.edit().putStringSet(KEY, map.map { (id, s) -> "${s.name}:$id" }.toSet()).apply()
        _states.value = map
    }

    fun mark(cardId: String, status: CardStatus) {
        write(_states.value + (cardId to status))
    }

    fun resetCards(ids: Collection<String>) {
        val next = _states.value.toMutableMap()
        ids.forEach { next.remove(it) }
        write(next)
    }

    fun resetDeck(deck: Deck) = resetCards(deck.cards.map { it.id })

    fun resetAll() = write(emptyMap())

    /** Applies a merged cloud copy: union of both sides, mastered wins on collision. */
    fun applyProgress(mastered: Set<String>, again: Set<String>) {
        val next = _states.value.toMutableMap()
        mastered.forEach { next[it] = CardStatus.KNOWN }
        again.forEach { next.putIfAbsent(it, CardStatus.AGAIN) }
        write(next)
    }

    fun masteredIds(): Set<String> = _states.value.filterValues { it == CardStatus.KNOWN }.keys

    fun againIds(): Set<String> = _states.value.filterValues { it == CardStatus.AGAIN }.keys

    private companion object {
        const val KEY = "status"
    }
}