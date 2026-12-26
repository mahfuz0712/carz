package com.mux.carz.game

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/** A stretch of road. Positive curve bends right. */
data class Section(val metres: Int, val curve: Float)

class Track(
    val id: String,
    val name: String,
    val scoreMultiplier: Float,
    val laps: Int,
    sections: List<Section>
) {
    private val curves: FloatArray = buildList {
        for (s in sections) {
            val count = s.metres / SEGMENT
            for (i in 0 until count) {
                // Ease into and out of every bend.
                val t = (i + 0.5f) / count
                val ease = if (t < RAMP) t / RAMP else if (t > 1f - RAMP) (1f - t) / RAMP else 1f
                add(s.curve * sin(ease * PI.toFloat() / 2f))
            }
        }
    }.toFloatArray()

    val segmentCount: Int get() = curves.size
    val length: Float get() = curves.size * SEGMENT.toFloat()

    fun segmentIndex(distance: Float): Int = floor(distance / SEGMENT).toInt().mod(curves.size)

    fun curveOfSegment(index: Int): Float = curves[index.mod(curves.size)]

    fun curveAt(distance: Float): Float = curves[segmentIndex(distance)]

    /** Shortest signed gap along the loop from [from] to [to]. */
    fun gap(from: Float, to: Float): Float {
        var d = (to - from) % length
        if (d > length / 2) d -= length
        if (d < -length / 2) d += length
        return d
    }

    companion object {
        const val SEGMENT = 5
        const val ROAD_HALF_WIDTH = 6f
        private const val RAMP = 0.25f
    }
}

