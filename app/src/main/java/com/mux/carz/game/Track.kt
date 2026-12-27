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

    private val seed = id.fold(17) { a, c -> a * 31 + c.code }.and(0x7fffffff)

    val segmentCount: Int get() = curves.size
    val length: Float get() = curves.size * SEGMENT.toFloat()

    fun segmentIndex(distance: Float): Int = floor(distance / SEGMENT).toInt().mod(curves.size)

    fun curveOfSegment(index: Int): Float = curves[index.mod(curves.size)]

    fun curveAt(distance: Float): Float = curves[segmentIndex(distance)]

    /** Height of the road in metres. Whole waves per lap, so the loop closes smoothly. */
    fun heightAt(distance: Float): Float {
        val turn = distance / length * 2f * PI.toFloat()
        val long = (length / 420f).toInt().coerceAtLeast(1)
        val short = (length / 170f).toInt().coerceAtLeast(2)
        return HILL * sin(turn * long + seed % 7) + HUMP * sin(turn * short + seed % 11)
    }

    /** Ramps, nitro canisters and loose props, sorted by distance. */
    val features: List<Feature> by lazy {
        val lanes = floatArrayOf(-3f, 0f, 3f)
        buildList {
            var at = 260f
            var i = 0
            while (at < length - 80f) {
                val lane = lanes[(seed / 7 + i * 5) % 3]
                add(Feature(if (i % 2 == 0) FeatureKind.NITRO else FeatureKind.RAMP, at, lane))
                at += 190f + (seed / 13 + i * 37) % 90
                i++
            }
            var d = 90f
            var j = 0
            val loose = arrayOf(FeatureKind.CRATE, FeatureKind.CONE, FeatureKind.BARREL)
            while (d < length - 40f) {
                val side = if ((seed / 3 + j) % 2 == 0) 1f else -1f
                val kind = loose[(seed / 5 + j) % loose.size]
                for (k in 0 until 3) add(Feature(kind, d + k * 4f, side * (7.6f + k * 0.8f)))
                d += 140f + (seed / 11 + j * 53) % 80
                j++
            }
        }.sortedBy { it.distance }
    }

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
        private const val HILL = 3.2f
        private const val HUMP = 1.1f
    }
}

