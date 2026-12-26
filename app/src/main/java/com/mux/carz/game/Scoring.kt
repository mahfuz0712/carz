package com.mux.carz.game

data class ScoreBreakdown(val position: Int, val time: Int, val clean: Int, val total: Int)

object Scoring {
    private val POSITION_POINTS = intArrayOf(5000, 3500, 2500, 1800, 1200, 800)
    private const val PAR_SPEED = 50f

    fun score(position: Int, seconds: Float, collisions: Int, track: Track): ScoreBreakdown {
        val place = POSITION_POINTS[(position - 1).coerceIn(0, POSITION_POINTS.lastIndex)]
        val par = track.length * track.laps / PAR_SPEED
        val time = ((par - seconds).coerceAtLeast(0f) * 50f).toInt()
        val clean = (1000 - collisions * 100).coerceAtLeast(0)
        val total = ((place + time + clean) * track.scoreMultiplier).toInt()
        return ScoreBreakdown(place, time, clean, total)
    }
}
