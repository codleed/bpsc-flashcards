package com.bpsc.flashcards.interview

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wire-format tests: the app talks to Gemini directly, so shapes must be exact. */
class LiveProtocolTest {

    private val instruction = SystemInstructions.build(
        listOf(
            InterviewQuestion(
                id = "opening-1", deckId = -1, deckTitle = "Introduction", deckTitleUr = "تعارف",
                tag = DeckTag.MIXED, n = 0,
                q = "Tell us about yourself.", a = "A concise introduction.", qUr = "تعارف۔", aUr = "مختصر تعارف۔",
                isOpening = true,
            ),
        ),
        LangMode.FOLLOW_ME,
    )

    @Test
    fun `setup message carries audio, instruction, voice, tools, transcriptions`() {
        val setup = JSONObject(LiveProtocol.setupMessage("gemini-test-model", instruction, "Kore"))
            .getJSONObject("setup")
        assertEquals("models/gemini-test-model", setup.getString("model"))

        val gen = setup.getJSONObject("generationConfig")
        assertEquals("AUDIO", gen.getJSONArray("responseModalities").getString(0))
        assertEquals("Kore", gen.getJSONObject("speechConfig").getJSONObject("voiceConfig")
            .getJSONObject("prebuiltVoiceConfig").getString("voiceName"))

        val systemText = setup.getJSONObject("systemInstruction").getJSONArray("parts")
            .getJSONObject(0).getString("text")
        assertTrue(systemText.contains("Tell us about yourself."))
        assertTrue(systemText.contains("opening-1"))
        assertTrue(systemText.contains("Follow the candidate"))

        val tool = setup.getJSONArray("tools").getJSONObject(0)
            .getJSONArray("functionDeclarations").getJSONObject(0)
        assertEquals("report_progress", tool.getString("name"))
        assertEquals("STRING", tool.getJSONObject("parameters").getJSONObject("properties")
            .getJSONObject("question_id").getString("type"))
        assertEquals("question_id", tool.getJSONObject("parameters").getJSONArray("required").getString(0))

        assertTrue(setup.has("inputAudioTranscription"))
        assertTrue(setup.has("outputAudioTranscription"))
        assertTrue(setup.getJSONObject("contextWindowCompression").has("slidingWindow"))
        assertFalse(setup.getJSONObject("sessionResumption").has("handle"))
    }

    @Test
    fun `resumed setup carries the handle and compression can be skipped`() {
        val setup = JSONObject(
            LiveProtocol.setupMessage("m", instruction, "Puck", resumeHandle = "abc123", contextCompression = false),
        ).getJSONObject("setup")
        assertEquals("abc123", setup.getJSONObject("sessionResumption").getString("handle"))
        assertFalse(setup.has("contextWindowCompression"))
    }

    @Test
    fun `audio and wrap-up messages use the realtime input shape`() {
        val audio = JSONObject(LiveProtocol.audioMessage("QUJD"))
        val realtime = audio.getJSONObject("realtimeInput").getJSONObject("audio")
        assertEquals("QUJD", realtime.getString("data"))
        assertEquals("audio/pcm;rate=16000", realtime.getString("mimeType"))

        val text = JSONObject(LiveProtocol.clientTextMessage("WRAP_UP"))
        val content = text.getJSONObject("clientContent")
        assertTrue(content.getBoolean("turnComplete"))
        assertEquals("WRAP_UP", content.getJSONArray("turns").getJSONObject(0)
            .getJSONArray("parts").getJSONObject(0).getString("text"))
    }

    @Test
    fun `tool response acknowledges the call`() {
        val response = JSONObject(LiveProtocol.toolResponse("call-7"))
        val fn = response.getJSONObject("toolResponse").getJSONArray("functionResponses").getJSONObject(0)
        assertEquals("call-7", fn.getString("id"))
        assertEquals("report_progress", fn.getString("name"))
        assertTrue(fn.getJSONObject("response").getBoolean("ok"))
    }

    @Test
    fun `server messages parse to their events`() {
        assertEquals(
            ServerMessage.SetupComplete,
            LiveProtocol.parse("""{"setupComplete":{}}"""),
        )
        val audio = LiveProtocol.parse(
            """{"serverContent":{"modelTurn":{"parts":[{"inlineData":{"data":"UElDSg==","mimeType":"audio/pcm;rate=24000"}}]}}}""",
        )
        assertEquals(ServerMessage.Audio("UElDSg=="), audio)

        assertEquals(
            ServerMessage.InputTranscript("my answer"),
            LiveProtocol.parse("""{"serverContent":{"inputTranscription":{"text":"my answer"}}}"""),
        )
        assertEquals(
            ServerMessage.OutputTranscript("next question"),
            LiveProtocol.parse("""{"serverContent":{"outputTranscription":{"text":"next question"}}}"""),
        )
        assertEquals(
            ServerMessage.TurnComplete,
            LiveProtocol.parse("""{"serverContent":{"turnComplete":true}}"""),
        )
        assertEquals(
            ServerMessage.Interrupted,
            LiveProtocol.parse("""{"serverContent":{"interrupted":true}}"""),
        )
        val toolCall = LiveProtocol.parse(
            """{"toolCall":{"functionCalls":[{"id":"c1","name":"report_progress","args":{"question_id":"5-12"}}]}}""",
        ) as ServerMessage.ToolCall
        assertEquals("c1", toolCall.id)
        assertEquals("report_progress", toolCall.name)
        assertEquals("5-12", toolCall.questionId)
        assertEquals(
            ServerMessage.GoAway(30),
            LiveProtocol.parse("""{"goAway":{"timeLeft":"30s"}}"""),
        )
        assertEquals(
            ServerMessage.GoAway(10),
            LiveProtocol.parse("""{"goAway":{"timeLeft":10}}"""),
        )
        assertEquals(
            ServerMessage.GoAway(null),
            LiveProtocol.parse("""{"goAway":{}}"""),
        )
        assertEquals(
            ServerMessage.Resumable("handle-9"),
            LiveProtocol.parse("""{"sessionResumptionUpdate":{"resumable":true,"newHandle":"handle-9"}}"""),
        )
        assertTrue(LiveProtocol.parse("""{"serverContent":{"turnComplete":false}}""") is ServerMessage.Unknown)
    }

    @Test
    fun `errors are classified the way the prototype does`() {
        assertEquals(LiveProtocol.ErrorCode.QUOTA_EXCEEDED, LiveProtocol.classifyError("429 Too Many Requests"))
        assertEquals(LiveProtocol.ErrorCode.QUOTA_EXCEEDED, LiveProtocol.classifyError("RESOURCE_EXHAUSTED: quota"))
        assertEquals(LiveProtocol.ErrorCode.MODEL_NOT_FOUND, LiveProtocol.classifyError("404 models/x is not found"))
        assertEquals(LiveProtocol.ErrorCode.MISSING_KEY, LiveProtocol.classifyError("API key not valid. Please pass a valid API key."))
        assertEquals(LiveProtocol.ErrorCode.LIVE_ERROR, LiveProtocol.classifyError("connection reset"))
    }

    /**
     * The real close OkHttp reports for a rejected key. It used to be dropped
     * on the floor (no onClosing override), which left the app spinning on
     * "connecting" with no message; it must classify as a key problem.
     */
    @Test
    fun `the live api close reason for a bad key classifies as a key problem`() {
        assertEquals(
            LiveProtocol.ErrorCode.MISSING_KEY,
            LiveProtocol.classifyError("API key not valid. Please pass a valid API key."),
        )
        assertEquals(
            LiveProtocol.ErrorCode.MODEL_NOT_FOUND,
            LiveProtocol.classifyError("models/gemini-3.8-live is not found or does not support the requested operation."),
        )
        // A close with no reason at all is a drop, not a key problem.
        assertEquals(LiveProtocol.ErrorCode.LIVE_ERROR, LiveProtocol.classifyError(""))
    }

    @Test
    fun `system instruction guards the reference answers and names the wrap up`() {
        assertTrue(instruction.contains("Never read them out or reveal them"))
        assertTrue(instruction.contains("WRAP_UP"))
        assertTrue(instruction.contains("report_progress"))
        val urdu = SystemInstructions.build(emptyList(), LangMode.URDU)
        assertTrue(urdu.contains("polite formal Urdu"))
        val english = SystemInstructions.build(emptyList(), LangMode.ENGLISH)
        assertTrue(english.contains("switch to Urdu if the candidate asks"))
    }
}