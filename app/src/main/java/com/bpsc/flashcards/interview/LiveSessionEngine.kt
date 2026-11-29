package com.bpsc.flashcards.interview

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.SystemClock
import android.util.Log
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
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
import okio.ByteString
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

    private val tag = "BPSC"

    private val _state = MutableStateFlow(InterviewUiState())
    val state: StateFlow<InterviewUiState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS) // keep the connection through mobile NATs
        .build()

    @Volatile private var ws: WebSocket? = null
    private var recorder: AudioRecord? = null
    private var player: AudioTrack? = null
    private var micJob: kotlinx.coroutines.Job? = null
    private var speakerJob: kotlinx.coroutines.Job? = null
    private val audioQueue = Channel<ByteArray>(Channel.UNLIMITED)

    @Volatile private var modelIndex = 0
    @Volatile private var resumeHandle: String? = null
    @Volatile private var setupComplete = false
    @Volatile private var closedIntentionally = false
    /**
     * While this is in the future the panel is still speaking (or its voice is
     * still queued in the speaker buffer), so the mic must not be streamed:
     * otherwise the server hears the panel through the loudspeaker, treats it as
     * the candidate, and cuts the panel off mid-sentence.
     */
    @Volatile private var panelBusyUntil = 0L
    private var framesWritten = 0L
    private var script: List<InterviewQuestion> = emptyList()
    private var langMode: LangMode = LangMode.FOLLOW_ME
    private var voice: String = LiveModels.DEFAULT_VOICE
    @Volatile private var connectWatchdog: Job? = null

    /**
     * Reconnects are bounded. A server that accepts then immediately drops us
     * must not spin us in a silent reopen loop on "connecting"; once the budget
     * is spent we say what happened. Reset when a session actually comes up.
     */
    @Volatile private var reconnectAttempts = 0

    fun start(questions: List<InterviewQuestion>, langMode: LangMode, voice: String) {
        script = questions
        this.langMode = langMode
        this.voice = voice
        // Publish the panel's script so progress tracking and the on-screen
        // question have something to resolve against once connected.
        _state.value = _state.value.copy(questions = questions, langMode = langMode)
        emit(InterviewEvent.Connecting(LiveModels.CHAIN[modelIndex]))
        Log.d(tag, "start: apiKeyPresent=${apiKey.isNotBlank()} apiKeyLen=${apiKey.length} questions=${questions.size} model=${LiveModels.DEFAULT_MODEL}")
        openSocket(LiveModels.DEFAULT_MODEL, resumeHandle = null)
        startConnectWatchdog()
    }

    /**
     * The Live API answers the setup with either `setupComplete` or a close.
     * A server that never answers (dead link, captive portal, a key that is
     * rejected before it says why) used to leave the screen spinning on
     * "connecting" forever; this gives it a hard, readable limit instead.
     */
    private fun startConnectWatchdog() {
        connectWatchdog?.cancel()
        connectWatchdog = scope.launch {
            delay(CONNECT_TIMEOUT_MS)
            Log.d(tag, "watchdog fired: setupComplete=$setupComplete closed=$closedIntentionally error=${_state.value.error}")
            if (!closedIntentionally && !setupComplete && _state.value.error == null) {
                fail("The panel never answered. Check your internet connection or API key and try again.")
            }
        }
    }

    /** Tells the panel to wrap up: closing question, thanks, "that concludes…". */
    fun wrapUp() {
        ws?.send(LiveProtocol.clientTextMessage(LiveProtocol.WRAP_UP))
        emit(InterviewEvent.WrappingUp)
    }

    /** Ends the interview: mic off, connection closed, final state ready to score. */
    fun stop() {
        if (closedIntentionally) return // idempotent: screen and engine can both stop
        closedIntentionally = true
        connectWatchdog?.cancel()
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

    private fun openSocket(model: String, resumeHandle: String?) {
        // Each socket starts unproven: the reconnect watchdog must cover it.
        setupComplete = false
        val instruction = SystemInstructions.build(script, langMode)
        val setup = LiveProtocol.setupMessage(model, instruction, voice, resumeHandle)
        val socket = runCatching {
            val request = Request.Builder().url(LiveModels.webSocketUrl(apiKey)).build()
            Log.d(tag, "openSocket model=$model host=${request.url.host} scheme=${request.url.scheme}")
            client.newWebSocket(request, object : WebSocketListener() {

                override fun onOpen(webSocket: WebSocket, response: Response) {
                    Log.d(tag, "onOpen code=${response.code}")
                    val sent = webSocket.send(setup)
                    Log.d(tag, "setup sent=$sent len=${setup.length}")
                    Log.d(tag, "setup json=$setup")
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    Log.d(tag, "onMessage len=${text.length} ${text.take(160)}")
                    handleServerMessage(webSocket, text)
                }

                /**
                 * The Live API answers in **binary** frames, not text ones: a
                 * client that only overrides the String overload hears nothing
                 * and sits on "connecting" until the watchdog fires. Both
                 * overloads must land in the same handler.
                 */
                override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                    val text = bytes.utf8()
                    Log.d(tag, "onMessage(binary) len=${text.length} ${text.take(160)}")
                    handleServerMessage(webSocket, text)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    Log.d(tag, "onFailure ${t.javaClass.simpleName}: ${t.message} resp=${response?.code}")
                    if (closedIntentionally || webSocket !== ws) return
                    val message = t.message?.takeIf { it.isNotBlank() }
                        ?: response?.message?.takeIf { it.isNotBlank() }
                        ?: "Live session failed"
                    handleServerClosed(webSocket, ABNORMAL_CLOSE, message)
                }

                /**
                 * The server ended the session — this is how the Live API reports
                 * "API key not valid", a model the key has no access to, an exhausted
                 * quota, or its own `goAway`. OkHttp delivers that here, not to
                 * onFailure/onClosed; ignoring it left the interview hanging on
                 * "connecting" with nothing to show the user. [onClosed] then
                 * follows once the close handshake finishes.
                 */
                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    Log.d(tag, "onClosing code=$code reason=$reason")
                    if (closedIntentionally || webSocket !== ws) return
                    // Echo the close so the socket is actually released, then decide
                    // what the server was telling us.
                    runCatching { webSocket.close(NORMAL_CLOSE_CODE, null) }
                    handleServerClosed(webSocket, code, reason)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    Log.d(tag, "onClosed code=$code reason=$reason")
                    if (closedIntentionally || webSocket !== ws) return
                    handleServerClosed(webSocket, code, reason)
                }
            })
        }.getOrElse {
            // A malformed URL or a client-side refusal to open must not spin silently.
            Log.d(tag, "openSocket threw ${it.javaClass.simpleName}: ${it.message}")
            fail("Couldn't open a connection to the panel. Check your API key and internet connection.")
            null
        }
        if (socket != null) ws = socket
    }

    /**
     * The one place every shutdown route lands: a bad key, a model the key
     * cannot reach, a used-up quota, a `goAway`, or a plain drop. Falls through
     * the model chain while the key is still good, resumes the session when the
     * server hands us a handle, and otherwise says what happened in words the
     * candidate can act on.
     *
     * One close, one decision: only the live socket counts, and once its close
     * is handled it is detached so OkHttp's [WebSocketListener.onClosed], which
     * follows the echoed close in [WebSocketListener.onClosing], cannot re-fire
     * this (that double-handling used to skip a model / open two sockets).
     */
    private fun handleServerClosed(webSocket: WebSocket, code: Int, reason: String) {
        Log.d(tag, "handleServerClosed code=$code reason=$reason classify=${LiveProtocol.classifyError(reason)}")
        if (closedIntentionally) return
        if (webSocket !== ws) return
        ws = null
        when (LiveProtocol.classifyError(reason)) {
            LiveProtocol.ErrorCode.MODEL_NOT_FOUND ->
                if (!setupComplete && modelIndex + 1 < LiveModels.CHAIN.size && canReconnect()) {
                    modelIndex += 1
                    reconnectAttempts += 1
                    emit(InterviewEvent.Connecting(LiveModels.CHAIN[modelIndex]))
                    openSocket(LiveModels.CHAIN[modelIndex], resumeHandle)
                    startConnectWatchdog()
                } else {
                    fail("That live model isn't available on your key right now. Try another key or later.")
                }

            LiveProtocol.ErrorCode.MISSING_KEY ->
                fail("That Gemini API key didn't work — check it in settings.")

            LiveProtocol.ErrorCode.QUOTA_EXCEEDED ->
                fail("Your Gemini key's free quota is used up for now — try again later.")

            LiveProtocol.ErrorCode.LIVE_ERROR -> {
                val handle = resumeHandle
                if (handle != null && canReconnect()) {
                    // goAway: the same panel, same questions, picked back up.
                    reconnectAttempts += 1
                    openSocket(LiveModels.CHAIN[modelIndex], handle)
                    startConnectWatchdog()
                } else if (code == NORMAL_CLOSE_CODE) {
                    stop()
                } else {
                    fail(reason.ifBlank { "The interview connection dropped." })
                }
            }
        }
    }

    /** A reopened socket still has to beat the clock; never loop forever. */
    private fun canReconnect(): Boolean = reconnectAttempts < MAX_RECONNECT_ATTEMPTS

    private fun handleServerMessage(webSocket: WebSocket, text: String) {
        if (closedIntentionally || webSocket !== ws) return // ignore a replaced socket's stragglers
        when (val message = LiveProtocol.parse(text)) {
            ServerMessage.SetupComplete -> {
                Log.d(tag, "SetupComplete -> live")
                setupComplete = true
                reconnectAttempts = 0
                connectWatchdog?.cancel()
                emit(InterviewEvent.Connected(LiveModels.CHAIN[modelIndex], resumed = resumeHandle != null))
                startAudio()
                // A fresh session has not been greeted yet; the model waits for
                // the candidate (the prototype sends the same opening turn). On a
                // resumed session the panel already has its context, so don't
                // make it start over.
                if (resumeHandle == null) {
                    val sent = webSocket.send(LiveProtocol.clientTextMessage(LiveProtocol.BEGIN))
                    Log.d(tag, "begin turn sent=$sent")
                }
            }
            is ServerMessage.Audio -> {
                // Close the mic as soon as the panel starts: its voice is about to
                // come out of the loudspeaker and must not be fed back.
                panelBusyUntil = maxOf(panelBusyUntil, SystemClock.elapsedRealtime() + MIC_ECHO_TAIL_MS)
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
        Log.d(tag, "fail: $message")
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
        // VOICE_COMMUNICATION is the VoIP path: the platform's echo canceller is
        // tuned for exactly this — the panel's own voice coming back through the
        // loudspeaker. A plain MIC capture hears the panel, the server treats it
        // as the candidate talking, and interrupts the panel mid-sentence.
        //
        // Without RECORD_AUDIO the constructor itself throws; don't let that kill
        // the coroutine silently (and don't crash), but say so: a session with a
        // dead mic looks like the panel ignoring the candidate.
        val record = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                LiveModels.INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuffer, CHUNK_BYTES) * 2,
            )
        }.getOrNull()
        if (record == null) {
            fail("The microphone is off — allow microphone access for this app and try again.")
            return
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record.release() }
            fail("The microphone is unavailable — close other apps using it and retry.")
            return
        }
        recorder = record
        // Hardware AEC where the device offers it; harmless when it doesn't.
        val echoCanceller = runCatching {
            AcousticEchoCanceler.create(record.audioSessionId)?.also { it.enabled = true }
        }.getOrNull()
        val noiseSuppressor = runCatching {
            NoiseSuppressor.create(record.audioSessionId)?.also { it.enabled = true }
        }.getOrNull()
        Log.d(tag, "mic aec=${echoCanceller?.enabled} ns=${noiseSuppressor?.enabled}")

        record.startRecording()
        val chunk = ByteArray(CHUNK_BYTES)
        try {
            while (scope.isActive) {
                val read = record.read(chunk, 0, chunk.size)
                if (read <= 0) break
                // Half-duplex guard: while the panel's audio is still queued in the
                // speaker buffer, the mic only hears the phone. Keep draining the
                // recorder so the next chunk is fresh, but don't send the echo.
                if (SystemClock.elapsedRealtime() < panelBusyUntil) continue
                val data = chunk.copyOf(read)
                runCatching {
                    ws?.send(LiveProtocol.audioMessage(Base64.encodeToString(data, Base64.NO_WRAP)))
                }
            }
        } finally {
            runCatching { echoCanceller?.release() }
            runCatching { noiseSuppressor?.release() }
            runCatching { record.stop() }
            runCatching { record.release() }
        }
    }

    private suspend fun pumpSpeakers() {
        while (scope.isActive) {
            val chunk = audioQueue.receiveCatching().getOrNull() ?: break
            val track = player ?: createPlayer().also { player = it }
            runCatching { track.write(chunk, 0, chunk.size) }
            framesWritten += chunk.size / 2
            // How much of what we queued is still waiting to be played: the mic
            // stays closed until the speaker is quiet again (plus a short tail
            // for the room's reverb). The track can already be released (engine
            // stopped / panel audio flushed) — that must not crash the app.
            val played = runCatching { track.playbackHeadPosition.toLong() and 0xFFFF_FFFFL }
                .getOrElse { framesWritten }
            val pendingFrames = (framesWritten - played).coerceAtLeast(0)
            panelBusyUntil = SystemClock.elapsedRealtime() +
                pendingFrames * 1_000 / LiveModels.OUTPUT_SAMPLE_RATE +
                MIC_ECHO_TAIL_MS
        }
    }

    private fun createPlayer(): AudioTrack {
        val minBuffer = AudioTrack.getMinBufferSize(
            LiveModels.OUTPUT_SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
        )
        framesWritten = 0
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

        /** A healthy Live API session is ready in a couple of seconds. */
        const val CONNECT_TIMEOUT_MS = 20_000L

        /** OkHttp close codes we read to tell "session over" from "it broke". */
        const val NORMAL_CLOSE_CODE = 1000
        const val ABNORMAL_CLOSE = 1006

        /** Hard cap on reopen attempts between successful sessions. */
        const val MAX_RECONNECT_ATTEMPTS = 4

        /**
         * Quiet time after the panel's last queued audio before the mic reopens:
         * covers the room's reverb so the tail of the panel's own voice is not
         * mistaken for the candidate.
         */
        const val MIC_ECHO_TAIL_MS = 400L
    }
}