package com.mux.carz.rendering

import com.mux.carz.game.Track

/** The projected road of the current frame, shared between the road and the scenery painters. */
class RoadView {
    var width = 0f
    var height = 0f
    var horizon = 0f
    /** Pixels per metre at scale 1. */
    var unit = 0f
    /** Segment number (not wrapped) of the nearest slice. */
    var base = 0
    lateinit var track: Track
    /** Race time, for things that move by themselves. */
    var time = 0f
    /** Where the player is, so that people can get out of the way. */
    var playerDistance = 0f
    var playerX = 0f
    /** Height of the nearest ground in front of each slice; anything below it is behind a hill. */
    val clips = FloatArray(DRAW_SEGMENTS + 1)

    val xs = FloatArray(DRAW_SEGMENTS + 1)
    val ys = FloatArray(DRAW_SEGMENTS + 1)
    val scales = FloatArray(DRAW_SEGMENTS + 1)

    /** Screen x of a point [lateral] metres right of the road centre at slice edge [n]. */
    fun x(n: Int, lateral: Float): Float = xs[n] + lateral * scales[n] * unit

    /** Pixels per metre at slice edge [n]. */
    fun metre(n: Int): Float = scales[n] * unit

    /** 0 near the camera, rising to most of the haze colour at the far end. */
    fun haze(n: Int): Float = ((n - DRAW_SEGMENTS * 0.3f) / (DRAW_SEGMENTS * 0.7f)).coerceIn(0f, 1f) * 0.85f

    /** Segment number within one lap, for placing objects. */
    fun index(n: Int): Int = (base + n).mod(track.segmentCount)

    companion object {
        const val DRAW_SEGMENTS = 120
    }
}
