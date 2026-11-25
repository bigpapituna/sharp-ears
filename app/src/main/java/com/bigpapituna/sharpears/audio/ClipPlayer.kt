package com.bigpapituna.sharpears.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioFocusRequest
import android.media.AudioManager
import com.bigpapituna.sharpears.engine.voice.FocusRule
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.bigpapituna.sharpears.TAG

/**
 * 2.18: one recorded clip at a time from the APK's assets (2.20: or a downloaded file, an absolute path) (MediaPlayer), on the
 * main thread: the voice's recorded and narrated
 * lines (audio/Voice.kt) and the coach's lines (src/afterdark CoachHost) share it, so both end their lines the same way.
 * [play]'s ended comes exactly once: finished (true), failed or stopped (false); a clip whose end is never reported ends just
 * after its length. [report]: the analytics error name for a clip that fails (null: none).
 * cook-audit: the one place a spoken clip plays (the voice's lines, Liam's narration, the coach's lines and notes), so the one
 * place that holds audio focus: AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK while a line plays (the cook's music ducks under Liam and comes
 * back FocusRule.TAIL_MS after his last line), a call or an alarm stops the line ([onInterrupted]: its owner stops what it
 * queued), and headphones coming out stop it when [stopWhenUnplugged] says so (the coach's "Only with headphones"). A line
 * that cannot get focus (a call is on) is not played. [warmUp]'s silent prepare takes none, nor do the step clips (StepClip).
 */
class ClipPlayer(context: Context, private val report: String? = null) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var mp: MediaPlayer? = null
    private var ended: ((Boolean) -> Unit)? = null
    /** cook-audit: the phone cut the line ("audio focus lost", "headphones out", "no audio focus"): the owner stops its queue. */
    var onInterrupted: ((String) -> Unit)? = null
    /** cook-audit: whether headphones coming out stop the line (read as they come out). */
    var stopWhenUnplugged: () -> Boolean = { false }
    private val audio: AudioManager? = app.getSystemService(AudioManager::class.java)
    private var focus: AudioFocusRequest? = null
    private val giveBack = Runnable { focus?.let { audio?.abandonAudioFocusRequest(it) }; focus = null }
    private val unplugged = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val m = mp ?: return
            if (!stopWhenUnplugged()) return
            Log.d(TAG, "clip: headphones out, the line stops")
            finish(m, false); onInterrupted?.invoke("headphones out")
        }
    }
    private var listening = false
    // 2.18.1: the piano's usage (Stage.kt), so the voice gets the same stereo speakers and processing as the notes; as
    // ACCESSIBILITY it went out the primary path in mono and sounded like the earpiece on Roy's Fold (dumpsys, 2026-10-28)
    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()

    /** A clip is loading or playing. */
    val busy: Boolean get() = mp != null

    /** Plays [asset] (anything playing stops first): [started] with its length once it sounds, [ended] once when it is over. */
    fun play(asset: String, started: (lengthMs: Long?) -> Unit, ended: (ok: Boolean) -> Unit) {
        stop()
        val m = MediaPlayer()
        mp = m
        this.ended = ended
        val asked = android.os.SystemClock.uptimeMillis()
        try {
            source(m, asset)
            m.setAudioAttributes(attrs)
            m.setOnPreparedListener {
                if (mp !== m) return@setOnPreparedListener
                if (!takeFocus()) {
                    Log.d(TAG, "clip: $asset not played, no audio focus (a call?)")
                    finish(m, false); onInterrupted?.invoke("no audio focus"); return@setOnPreparedListener
                }
                m.start()
                val length = m.duration.toLong().takeIf { it > 0 }
                started(length)
                // 2.19.0: the prepare time (QA B-07) and the end below, for the QA harness and the timing logs.
                Log.d(TAG, "clip: $asset started, prepared in ${android.os.SystemClock.uptimeMillis() - asked} ms, $length ms long")
                // Should its end never be reported, the clip still ends.
                main.postDelayed({ if (mp === m) finish(m, true) }, (length ?: LOST_MS) + 2_000)
            }
            m.setOnCompletionListener { Log.d(TAG, "clip: $asset end"); finish(m, true) }
            m.setOnErrorListener { _, what, extra -> Log.d(TAG, "clip: $asset failed ($what, $extra)"); finish(m, false); true }
            m.prepareAsync()
        } catch (e: Exception) {
            Log.w(TAG, "clip: $asset did not play", e)
            report?.let { com.bigpapituna.sharpears.analytics.Errors.report(it, e) }
            finish(m, false)
        }
    }

    /**
     * 2.19.0 (QA B-07): the first clip of a process took up to 1 s to prepare (the decoder and the media server's first track),
     * so the app's first line started late. This prepares [asset] once, silently, and lets it go: the next real clip is warm.
     */
    fun warmUp(asset: String) {
        val m = MediaPlayer()
        runCatching {
            source(m, asset)
            m.setAudioAttributes(attrs)
            m.setOnPreparedListener { it.release() }
            m.setOnErrorListener { p, _, _ -> p.release(); true }
            m.prepareAsync()
        }.onFailure { m.release() }
    }

    /** An asset path, or an absolute path to a file the app downloaded (2.20: the build's extra's downloaded clips). */
    private fun source(m: MediaPlayer, path: String) =
        if (path.startsWith("/")) java.io.FileInputStream(path).use { m.setDataSource(it.fd) }
        else app.assets.openFd(path).use { m.setDataSource(it.fileDescriptor, it.startOffset, it.length) }

    /** Cuts off the clip playing (its ended comes now, false). */
    fun stop() { mp?.let { finish(it, false) } }

    /** cook-audit: focus for a line, kept from the line before when it is still held; false when the phone refuses it. */
    private fun takeFocus(): Boolean {
        main.removeCallbacks(giveBack)
        if (!listening) { listening = true; runCatching { androidx.core.content.ContextCompat.registerReceiver(app, unplugged,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED) } }
        if (focus != null) return true
        val am = audio ?: return true
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener({ change ->
                if (FocusRule.dropsHold(change)) focus = null
                val m = mp
                if (m != null && FocusRule.stops(change)) {
                    Log.d(TAG, "clip: audio focus lost ($change), the line stops")
                    finish(m, false); onInterrupted?.invoke("audio focus lost")
                }
            }, main).build()
        if (am.requestAudioFocus(req) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        focus = req
        return true
    }

    private fun finish(m: MediaPlayer, ok: Boolean) {
        if (mp !== m) { runCatching { m.release() }; return }
        mp = null
        val e = ended
        ended = null
        runCatching { m.stop() }
        runCatching { m.release() }
        // cook-audit: the focus goes back a moment later (the next queued line keeps it), the unplug watch at once.
        main.removeCallbacks(giveBack); main.postDelayed(giveBack, FocusRule.TAIL_MS)
        if (listening) { listening = false; runCatching { app.unregisterReceiver(unplugged) } }
        e?.invoke(ok)
    }

    private companion object {
        /** A clip whose length MediaPlayer could not tell: the longest any line runs, and then some. */
        const val LOST_MS = 60_000L
    }
}
