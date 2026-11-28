package com.bpsc.flashcards.interview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InterviewHistoryStoreTest {

    private val script = listOf(
        ScriptedQuestions.OPENING,
        InterviewQuestion(
            id = "5-1", deckId = 5, deckTitle = "IT & Computer Science", deckTitleUr = "آئی ٹی",
            tag = DeckTag.IT, n = 1,
            q = "What is RAM?", a = "Volatile working memory.",
            qUr = "ریم کیا ہے؟", aUr = "رینڈم ایکسس میموری۔",
        ),
        ScriptedQuestions.CLOSING,
    )

    private val scorecard = ScorecardResult(
        overallScore = 78,
        perQuestion = listOf(
            ScorecardQuestionResult(
                id = "opening-1", question = "Tell us about yourself.",
                candidateAnswerSummary = "Clear introduction.", score = 4,
                verdict = ScorecardQuestionResult.Verdict.CORRECT,
                whatWasMissing = "None", modelAnswer = "…",
            ),
            ScorecardQuestionResult(
                id = "5-1", question = "What is RAM?",
                candidateAnswerSummary = "Partial answer.", score = 3,
                verdict = ScorecardQuestionResult.Verdict.PARTIAL,
                whatWasMissing = "Volatility", modelAnswer = "Volatile, fast memory.",
            ),
        ),
        strengths = listOf("Confident", "Structured"),
        top3Improvements = listOf("Add depth"),
        communicationNotes = "Calm.",
    )

    private val interview = StoredInterview(
        savedAt = 1_700_000_000_000,
        duration = DurationMinutes.SEVEN,
        langMode = LangMode.URDU,
        scorecard = scorecard,
        questions = script,
    )

    @Test
    fun `history round-trips, urdu included`() {
        val decoded = decodeHistory(encodeHistory(listOf(interview)))
        assertEquals(1, decoded.size)
        val back = decoded.first()
        assertEquals(interview.savedAt, back.savedAt)
        assertEquals(DurationMinutes.SEVEN, back.duration)
        assertEquals(LangMode.URDU, back.langMode)
        assertEquals(78, back.scorecard.overallScore)
        assertEquals(2, back.scorecard.perQuestion.size)
        assertEquals(ScorecardQuestionResult.Verdict.PARTIAL, back.scorecard.perQuestion[1].verdict)
        assertEquals(3, back.questions.size)
        val itQ = back.questions[1]
        assertEquals("ریم کیا ہے؟", itQ.qUr)
        assertEquals("رینڈم ایکسس میموری۔", itQ.aUr)
        assertTrue(itQ.deckTitleUr != null)
        assertEquals(listOf("Confident", "Structured"), back.scorecard.strengths)
        assertEquals("Calm.", back.scorecard.communicationNotes)
    }

    @Test
    fun `history sorts newest first`() {
        val older = interview.copy(savedAt = 1_700_000_000_000 - 60_000)
        val newer = interview.copy(savedAt = 1_700_000_000_000 + 60_000)
        val decoded = decodeHistory(encodeHistory(listOf(older, interview, newer)))
        assertEquals(
            listOf(1_700_000_060_000, 1_700_000_000_000, 1_699_999_940_000),
            decoded.map { it.savedAt },
        )
    }

    @Test
    fun `an empty history encodes and decodes to empty`() {
        assertEquals(emptyList<StoredInterview>(), decodeHistory(encodeHistory(emptyList())))
    }

    @Test
    fun `a corrupt file decodes to empty instead of crashing`() {
        assertEquals(emptyList<StoredInterview>(), decodeHistory("not json at all"))
        assertEquals(emptyList<StoredInterview>(), decodeHistory("{}"))
    }

    @Test
    fun `partial records survive with defaults`() {
        val partial = """
            {"interviews": [{"savedAt": 5, "scorecard": {"overall_score_0_100": 40,
              "per_question": [{"id": "a", "score_0_5": 2, "verdict": "partial"}]}}]}
        """.trimIndent()
        val decoded = decodeHistory(partial)
        assertEquals(1, decoded.size)
        assertEquals(40, decoded.first().scorecard.overallScore)
        assertEquals(2, decoded.first().scorecard.perQuestion.first().score)
        assertEquals(DurationMinutes.SEVEN, decoded.first().duration) // defaulted
        assertTrue(decoded.first().questions.isEmpty())
    }

    @Test
    fun `score bands read as a grade for the history list`() {
        assertEquals(
            ScorecardQuestionResult.Verdict.CORRECT,
            interview.copy(scorecard = scorecard.copy(overallScore = 85)).band,
        )
        assertEquals(
            ScorecardQuestionResult.Verdict.PARTIAL,
            interview.copy(scorecard = scorecard.copy(overallScore = 65)).band,
        )
        assertEquals(
            ScorecardQuestionResult.Verdict.MISSING,
            interview.copy(scorecard = scorecard.copy(overallScore = 30)).band,
        )
    }
}