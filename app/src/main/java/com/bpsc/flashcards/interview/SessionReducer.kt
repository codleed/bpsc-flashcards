package com.bpsc.flashcards.interview

/**
 * The session state machine, pure: the engine feeds it events, the screen reads
 * the state. Everything the interview does visually (which question is on, the
 * transcript, phase) is decided here and unit-tested — no Android types.
 */
object SessionReducer {

    fun reduce(state: InterviewUiState, event: InterviewEvent): InterviewUiState = when (event) {
        is InterviewEvent.Connecting -> state.copy(phase = InterviewUiState.Phase.CONNECTING, model = event.model)
        is InterviewEvent.Connected -> state.copy(
            phase = InterviewUiState.Phase.LIVE,
            model = event.model,
            resumed = event.resumed,
        )
        is InterviewEvent.PanelAudio -> state.copy(phase = InterviewUiState.Phase.LIVE)
        is InterviewEvent.CandidateSaid -> state.copy(
            turns = state.turns + TranscriptTurn(TranscriptTurn.Role.CANDIDATE, event.text, now()),
        )
        is InterviewEvent.PanelSaid -> state.copy(
            turns = state.turns + TranscriptTurn(TranscriptTurn.Role.PANEL, event.text, now()),
        )
        is InterviewEvent.Progress -> {
            val index = state.questions.indexOfFirst { it.id == event.questionId }
            if (index >= 0) state.copy(currentIndex = index) else state
        }
        is InterviewEvent.CandidateTurnDone -> state.copy(phase = InterviewUiState.Phase.LIVE)
        InterviewEvent.Interrupted -> state.copy(phase = InterviewUiState.Phase.LIVE)
        InterviewEvent.WrappingUp -> state.copy(wrappingUp = true)
        is InterviewEvent.GoAway -> state
        is InterviewEvent.Failed -> state.copy(error = event.message)
        InterviewEvent.Ended -> state.copy(
            phase = InterviewUiState.Phase.ENDED,
            ended = true,
            currentIndex = -1,
        )
    }

    /**
     * The scorecard input: the whole interview as "PANEL: … / CANDIDATE: …"
     * turns, in order. Later events with the same role merge (transcriptions
     * arrive incrementally), keeping the shape the prototype scores with.
     */
    fun transcriptForScorecard(turns: List<TranscriptTurn>): String {
        val merged = mutableListOf<TranscriptTurn>()
        for (turn in turns) {
            val last = merged.lastOrNull()
            if (last != null && last.role == turn.role) {
                merged[merged.lastIndex] = last.copy(text = last.text + " " + turn.text)
            } else {
                merged += turn
            }
        }
        return merged.joinToString("\n") { turn ->
            val who = if (turn.role == TranscriptTurn.Role.PANEL) "PANEL" else "CANDIDATE"
            "$who: ${turn.text.trim()}"
        }.trim()
    }

    private fun now() = System.currentTimeMillis()
}