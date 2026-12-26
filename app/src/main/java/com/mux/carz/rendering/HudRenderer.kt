package com.mux.carz.rendering

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.mux.carz.core.Control
import com.mux.carz.core.TouchLayout
import com.mux.carz.game.Race
import com.mux.carz.game.RacePhase
import com.mux.carz.utils.formatTime
import kotlin.math.ceil

/** Race information, countdown and touch buttons, drawn over the road. */
class HudRenderer {
    private val brush = Brush()
    private val arc = RectF()

    // Strings are rebuilt only when the value on screen changes.
    private val position = Label { "$it" }
    private val lap = Label { "$it" }
    private val speed = Label { "$it" }
    private val level = Label { "LEVEL $it" }
    private val coin = Label { "$it" }
    private val field = Label { "of $it" }
    private val laps = Label { "/$it" }
    private val count = Label { "$it" }
    private val clock = Label { formatTime(it / 100f) }
    private val best = Label { "BEST LAP " + formatTime(it / 100f) }

    private class Label(private val make: (Int) -> String) {
        private var value = Int.MIN_VALUE
        private var text = ""
        operator fun invoke(next: Int): String {
            if (next != value) {
                value = next
                text = make(next)
            }
            return text
        }
    }

    fun draw(canvas: Canvas, race: Race, layout: TouchLayout, held: Set<Control>, coins: Int) {
        brush.canvas = canvas
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        val u = h / 100f
        val b = brush
        val player = race.player

        // Position and lap
        pill(3f * u, 3f * u, 45f * u, 17f * u, u)
        b.circle(10f * u, 10f * u, 5.6f * u, ORANGE)
        b.text(position(race.position), 10f * u, 12.8f * u, 8f * u, -1)
        b.text("POS", 20f * u, 8.5f * u, 3f * u, MUTED)
        b.text(field(race.cars.size), 20f * u, 14f * u, 4.2f * u, INK)
        b.text("LAP", 35f * u, 8.5f * u, 3f * u, MUTED)
        b.text(lap(race.lap), 33f * u, 14.5f * u, 5.5f * u, INK)
        b.text(laps(race.track.laps), 36.5f * u, 14.5f * u, 4f * u, MUTED, Paint.Align.LEFT)

        // Level and coins
        pill(3f * u, 19f * u, 37f * u, 27f * u, u)
        b.text(level(race.level.number), 6f * u, 24.6f * u, 4f * u, INK, Paint.Align.LEFT)
        b.circle(25f * u, 23f * u, 2.6f * u, GOLD_DARK)
        b.circle(25f * u, 23f * u, 1.8f * u, GOLD)
        b.text(coin(coins), 29f * u, 24.6f * u, 4f * u, INK, Paint.Align.LEFT)

        // Time
        pill(w / 2f - 18f * u, 3f * u, w / 2f + 18f * u, 14f * u, u)
        b.text(clock((race.time * 100).toInt()), w / 2f, 11.2f * u, 7f * u, INK)
        race.bestLap?.let {
            b.text(best((it * 100).toInt()), w / 2f, 19f * u, 3.2f * u, -1)
        }

        speedometer(race, w - 29f * u, 16f * u, u)

        // Nitro bar
        val left = w / 2f - 20f * u
        val top = h - 8f * u
        b.round(left - 9f * u, top - 1.5f * u, left + 42f * u, top + 4.5f * u, 3f * u, PANEL)
        b.text("NITRO", left - 3.5f * u, top + 2.8f * u, 3.4f * u, BLUE)
        b.round(left + 2f * u, top, left + 40f * u, top + 3f * u, 1.5f * u, TRACK)
        if (player.nitro > 0.02f) {
            b.round(left + 2f * u, top, left + (2f + 38f * player.nitro.coerceAtMost(1f)) * u, top + 3f * u, 1.5f * u, BLUE)
        }

        for ((control, zone) in layout.zones) {
            button(control, zone.cx, zone.cy, minOf(zone.right - zone.left, zone.bottom - zone.top) / 2f, control in held)
        }

        if (race.phase == RacePhase.COUNTDOWN) {
            countdown(w / 2f, h * 0.36f, u, ceil(race.countdown).toInt().coerceIn(1, 3))
        } else if (race.phase == RacePhase.RACING && race.time < 0.8f) {
            b.circle(w / 2f, h * 0.36f, 13f * u, GREEN)
            b.text("GO!", w / 2f, h * 0.36f + 5f * u, 13f * u, -1)
        }
    }

    private fun button(control: Control, x: Float, y: Float, radius: Float, active: Boolean) {
        val b = brush
        val r = radius * if (active) 0.94f else 1f
        val color = when (control) {
            Control.GAS -> GREEN
            Control.BRAKE -> RED
            Control.NITRO -> BLUE
            else -> -1
        }
        val alpha = if (active) 235 else 140
        b.circle(x, y + r * 0.08f, r, 0x40000000)
        b.circle(x, y, r, withAlpha(-1, alpha))
        b.circle(x, y, r * 0.86f, withAlpha(color, alpha))
        val ink = if (color == -1) INK else -1
        when (control) {
            Control.LEFT -> b.triangle(x - r * 0.45f, y, x + r * 0.28f, y - r * 0.45f, x + r * 0.28f, y + r * 0.45f, ink)
            Control.RIGHT -> b.triangle(x + r * 0.45f, y, x - r * 0.28f, y - r * 0.45f, x - r * 0.28f, y + r * 0.45f, ink)
            Control.PAUSE -> {
                b.round(x - r * 0.32f, y - r * 0.38f, x - r * 0.08f, y + r * 0.38f, r * 0.08f, ink)
                b.round(x + r * 0.08f, y - r * 0.38f, x + r * 0.32f, y + r * 0.38f, r * 0.08f, ink)
            }
            Control.GAS -> b.text("GAS", x, y + r * 0.17f, r * 0.5f, ink)
            Control.BRAKE -> b.text("BRAKE", x, y + r * 0.14f, r * 0.4f, ink)
            Control.NITRO -> b.text("NITRO", x, y + r * 0.14f, r * 0.4f, ink)
        }
    }

    private fun speedometer(race: Race, cx: Float, cy: Float, u: Float) {
        val b = brush
        val player = race.player
        val r = 13f * u
        b.circle(cx, cy, r, PANEL)
        arc.set(cx - r * 0.84f, cy - r * 0.84f, cx + r * 0.84f, cy + r * 0.84f)
        val paint = b.paint
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * u
        paint.color = TRACK
        b.canvas.drawArc(arc, 135f, 270f, false, paint)
        val ratio = (player.speed / (player.spec.topSpeed * player.spec.nitroBoost)).coerceIn(0f, 1f)
        paint.color = if (player.boosting) BLUE else if (ratio > 0.7f) ORANGE else GREEN
        b.canvas.drawArc(arc, 135f, 270f * ratio, false, paint)
        b.text(speed((player.speed * 3.6f).toInt()), cx, cy + 3f * u, 8.5f * u, INK)
        b.text("km/h", cx, cy + 7.5f * u, 3f * u, MUTED)
    }

    /** Three lights that fill up as the start gets closer. */
    private fun countdown(cx: Float, cy: Float, u: Float, value: Int) {
        val b = brush
        b.round(cx - 22f * u, cy - 9f * u, cx + 22f * u, cy + 9f * u, 9f * u, 0xF0263238.toInt())
        for (i in 0 until 3) {
            val x = cx + (i - 1) * 13.5f * u
            val on = i < 4 - value
            b.circle(x, cy, 5.6f * u, if (on) (if (value == 1) GOLD else RED) else 0xFF455A64.toInt())
        }
        b.text(count(value), cx, cy + 22f * u, 13f * u, -1)
    }

    private fun pill(l: Float, t: Float, r: Float, bottom: Float, u: Float) {
        val radius = (bottom - t) / 2.6f
        brush.round(l, t + 0.8f * u, r, bottom + 0.8f * u, radius, 0x38000000)
        brush.round(l, t, r, bottom, radius, PANEL)
    }

    private companion object {
        val PANEL = 0xEBFFFFFF.toInt()
        val INK = 0xFF1F2A44.toInt()
        val MUTED = 0xFF7B869C.toInt()
        val TRACK = 0xFFDCE3EE.toInt()
        val ORANGE = 0xFFFF7A1A.toInt()
        val GREEN = 0xFF2EB85C.toInt()
        val RED = 0xFFE53935.toInt()
        val BLUE = 0xFF1E88E5.toInt()
        val GOLD = 0xFFFFD54F.toInt()
        val GOLD_DARK = 0xFFF5A300.toInt()
    }
}
