package com.bpsc.flashcards.interview

import org.json.JSONArray
import org.json.JSONObject

/**
 * The BidiGenerateContent WebSocket protocol, ported from the prototype's
 * server (liveClient.ts) to raw JSON — the app speaks to Gemini directly with
 * the user's own key, no server in between. Pure Kotlin: every message this
 * file builds or parses is unit-tested; audio bytes never enter here.
 */
object LiveProtocol {

    const val REPORT_PROGRESS = "report_progress"
    const val WRAP_UP = "WRAP_UP"

    /**
     * The panel only starts talking when the candidate opens the floor: the
     * Live API sends `setupComplete` and then waits. The prototype sends this
     * same turn right after connecting; without it the session sits silent
     * (and the screen looks like it never left "connecting").
     */
    const val BEGIN = "Begin the interview now."

    // ---------------------------------------------------------------- client

    /** Opens the session: audio out, the panel instruction, the progress tool. */
    fun setupMessage(
        model: String,
        systemInstruction: String,
        voice: String,
        resumeHandle: String? = null,
        contextCompression: Boolean = true,
    ): String {
        val tools = JSONObject().put(
            "functionDeclarations",
            JSONArray().put(
                JSONObject()
                    .put("name", REPORT_PROGRESS)
                    .put(
                        "description",
                        "Report progress whenever the panel begins asking a new question from the ordered QUESTIONS list.",
                    )
                    .put(
                        "parameters",
                        JSONObject()
                            .put("type", "OBJECT")
                            .put(
                                "properties",
                                JSONObject().put(
                                    "question_id",
                                    JSONObject()
                                        .put("type", "STRING")
                                        .put(
                                            "description",
                                            "The exact question id from the QUESTIONS list (e.g. opening-1 or 5-12).",
                                        ),
                                ),
                            )
                            .put("required", JSONArray().put("question_id")),
                    ),
            ),
        )

        val setup = JSONObject()
            .put("model", "models/$model")
            .put(
                "generationConfig",
                JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put(
                        "speechConfig",
                        JSONObject().put(
                            "voiceConfig",
                            JSONObject().put(
                                "prebuiltVoiceConfig",
                                JSONObject().put("voiceName", voice),
                            ),
                        ),
                    ),
            )
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction))),
            )
            .put("tools", JSONArray().put(tools))
            .put("inputAudioTranscription", JSONObject())
            .put("outputAudioTranscription", JSONObject())
            .put(
                "sessionResumption",
                if (resumeHandle != null) JSONObject().put("handle", resumeHandle) else JSONObject(),
            )
        if (contextCompression) {
            setup.put("contextWindowCompression", JSONObject().put("slidingWindow", JSONObject()))
        }
        return JSONObject().put("setup", setup).toString()
    }

    /** One mic chunk: base64 PCM16 mono at 16 kHz. */
    fun audioMessage(base64Pcm: String): String =
        JSONObject()
            .put(
                "realtimeInput",
                JSONObject().put(
                    "audio",
                    JSONObject()
                        .put("data", base64Pcm)
                        .put("mimeType", LiveModels.PCM_IN_MIME),
                ),
            )
            .toString()

    /** Text from the app to the panel — the stage manager's WRAP_UP cue. */
    fun clientTextMessage(text: String): String =
        JSONObject()
            .put(
                "clientContent",
                JSONObject()
                    .put(
                        "turns",
                        JSONArray().put(
                            JSONObject()
                                .put("role", "user")
                                .put("parts", JSONArray().put(JSONObject().put("text", text))),
                        ),
                    )
                    .put("turnComplete", true),
            )
            .toString()

    /** Acknowledge a tool call so the model keeps talking. */
    fun toolResponse(callId: String, name: String = REPORT_PROGRESS): String =
        JSONObject()
            .put(
                "toolResponse",
                JSONObject().put(
                    "functionResponses",
                    JSONArray().put(
                        JSONObject()
                            .put("id", callId)
                            .put("name", name)
                            .put("response", JSONObject().put("ok", true)),
                    ),
                ),
            )
            .toString()

    // ---------------------------------------------------------------- server

    fun parse(json: String): ServerMessage {
        val obj = JSONObject(json)
        if (obj.has("setupComplete")) return ServerMessage.SetupComplete
        if (obj.has("serverContent")) return parseServerContent(obj.getJSONObject("serverContent"))
        if (obj.has("toolCall")) {
            val calls = obj.getJSONObject("toolCall").getJSONArray("functionCalls")
            if (calls.length() > 0) {
                val call = calls.getJSONObject(0)
                return ServerMessage.ToolCall(
                    id = call.optString("id"),
                    name = call.optString("name"),
                    args = call.optJSONObject("args") ?: JSONObject(),
                )
            }
        }
        if (obj.has("goAway")) {
            val ga = obj.getJSONObject("goAway")
            val raw = ga.opt("timeLeft")
            val seconds = when (raw) {
                is Number -> raw.toInt()
                is String -> Regex("(\\d+)").find(raw)?.groupValues?.get(1)?.toIntOrNull()
                else -> null
            }
            return ServerMessage.GoAway(seconds?.takeIf { it > 0 })
        }
        if (obj.has("sessionResumptionUpdate")) {
            val update = obj.getJSONObject("sessionResumptionUpdate")
            val handle = update.optString("newHandle")
            if (update.optBoolean("resumable") && handle.isNotBlank()) {
                return ServerMessage.Resumable(handle)
            }
        }
        if (obj.has("error")) {
            return ServerMessage.Error(obj.optJSONObject("error")?.optString("message").orEmpty())
        }
        return ServerMessage.Unknown(json)
    }

    private fun parseServerContent(content: JSONObject): ServerMessage {
        if (content.optBoolean("interrupted")) return ServerMessage.Interrupted
        val turn = content.optJSONObject("modelTurn")
        val audio = turn?.optJSONArray("parts")?.let { parts ->
            (0 until parts.length())
                .map { parts.getJSONObject(it) }
                .firstOrNull { it.has("inlineData") }
                ?.optJSONObject("inlineData")
                ?.optString("data")
        }
        if (!audio.isNullOrBlank()) return ServerMessage.Audio(audio)
        content.optJSONObject("inputTranscription")?.optString("text")?.takeIf { it.isNotBlank() }
            ?.let { return ServerMessage.InputTranscript(it) }
        content.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotBlank() }
            ?.let { return ServerMessage.OutputTranscript(it) }
        if (content.optBoolean("turnComplete")) return ServerMessage.TurnComplete
        return ServerMessage.Unknown(content.toString())
    }

    // ---------------------------------------------------------------- errors

    enum class ErrorCode { MISSING_KEY, QUOTA_EXCEEDED, MODEL_NOT_FOUND, LIVE_ERROR }

    /** Same classification as the prototype: quota/user-readable sentences. */
    fun classifyError(message: String): ErrorCode {
        val lower = message.lowercase()
        return when {
            lower.contains("429") || lower.contains("resource_exhausted") || lower.contains("quota") ->
                ErrorCode.QUOTA_EXCEEDED
            lower.contains("api key not valid") || lower.contains("api_key_invalid") ->
                ErrorCode.MISSING_KEY
            lower.contains("404") || lower.contains("not found") || lower.contains("not_found") ||
                lower.contains("unsupported") || lower.contains("unknown model") ->
                ErrorCode.MODEL_NOT_FOUND
            else -> ErrorCode.LIVE_ERROR
        }
    }
}

sealed interface ServerMessage {
    data object SetupComplete : ServerMessage
    /** Base64 PCM16 (24 kHz) of the panel's voice. */
    data class Audio(val base64: String) : ServerMessage
    /** What the candidate said (server transcription). */
    data class InputTranscript(val text: String) : ServerMessage
    /** What the panel said (server transcription). */
    data class OutputTranscript(val text: String) : ServerMessage
    data object TurnComplete : ServerMessage
    data object Interrupted : ServerMessage
    /** Connection ends soon; the client reconnects with the resumption handle. */
    data class GoAway(val secondsLeft: Int?) : ServerMessage
    /** New handle to resume with after a drop. */
    data class Resumable(val handle: String) : ServerMessage
    data class ToolCall(val id: String, val name: String, val args: JSONObject) : ServerMessage {
        /** The question the panel just started, when this is report_progress. */
        val questionId: String? get() = args.optString("question_id").takeIf { it.isNotBlank() }
    }

    data class Error(val message: String) : ServerMessage
    data class Unknown(val raw: String) : ServerMessage
}