package com.bpsc.flashcards.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import com.bpsc.flashcards.data.Analytics
import com.bpsc.flashcards.data.Deck
import com.bpsc.flashcards.interview.DurationMinutes
import com.bpsc.flashcards.interview.InterviewHistoryStore
import com.bpsc.flashcards.interview.InterviewBank
import com.bpsc.flashcards.interview.InterviewPrefs
import com.bpsc.flashcards.interview.InterviewQuestion
import com.bpsc.flashcards.interview.LiveSessionEngine
import com.bpsc.flashcards.interview.PoolDeck
import com.bpsc.flashcards.interview.QuestionPicker
import com.bpsc.flashcards.interview.RepeatedEntry
import com.bpsc.flashcards.interview.ScorecardClient
import com.bpsc.flashcards.interview.SessionReducer
import com.bpsc.flashcards.interview.StoredInterview
import com.bpsc.flashcards.interview.VoiceName
import kotlinx.coroutines.launch

private enum class InterviewRoute { SETUP, LIVE, SCORE, HISTORY }

/**
 * The whole interview feature behind one tab: setup → panel → scorecard, plus
 * the history list. Owns the engine and the one scorecard call per interview;
 * everything else (picker, protocol, scoring, history) is the tested layers
 * below it.
 */
@Composable
fun InterviewTab(
    decks: List<Deck>,
    pool: List<PoolDeck>,
    repeated: List<RepeatedEntry>,
    prefs: InterviewPrefs,
    history: InterviewHistoryStore,
) {
    val scope = rememberCoroutineScope()
    var route by remember { mutableStateOf(InterviewRoute.SETUP) }
    var script by remember { mutableStateOf<List<InterviewQuestion>>(emptyList()) }
    var engine by remember { mutableStateOf<LiveSessionEngine?>(null) }
    var scoring by remember { mutableStateOf<ScoringUiState>(ScoringUiState.Scoring) }
    var historyVersion by remember { mutableStateOf(0) }
    // The saved key, held as Compose state so editing it recomposes the field
    // and the start button; SharedPreferences alone can't drive recomposition.
    var apiKey by remember { mutableStateOf(prefs.apiKey) }
    // Same for the selections. InterviewPrefs persists them, but writing
    // SharedPreferences doesn't invalidate composition: without mirroring, a
    // tapped radio shows selected yet the screen renders it unselected until
    // the user navigates away and back. Mirror + persist in one step.
    var langMode by remember { mutableStateOf(prefs.langMode) }
    var duration by remember { mutableStateOf(prefs.duration) }
    var selectedDeckIds by remember { mutableStateOf(prefs.selectedDeckIds) }

    // Route names as screens, so the funnel setup → panel → scorecard is legible
    // in the console without instrumenting every composable inside. Sits above
    // the per-route blocks below because three of them return early.
    LaunchedEffect(route) {
        Analytics.screen(
            when (route) {
                InterviewRoute.SETUP -> "interview_setup"
                InterviewRoute.LIVE -> "interview_live"
                InterviewRoute.SCORE -> "interview_score"
                InterviewRoute.HISTORY -> "interview_history"
            },
        )
    }

    // Mic permission is asked for when the candidate taps start, and the
    // interview only opens once the answer is in: requesting it after the
    // socket was already up used to leave the first interview of a fresh
    // install with a dead microphone.
    var pendingStart by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val beginInterview = {
        val filtered = pool.filter { it.id in selectedDeckIds || selectedDeckIds.isEmpty() }
        val picked = QuestionPicker.pickInterviewQuestions(filtered, repeated, duration)
        script = picked
        engine = LiveSessionEngine(prefs.apiKey.trim()).also { it.start(picked, langMode, prefs.voice.wireName()) }
        route = InterviewRoute.LIVE
        Analytics.interviewStart(duration, langMode, filtered.size)
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (pendingStart) {
            pendingStart = false
            beginInterview()
        }
    }

    // --- setup ---------------------------------------------------------------
    if (route == InterviewRoute.SETUP) {
        InterviewSetupScreen(
            decks = decks.filter { com.bpsc.flashcards.interview.InterviewBank.deckTag(it.tag) != null },
            langMode = langMode,
            duration = duration,
            selectedDeckIds = selectedDeckIds,
            apiKey = apiKey,
            hasApiKey = apiKey.isNotBlank(),
            onLangMode = { langMode = it; prefs.langMode = it },
            onDuration = { duration = it; prefs.duration = it },
            onToggleDeck = { id ->
                // Clear is the section header's "back to every deck" action.
                if (id == CLEAR_DECKS_SENTINEL) {
                    selectedDeckIds = emptySet()
                    prefs.selectedDeckIds = emptySet()
                    return@InterviewSetupScreen
                }
                val next = selectedDeckIds.toMutableSet()
                if (!next.add(id)) next.remove(id)
                // Assign a NEW set (not in-place mutation) so Compose sees the
                // change, and persist it. `next` is not remembered, so emitting
                // it as state is safe.
                selectedDeckIds = next
                prefs.selectedDeckIds = next
            },
            // Persist and mirror into Compose state in one step; the setter trims.
            onApiKey = { prefs.apiKey = it; apiKey = prefs.apiKey },
            onStart = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                ) {
                    beginInterview()
                } else {
                    pendingStart = true
                    micPermission.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onHistory = { historyVersion += 1; route = InterviewRoute.HISTORY },
        )
        return
    }

    // --- history ---------------------------------------------------------------
    if (route == InterviewRoute.HISTORY) {
        val interviews by produceState(initialValue = emptyList<StoredInterview>(), historyVersion) {
            value = history.list()
        }
        InterviewHistoryScreen(
            interviews = interviews,
            onOpen = { scoring = ScoringUiState.Ready(it); route = InterviewRoute.SCORE },
            onDelete = { scope.launch { history.delete(it.savedAt); historyVersion += 1 } },
            onNew = { route = InterviewRoute.SETUP },
            onBack = { route = InterviewRoute.SETUP },
        )
        return
    }

    // --- live ------------------------------------------------------------------
    val active = engine
    if (route == InterviewRoute.LIVE && active != null) {
        val liveState by active.state.collectAsState()

        // Release the mic and the socket when the tab leaves.
        DisposableEffect(active) {
            onDispose { active.stop() }
        }

        val endAndScore = {
            active.stop()
            scope.launch {
                finishInterview(active, script, prefs, history, scoring = { scoring = it })
            }
            route = InterviewRoute.SCORE
        }

        // A session that failed to start (bad key, no connection) has nothing to
        // score: drop it and go back to the setup screen, where the fix is.
        val discardAndBack = {
            active.stop()
            engine = null
            script = emptyList()
            route = InterviewRoute.SETUP
            Analytics.interviewDiscard()
        }

        InterviewLiveScreen(
            state = liveState,
            onWrapUp = { active.wrapUp() },
            onEnd = endAndScore,
            onDiscard = discardAndBack,
        )
        return
    }

    // --- score -------------------------------------------------------------------
    InterviewScoreScreen(
        scoring = scoring,
        onRetry = {
            scope.launch { finishInterview(engine ?: return@launch, script, prefs, history, scoring = { scoring = it }) }
        },
        onDone = { historyVersion += 1; route = InterviewRoute.HISTORY },
        onHome = { route = InterviewRoute.SETUP },
    )
}

/** "Zephyr" etc. — the wire spelling of the enum. */
private fun VoiceName.wireName(): String =
    name.lowercase().replaceFirstChar { it.uppercase() }

/** Stops the engine, scores the transcript, saves history. */
private suspend fun finishInterview(
    engine: LiveSessionEngine,
    script: List<InterviewQuestion>,
    prefs: InterviewPrefs,
    history: InterviewHistoryStore,
    scoring: (ScoringUiState) -> Unit,
) {
    engine.stop()
    val transcript = SessionReducer.transcriptForScorecard(engine.state.value.turns)
    val result = ScorecardClient(prefs.apiKey).score(transcript, script)
    result.fold(
        onSuccess = { scorecard ->
            // The only place the scorecard exists: completions and their scores
            // are counted here, with no transcript text leaving the device.
            Analytics.interviewComplete(
                duration = prefs.duration,
                langMode = prefs.langMode,
                score = scorecard.overallScore,
            )
            val stored = StoredInterview(
                savedAt = System.currentTimeMillis(),
                duration = prefs.duration,
                langMode = prefs.langMode,
                scorecard = scorecard,
                questions = script,
            )
            history.save(stored)
            scoring(ScoringUiState.Ready(stored))
        },
        onFailure = { scoring(ScoringUiState.Failed(it.message ?: "Scoring failed.")) },
    )
}