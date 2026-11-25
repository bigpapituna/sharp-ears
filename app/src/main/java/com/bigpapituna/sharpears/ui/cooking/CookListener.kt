package com.bigpapituna.sharpears.ui.cooking

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.engine.cooking.CookCommand

/** What the session's voice control is doing, for the mic chip. */
enum class EarState { STARTING, LISTENING, PAUSED, OFF }

/**
 * The cooking session's ears: Android's SpeechRecognizer listening for "next", "done", "repeat" and "how long" (the
 * Dictation pattern: on-device where the phone has one, never asked to use the network on purpose). It owns the mic for the
 * session; piano's MicInput is never started on this screen. Recognition stops itself after each phrase, so it starts
 * again after every result and after a quiet spell (no match, speech timeout). Any other error turns it [EarState.OFF] for
 * the session, logged once, no dialog: the buttons carry on. [pause] while the app's own voice talks (the speaker is next
 * to the mic), [resume] after. [release] on leaving. cook-play: [parse] reads each phrase (CookCommand.of with the words of
 * the card on screen, so a card's answers are heard only while it waits for one).
 */
class CookListener(private val context: Context, private val parse: (String) -> CookCommand? = { CookCommand.of(it) },
                   private val onCommand: (CookCommand, String) -> Unit) {
    var state by mutableStateOf(EarState.STARTING)
        private set
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var paused = false
    private var generation = 0      // a result from a listen that a pause cut off is dropped
    private var retries = 0         // client or busy errors in a row

    /** Starts listening when the phone can and the mic is allowed; otherwise [EarState.OFF] at once. */
    fun open(micAllowed: Boolean) {
        val any = runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
        val onDevice = Build.VERSION.SDK_INT >= 33 && runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
        Log.d(TAG, "cook: recognizer isRecognitionAvailable=$any onDevice=$onDevice mic=${if (micAllowed) "allowed" else "not allowed"}")
        if (!micAllowed || !(any || onDevice)) { off(if (!micAllowed) "no mic permission" else "no recognizer on this phone"); return }
        canFallBack = onDevice && any
        create(onDevice)
    }

    private var canFallBack = false

    private var onDevice = false

    private fun create(onDevice: Boolean) {
        this.onDevice = onDevice
        recognizer = runCatching { if (onDevice && Build.VERSION.SDK_INT >= 33) SpeechRecognizer.createOnDeviceSpeechRecognizer(context) else SpeechRecognizer.createSpeechRecognizer(context) }
            .onFailure { off("create failed: $it") }.getOrNull() ?: return
        recognizer?.setRecognitionListener(listener)
        listen()
    }

    fun pause() {
        if (state == EarState.OFF || paused) return
        paused = true; generation++
        runCatching { recognizer?.cancel() }
        state = EarState.PAUSED
        Log.d(TAG, "cook: listening paused while the voice talks")
    }

    fun resume() {
        if (state == EarState.OFF || !paused) return
        paused = false
        state = EarState.STARTING
        listen()
    }

    /**
     * cook-audit: voice control again after it went [EarState.OFF] (the mic just allowed, or the "Voice off" chip tapped after
     * an error switched it off): a fresh recogniser, its error count and pause cleared. The session pauses it again at once
     * while its voice talks.
     */
    fun retry(micAllowed: Boolean) {
        release()
        paused = false; retries = 0; generation++
        state = EarState.STARTING
        Log.d(TAG, "cook: voice control asked to start again")
        open(micAllowed)
    }

    fun release() {
        main.removeCallbacksAndMessages(null)
        recognizer?.let { runCatching { it.destroy() } }
        recognizer = null
        if (state != EarState.OFF) Log.d(TAG, "cook: recognizer released")
        state = EarState.OFF
    }

    private fun listen() {
        val r = recognizer ?: return
        if (paused || state == EarState.OFF) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            // cook-audit (session audit S3): the commands are English words; a phone set to French heard "next" in French.
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, COMMAND_LANGUAGE)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        runCatching { r.startListening(intent) }.onFailure { off("start failed: $it") }
    }

    private fun again(delayMs: Long = 250) { main.postDelayed({ listen() }, delayMs) }

    private fun off(why: String) {
        if (state == EarState.OFF) return
        Log.d(TAG, "cook: voice control off ($why), buttons only")
        release()
    }

    internal companion object {
        const val MAX_RETRIES = 5
        /** The language the commands are in (CookCommand.of reads English words). */
        const val COMMAND_LANGUAGE = "en-US"
    }

    private val listener = object : RecognitionListener {
        private var gen = 0
        override fun onReadyForSpeech(params: Bundle?) {
            gen = generation; retries = 0
            if (!paused && state != EarState.LISTENING) { state = EarState.LISTENING; Log.d(TAG, "cook: listening") }
        }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
        override fun onPartialResults(partialResults: Bundle?) {}
        override fun onResults(results: Bundle?) {
            val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val hit = heard.firstNotNullOfOrNull { h -> parse(h)?.let { it to h } }
            Log.d(TAG, "cook: heard ${heard.take(3)}${hit?.let { " -> ${it.first}" } ?: ""}")
            if (hit != null && gen == generation && !paused) onCommand(hit.first, hit.second)
            again()
        }
        override fun onError(error: Int) {
            when (error) {
                // Quiet spells are part of listening all evening: start again.
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> again()
                // A pause's cancel, or a listen asked while one was ending: try again shortly.
                SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> if (++retries > MAX_RETRIES) off("error $error, $retries in a row") else if (!paused) again(600)
                // 2.22.1: the service dropped this recogniser (seen as a recreated session opens its own on a dark-mode flip):
                // listening again on it fails every time, so a new one, a few times at most.
                SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> if (++retries > MAX_RETRIES) off("error $error, $retries in a row") else {
                    recognizer?.let { runCatching { it.destroy() } }
                    recognizer = null
                    main.postDelayed({ if (state != EarState.OFF) create(onDevice) }, 600)
                }
                // The on-device model is missing for the language (12, 13): once, the phone's default recogniser (still asked to stay offline).
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> if (canFallBack) {
                    canFallBack = false
                    Log.d(TAG, "cook: on-device recognizer error $error (no language model), trying the default recognizer")
                    recognizer?.let { runCatching { it.destroy() } }
                    create(onDevice = false)
                } else off("error $error")
                else -> off("error $error")
            }
        }
    }
}
