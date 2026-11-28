package com.bpsc.flashcards.interview

/**
 * Mock-interview domain types, ported from the google-live web prototype
 * (src/types/interview.ts) so the interview behaves identically on the phone.
 */

enum class DeckTag { IT, GK, ISLAMIYAT, TEACHING, MIXED }

/** Interview length drives the question count: 5 min -> 7 questions, etc. */
enum class DurationMinutes(val minutes: Int, val questionCount: Int) {
    FIVE(5, 7),
    SEVEN(7, 9),
    TEN(10, 12),
}

/** English / Urdu / "Follow me" — the panel follows whichever language you answer in. */
enum class LangMode { ENGLISH, URDU, FOLLOW_ME }

enum class VoiceName { Zephyr, Kore, Puck, Charon, Fenrir }

/** One question in the interview script. */
data class InterviewQuestion(
    val id: String,
    val deckId: Int,
    val deckTitle: String,
    val deckTitleUr: String?,
    val tag: DeckTag,
    val n: Int,
    val q: String,
    val a: String,
    val qUr: String?,
    val aUr: String?,
    val timesAsked: Int = 0,
    val weight: Int = 1,
    val isOpening: Boolean = false,
    val isClosing: Boolean = false,
)

/**
 * The panel always opens with an introduction and closes with "any questions
 * for us" — the two questions every BPSC panel actually starts and ends with.
 */
object ScriptedQuestions {
    val OPENING = InterviewQuestion(
        id = "opening-1",
        deckId = -1,
        deckTitle = "Introduction",
        deckTitleUr = "تعارف",
        tag = DeckTag.MIXED,
        n = 0,
        q = "Tell us about yourself and your family.",
        a = "A concise, polite introduction covering education, IT background, teaching motivation, and family background in Balochistan.",
        qUr = "اپنے اور اپنے خاندان کے بارے میں بتائیں۔",
        aUr = "اپنی تعلیم، آئی ٹی کے پس منظر، تدریس کے شوق اور خاندانی پس منظر کا مختصر اور شائستہ تعارف۔",
        isOpening = true,
    )

    val CLOSING = InterviewQuestion(
        id = "closing-1",
        deckId = -1,
        deckTitle = "Closing",
        deckTitleUr = "اختتامی سوال",
        tag = DeckTag.MIXED,
        n = 999,
        q = "Do you have any questions for us?",
        a = "A thoughtful, respectful closing question about school IT lab resources, curriculum priorities, or teacher onboarding in Balochistan.",
        qUr = "کیا آپ ہم سے کوئی سوال پوچھنا چاہتے ہیں؟",
        aUr = "اسکولوں میں آئی ٹی لیب کے وسائل یا تدریسی ترجیحات کے بارے میں ایک باادب اور بامقصد سوال۔",
        isClosing = true,
    )
}

/** A deck as the picker sees it; the app adapts its local snapshot to this. */
data class PoolDeck(
    val id: Int,
    val title: String,
    val titleUr: String?,
    val tag: DeckTag,
    val questions: List<PoolQuestion>,
)

data class PoolQuestion(
    val n: Int,
    val q: String,
    val a: String,
    val qUr: String?,
    val aUr: String?,
)

/** A ranked "asked in many panels" entry (assets/repeated_questions.json). */
data class RepeatedEntry(
    val rank: Int,
    val question: String,
    val timesAsked: Int,
    val variants: List<String>,
)