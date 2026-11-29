package com.bpsc.flashcards.interview

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
// DeckTag is in this package (com.bpsc.flashcards.interview); no import needed.
import com.bpsc.flashcards.ui.InterviewHistoryScreen
import com.bpsc.flashcards.ui.InterviewLiveScreen
import com.bpsc.flashcards.ui.InterviewScoreScreen
import com.bpsc.flashcards.ui.ScoringUiState
import com.bpsc.flashcards.ui.theme.BpscFlashTheme
import com.bpsc.flashcards.ui.theme.LocalPaperColors
import com.bpsc.flashcards.ui.theme.rememberPaperColors

/** DEBUG-ONLY: every mock-interview screen in one scroll, with sample data. */
class InterviewStatesPreviewActivity : ComponentActivity() {

    private fun q(id: String, n: Int, question: String, urdu: String) = InterviewQuestion(
        id = id, deckId = 5, deckTitle = "IT & Computer Science", deckTitleUr = null,
        tag = DeckTag.IT, n = n, q = question, a = "A reference answer.", qUr = urdu, aUr = null,
    )

    private fun script(): List<InterviewQuestion> = listOf(
        ScriptedQuestions.OPENING,
        q("5-12", 12, "What is the difference between RAM and ROM?", "RAM اور ROM میں کیا فرق ہے؟"),
        q("5-3", 3, "What is an operating system and give two examples?", "آپریٹنگ سسٹم کیا ہے؟"),
        q("2-7", 7, "How would you use a computer to teach mathematics in class 9?", "کلاس 9 میں ریاضی پڑھانے میں کمپیوٹر کیسے استعمال کریں؟"),
        ScriptedQuestions.CLOSING,
    )

    private fun scorecard() = ScorecardResult(
        overallScore = 72,
        perQuestion = listOf(
            ScorecardQuestionResult(
                id = "opening-1", question = "Tell us about yourself and your family.",
                candidateAnswerSummary = "Gave a short, clear introduction.",
                score = 4, verdict = ScorecardQuestionResult.Verdict.CORRECT,
                whatWasMissing = "None", modelAnswer = "…",
            ),
            ScorecardQuestionResult(
                id = "5-12", question = "What is the difference between RAM and ROM?",
                candidateAnswerSummary = "Said RAM is temporary, ROM permanent.",
                score = 3, verdict = ScorecardQuestionResult.Verdict.PARTIAL,
                whatWasMissing = "Volatility and who writes to each.", modelAnswer = "…",
            ),
            ScorecardQuestionResult(
                id = "2-7", question = "How would you use a computer to teach mathematics in class 9?",
                candidateAnswerSummary = "Could not answer.",
                score = 1, verdict = ScorecardQuestionResult.Verdict.MISSING,
                whatWasMissing = "Named no tool or activity.", modelAnswer = "…",
            ),
        ),
        strengths = listOf("Clear, confident introduction.", "Short answers that stayed on topic."),
        top3Improvements = listOf("Prepare ICT-in-education examples per subject."),
        communicationNotes = "Calm and polite; pause longer before answering.",
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val questions = script()
        val stored = StoredInterview(
            savedAt = System.currentTimeMillis(),
            duration = DurationMinutes.SEVEN,
            langMode = LangMode.FOLLOW_ME,
            scorecard = scorecard(),
            questions = questions,
        )

        setContent {
            val colors = rememberPaperColors(dark = false)
            BpscFlashTheme(darkTheme = false) {
                androidx.compose.runtime.CompositionLocalProvider(LocalPaperColors provides colors) {
                    Surface(color = colors.paper, modifier = Modifier.fillMaxSize()) {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                        ) {
                            InterviewLiveScreen(
                                state = InterviewUiState(
                                    phase = InterviewUiState.Phase.LIVE,
                                    questions = questions,
                                    currentIndex = 1,
                                    turns = listOf(
                                        TranscriptTurn(TranscriptTurn.Role.PANEL, "Please introduce yourself.", 1),
                                        TranscriptTurn(TranscriptTurn.Role.CANDIDATE, "I am Waleed, an IT graduate.", 2),
                                        TranscriptTurn(TranscriptTurn.Role.PANEL, "What is the difference between RAM and ROM?", 3),
                                    ),
                                    langMode = LangMode.FOLLOW_ME,
                                    model = "gemini-3.8-live",
                                ),
                                onWrapUp = {}, onEnd = {}, onDiscard = {},
                            )
                            Spacer(Modifier.height(120.dp))
                            InterviewScoreScreen(
                                scoring = ScoringUiState.Ready(stored),
                                onRetry = {}, onDone = {}, onHome = {},
                            )
                            Spacer(Modifier.height(120.dp))
                            InterviewHistoryScreen(
                                interviews = listOf(stored),
                                onOpen = {}, onDelete = {}, onNew = {}, onBack = {},
                            )
                            Spacer(Modifier.height(120.dp))
                        }
                    }
                }
            }
        }
    }
}