package com.mux.carz.core

/** Turns variable frame times into a whole number of fixed simulation steps. */
class FixedStepClock(val step: Float = 1f / 60f, private val maxSteps: Int = 5) {
    private var accumulator = 0f

    fun advance(frameSeconds: Float): Int {
        // Cap long stalls so the race never jumps ahead or spirals.
        accumulator = (accumulator + frameSeconds.coerceAtLeast(0f)).coerceAtMost(step * maxSteps)
        val steps = (accumulator / step + 1e-4f).toInt()
        accumulator = (accumulator - steps * step).coerceAtLeast(0f)
        return steps
    }

    fun reset() {
        accumulator = 0f
    }
}
