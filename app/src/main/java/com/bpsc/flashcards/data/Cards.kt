package com.bpsc.flashcards.data

/**
 * Card deck is content, not code. The seed is bundled in the APK assets
 * (questions.json); the live copy is applied to a local cache by delta sync from
 * Firestore, with the hosted JSON as the legacy fallback updater.
 * The UI only ever reads [QuestionsStore.decks] — never Firestore directly.
 */
const val REMOTE_CARDS_URL: String = "https://bpsc-qbank.netlify.app/questions.json"

/** Synthetic deck that repeats every card; it must not be counted or searched twice. */
const val MIXED_DECK_ID: Int = 0

/** The ranked "most asked" deck. It is the deck worth seeing first, so it leads the home. */
const val MOST_REPEATED_DECK_ID: Int = 24

data class Card(
    val deckId: Int,
    val n: Int,
    val q: String,
    val a: String,
    val qUr: String? = null,
    val aUr: String? = null,
) {
    val id: String get() = questionId(deckId, q)

    val hasUrdu: Boolean get() = qUr != null && aUr != null

    fun q(lang: AppLang): String = if (lang == AppLang.UR) qUr ?: q else q

    fun a(lang: AppLang): String = if (lang == AppLang.UR) aUr ?: a else a
}

data class Deck(
    val id: Int,
    val title: String,
    val desc: String,
    val tag: String,
    val cards: List<Card>,
    val titleUr: String? = null,
    val descUr: String? = null,
    val tagUr: String? = null,
) {
    val hasUrduMeta: Boolean get() = titleUr != null

    val urduCards: Int get() = cards.count { it.hasUrdu }

    fun title(lang: AppLang): String = if (lang == AppLang.UR) titleUr ?: title else title

    fun desc(lang: AppLang): String = if (lang == AppLang.UR) descUr ?: desc else desc

    fun tag(lang: AppLang): String = if (lang == AppLang.UR) tagUr ?: tag else tag
}

/** Status of the content updater (delta sync, or the legacy hosted-file fallback). */
sealed interface CardsStatus {
    data object Idle : CardsStatus
    data object Loading : CardsStatus
    /** Content is up to date. `changed` = the delta applied new or removed cards. */
    data class Updated(val changed: Boolean, val total: Int) : CardsStatus
    /** Nothing fresh could be fetched; operating on the local copy. */
    data class Stale(val reason: String) : CardsStatus
}