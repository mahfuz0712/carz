package com.mux.carz.rendering

import android.graphics.LinearGradient
import android.graphics.Shader

/** Sun and clouds by day, moon and stars by night. */
class SkyPainter {
    private var gradient: LinearGradient? = null
    private var gradientHeight = 0f
    private var gradientStyle: SkyStyle? = null
    private val stops = floatArrayOf(0f, 0.55f, 1f)

    fun draw(b: Brush, style: EnvironmentStyle, view: RoadView, time: Float, drift: Float) {
        val w = view.width
        val h = view.height
        val horizon = view.horizon
        val sky = style.sky
        if (gradientHeight != horizon || gradientStyle !== sky) {
            gradientHeight = horizon
            gradientStyle = sky
            gradient = LinearGradient(
                0f, 0f, 0f, horizon, intArrayOf(sky.top, sky.middle, sky.horizon), stops, Shader.TileMode.CLAMP
            )
        }
        b.paint.shader = gradient
        b.rect(0f, 0f, w, horizon, -1)
        b.paint.shader = null

        if (style.night) night(b, w, h, time) else day(b, w, h, time, drift)
    }

    private fun day(b: Brush, w: Float, h: Float, time: Float, drift: Float) {
        val sx = w * 0.64f
        val sy = h * 0.11f
        b.circle(sx, sy, h * 0.11f, 0x22FFF3B0)
        b.circle(sx, sy, h * 0.075f, 0x44FFF3B0)
        b.circle(sx, sy, h * 0.048f, 0xFFFFE566.toInt())
        for (i in 0 until 6) {
            val span = w * 1.3f
            val x = (i * span / 6f + time * h * 0.006f * (1 + i % 2) - drift * 0.2f).mod(span) - w * 0.15f
            val y = h * (0.07f + hash(i + 40) % 14 * 0.01f)
            cloud(b, x, y, h * (0.032f + i % 3 * 0.009f))
        }
    }

    private fun cloud(b: Brush, x: Float, y: Float, r: Float) {
        val shadow = 0xFFDCEEFB.toInt()
        b.round(x - r * 2.6f, y - r * 0.2f, x + r * 2.6f, y + r * 0.95f, r * 0.6f, shadow)
        b.circle(x - r * 1.3f, y, r * 0.85f, -1)
        b.circle(x, y - r * 0.45f, r * 1.25f, -1)
        b.circle(x + r * 1.35f, y + r * 0.05f, r * 0.8f, -1)
        b.round(x - r * 2.4f, y, x + r * 2.4f, y + r * 0.7f, r * 0.35f, -1)
    }

    private fun night(b: Brush, w: Float, h: Float, time: Float) {
        for (i in 0 until 90) {
            val x = hash(i * 3 + 1) % 1000 / 1000f * w
            val y = hash(i * 3 + 2) % 1000 / 1000f * h * 0.3f
            val twinkle = if ((i + (time * 2f).toInt()) % 11 == 0) 90 else 220
            b.circle(x, y, h * (0.0016f + i % 3 * 0.0008f), withAlpha(-1, twinkle))
        }
        val mx = w * 0.64f
        val my = h * 0.11f
        b.circle(mx, my, h * 0.1f, 0x18CFE0FF)
        b.circle(mx, my, h * 0.065f, 0x30CFE0FF)
        b.circle(mx, my, h * 0.042f, 0xFFF4F1DC.toInt())
        b.circle(mx - h * 0.012f, my - h * 0.008f, h * 0.009f, 0xFFD8D4BC.toInt())
        b.circle(mx + h * 0.014f, my + h * 0.012f, h * 0.007f, 0xFFD8D4BC.toInt())
        b.circle(mx + h * 0.01f, my - h * 0.018f, h * 0.004f, 0xFFD8D4BC.toInt())
    }
}
