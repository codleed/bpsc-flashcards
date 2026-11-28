package com.bpsc.flashcards.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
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

    // --- setup ---------------------------------------------------------------
    if (route == InterviewRoute.SETUP) {
        InterviewSetupScreen(
            decks = decks.filter { com.bpsc.flashcards.interview.InterviewBank.deckTag(it.tag) != null },
            langMode = prefs.langMode,
            duration = prefs.duration,
            selectedDeckIds = prefs.selectedDeckIds,
            apiKey = prefs.apiKey,
            hasApiKey = prefs.hasApiKey,
            onLangMode = { prefs.langMode = it },
            onDuration = { prefs.duration = it },
            onToggleDeck = { id ->
                val next = prefs.selectedDeckIds.toMutableSet()
                if (!next.add(id)) next.remove(id)
                prefs.selectedDeckIds = next
            },
            onApiKey = { prefs.apiKey = it },
            onStart = {
                val filtered = pool.filter { it.id in prefs.selectedDeckIds || prefs.selectedDeckIds.isEmpty() }
                val picked = QuestionPicker.pickInterviewQuestions(filtered, repeated, prefs.duration)
                script = picked
                engine = LiveSessionEngine(prefs.apiKey).also { it.start(picked, prefs.langMode, prefs.voice.wireName()) }
                route = InterviewRoute.LIVE
            },
            onHistory = { historyVersion += 1; route = InterviewRoute.HISTORY },
        )
        return
    }

    // --- history ---------------------------------------------------------------
    if (route == InterviewRoute.HISTORY) {
        val interviews = remember(historyVersion) { mutableStateOf<List<StoredInterview>>(emptyList()) }
        androidx.compose.runtime.LaunchedEffect(historyVersion) {
            interviews.value = history.list()
        }
        InterviewHistoryScreen(
            interviews = interviews.value,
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

        val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }

        InterviewLiveScreen(
            state = liveState,
            onWrapUp = { active.wrapUp() },
            onEnd = {
                active.stop()
                scope.launch {
                    finishInterview(active, script, prefs, history, scoring = { scoring = it })
                }
                route = InterviewRoute.SCORE
            },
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