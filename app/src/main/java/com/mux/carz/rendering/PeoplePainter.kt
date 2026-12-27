package com.mux.carz.rendering

import com.mux.carz.game.EnvironmentType
import kotlin.math.abs
import kotlin.math.sin

/**
 * People strolling beside the road. They are scenery only: when the player's car comes close
 * they step out of its way, so nobody is ever run over.
 */
class PeoplePainter {
    private val shirts = intArrayOf(c(0xFFE53935), c(0xFF1E88E5), c(0xFF43A047), c(0xFFFB8C00), c(0xFF8E24AA), c(0xFF00897B), c(0xFFF06292))
    private val skins = intArrayOf(c(0xFFF1C9A5), c(0xFFD9A06E), c(0xFFB97F52), c(0xFF8D5A3B))
    private val trousers = intArrayOf(c(0xFF37474F), c(0xFF3949AB), c(0xFF6D4C41), c(0xFF455A64))

    fun draw(b: Brush, s: EnvironmentStyle, view: RoadView, n: Int) {
        val index = view.index(n)
        if (index < 3) return
        val village = s.scene.environment == EnvironmentType.VILLAGE
        for (side in -1..1 step 2) {
            val seed = hash(index * 7 + side + 4099)
            if (seed % (if (village) 5 else 3) != 0) continue
            person(b, s, view, n, side, seed, village)
        }
    }

    private fun person(b: Brush, s: EnvironmentStyle, view: RoadView, n: Int, side: Int, seed: Int, village: Boolean) {
        // Walk back and forth inside the slice.
        val pace = 0.12f + seed % 5 * 0.02f
        val cycle = (view.time * pace + seed % 100 / 100f).mod(1f)
        val along = if (cycle < 0.5f) cycle * 2f else 2f - cycle * 2f
        var lateral = side * ((if (village) 9.6f else 10.8f) + seed / 3 % 20 * 0.09f)

        val distance = (view.base + n + along) * com.mux.carz.game.Track.SEGMENT
        val gap = view.track.gap(view.playerDistance, distance)
        var hop = 0f
        if (gap > -6f && gap < 14f && abs(view.playerX - lateral) < 3.2f) {
            val scare = ((14f - abs(gap)) / 8f).coerceIn(0f, 1f)
            // Away from the car, whichever side it comes from.
            val away = if (lateral >= view.playerX) 1f else -1f
            lateral += away * scare * 3f
            hop = sin(scare * 3.14f) * 0.5f
        }

        val t = along
        val m = view.metre(n) + (view.metre(n + 1) - view.metre(n)) * t
        if (m < 2f) return
        val x = view.x(n, lateral) + (view.x(n + 1, lateral) - view.x(n, lateral)) * t
        if (x < -m * 2f || x > view.width + m * 2f) return
        val ground = view.ys[n] + (view.ys[n + 1] - view.ys[n]) * t
        val y = ground - hop * m
        val haze = view.haze(n)
        SceneryKit.shadow(b, x, ground, m * 0.55f)
        val stride = sin(view.time * 7f + seed % 6) * 0.3f * m
        val legs = s.light.apply(trousers[seed / 5 % trousers.size], haze)
        b.line(x - m * 0.12f, y - m * 0.95f, x - m * 0.2f + stride, y, m * 0.22f, legs)
        b.line(x + m * 0.12f, y - m * 0.95f, x + m * 0.2f - stride, y, m * 0.22f, legs)
        val shirt = s.light.apply(shirts[seed / 7 % shirts.size], haze)
        b.round(x - m * 0.38f, y - m * 1.85f, x + m * 0.38f, y - m * 0.85f, m * 0.22f, shirt)
        val skin = s.light.apply(skins[seed / 11 % skins.size], haze)
        // Arms go up when jumping out of the way.
        val hand = if (hop > 0.05f) y - m * 2.3f else y - m * 1.05f
        b.line(x - m * 0.34f, y - m * 1.65f, x - m * 0.62f, hand - stride * 0.3f, m * 0.14f, skin)
        b.line(x + m * 0.34f, y - m * 1.65f, x + m * 0.62f, hand + stride * 0.3f, m * 0.14f, skin)
        b.circle(x, y - m * 2.14f, m * 0.3f, skin)
        b.oval(x - m * 0.32f, y - m * 2.5f, x + m * 0.32f, y - m * 2.18f, s.light.apply(c(0xFF2B1B14), haze))
        if (village && seed % 4 == 0) {
            b.round(x - m * 0.55f, y - m * 2.85f, x + m * 0.55f, y - m * 2.45f, m * 0.15f, s.light.apply(c(0xFFB0793F), haze))
        }
    }

    private fun c(v: Long) = v.toInt()
}
