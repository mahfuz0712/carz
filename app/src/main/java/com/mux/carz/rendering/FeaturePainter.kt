package com.mux.carz.rendering

import com.mux.carz.game.FeatureKind
import kotlin.math.sin

/** Ramps, nitro canisters and the loose things on the verge. */
class FeaturePainter {
    /** A wedge rising from the near edge to [lipY] at the far edge, whose ground line is [farY]. */
    fun ramp(
        b: Brush, s: EnvironmentStyle, nearLeft: Float, nearRight: Float, nearY: Float,
        farLeft: Float, farRight: Float, lipY: Float, farY: Float
    ) {
        val side = s.light.apply(c(0xFF8D5A34))
        b.triangle(nearLeft, nearY, farLeft, lipY, farLeft, farY, side)
        b.triangle(nearRight, nearY, farRight, lipY, farRight, farY, side)
        b.quad(nearLeft, nearY, nearRight, nearY, farRight, lipY, farLeft, lipY, s.light.apply(c(0xFFFFC21A)))
        // Arrows pointing up the slope
        val dark = s.light.apply(c(0xFF37474F))
        for (row in 0 until 2) {
            val t = 0.18f + row * 0.38f
            val y = nearY + (lipY - nearY) * t
            val tip = nearY + (lipY - nearY) * (t + 0.3f)
            val left = nearLeft + (farLeft - nearLeft) * t
            val right = nearRight + (farRight - nearRight) * t
            val middle = (left + right) / 2f
            val half = (right - left) * 0.3f
            b.triangle(middle - half, y, middle, tip, middle + half, y, dark)
        }
        b.line(farLeft, lipY, farRight, lipY, (nearY - lipY) * 0.08f, -1)
    }

    fun item(b: Brush, s: EnvironmentStyle, kind: FeatureKind, x: Float, y: Float, m: Float, time: Float) {
        SceneryKit.shadow(b, x, y, m * 0.8f)
        when (kind) {
            FeatureKind.NITRO -> {
                val top = y - m * (2f + 0.2f * sin(time * 4f))
                b.circle(x, top + m * 0.75f, m * 1.25f, 0x3340C4FF)
                b.round(x - m * 0.5f, top, x + m * 0.5f, top + m * 1.6f, m * 0.3f, c(0xFF1E88E5))
                b.rect(x - m * 0.2f, top - m * 0.3f, x + m * 0.2f, top, c(0xFFCFD8DC))
                b.rect(x - m * 0.5f, top + m * 0.55f, x + m * 0.5f, top + m * 1.05f, -1)
                b.text("N", x, top + m * 1.02f, m * 0.62f, c(0xFF1565C0))
            }
            FeatureKind.CRATE -> {
                val wood = s.light.apply(c(0xFFD29A52))
                val frame = s.light.apply(c(0xFF8D5A2B))
                b.rect(x - m * 0.75f, y - m * 1.4f, x + m * 0.75f, y, wood)
                b.line(x - m * 0.7f, y - m * 1.35f, x + m * 0.7f, y - m * 0.05f, m * 0.16f, frame)
                b.line(x - m * 0.7f, y - m * 0.05f, x + m * 0.7f, y - m * 1.35f, m * 0.16f, frame)
                b.rect(x - m * 0.75f, y - m * 1.4f, x + m * 0.75f, y - m * 1.22f, frame)
                b.rect(x - m * 0.75f, y - m * 0.18f, x + m * 0.75f, y, frame)
            }
            FeatureKind.CONE -> {
                val orange = s.light.apply(c(0xFFFF6D00))
                b.rect(x - m * 0.6f, y - m * 0.18f, x + m * 0.6f, y, orange)
                b.triangle(x - m * 0.42f, y - m * 0.15f, x, y - m * 1.5f, x + m * 0.42f, y - m * 0.15f, orange)
                b.quad(x - m * 0.27f, y - m * 0.65f, x - m * 0.17f, y - m * 0.95f, x + m * 0.17f, y - m * 0.95f, x + m * 0.27f, y - m * 0.65f, -1)
            }
            else -> {
                val red = s.light.apply(c(0xFFD84315))
                val band = s.light.apply(c(0xFFECEFF1))
                b.round(x - m * 0.6f, y - m * 1.5f, x + m * 0.6f, y, m * 0.22f, red)
                b.rect(x - m * 0.63f, y - m * 1.15f, x + m * 0.63f, y - m * 0.95f, band)
                b.rect(x - m * 0.63f, y - m * 0.55f, x + m * 0.63f, y - m * 0.35f, band)
            }
        }
    }

    private fun c(v: Long) = v.toInt()
}
