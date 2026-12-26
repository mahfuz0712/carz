package com.mux.carz.rendering

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.sin

/** Roadside city. Everything is derived from the segment number, so it never flickers. */
class Scenery {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val signs = arrayOf("NOVA", "RAMEN 24", "KIRO", "VOLT", "ZEN-X", "GRID", "HOTEL", "NOODLE", "SYNTH", "ARC")
    private val font by lazy { Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }

    private fun hash(value: Int): Int {
        var v = value * -0x61c88647
        v = v xor (v ushr 15)
        return v and 0x7fffffff
    }

    /**
     * Draws the props of one segment. [x] and [y] are the road centre on the ground, [road] its
     * half width and [metre] the on-screen size of a metre at this depth.
     */
    fun draw(canvas: Canvas, style: DistrictStyle, index: Int, x: Float, y: Float, road: Float, metre: Float, fade: Int) {
        if (style.buildings) {
            if (index % 3 == 0) {
                building(canvas, style, hash(index), x - road * 1.35f, y, metre, -1, fade)
                building(canvas, style, hash(index + 9173), x + road * 1.35f, y, metre, 1, fade)
            }
        } else if (index % 2 == 0) {
            railing(canvas, style, x, y, road, metre, fade, index % 16 == 0)
        }
        if (style.lanterns && index % 14 == 0) lanterns(canvas, x, y, road, metre, fade)
        if (index % 10 == 5) lamps(canvas, style, x, y, road, metre, fade)
    }

    private fun building(
        canvas: Canvas, style: DistrictStyle, seed: Int, edge: Float, y: Float, metre: Float, side: Int, fade: Int
    ) {
        val width = metre * (7 + seed % 5)
        val height = metre * (7 + seed / 7 % 16)
        val left = if (side < 0) edge - width else edge
        val right = left + width
        if (right < 0f || left > canvas.width) return
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(style.tower, fade)
        canvas.drawRect(left, y - height, right, y, paint)
        paint.color = withAlpha(style.neon[seed % style.neon.size], fade / 2)
        canvas.drawRect(left, y - height, right, y - height + metre * 0.2f, paint)

        // Windows only where they are big enough to see
        if (metre > 6f) {
            paint.color = withAlpha(style.window, fade * 2 / 3)
            val cell = width / 4f
            val rows = (height / (metre * 2.4f)).toInt().coerceAtMost(6)
            for (row in 0 until rows) {
                for (col in 0 until 4) {
                    if (hash(seed + row * 31 + col) % 3 != 0) continue
                    val wx = left + col * cell + cell * 0.25f
                    val wy = y - height + metre * (1f + row * 2.4f)
                    canvas.drawRect(wx, wy, wx + cell * 0.5f, wy + metre * 0.9f, paint)
                }
            }
        }

        if (seed % 3 != 2 && metre > 3f) {
            val color = style.neon[seed / 5 % style.neon.size]
            val label = signs[seed / 11 % signs.size]
            val size = (metre * 1.3f).coerceAtMost(96f)
            val signWidth = size * 0.62f * label.length + size * 0.6f
            val signLeft = if (side < 0) right - signWidth - metre * 0.4f else left + metre * 0.4f
            val signTop = y - metre * (4 + seed % 4)
            paint.color = withAlpha(color, fade / 5)
            canvas.drawRect(signLeft - metre * 0.3f, signTop - metre * 0.3f, signLeft + signWidth + metre * 0.3f, signTop + size * 1.4f + metre * 0.3f, paint)
            paint.color = withAlpha(0xFF02060A.toInt(), fade)
            canvas.drawRect(signLeft, signTop, signLeft + signWidth, signTop + size * 1.4f, paint)
            paint.color = withAlpha(color, fade)
            paint.typeface = font
            paint.textSize = size
            paint.textAlign = Paint.Align.LEFT
            canvas.drawText(label, signLeft + size * 0.3f, signTop + size * 1.05f, paint)
            // Reflection on the wet pavement
            paint.color = withAlpha(color, fade / 7)
            canvas.drawRect(signLeft + signWidth * 0.2f, y, signLeft + signWidth * 0.8f, y + metre * 2.5f, paint)
        }
    }

    private fun railing(
        canvas: Canvas, style: DistrictStyle, x: Float, y: Float, road: Float, metre: Float, fade: Int, pylon: Boolean
    ) {
        paint.style = Paint.Style.FILL
        for (side in intArrayOf(-1, 1)) {
            val px = x + side * road * 1.25f
            paint.color = withAlpha(0xFF6F8796.toInt(), fade)
            canvas.drawRect(px - metre * 0.12f, y - metre * 1.4f, px + metre * 0.12f, y, paint)
            paint.color = withAlpha(style.neon[0], fade)
            canvas.drawRect(px - metre * 0.2f, y - metre * 1.55f, px + metre * 0.2f, y - metre * 1.35f, paint)
            if (pylon) {
                val tx = x + side * road * 1.6f
                paint.color = withAlpha(style.tower, fade)
                canvas.drawRect(tx - metre * 0.6f, y - metre * 18f, tx + metre * 0.6f, y, paint)
                paint.color = withAlpha(style.neon[2], fade)
                canvas.drawRect(tx - metre * 0.3f, y - metre * 18.6f, tx + metre * 0.3f, y - metre * 18f, paint)
                paint.strokeWidth = (metre * 0.1f).coerceAtLeast(1f)
                paint.color = withAlpha(style.neon[1], fade / 2)
                canvas.drawLine(tx, y - metre * 17f, x + side * road * 1.25f, y - metre * 1.5f, paint)
            }
        }
    }

    private fun lanterns(canvas: Canvas, x: Float, y: Float, road: Float, metre: Float, fade: Int) {
        val top = y - metre * 8f
        paint.style = Paint.Style.FILL
        paint.strokeWidth = (metre * 0.06f).coerceAtLeast(1f)
        paint.color = withAlpha(0xFF2A3440.toInt(), fade)
        canvas.drawLine(x - road * 1.3f, top, x + road * 1.3f, top, paint)
        for (i in -2..2) {
            val lx = x + i * road * 0.45f
            val drop = top + metre * (0.3f + 0.3f * abs(sin(i * 1.7f)))
            paint.color = withAlpha(0xFFFF4A30.toInt(), fade / 4)
            canvas.drawCircle(lx, drop, metre * 0.9f, paint)
            paint.color = withAlpha(0xFFFF4A30.toInt(), fade)
            canvas.drawOval(lx - metre * 0.4f, drop - metre * 0.5f, lx + metre * 0.4f, drop + metre * 0.5f, paint)
        }
    }

    private fun lamps(canvas: Canvas, style: DistrictStyle, x: Float, y: Float, road: Float, metre: Float, fade: Int) {
        paint.style = Paint.Style.FILL
        for (side in intArrayOf(-1, 1)) {
            val px = x + side * road * 1.18f
            val top = y - metre * 5.5f
            paint.color = withAlpha(0xFF39505F.toInt(), fade)
            canvas.drawRect(px - metre * 0.1f, top, px + metre * 0.1f, y, paint)
            val head = px - side * metre * 1.1f
            canvas.drawRect(minOf(px, head), top, maxOf(px, head), top + metre * 0.18f, paint)
            paint.color = withAlpha(style.neon[0], fade / 4)
            canvas.drawCircle(head, top + metre * 0.3f, metre * 0.8f, paint)
            paint.color = withAlpha(0xFFD6F8FF.toInt(), fade)
            canvas.drawCircle(head, top + metre * 0.3f, metre * 0.22f, paint)
        }
    }
}
