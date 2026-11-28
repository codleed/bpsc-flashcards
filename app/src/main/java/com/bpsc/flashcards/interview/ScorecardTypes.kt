package com.bpsc.flashcards.interview

/** One judged question. */
data class ScorecardQuestionResult(
    val id: String,
    val question: String,
    val candidateAnswerSummary: String,
    val score: Int,
    val verdict: Verdict,
    val whatWasMissing: String,
    val modelAnswer: String,
) {
    enum class Verdict { CORRECT, PARTIAL, MISSING }
}

/** The whole interview's verdict. */
data class ScorecardResult(
    val overallScore: Int,
    val perQuestion: List<ScorecardQuestionResult>,
    val strengths: List<String>,
    val top3Improvements: List<String>,
    val communicationNotes: String,
)

/** What gets kept in history, mirroring the prototype's StoredScorecard. */
data class StoredInterview(
    val savedAt: Long,
    val duration: DurationMinutes,
    val langMode: LangMode,
    val scorecard: ScorecardResult,
    val questions: List<InterviewQuestion>,
) {
    /** Overall grade bands for the history list. */
    val band: ScorecardQuestionResult.Verdict
        get() = when {
            scorecard.overallScore >= 80 -> ScorecardQuestionResult.Verdict.CORRECT
            scorecard.overallScore >= 60 -> ScorecardQuestionResult.Verdict.PARTIAL
            else -> ScorecardQuestionResult.Verdict.MISSING
        }
}