package com.mux.carz.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/** All sound is generated in code: no audio files, no third-party licences. */
object Synth {
    const val RATE = 22050

    private fun saw(phase: Float) = 2f * (phase - floor(phase)) - 1f
    private fun square(phase: Float) = if (phase - floor(phase) < 0.5f) 1f else -1f
    private fun sine(phase: Float) = sin(2f * PI.toFloat() * phase)

    /**
     * One of the original loops listed in [MusicTracks], eight bars of drums, bass, chords and a
     * melody, all synthesised.
     */
    fun musicLoop(track: Int = 0): FloatArray {
        val style = STYLES[track.coerceIn(0, STYLES.size - 1)]
        val beat = RATE * 60 / style.bpm
        val sixteenth = beat / 4
        val bar = beat * 4
        val out = FloatArray(bar * 8)
        val noise = Random(7 + track)
        for (i in out.indices) {
            val chord = (i / bar) % 4
            val root = style.roots[chord]
            val third = if (style.minor[chord]) 3 else 4
            val t = i.toFloat() / RATE
            val inBeat = (i % beat).toFloat() / RATE
            val inStep = (i % sixteenth).toFloat() / RATE
            val step = (i / sixteenth) % 16
            val beatNumber = step / 4
            var sample = 0f
            // Kick on the beats the style asks for, snare on two and four
            if (style.kick[beatNumber]) sample += sine(48f * inBeat + 4f * (1f - exp(-inBeat * 28f))) * exp(-inBeat * 13f) * 0.42f
            val hiss = noise.nextFloat() * 2f - 1f
            if (beatNumber % 2 == 1) sample += (hiss * 0.6f + sine(190f * inBeat)) * exp(-inBeat * 22f) * style.snare
            val half = (i % (beat / 2)).toFloat() / RATE
            sample += hiss * exp(-half * 70f) * style.hat
            val bass = style.bass[(i / (beat / 2)) % style.bass.size]
            if (bass >= 0) sample += saw(root * semitone(bass) * t) * exp(-half * 5f) * 0.13f
            // Soft chord held for the bar
            val swell = ((i % bar).toFloat() / beat).coerceAtMost(1f)
            sample += (sine(root * 4f * t) + sine(root * 4f * semitone(third) * t) + sine(root * 6f * t)) * swell * style.pad
            // Melody: the second half of the loop goes an octave up
            val note = style.melody[((i / sixteenth) % style.melody.size)]
            if (note >= 0) {
                val pitch = root * semitone(if (note % 12 == 4) note - 4 + third else note) * if (i >= bar * 4) 8f else 4f
                val voice = if (style.soft) sine(pitch * t) + sine(pitch * 2f * t) * 0.3f else square(pitch * t) * 0.5f
                sample += voice * exp(-inStep * style.decay) * style.lead
            }
            out[i] = sample.coerceIn(-1f, 1f)
        }
        return out
    }

    private class Style(
        val bpm: Int, val roots: FloatArray, val minor: BooleanArray, val kick: BooleanArray, val bass: IntArray,
        val melody: IntArray, val snare: Float, val hat: Float, val pad: Float, val lead: Float, val decay: Float,
        val soft: Boolean
    )

    private val STYLES by lazy {
        val all = booleanArrayOf(true, true, true, true)
        val one = booleanArrayOf(true, false, true, false)
        arrayOf(
            // City Drive: bright and steady
            Style(122, floatArrayOf(55f, 43.65f, 65.41f, 49f), booleanArrayOf(true, false, false, false), all,
                intArrayOf(0, 0, 12, 0, 0, 7, 12, 7), intArrayOf(12, -1, 16, -1, 19, -1, 16, 12, -1, 19, -1, 24, -1, 19, 16, -1),
                0.12f, 0.07f, 0.035f, 0.11f, 16f, false),
            // Monsoon: slow, soft keys
            Style(84, floatArrayOf(73.42f, 58.27f, 87.31f, 65.41f), booleanArrayOf(true, false, false, false), one,
                intArrayOf(0, -1, -1, 0, 7, -1, -1, -1), intArrayOf(19, -1, -1, -1, 16, -1, 12, -1, -1, -1, 14, -1, 16, -1, -1, -1),
                0.06f, 0.03f, 0.07f, 0.17f, 5f, true),
            // Highway Rush: fast and driving
            Style(148, floatArrayOf(41.2f, 49f, 55f, 36.71f), booleanArrayOf(true, false, true, false), all,
                intArrayOf(0, 12, 0, 12, 0, 12, 0, 12), intArrayOf(12, 12, -1, 19, -1, 12, 22, -1, 19, -1, 16, -1, 19, 22, 24, -1),
                0.16f, 0.09f, 0.03f, 0.1f, 22f, false),
            // Old Town: a swaying tune over hand drums
            Style(102, floatArrayOf(65.41f, 69.3f, 65.41f, 58.27f), booleanArrayOf(false, false, false, true), booleanArrayOf(true, false, true, true),
                intArrayOf(0, -1, 7, -1, 0, 7, -1, 7), intArrayOf(12, 13, 16, -1, 17, 16, 13, -1, 12, -1, 19, 20, 19, 17, 16, 13),
                0.1f, 0.05f, 0.045f, 0.14f, 8f, true)
        )
    }

    private fun semitone(n: Int): Float = Math.pow(2.0, n / 12.0).toFloat()

    fun tone(frequency: Float, seconds: Float): FloatArray {
        val count = (RATE * seconds).toInt()
        return FloatArray(count) { i ->
            val fade = 1f - i.toFloat() / count
            square(frequency * i / RATE) * 0.3f * fade
        }
    }

    fun crash(): FloatArray {
        val noise = Random(3)
        val count = RATE * 3 / 10
        return FloatArray(count) { i -> (noise.nextFloat() * 2f - 1f) * exp(-i * 14f / RATE) * 0.6f }
    }

    fun fanfare(): FloatArray {
        val notes = floatArrayOf(440f, 554f, 659f, 880f)
        var out = FloatArray(0)
        for (note in notes) out += tone(note, 0.16f)
        return out + tone(880f, 0.4f)
    }

    fun engineSample(phase: Float): Float = saw(phase) * 0.6f + square(phase * 0.5f) * 0.4f
}
