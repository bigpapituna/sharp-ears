package com.bigpapituna.sharpears.audio

import android.content.Context

/**
 * The piano's notes (assets/samples/p<midi>.ogg, VSCO 2 CE upright piano, CC0). 2.18: a handle on the Stage (audio/Stage.kt),
 * which owns the one piano pool, the duck under a coach line and the speaker-and-mic rule; [onReady] runs once the samples
 * are loaded.
 */
class Sampler(context: Context, onReady: () -> Unit = {}) {
    init { Stage.init(context); Stage.whenPianoReady(onReady) }

    fun noteOn(midi: Int, velocity: Int) = Stage.noteOn(midi, velocity)

    /** A sounding note turned down to [share] of the volume it was struck at (the step pop's chime fades before its noteOff). */
    fun noteVolume(midi: Int, share: Float) = Stage.noteVolume(midi, share)

    fun noteOff(midi: Int) = Stage.noteOff(midi)

    /** 2.20: the notes sound as [inst] (a ukulele or guitar lesson), or as the piano again (null). See [Stage.instrument]. */
    fun instrument(inst: com.bigpapituna.sharpears.engine.strings.Instrument?) = Stage.instrument(inst)

    /** 2.22.1: [inst]'s samples have settled (loaded, or never will here). See [Stage.instrumentReady]. */
    fun instrumentReady(inst: com.bigpapituna.sharpears.engine.strings.Instrument): Boolean = Stage.instrumentReady(inst)

    /** The activity's end: the Stage lets go of its pools (the next activity loads them again). */
    fun release() = Stage.release()
}
