package com.bpsc.flashcards.interview

/** One spoken line of the interview, kept for the transcript and the scorecard. */
data class TranscriptTurn(
    val role: Role,
    val text: String,
    val atMillis: Long,
) {
    enum class Role { PANEL, CANDIDATE }
}

/** What the interview screen renders. [reduce] is the only way it changes. */
data class InterviewUiState(
    val phase: Phase = Phase.IDLE,
    val questions: List<InterviewQuestion> = emptyList(),
    /** Index into [questions] of the question the panel is on, or -1. */
    val currentIndex: Int = -1,
    val turns: List<TranscriptTurn> = emptyList(),
    val langMode: LangMode = LangMode.FOLLOW_ME,
    val model: String? = null,
    val resumed: Boolean = false,
    val error: String? = null,
    val wrappingUp: Boolean = false,
    /** Set when the session is over; the transcript for the scorecard is in [turns]. */
    val ended: Boolean = false,
) {
    val currentQuestion: InterviewQuestion? get() = questions.getOrNull(currentIndex)

    val answeredCount: Int get() = currentIndex.coerceAtLeast(0)

    enum class Phase { IDLE, CONNECTING, LIVE, ENDING, ENDED }
}

/** Everything that can happen mid-session; the engine maps protocol events to these. */
sealed interface InterviewEvent {
    data class Connecting(val model: String) : InterviewEvent
    data class Connected(val model: String, val resumed: Boolean) : InterviewEvent
    /** Panel voice arrived: it is speaking. */
    data class PanelAudio(val base64: String) : InterviewEvent
    data class CandidateSaid(val text: String) : InterviewEvent
    data class PanelSaid(val text: String) : InterviewEvent
    data class Progress(val questionId: String) : InterviewEvent
    data object CandidateTurnDone : InterviewEvent
    /** The panel stopped mid-sentence because the candidate started talking. */
    data object Interrupted : InterviewEvent
    data object WrappingUp : InterviewEvent
    data class GoAway(val secondsLeft: Int?) : InterviewEvent
    data class Failed(val message: String) : InterviewEvent
    data object Ended : InterviewEvent
}