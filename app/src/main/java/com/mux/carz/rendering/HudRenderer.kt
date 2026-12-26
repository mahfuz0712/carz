package com.mux.carz.rendering

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.mux.carz.core.Control
import com.mux.carz.core.TouchLayout
import com.mux.carz.game.Race
import com.mux.carz.game.RacePhase
import com.mux.carz.game.VehiclePhysics
import com.mux.carz.utils.formatTime
import kotlin.math.ceil

/** Telemetry, countdown and touch controls, drawn over the road. */
class HudRenderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val arc = RectF()

    fun draw(canvas: Canvas, race: Race, layout: TouchLayout, held: Set<Control>, coins: Int) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        val u = h / 100f
        val player = race.player

        panel(canvas, 4f * u, 4f * u, 36f * u, 24f * u, u)
        text(canvas, "POS", 7f * u, 10f * u, 3f * u, DIM)
        text(canvas, "${race.position}/${race.cars.size}", 7f * u, 20f * u, 8f * u, CYAN)
        text(canvas, "LAP", 24f * u, 10f * u, 3f * u, DIM)
        text(canvas, "${race.lap}/${race.track.laps}", 24f * u, 19f * u, 6f * u, TEXT)

        text(canvas, "LEVEL ${race.level.number}  ◆ $coins", 4f * u, 29f * u, 3.6f * u, AMBER)

        panel(canvas, w / 2f - 20f * u, 4f * u, w / 2f + 20f * u, 17f * u, u)
        text(canvas, formatTime(race.time), w / 2f, 13f * u, 6.5f * u, TEXT, Paint.Align.CENTER)
        race.bestLap?.let {
            text(canvas, "BEST LAP ${formatTime(it)}", w / 2f, 22f * u, 3f * u, DIM, Paint.Align.CENTER)
        }

        speedometer(canvas, race, w - 32f * u, 19f * u, u)

        // Nitro gauge: ten cells
        val left = w / 2f - 20f * u
        val top = h - 8f * u
        paint.style = Paint.Style.FILL
        for (i in 0 until 10) {
            paint.color = if (player.nitro * 10f > i + 0.2f) AMBER else withAlpha(AMBER, 45)
            canvas.drawRect(left + i * 4f * u, top, left + i * 4f * u + 3.2f * u, top + 2.4f * u, paint)
        }

        for ((control, zone) in layout.zones) {
            val active = control in held
            path.hudBox(zone.left, zone.top, zone.right, zone.bottom, 3f * u)
            paint.style = Paint.Style.FILL
            paint.color = withAlpha(CYAN, if (active) 90 else 28)
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.35f * u
            paint.color = withAlpha(CYAN, if (active) 255 else 150)
            canvas.drawPath(path, paint)
            val label = when (control) {
                Control.LEFT -> "◀"
                Control.RIGHT -> "▶"
                Control.GAS -> "GAS"
                Control.BRAKE -> "BRAKE"
                Control.NITRO -> "N2O"
                Control.PAUSE -> "II"
            }
            val size = if (control == Control.LEFT || control == Control.RIGHT) 9f * u else 4.5f * u
            text(canvas, label, zone.cx, zone.cy + size * 0.36f, size, TEXT, Paint.Align.CENTER)
        }

        if (race.phase == RacePhase.COUNTDOWN) {
            val value = ceil(race.countdown).toInt().coerceAtLeast(1)
            banner(canvas, value.toString(), w, h, AMBER)
        } else if (race.phase == RacePhase.RACING && race.time < 0.8f) {
            banner(canvas, "GO", w, h, CYAN)
        }
    }

    private fun speedometer(canvas: Canvas, race: Race, cx: Float, cy: Float, u: Float) {
        val player = race.player
        val top = player.spec.topSpeed
        val r = 13f * u
        arc.set(cx - r, cy - r, cx + r, cy + r)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.6f * u
        paint.color = withAlpha(CYAN, 45)
        canvas.drawArc(arc, 150f, 240f, false, paint)
        paint.color = if (player.boosting) AMBER else CYAN
        val ratio = (player.speed / (top * player.spec.nitroBoost)).coerceIn(0f, 1f)
        canvas.drawArc(arc, 150f, 240f * ratio, false, paint)
        text(canvas, (player.speed * 3.6f).toInt().toString(), cx, cy + 2f * u, 8f * u, TEXT, Paint.Align.CENTER)
        text(canvas, "KM/H", cx, cy + 7f * u, 2.6f * u, DIM, Paint.Align.CENTER)
        val gear = if (player.speed < 0.5f) "N" else VehiclePhysics.gear(player.speed, top).toString()
        text(canvas, "G$gear", cx, cy - 6f * u, 3.4f * u, CYAN, Paint.Align.CENTER)
    }

    private fun banner(canvas: Canvas, label: String, w: Float, h: Float, color: Int) {
        val u = h / 100f
        panel(canvas, w / 2f - 16f * u, h * 0.27f, w / 2f + 16f * u, h * 0.27f + 26f * u, u)
        text(canvas, label, w / 2f, h * 0.27f + 20f * u, 19f * u, color, Paint.Align.CENTER)
    }

    private fun panel(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, u: Float) {
        path.hudBox(l, t, r, b, 2.5f * u)
        paint.style = Paint.Style.FILL
        paint.color = 0xB008141F.toInt()
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.3f * u
        paint.color = withAlpha(CYAN, 140)
        canvas.drawPath(path, paint)
    }

    private fun text(
        canvas: Canvas, value: String, x: Float, y: Float, size: Float, color: Int,
        align: Paint.Align = Paint.Align.LEFT
    ) {
        paint.style = Paint.Style.FILL
        paint.typeface = FONT
        paint.textSize = size
        paint.textAlign = align
        paint.color = color
        canvas.drawText(value, x, y, paint)
    }

    private companion object {
        val FONT: Typeface by lazy { Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }
        const val CYAN = 0xFF19E3FF.toInt()
        const val AMBER = 0xFFFFB000.toInt()
        const val TEXT = 0xFFD6F8FF.toInt()
        const val DIM = 0xFF3C8A99.toInt()
    }
}
