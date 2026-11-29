package com.bpsc.flashcards.interview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionReducerTest {

    private val questions = listOf(
        ScriptedQuestions.OPENING,
        InterviewQuestion(
            id = "5-1", deckId = 5, deckTitle = "IT", deckTitleUr = null, tag = DeckTag.IT,
            n = 1, q = "What is RAM?", a = "…", qUr = null, aUr = null,
        ),
        InterviewQuestion(
            id = "5-2", deckId = 5, deckTitle = "IT", deckTitleUr = null, tag = DeckTag.IT,
            n = 2, q = "What is ROM?", a = "…", qUr = null, aUr = null,
        ),
        ScriptedQuestions.CLOSING,
    )

    private fun live() = InterviewUiState(
        questions = questions,
        phase = InterviewUiState.Phase.LIVE,
        langMode = LangMode.FOLLOW_ME,
    )

    @Test
    fun `connect then setup complete puts the session live`() {
        var state = SessionReducer.reduce(InterviewUiState(questions = questions), InterviewEvent.Connecting("gemini-x"))
        assertEquals(InterviewUiState.Phase.CONNECTING, state.phase)
        state = SessionReducer.reduce(state, InterviewEvent.Connected("gemini-x", resumed = false))
        assertEquals(InterviewUiState.Phase.LIVE, state.phase)
        assertEquals("gemini-x", state.model)
        assertFalse(state.resumed)
    }

    @Test
    fun `report_progress moves the on-screen question`() {
        val state = SessionReducer.reduce(live(), InterviewEvent.Progress("5-2"))
        assertEquals(2, state.currentIndex)
        assertEquals("What is ROM?", state.currentQuestion?.q)
    }

    @Test
    fun `an unknown question id leaves the state alone`() {
        val state = SessionReducer.reduce(live(), InterviewEvent.Progress("99-9"))
        assertEquals(-1, state.currentIndex)
        assertNull(state.currentQuestion)
    }

    @Test
    fun `turns accumulate in order with roles`() {
        var state = SessionReducer.reduce(live(), InterviewEvent.PanelSaid("Tell us about yourself."))
        state = SessionReducer.reduce(state, InterviewEvent.CandidateSaid("I am Waleed."))
        state = SessionReducer.reduce(state, InterviewEvent.PanelSaid("What is RAM?"))
        state = SessionReducer.reduce(state, InterviewEvent.CandidateSaid("Random access memory."))
        assertEquals(4, state.turns.size)
        assertEquals(
            listOf(
                TranscriptTurn.Role.PANEL,
                TranscriptTurn.Role.CANDIDATE,
                TranscriptTurn.Role.PANEL,
                TranscriptTurn.Role.CANDIDATE,
            ),
            state.turns.map { it.role },
        )
    }

    @Test
    fun `wrap up then end freezes the script and marks the transcript final`() {
        var state = SessionReducer.reduce(live(), InterviewEvent.WrappingUp)
        assertTrue(state.wrappingUp)
        state = SessionReducer.reduce(state, InterviewEvent.Ended)
        assertEquals(InterviewUiState.Phase.ENDED, state.phase)
        assertTrue(state.ended)
        assertEquals(-1, state.currentIndex)
    }

    @Test
    fun `failures surface a message and keep the turns`() {
        var state = SessionReducer.reduce(live(), InterviewEvent.CandidateSaid("half an answer"))
        state = SessionReducer.reduce(state, InterviewEvent.Failed("quota used up"))
        assertEquals("quota used up", state.error)
        assertEquals(1, state.turns.size) // what was said is still scoreable
    }

    /**
     * A session the server rejected never reaches LIVE, and its message has to
     * survive the stop that follows — that message is the only thing the
     * screen has to show, and the only reason the hang was invisible.
     */
    @Test
    fun `a connecting failure keeps its message through the stop`() {
        var state = SessionReducer.reduce(InterviewUiState(questions = questions), InterviewEvent.Connecting("gemini-x"))
        state = SessionReducer.reduce(state, InterviewEvent.Failed("That Gemini API key didn't work — check it in settings."))
        state = SessionReducer.reduce(state, InterviewEvent.Ended)
        assertEquals("That Gemini API key didn't work — check it in settings.", state.error)
        assertEquals(InterviewUiState.Phase.ENDED, state.phase)
    }

    @Test
    fun `scorecard transcript merges same-role fragments into readable turns`() {
        val turns = listOf(
            TranscriptTurn(TranscriptTurn.Role.PANEL, "Hello,", 1),
            TranscriptTurn(TranscriptTurn.Role.PANEL, "please introduce yourself.", 2),
            TranscriptTurn(TranscriptTurn.Role.CANDIDATE, "My name is", 3),
            TranscriptTurn(TranscriptTurn.Role.CANDIDATE, "Waleed.", 4),
            TranscriptTurn(TranscriptTurn.Role.PANEL, "What is RAM?", 5),
        )
        val transcript = SessionReducer.transcriptForScorecard(turns)
        assertEquals(
            "PANEL: Hello, please introduce yourself.\n" +
                "CANDIDATE: My name is Waleed.\n" +
                "PANEL: What is RAM?",
            transcript,
        )
    }

    @Test
    fun `an empty transcript scores as empty`() {
        assertEquals("", SessionReducer.transcriptForScorecard(emptyList()))
    }
}