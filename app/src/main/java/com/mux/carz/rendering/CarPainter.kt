package com.mux.carz.rendering

import android.graphics.Paint
import com.mux.carz.game.BodyStyle
import com.mux.carz.game.CarSpec

/** Vector arcade cars, rear view for the race and side view for the garage. */
class CarPainter {
    /** Proportions per body style, as fractions of the car's width or length. */
    private class Shape(
        val height: Float, val deck: Float, val roof: Float, val roofWidth: Float, val lightBar: Boolean,
        /** Side profile from tail to nose: x, y pairs with y up. */
        val profile: FloatArray
    )

    private val shapes = Array(BodyStyle.entries.size) { build(BodyStyle.entries[it]) }
    private val windows = Array(BodyStyle.entries.size) { panes(BodyStyle.entries[it]) }

    private fun shape(style: BodyStyle): Shape = shapes[style.ordinal]

    private fun glass(style: BodyStyle): FloatArray = windows[style.ordinal]

    private fun build(style: BodyStyle): Shape = when (style) {
        BodyStyle.COUPE -> Shape(0.58f, 0.58f, 1.00f, 0.40f, false,
            floatArrayOf(0f, .08f, 0f, .19f, .14f, .21f, .32f, .31f, .55f, .30f, .70f, .20f, .97f, .14f, 1f, .06f))
        BodyStyle.ROADSTER -> Shape(0.50f, 0.66f, 0.92f, 0.28f, false,
            floatArrayOf(0f, .07f, .01f, .18f, .30f, .19f, .36f, .25f, .40f, .18f, .58f, .18f, .66f, .26f, .72f, .16f, .98f, .11f, 1f, .05f))
        BodyStyle.MUSCLE -> Shape(0.62f, 0.62f, 1.00f, 0.48f, false,
            floatArrayOf(0f, .09f, 0f, .23f, .18f, .23f, .28f, .32f, .52f, .32f, .61f, .23f, .98f, .21f, 1f, .07f))
        BodyStyle.TRUCK -> Shape(0.82f, 0.60f, 1.00f, 0.66f, false,
            floatArrayOf(0f, .12f, 0f, .25f, .36f, .25f, .37f, .41f, .63f, .41f, .73f, .28f, .97f, .25f, 1f, .11f))
        BodyStyle.WEDGE -> Shape(0.52f, 0.66f, 0.96f, 0.56f, true,
            floatArrayOf(0f, .08f, 0f, .22f, .10f, .23f, .34f, .30f, .52f, .30f, .80f, .17f, 1f, .10f, 1f, .06f))
        BodyStyle.SUPER -> Shape(0.48f, 0.62f, 0.94f, 0.38f, false,
            floatArrayOf(0f, .09f, 0f, .24f, .22f, .22f, .42f, .27f, .56f, .26f, .76f, .15f, 1f, .07f, 1f, .05f))
        BodyStyle.GRAND -> Shape(0.54f, 0.60f, 0.98f, 0.36f, true,
            floatArrayOf(0f, .07f, .06f, .18f, .20f, .27f, .38f, .29f, .50f, .21f, .94f, .18f, 1f, .13f, .99f, .05f))
        BodyStyle.HYPER -> Shape(0.45f, 0.60f, 0.92f, 0.28f, true,
            floatArrayOf(0f, .12f, .02f, .25f, .08f, .19f, .30f, .21f, .46f, .27f, .58f, .25f, .78f, .12f, 1f, .06f, 1f, .04f))
    }

    /** Rear view: [cx] is the centre, [base] the ground line, [w] the car width in pixels. */
    fun draw(
        b: Brush, cx: Float, base: Float, w: Float, spec: CarSpec,
        braking: Boolean, boosting: Boolean, night: Boolean,
        /** Pixels above the ground while jumping, and steering -1..1 that tips the body. */
        lift: Float = 0f, lean: Float = 0f
    ) {
        val s = shape(spec.style)
        val h = w * s.height
        val truck = spec.style == BodyStyle.TRUCK
        val paintwork = if (night) shade(spec.color, 0.72f) else spec.color
        val trim = if (night) shade(spec.accent, 0.75f) else spec.accent
        val light = shade(paintwork, 1.3f)
        val dark = shade(paintwork, 0.68f)

        b.oval(cx - w * 0.66f, base - h * 0.08f, cx + w * 0.66f, base + h * 0.14f, if (lift > 0f) 0x38000000 else 0x55000000)
        b.canvas.save()
        b.canvas.translate(0f, -lift)
        b.canvas.rotate(lean * 4f, cx, base)
        // Fat off-road tyres that stick out past the body
        val tyre = if (truck) 0.62f else 0.54f
        for (side in -1..1 step 2) {
            val outer = cx + side * w * 0.62f
            val inner = cx + side * w * 0.33f
            b.round(outer, base - h * tyre, inner, base + h * 0.02f, w * 0.09f, TYRE)
            for (i in 1 until 4) {
                val y = base - h * tyre + h * tyre * i / 4f
                b.rect(outer - side * w * 0.04f, y, inner + side * w * 0.05f, y + h * 0.035f, TREAD)
            }
        }

        // Cabin first, so the body overlaps its lower edge
        val half = w * s.roofWidth / 2f
        val deck = base - h * s.deck
        val roof = base - h * s.roof
        cabin(b, cx, half + w * 0.13f, half, deck, roof, h * 0.07f, paintwork)
        cabin(b, cx, half + w * 0.07f, half - w * 0.02f, deck - h * 0.03f, roof + h * 0.08f, h * 0.04f, if (night) GLASS_NIGHT else GLASS)
        b.triangle(cx - half * 0.55f, roof + h * 0.09f, cx - half * 0.15f, roof + h * 0.09f, cx - half * 0.8f, deck - h * 0.05f, 0x40FFFFFF)
        // The driver, seen through the rear window
        val helmet = minOf(w * 0.085f, (deck - roof) * 0.42f)
        b.circle(cx - w * 0.08f, deck - helmet * 0.9f, helmet, trim)
        b.rect(cx - w * 0.08f - helmet, deck - helmet * 1.15f, cx - w * 0.08f + helmet, deck - helmet * 0.85f, -1)
        // Mirrors
        for (side in -1..1 step 2) {
            b.round(cx + side * (half + w * 0.10f), deck - h * 0.12f, cx + side * (half + w * 0.21f), deck - h * 0.02f, w * 0.02f, paintwork)
        }

        // Body with rounded rear haunches
        val path = b.path
        path.reset()
        path.moveTo(cx - w * 0.47f, base - h * 0.13f)
        path.quadTo(cx - w * 0.56f, base - h * 0.34f, cx - w * 0.50f, base - h * (s.deck - 0.10f))
        path.quadTo(cx - w * 0.47f, deck, cx - w * 0.36f, deck)
        path.lineTo(cx + w * 0.36f, deck)
        path.quadTo(cx + w * 0.47f, deck, cx + w * 0.50f, base - h * (s.deck - 0.10f))
        path.quadTo(cx + w * 0.56f, base - h * 0.34f, cx + w * 0.47f, base - h * 0.13f)
        path.close()
        b.paint.style = Paint.Style.FILL
        b.paint.color = paintwork
        b.canvas.drawPath(path, b.paint)
        b.round(cx - w * 0.40f, deck + h * 0.015f, cx + w * 0.40f, deck + h * 0.075f, h * 0.03f, light)
        b.round(cx - w * 0.48f, base - h * 0.27f, cx + w * 0.48f, base - h * 0.11f, h * 0.06f, dark)
        // Exhausts and number plate
        for (side in -1..1 step 2) b.circle(cx + side * w * 0.27f, base - h * 0.18f, w * 0.035f, EXHAUST)
        b.round(cx - w * 0.12f, base - h * 0.37f, cx + w * 0.12f, base - h * 0.23f, w * 0.01f, PLATE)

        // Tail lights
        val lamp = if (braking) 0xFFFF2D2D.toInt() else 0xFFD32F3F.toInt()
        val top = base - h * (s.deck - 0.11f)
        val bottom = top + h * 0.11f
        val inner = if (s.lightBar) 0.02f else 0.19f
        for (side in -1..1 step 2) {
            if (braking || night) {
                b.circle(cx + side * w * 0.32f, (top + bottom) / 2f, w * if (braking) 0.14f else 0.10f, withAlpha(lamp, 80))
            }
            b.round(cx + side * w * inner, top, cx + side * w * 0.45f, bottom, h * 0.04f, lamp)
        }

        if (spec.style == BodyStyle.SUPER || spec.style == BodyStyle.HYPER) {
            for (side in -1..1 step 2) {
                b.rect(cx + side * w * 0.36f, base - h * (s.deck + 0.14f), cx + side * w * 0.31f, deck, dark)
            }
            b.round(cx - w * 0.52f, base - h * (s.deck + 0.21f), cx + w * 0.52f, base - h * (s.deck + 0.12f), h * 0.04f, trim)
        } else {
            // Twin racing stripes over the roof
            for (side in -1..1 step 2) {
                b.rect(cx + side * w * 0.03f, roof, cx + side * w * 0.08f, roof + h * 0.08f, trim)
            }
        }

        if (boosting) {
            for (side in -1..1 step 2) {
                val x = cx + side * w * 0.27f
                val y = base - h * 0.18f
                b.triangle(x - w * 0.09f, y, x, y + h * 0.55f, x + w * 0.09f, y, 0x99FF6D00.toInt())
                b.circle(x, y, w * 0.11f, 0x99FF8F00.toInt())
                b.circle(x, y, w * 0.07f, 0xFFFFC400.toInt())
                b.circle(x, y, w * 0.032f, -1)
            }
        }
        b.canvas.restore()
    }

    private fun cabin(
        b: Brush, cx: Float, bottomHalf: Float, topHalf: Float, bottom: Float, top: Float,
        round: Float, color: Int
    ) {
        val path = b.path
        path.reset()
        path.moveTo(cx - bottomHalf, bottom)
        path.lineTo(cx - topHalf, top + round)
        path.quadTo(cx - topHalf, top, cx - topHalf + round, top)
        path.lineTo(cx + topHalf - round, top)
        path.quadTo(cx + topHalf, top, cx + topHalf, top + round)
        path.lineTo(cx + bottomHalf, bottom)
        path.close()
        b.paint.style = Paint.Style.FILL
        b.paint.color = color
        b.canvas.drawPath(path, b.paint)
    }

    /** Side windows, in the same units as the profile. */
    private fun panes(style: BodyStyle): FloatArray = when (style) {
        BodyStyle.COUPE -> floatArrayOf(.19f, .215f, .33f, .29f, .54f, .285f, .66f, .205f)
        BodyStyle.ROADSTER -> floatArrayOf(.60f, .185f, .655f, .24f, .695f, .175f)
        BodyStyle.MUSCLE -> floatArrayOf(.23f, .235f, .30f, .30f, .51f, .30f, .58f, .235f)
        BodyStyle.TRUCK -> floatArrayOf(.40f, .28f, .41f, .385f, .62f, .385f, .70f, .28f)
        BodyStyle.WEDGE -> floatArrayOf(.24f, .235f, .36f, .28f, .51f, .28f, .70f, .20f)
        BodyStyle.SUPER -> floatArrayOf(.33f, .23f, .43f, .255f, .55f, .245f, .69f, .17f)
        BodyStyle.GRAND -> floatArrayOf(.13f, .19f, .22f, .25f, .36f, .265f, .45f, .205f)
        BodyStyle.HYPER -> floatArrayOf(.34f, .205f, .47f, .25f, .57f, .232f, .69f, .16f)
    }

    /** Side view facing right: [left] and [base] are the rear ground corner. */
    fun drawSide(b: Brush, left: Float, base: Float, length: Float, spec: CarSpec) {
        val p = shape(spec.style).profile
        val wheel = length * if (spec.style == BodyStyle.TRUCK) 0.115f else 0.095f
        b.oval(left - length * 0.01f, base - wheel * 0.22f, left + length * 1.01f, base + wheel * 0.3f, 0x50000000)
        outlineOf(b, p, left, base, length)
        b.paint.color = spec.color
        b.canvas.drawPath(b.path, b.paint)
        b.paint.style = Paint.Style.STROKE
        b.paint.strokeWidth = (length * 0.007f).coerceAtLeast(1f)
        b.paint.color = shade(spec.color, 0.6f)
        b.canvas.drawPath(b.path, b.paint)

        outlineOf(b, glass(spec.style), left, base, length)
        b.paint.color = GLASS
        b.canvas.drawPath(b.path, b.paint)

        b.round(left + length * 0.06f, base - length * 0.112f, left + length * 0.94f, base - length * 0.092f, length * 0.01f, spec.accent)
        b.round(left + length * 0.04f, base - length * 0.072f, left + length * 0.96f, base - length * 0.045f, length * 0.012f, shade(spec.color, 0.62f))
        val tail = base - p[3] * length
        b.round(left, tail, left + length * 0.03f, tail + length * 0.045f, length * 0.008f, 0xFFD32F3F.toInt())
        val last = p.size - 4
        val nose = left + p[last] * length
        val noseY = base - p[last + 1] * length
        b.round(nose - length * 0.05f, noseY + length * 0.008f, nose - length * 0.01f, noseY + length * 0.035f, length * 0.008f, 0xFFFFF4B0.toInt())

        for (side in 0..1) {
            val cx = left + length * if (side == 0) 0.20f else 0.80f
            val cy = base - wheel
            b.circle(cx, cy, wheel * 1.12f, shade(spec.color, 0.45f))
            b.circle(cx, cy, wheel, TYRE)
            b.circle(cx, cy, wheel * 0.64f, 0xFFDDE3EA.toInt())
            for (spoke in 0 until 3) {
                val a = spoke * Math.PI.toFloat() / 3f
                val dx = kotlin.math.cos(a) * wheel * 0.58f
                val dy = kotlin.math.sin(a) * wheel * 0.58f
                b.line(cx - dx, cy - dy, cx + dx, cy + dy, wheel * 0.12f, 0xFF8A95A3.toInt())
            }
            b.circle(cx, cy, wheel * 0.18f, spec.accent)
        }
    }

    private fun outlineOf(b: Brush, points: FloatArray, left: Float, base: Float, length: Float) {
        val path = b.path
        path.reset()
        path.moveTo(left + points[0] * length, base - points[1] * length)
        for (i in 2 until points.size step 2) path.lineTo(left + points[i] * length, base - points[i + 1] * length)
        path.close()
        b.paint.style = Paint.Style.FILL
    }

    private companion object {
        val TYRE = 0xFF1C1F24.toInt()
        val TREAD = 0xFF3A404A.toInt()
        val EXHAUST = 0xFF33373D.toInt()
        val PLATE = 0xFFF5F5F5.toInt()
        val GLASS = 0xFF7EC8F2.toInt()
        val GLASS_NIGHT = 0xFF26435F.toInt()
    }
}
