package com.bpsc.flashcards.interview

/** Live API model chain and connection endpoint, mirroring the prototype. */
object LiveModels {

    /**
     * Tried in order; a model that 404s (not available on the user's key) falls
     * through to the next, so interviews survive model deprecations.
     */
    val CHAIN = listOf(
        "gemini-3.1-flash-live-preview",
        "gemini-2.5-flash-native-audio-preview-12-2025",
        "gemini-3.8-live",
    )

    val DEFAULT_MODEL = CHAIN.first()

    const val DEFAULT_VOICE = "Zephyr"

    /** The WebSocket the app opens directly with the user's own key (BYO model). */
    fun webSocketUrl(apiKey: String): String =
        "wss://generativelanguage.googleapis.com/ws/" +
            "google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent" +
            "?key=$apiKey"

    const val PCM_IN_MIME = "audio/pcm;rate=16000"
    const val OUTPUT_SAMPLE_RATE = 24_000
    const val INPUT_SAMPLE_RATE = 16_000
}