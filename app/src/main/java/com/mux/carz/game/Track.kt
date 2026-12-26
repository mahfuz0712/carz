package com.mux.carz.game

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/** A stretch of road. Positive curve bends right. */
data class Section(val metres: Int, val curve: Float)

class Track(
    val id: String,
    val name: String,
    val difficulty: String,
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

object TrackCatalog {
    val tracks = listOf(
        Track(
            "neon", "NEON LOOP", "EASY", 1.0f, 3,
            listOf(
                Section(350, 0f), Section(300, 2f), Section(250, 0f), Section(300, 2.5f),
                Section(350, 0f), Section(250, -2f), Section(200, 0f)
            )
        ),
        Track(
            "harbor", "HARBOR RUN", "MEDIUM", 1.25f, 3,
            listOf(
                Section(300, 0f), Section(250, 3.5f), Section(150, -3f), Section(350, 0f),
                Section(300, -3.5f), Section(200, 0f), Section(300, 4f), Section(250, 0f),
                Section(200, -2f), Section(150, 0f)
            )
        ),
        Track(
            "apex", "APEX GRID", "HARD", 1.5f, 3,
            listOf(
                Section(250, 0f), Section(200, 5f), Section(150, -5f), Section(150, 4.5f),
                Section(300, 0f), Section(300, -5.5f), Section(150, 0f), Section(200, 4f),
                Section(150, -4f), Section(400, 0f), Section(250, 5f), Section(150, 0f)
            )
        )
    )

    fun byId(id: String): Track = tracks.firstOrNull { it.id == id } ?: tracks.first()
}
