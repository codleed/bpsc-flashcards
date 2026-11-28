package com.bpsc.flashcards.interview

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * The post-interview scorecard: ONE plain text call with the transcript and the
 * reference answers, judged per question (0–5) and overall (0–100). Ported from
 * the prototype's scorecardService — same prompt, same JSON schema.
 *
 * The request building and the response parsing are pure Kotlin (unit-tested);
 * only [ScorecardClient.score] touches the network, with the user's own key.
 */
object ScorecardService {

    /**
     * A widely available text model (the prototype used an AI-Studio-only
     * preview, which BYO keys elsewhere may not have). One call per interview
     * sits far inside the free tier's text limits.
     */
    const val MODEL = "gemini-2.5-flash"

    const val SYSTEM_INSTRUCTION =
        "You are an impartial Balochistan Public Service Commission (BPSC) IT Teacher interview evaluator. " +
            "Return valid JSON matching the requested schema."

    fun buildPrompt(transcript: String, questions: List<InterviewQuestion>): String {
        val referenceBlock = questions.mapIndexed { i, q ->
            "${i + 1}. id=\"${q.id}\" | English: ${q.q} | Urdu: ${q.qUr ?: ""} | Reference Answer: ${q.a}"
        }.joinToString("\n")

        return """
Evaluate this Balochistan IT Teacher government mock interview transcript.

QUESTIONS LIST (with reference answers):
$referenceBlock

FULL ORDERED TRANSCRIPT (may mix English and Urdu):
${transcript.ifBlank { "(No spoken transcript recorded — candidate ended early or microphone captured no speech.)" }}

INSTRUCTIONS:
1. Judge strictly by meaning across English, Urdu, or mixed speech. Never penalize accent, pronunciation, or switching between English and Urdu.
2. Skip any questions from the list that were NEVER asked during the interview; only include asked questions in per_question. If the transcript is empty or no questions were clearly answered, include the first opening question as "missing" with score_0_5 = 0 and constructive feedback.
3. For each asked question, return:
   - id (exact id from the list)
   - question (clean English question text)
   - candidate_answer_summary (1-2 sentence summary of what the candidate actually said)
   - score_0_5 (integer 0 to 5)
   - verdict ("correct", "partial", or "missing")
   - what_was_missing (specific missing points, or "None" if complete)
   - model_answer (concise ideal English model answer)
4. Compute overall_score_0_100 (0 to 100), strengths (up to 4 bullet items), top_3_improvements (up to 3 actionable items), and communication_notes (short paragraph on clarity, confidence, and composure).
        """.trimIndent()
    }

    /** The generateContent request body: prompt + system instruction + JSON schema. */
    fun buildRequestBody(prompt: String): String =
        JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", prompt))),
                ),
            )
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", SYSTEM_INSTRUCTION))))
            .put("generationConfig", JSONObject().put("responseMimeType", "application/json").put("responseSchema", responseSchema()))
            .toString()

    private fun responseSchema(): JSONObject = JSONObject()
        .put("type", "OBJECT")
        .put(
            "properties",
            JSONObject()
                .put("overall_score_0_100", JSONObject().put("type", "INTEGER"))
                .put(
                    "per_question",
                    JSONObject()
                        .put("type", "ARRAY")
                        .put(
                            "items",
                            JSONObject()
                                .put("type", "OBJECT")
                                .put(
                                    "properties",
                                    JSONObject()
                                        .put("id", JSONObject().put("type", "STRING"))
                                        .put("question", JSONObject().put("type", "STRING"))
                                        .put("candidate_answer_summary", JSONObject().put("type", "STRING"))
                                        .put("score_0_5", JSONObject().put("type", "INTEGER"))
                                        .put(
                                            "verdict",
                                            JSONObject()
                                                .put("type", "STRING")
                                                .put("enum", JSONArray().put("correct").put("partial").put("missing")),
                                        )
                                        .put("what_was_missing", JSONObject().put("type", "STRING"))
                                        .put("model_answer", JSONObject().put("type", "STRING")),
                                )
                                .put(
                                    "required",
                                    JSONArray()
                                        .put("id").put("question").put("candidate_answer_summary")
                                        .put("score_0_5").put("verdict").put("what_was_missing").put("model_answer"),
                                ),
                        ),
                )
                .put("strengths", JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING")))
                .put("top_3_improvements", JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING")))
                .put("communication_notes", JSONObject().put("type", "STRING")),
        )
        .put(
            "required",
            JSONArray()
                .put("overall_score_0_100").put("per_question").put("strengths")
                .put("top_3_improvements").put("communication_notes"),
        )

    /** Tolerant JSON → result: a misbehaving model degrades to 0s, never crashes. */
    fun parseResult(json: String): ScorecardResult {
        val obj = JSONObject(json)
        val perQuestion = obj.optJSONArray("per_question") ?: JSONArray()
        return ScorecardResult(
            overallScore = obj.optInt("overall_score_0_100").coerceIn(0, 100),
            perQuestion = (0 until perQuestion.length()).map { i ->
                val q = perQuestion.getJSONObject(i)
                ScorecardQuestionResult(
                    id = q.optString("id"),
                    question = q.optString("question"),
                    candidateAnswerSummary = q.optString("candidate_answer_summary"),
                    score = q.optInt("score_0_5").coerceIn(0, 5),
                    verdict = when (q.optString("verdict").lowercase()) {
                        "correct" -> ScorecardQuestionResult.Verdict.CORRECT
                        "partial" -> ScorecardQuestionResult.Verdict.PARTIAL
                        else -> ScorecardQuestionResult.Verdict.MISSING
                    },
                    whatWasMissing = q.optString("what_was_missing"),
                    modelAnswer = q.optString("model_answer"),
                )
            },
            strengths = obj.optJSONArray("strengths")?.let { arr ->
                (0 until arr.length()).map { arr.optString(it) }
            } ?: emptyList(),
            top3Improvements = obj.optJSONArray("top_3_improvements")?.let { arr ->
                (0 until arr.length()).map { arr.optString(it) }
            } ?: emptyList(),
            communicationNotes = obj.optString("communication_notes"),
        )
    }

    /** Pulls the text payload out of a generateContent response. */
    fun extractText(responseJson: String): String {
        val candidates = JSONObject(responseJson).optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts") ?: return ""
        return (0 until parts.length())
            .map { parts.getJSONObject(it) }
            .mapNotNull { it.optString("text").takeIf { text -> text.isNotBlank() } }
            .joinToString("\n")
    }
}

/** Thin HTTP binding; the user's own key goes in the query string, as usual. */
class ScorecardClient(private val apiKey: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS) // the judgement call can think
        .build()

    /** @return the parsed scorecard, or an error message (quota/key/network). */
    suspend fun score(
        transcript: String,
        questions: List<InterviewQuestion>,
        model: String = ScorecardService.MODEL,
    ): Result<ScorecardResult> {
        val prompt = ScorecardService.buildPrompt(transcript, questions)
        val body = ScorecardService.buildRequestBody(prompt)
            .toRequestBody(JSON_MEDIA)
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey")
            .post(body)
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val message = runCatching { JSONObject(text).optString("message") }.getOrNull()
                    error(scorecardErrorMessage(text, message))
                }
                ScorecardService.parseResult(ScorecardService.extractText(text))
            }
        }
    }

    private fun scorecardErrorMessage(body: String, apiMessage: String?): String {
        val classified = LiveProtocol.classifyError(apiMessage ?: body)
        return when (classified) {
            LiveProtocol.ErrorCode.QUOTA_EXCEEDED -> "Your key's free quota is used up — the scorecard needs one text call. Try again later or use another key."
            LiveProtocol.ErrorCode.MISSING_KEY -> "That Gemini API key didn't work — check it in settings."
            LiveProtocol.ErrorCode.MODEL_NOT_FOUND -> "The scoring model is unavailable on your key: $apiMessage"
            LiveProtocol.ErrorCode.LIVE_ERROR -> apiMessage ?: "Scoring failed."
        }
    }

    private companion object {
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}