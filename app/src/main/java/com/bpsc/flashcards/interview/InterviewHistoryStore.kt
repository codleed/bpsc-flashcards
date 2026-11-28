package com.bpsc.flashcards.interview

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Every interview you've given, on the device: settings, the script, the
 * scorecard. One JSON file, newest first. The serializers are pure — the
 * storage itself works fully offline and never reads a network or Firestore
 * quota.
 */
class InterviewHistoryStore(context: Context) {

    private val file = File(context.applicationContext.filesDir, "interview-history.json")

    suspend fun list(): List<StoredInterview> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext emptyList()
        runCatching { decodeHistory(file.readText()) }.getOrElse { emptyList() }
    }

    suspend fun save(interview: StoredInterview) = withContext(Dispatchers.IO) {
        val current = list().toMutableList()
        current += interview
        writeAll(current)
        Unit
    }

    suspend fun delete(savedAt: Long) = withContext(Dispatchers.IO) {
        writeAll(list().filterNot { it.savedAt == savedAt })
        Unit
    }

    private fun writeAll(interviews: List<StoredInterview>) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(encodeHistory(interviews))
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }
}

/** Newest first — the list screen shows the latest attempt on top. */
fun List<StoredInterview>.sortedByRecency(): List<StoredInterview> =
    sortedByDescending { it.savedAt }

fun encodeHistory(interviews: List<StoredInterview>): String {
    val arr = JSONArray()
    for (interview in interviews) {
        val scorecard = interview.scorecard
        val perQuestion = JSONArray()
        for (q in scorecard.perQuestion) {
            perQuestion.put(
                JSONObject()
                    .put("id", q.id)
                    .put("question", q.question)
                    .put("candidate_answer_summary", q.candidateAnswerSummary)
                    .put("score_0_5", q.score)
                    .put("verdict", q.verdict.name.lowercase())
                    .put("what_was_missing", q.whatWasMissing)
                    .put("model_answer", q.modelAnswer),
            )
        }
        val questions = JSONArray()
        for (q in interview.questions) {
            questions.put(
                JSONObject()
                    .put("id", q.id)
                    .put("deckId", q.deckId)
                    .put("deckTitle", q.deckTitle)
                    .put("deckTitleUr", q.deckTitleUr ?: JSONObject.NULL)
                    .put("tag", q.tag.name)
                    .put("n", q.n)
                    .put("q", q.q)
                    .put("a", q.a)
                    .put("qUr", q.qUr ?: JSONObject.NULL)
                    .put("aUr", q.aUr ?: JSONObject.NULL)
                    .put("timesAsked", q.timesAsked)
                    .put("weight", q.weight)
                    .put("isOpening", q.isOpening)
                    .put("isClosing", q.isClosing),
            )
        }
        arr.put(
            JSONObject()
                .put("savedAt", interview.savedAt)
                .put("duration", interview.duration.name)
                .put("langMode", interview.langMode.name)
                .put(
                    "scorecard",
                    JSONObject()
                        .put("overall_score_0_100", scorecard.overallScore)
                        .put("per_question", perQuestion)
                        .put("strengths", JSONArray(scorecard.strengths))
                        .put("top_3_improvements", JSONArray(scorecard.top3Improvements))
                        .put("communication_notes", scorecard.communicationNotes),
                )
                .put("questions", questions),
        )
    }
    return JSONObject().put("interviews", arr).toString()
}

fun decodeHistory(json: String): List<StoredInterview> {
    val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
    val arr = root.optJSONArray("interviews") ?: return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        val scorecardObj = obj.optJSONObject("scorecard") ?: return@mapNotNull null
        val perQuestionArr = scorecardObj.optJSONArray("per_question") ?: JSONArray()
        val perQuestion = (0 until perQuestionArr.length()).mapNotNull { j ->
            val q = perQuestionArr.optJSONObject(j) ?: return@mapNotNull null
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
        }
        val questionsArr = obj.optJSONArray("questions") ?: JSONArray()
        val questions = (0 until questionsArr.length()).mapNotNull { j ->
            val q = questionsArr.optJSONObject(j) ?: return@mapNotNull null
            val tag = runCatching { DeckTag.valueOf(q.optString("tag")) }.getOrNull() ?: return@mapNotNull null
            InterviewQuestion(
                id = q.optString("id"),
                deckId = q.optInt("deckId"),
                deckTitle = q.optString("deckTitle"),
                deckTitleUr = q.optStringOrNull("deckTitleUr"),
                tag = tag,
                n = q.optInt("n"),
                q = q.optString("q"),
                a = q.optString("a"),
                qUr = q.optStringOrNull("qUr"),
                aUr = q.optStringOrNull("aUr"),
                timesAsked = q.optInt("timesAsked"),
                weight = q.optInt("weight", 1),
                isOpening = q.optBoolean("isOpening"),
                isClosing = q.optBoolean("isClosing"),
            )
        }
        StoredInterview(
            savedAt = obj.optLong("savedAt"),
            duration = runCatching { DurationMinutes.valueOf(obj.optString("duration")) }
                .getOrNull() ?: DurationMinutes.SEVEN,
            langMode = runCatching { LangMode.valueOf(obj.optString("langMode")) }
                .getOrNull() ?: LangMode.FOLLOW_ME,
            scorecard = ScorecardResult(
                overallScore = scorecardObj.optInt("overall_score_0_100").coerceIn(0, 100),
                perQuestion = perQuestion,
                strengths = scorecardObj.optJSONArray("strengths")?.let { arr2 ->
                    (0 until arr2.length()).map { arr2.optString(it) }
                } ?: emptyList(),
                top3Improvements = scorecardObj.optJSONArray("top_3_improvements")?.let { arr2 ->
                    (0 until arr2.length()).map { arr2.optString(it) }
                } ?: emptyList(),
                communicationNotes = scorecardObj.optString("communication_notes"),
            ),
            questions = questions,
        )
    }.sortedByRecency()
}

private fun JSONObject.optStringOrNull(key: String): String? =
    if (isNull(key)) null else optString(key).ifBlank { null }