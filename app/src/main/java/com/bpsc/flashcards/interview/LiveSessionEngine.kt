package com.bpsc.flashcards.interview

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/**
 * Runs a mock interview: opens the Live API session with the user's own key,
 * streams the mic up and the panel's voice down, tracks which question is on,
 * and keeps the transcript for the scorecard. Audio bytes touch only this file;
 * everything above it is pure Kotlin (protocol + reducer).
 *
 * Reconnects with the session-resumption handle if the connection drops, and
 * falls through the model chain if a model isn't available on the user's key.
 */
class LiveSessionEngine(private val apiKey: String) {

    private val _state = MutableStateFlow(InterviewUiState())
    val state: StateFlow<InterviewUiState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS) // keep the connection through mobile NATs
        .build()

    private var ws: WebSocket? = null
    private var recorder: AudioRecord? = null
    private var player: AudioTrack? = null
    private var micJob: kotlinx.coroutines.Job? = null
    private var speakerJob: kotlinx.coroutines.Job? = null
    private val audioQueue = Channel<ByteArray>(Channel.UNLIMITED)

    private var modelIndex = 0
    private var resumeHandle: String? = null
    private var setupComplete = false
    private var closedIntentionally = false
    private var script: List<InterviewQuestion> = emptyList()

    fun start(questions: List<InterviewQuestion>, langMode: LangMode, voice: String) {
        script = questions
        emit(InterviewEvent.Connecting(LiveModels.CHAIN[modelIndex]))
        openSocket(LiveModels.DEFAULT_MODEL, resumeHandle = null, langMode = langMode, voice = voice)
    }

    /** Tells the panel to wrap up: closing question, thanks, "that concludes…". */
    fun wrapUp() {
        ws?.send(LiveProtocol.clientTextMessage(LiveProtocol.WRAP_UP))
        emit(InterviewEvent.WrappingUp)
    }

    /** Ends the interview: mic off, connection closed, final state ready to score. */
    fun stop() {
        closedIntentionally = true
        runCatching { recorder?.stop() }
        runCatching { micJob?.cancel() }
        runCatching { speakerJob?.cancel() }
        audioQueue.close()
        runCatching { player?.pause(); player?.flush(); player?.release() }
        player = null
        ws?.close(1000, "interview ended")
        ws = null
        emit(InterviewEvent.Ended)
        scope.cancel()
    }

    // ---------------------------------------------------------------- wiring

    private fun emit(event: InterviewEvent) {
        _state.value = SessionReducer.reduce(_state.value, event)
    }

    private fun openSocket(model: String, resumeHandle: String?, langMode: LangMode, voice: String) {
        val instruction = SystemInstructions.build(script, langMode)
        val setup = LiveProtocol.setupMessage(model, instruction, voice, resumeHandle)
        val request = Request.Builder().url(LiveModels.webSocketUrl(apiKey)).build()
        ws = client.newWebSocket(request, object : WebSocketListener() {

            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(setup)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleServerMessage(webSocket, text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (closedIntentionally) return
                val message = t.message ?: response?.message ?: "Live session failed"
                when (LiveProtocol.classifyError(message)) {
                    LiveProtocol.ErrorCode.MODEL_NOT_FOUND ->
                        if (!setupComplete && modelIndex + 1 < LiveModels.CHAIN.size) {
                            modelIndex += 1
                            val next = LiveModels.CHAIN[modelIndex]
                            emit(InterviewEvent.Connecting(next))
                            openSocket(next, resumeHandle, langMode, voice)
                            return
                        } else {
                            fail(message)
                        }
                    LiveProtocol.ErrorCode.MISSING_KEY -> fail("That Gemini API key didn't work — check it in settings.")
                    LiveProtocol.ErrorCode.QUOTA_EXCEEDED -> fail("Your Gemini key's free quota is used up for now — try again later.")
                    LiveProtocol.ErrorCode.LIVE_ERROR -> fail(message)
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (closedIntentionally) return
                // Unexpected close: resume if we can, otherwise surface it.
                val handle = resumeHandle
                if (handle != null) {
                    openSocket(LiveModels.CHAIN[modelIndex], handle, langMode, voice)
                } else {
                    fail("The interview connection dropped.")
                }
            }
        })
    }

    private fun handleServerMessage(webSocket: WebSocket, text: String) {
        when (val message = LiveProtocol.parse(text)) {
            ServerMessage.SetupComplete -> {
                setupComplete = true
                emit(InterviewEvent.Connected(LiveModels.CHAIN[modelIndex], resumed = resumeHandle != null))
                startAudio()
            }
            is ServerMessage.Audio -> {
                audioQueue.trySend(Base64.decode(message.base64, Base64.NO_WRAP))
            }
            is ServerMessage.InputTranscript -> emit(InterviewEvent.CandidateSaid(message.text))
            is ServerMessage.OutputTranscript -> emit(InterviewEvent.PanelSaid(message.text))
            is ServerMessage.TurnComplete -> emit(InterviewEvent.CandidateTurnDone)
            ServerMessage.Interrupted -> {
                audioQueue.tryReceive() // drop one pending chunk; the rest drains below
                while (audioQueue.tryReceive().getOrNull() != null) { /* drained */ }
                emit(InterviewEvent.Interrupted)
            }
            is ServerMessage.ToolCall -> {
                message.questionId?.let { emit(InterviewEvent.Progress(it)) }
                runCatching {
                    webSocket.send(LiveProtocol.toolResponse(message.id, message.name))
                }
            }
            is ServerMessage.GoAway -> Unit // the close that follows resumes us with the handle
            is ServerMessage.Resumable -> resumeHandle = message.handle
            is ServerMessage.Error -> fail(message.message)
            is ServerMessage.Unknown -> Unit
        }
    }

    private fun fail(message: String) {
        emit(InterviewEvent.Failed(message))
        runCatching { stop() }
    }

    // ---------------------------------------------------------------- audio

    private fun startAudio() {
        micJob = scope.launch { pumpMic() }
        speakerJob = scope.launch { pumpSpeakers() }
    }

    private suspend fun pumpMic() {
        val minBuffer = AudioRecord.getMinBufferSize(
            LiveModels.INPUT_SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
        )
        val record = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            LiveModels.INPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuffer, CHUNK_BYTES) * 2,
        )
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            fail("The microphone is unavailable — close other apps using it and retry.")
            return
        }
        recorder = record
        record.startRecording()
        val chunk = ByteArray(CHUNK_BYTES)
        try {
            while (scope.isActive) {
                val read = record.read(chunk, 0, chunk.size)
                if (read <= 0) break
                val data = chunk.copyOf(read)
                runCatching {
                    ws?.send(LiveProtocol.audioMessage(Base64.encodeToString(data, Base64.NO_WRAP)))
                }
            }
        } finally {
            runCatching { record.stop() }
            runCatching { record.release() }
        }
    }

    private suspend fun pumpSpeakers() {
        while (scope.isActive) {
            val chunk = audioQueue.receiveCatching().getOrNull() ?: break
            val track = player ?: createPlayer().also { player = it }
            runCatching { track.write(chunk, 0, chunk.size) }
        }
    }

    private fun createPlayer(): AudioTrack {
        val minBuffer = AudioTrack.getMinBufferSize(
            LiveModels.OUTPUT_SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
        )
        return AudioTrack.Builder()
            .setAudioFormat(
                android.media.AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(LiveModels.OUTPUT_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(maxOf(minBuffer, 7200) * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
            .also {
                it.play()
            }
    }

    private companion object {
        /** ~100 ms of 16 kHz 16-bit mono audio per mic chunk. */
        const val CHUNK_BYTES = 3200
    }
}