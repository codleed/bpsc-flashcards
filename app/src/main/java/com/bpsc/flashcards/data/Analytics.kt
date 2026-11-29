package com.bpsc.flashcards.data

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.bpsc.flashcards.interview.DurationMinutes
import com.bpsc.flashcards.interview.LangMode

/**
 * Firebase Analytics, behind the same opt-in switch as [InstallTracker].
 *
 * The SDK is bundled but silent: collection stays disabled until [start] is
 * called with the user's consent, and the Privacy toggle in Settings calls
 * [setEnabled] directly. With no google-services.json, [fa] stays null and
 * every call here is a no-op — the same guard the rest of the Firebase code
 * uses, so a build without the config simply loses analytics, nothing else.
 *
 * What is logged is the shape of usage (screens, decks, study rounds, mock
 * interviews, update uptake), never content: no card text, no question, no
 * email, no account id. Values are kept to ids, counts and enums so the
 * console can answer "do people actually study" without knowing anything
 * about who tapped what.
 */
object Analytics {

    @Volatile
    private var fa: FirebaseAnalytics? = null

    /**
     * Bind the SDK and apply the stored consent. Safe to call on every launch:
     * idempotent, and the disabled state persists across reinstalls on its own.
     */
    fun start(context: Context, enabled: Boolean) {
        if (fa == null) {
            fa = runCatching {
                FirebaseAnalytics.getInstance(context.applicationContext)
            }.getOrNull()
        }
        setEnabled(enabled)
    }

    /** The Privacy toggle's other half: no consent, no collection, at all. */
    fun setEnabled(enabled: Boolean) {
        fa?.setAnalyticsCollectionEnabled(enabled)
    }

    // ------------------------------------------------------------------ logging

    fun log(event: String, vararg params: Pair<String, Any?>) {
        val analytics = fa ?: return
        val bundle = Bundle().apply {
            for ((key, value) in params) {
                when (value) {
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is Double -> putDouble(key, value)
                    is Boolean -> putInt(key, if (value) 1 else 0)
                    null -> Unit
                    else -> putString(key, value.toString().take(100))
                }
            }
        }
        analytics.logEvent(event, bundle)
    }

    fun userProperty(name: String, value: String?) {
        fa?.setUserProperty(name, value)
    }

    // ------------------------------------------------------------------ events

    /** Screen changes, so engagement is per-screen rather than per-activity. */
    fun screen(name: String) = log("screen_view", "screen_name" to name)

    fun deckOpen(deckId: Int, fromSearch: Boolean) = log(
        "deck_open",
        "deck_id" to deckId,
        "from_search" to fromSearch,
    )

    fun studyMark(deckId: Int, known: Boolean) = log(
        "study_mark",
        "deck_id" to deckId,
        "status" to if (known) "known" else "again",
    )

    /** One finished study round — the completion half of the study funnel. */
    fun studyRoundComplete(deckId: Int, round: Int, cards: Int) = log(
        "study_round_complete",
        "deck_id" to deckId,
        "round" to round,
        "cards" to cards,
    )

    fun interviewStart(duration: DurationMinutes, langMode: LangMode, decks: Int) = log(
        "interview_start",
        "duration_min" to duration.minutes,
        "lang_mode" to langMode.name.lowercase(),
        "deck_count" to decks,
    )

    /** Scorecard came back. `score` is the model's 0–100, nothing personal. */
    fun interviewComplete(duration: DurationMinutes, langMode: LangMode, score: Int) = log(
        "interview_complete",
        "duration_min" to duration.minutes,
        "lang_mode" to langMode.name.lowercase(),
        "score" to score,
    )

    /** Panel torn down with nothing to score (bad key, dead connection). */
    fun interviewDiscard() = log("interview_discard")

    fun contentSynced(changed: Boolean, totalCards: Int) = log(
        "content_synced",
        "changed" to changed,
        "total_cards" to totalCards,
    )

    fun updateAvailable(versionName: String, versionCode: Int) = log(
        "update_available",
        "version_name" to versionName,
        "version_code" to versionCode,
    )

    fun updateDownloaded(versionCode: Int) = log("update_downloaded", "version_code" to versionCode)

    /** The system installer was handed the APK (the install itself is Android's). */
    fun updateInstallStarted(versionCode: Int) =
        log("update_install_started", "version_code" to versionCode)

    fun contactDeveloper() = log("contact_developer")
}