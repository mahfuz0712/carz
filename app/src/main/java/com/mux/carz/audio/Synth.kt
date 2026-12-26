package com.mux.carz.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/** All sound is generated in code: no audio files, no third-party licences. */
object Synth {
    const val RATE = 22050
    private const val BPM = 128

    private fun saw(phase: Float) = 2f * (phase - floor(phase)) - 1f
    private fun square(phase: Float) = if (phase - floor(phase) < 0.5f) 1f else -1f
    private fun sine(phase: Float) = sin(2f * PI.toFloat() * phase)

    /** A four-bar synth loop: kick, hat, bass and arpeggio. */
    fun musicLoop(): FloatArray {
        val beat = RATE * 60 / BPM
        val sixteenth = beat / 4
        val out = FloatArray(beat * 16)
        val roots = floatArrayOf(55f, 43.65f, 65.41f, 49f) // A F C G
        val steps = intArrayOf(0, 7, 12, 15, 19, 15, 12, 7)
        val noise = Random(7)
        for (i in out.indices) {
            val root = roots[(i / (beat * 4)) % roots.size]
            val t = i.toFloat() / RATE
            val inBeat = (i % beat).toFloat() / RATE
            val inStep = (i % sixteenth).toFloat() / RATE
            val note = root * 4f * semitone(steps[(i / sixteenth) % steps.size])
            val kick = sine(45f * inBeat + 4f * (1f - exp(-inBeat * 28f))) * exp(-inBeat * 14f)
            val hat = if ((i / (beat / 2)) % 2 == 1) {
                (noise.nextFloat() * 2f - 1f) * exp(-((i % (beat / 2)).toFloat() / RATE) * 60f)
            } else 0f
            val bass = saw(root * t) * (1f - exp(-inBeat * 12f))
            val arp = square(note * t) * exp(-inStep * 18f)
            out[i] = kick * 0.45f + hat * 0.10f + bass * 0.14f + arp * 0.09f
        }
        return out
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
