package com.bpsc.flashcards.interview

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScorecardServiceTest {

    private val questions = listOf(
        ScriptedQuestions.OPENING,
        InterviewQuestion(
            id = "5-1", deckId = 5, deckTitle = "IT", deckTitleUr = "آئی ٹی", tag = DeckTag.IT,
            n = 1, q = "What is RAM?", a = "Volatile working memory.",
            qUr = "ریم کیا ہے؟", aUr = "رینڈم ایکسس میموری۔",
        ),
        ScriptedQuestions.CLOSING,
    )

    @Test
    fun `prompt carries the questions, reference answers, and the transcript`() {
        val prompt = ScorecardService.buildPrompt(
            "PANEL: Tell us about yourself.\nCANDIDATE: I am Waleed.",
            questions,
        )
        assertTrue(prompt.contains("id=\"opening-1\""))
        assertTrue(prompt.contains("id=\"5-1\""))
        assertTrue(prompt.contains("Volatile working memory."))
        assertTrue(prompt.contains("PANEL: Tell us about yourself."))
        assertTrue(prompt.contains("Never penalize accent"))
    }

    @Test
    fun `an empty transcript is stated, not blank`() {
        val prompt = ScorecardService.buildPrompt("  ", questions)
        assertTrue(prompt.contains("No spoken transcript recorded"))
    }

    @Test
    fun `request body asks for strict JSON with the full schema`() {
        val body = JSONObject(ScorecardService.buildRequestBody("prompt"))
        assertEquals("user", body.getJSONArray("contents").getJSONObject(0).getString("role"))
        assertTrue(
            body.getJSONObject("systemInstruction").getJSONArray("parts")
                .getJSONObject(0).getString("text").contains("BPSC"),
        )

        val config = body.getJSONObject("generationConfig")
        assertEquals("application/json", config.getString("responseMimeType"))
        val schema = config.getJSONObject("responseSchema")
        assertEquals("OBJECT", schema.getString("type"))
        val props = schema.getJSONObject("properties")
        assertEquals("INTEGER", props.getJSONObject("overall_score_0_100").getString("type"))
        val verdict = props.getJSONObject("per_question").getJSONObject("items")
            .getJSONObject("properties").getJSONObject("verdict")
        assertEquals("correct,partial,missing", verdict.getJSONArray("enum").let { arr ->
            (0 until arr.length()).joinToString(",") { arr.getString(it) }
        })
        assertEquals(5, schema.getJSONArray("required").length())
    }

    @Test
    fun `a realistic response parses into the scorecard`() {
        val json = """
            {"overall_score_0_100": 82,
             "per_question": [
               {"id": "opening-1", "question": "Tell us about yourself.",
                "candidate_answer_summary": "Concise introduction with IT background.",
                "score_0_5": 4, "verdict": "correct",
                "what_was_missing": "None", "model_answer": "Education, IT background, motivation."},
               {"id": "5-1", "question": "What is RAM?",
                "candidate_answer_summary": "Said 'memory' without volatility.",
                "score_0_5": 3, "verdict": "partial",
                "what_was_missing": "Volatility and speed",
                "model_answer": "Volatile, fast working memory."}
             ],
             "strengths": ["Clear English", "Confident delivery"],
             "top_3_improvements": ["Add technical depth", "Give examples"],
             "communication_notes": "Calm and composed."}
        """.trimIndent()
        val result = ScorecardService.parseResult(json)
        assertEquals(82, result.overallScore)
        assertEquals(2, result.perQuestion.size)
        val first = result.perQuestion.first()
        assertEquals("opening-1", first.id)
        assertEquals(4, first.score)
        assertEquals(ScorecardQuestionResult.Verdict.CORRECT, first.verdict)
        val second = result.perQuestion[1]
        assertEquals(ScorecardQuestionResult.Verdict.PARTIAL, second.verdict)
        assertEquals("Volatility and speed", second.whatWasMissing)
        assertEquals(listOf("Clear English", "Confident delivery"), result.strengths)
        assertEquals(2, result.top3Improvements.size)
    }

    @Test
    fun `malformed scores degrade to zero instead of crashing`() {
        val json = """
            {"overall_score_0_100": 250,
             "per_question": [{"id": "x", "question": "q", "candidate_answer_summary": "",
                               "score_0_5": 9, "verdict": "weird", "what_was_missing": "", "model_answer": ""}],
             "strengths": "not-an-array"}
        """.trimIndent()
        val result = ScorecardService.parseResult(json)
        assertEquals(100, result.overallScore) // clamped
        assertEquals(5, result.perQuestion.first().score) // clamped
        assertEquals(ScorecardQuestionResult.Verdict.MISSING, result.perQuestion.first().verdict)
        assertTrue(result.strengths.isEmpty())
    }

    @Test
    fun `an empty response yields a zeroed scorecard, not a crash`() {
        val result = ScorecardService.parseResult("{}")
        assertEquals(0, result.overallScore)
        assertTrue(result.perQuestion.isEmpty())
        assertTrue(result.strengths.isEmpty())
    }

    @Test
    fun `generateContent text extraction handles multiple parts`() {
        val response = """
            {"candidates": [{"content": {"parts": [
                {"text": "{\"overall_score_0_100\": 70"},
                {"text": ", \"per_question\": []}"}
            ]}}]}
        """.trimIndent()
        assertEquals(
            "{\"overall_score_0_100\": 70\n, \"per_question\": []}",
            ScorecardService.extractText(response),
        )
        // and the joined text still parses as the JSON the model intended
        val parsed = ScorecardService.parseResult(ScorecardService.extractText(response))
        assertEquals(70, parsed.overallScore)
    }
}