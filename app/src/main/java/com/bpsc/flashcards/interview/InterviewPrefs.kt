package com.bpsc.flashcards.interview

import android.content.Context

/**
 * Interview settings, on the device. The API key is the user's own free Gemini
 * key (BYO model) — never committed, never shared; that is what keeps the
 * feature free and unlimited to offer. Everything works without it until the
 * moment an interview starts.
 */
class InterviewPrefs(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("bpsc_interview", Context.MODE_PRIVATE)

    var langMode: LangMode
        get() = prefs.getString(KEY_LANG, null)?.let { runCatching { LangMode.valueOf(it) }.getOrNull() }
            ?: LangMode.FOLLOW_ME
        set(value) = prefs.edit().putString(KEY_LANG, value.name).apply()

    var duration: DurationMinutes
        get() = prefs.getString(KEY_DURATION, null)?.let { runCatching { DurationMinutes.valueOf(it) }.getOrNull() }
            ?: DurationMinutes.SEVEN
        set(value) = prefs.edit().putString(KEY_DURATION, value.name).apply()

    var voice: VoiceName
        get() = prefs.getString(KEY_VOICE, null)?.let { runCatching { VoiceName.valueOf(it) }.getOrNull() }
            ?: VoiceName.Zephyr
        set(value) = prefs.edit().putString(KEY_VOICE, value.name).apply()

    /** Empty until the user pastes their own Gemini API key. */
    var apiKey: String
        get() = prefs.getString(KEY_KEY, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_KEY, value.trim()).apply()

    val hasApiKey: Boolean get() = apiKey.isNotBlank()

    /** Deck ids included in the interview; empty means every eligible deck. */
    var selectedDeckIds: Set<Int>
        get() = prefs.getStringSet(KEY_DECKS, emptySet())?.mapNotNull { it.toIntOrNull() }?.toSet()
            ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_DECKS, value.map { it.toString() }.toSet()).apply()

    private companion object {
        const val KEY_LANG = "langMode"
        const val KEY_DURATION = "duration"
        const val KEY_VOICE = "voice"
        const val KEY_KEY = "geminiApiKey"
        const val KEY_DECKS = "selectedDecks"
    }
}