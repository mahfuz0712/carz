package com.mux.carz.rendering

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.mux.carz.game.BodyStyle
import com.mux.carz.game.CarSpec

/** Vector cyberpunk cars, rear view for the race and side view for the garage. */
class CarPainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    /** Proportions per body style, as fractions of the car's width or length. */
    private class Shape(
        val height: Float, val deck: Float, val roof: Float, val roofWidth: Float, val lightBar: Boolean,
        /** Side profile from tail to nose: x, y pairs with y up. */
        val profile: FloatArray
    )

    private fun shape(style: BodyStyle): Shape = when (style) {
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
    fun draw(canvas: Canvas, cx: Float, base: Float, w: Float, spec: CarSpec, braking: Boolean, boosting: Boolean) {
        val s = shape(spec.style)
        val h = w * s.height
        val truck = spec.style == BodyStyle.TRUCK
        paint.style = Paint.Style.FILL

        // Neon underglow and tyres
        paint.color = withAlpha(spec.accent, 70)
        canvas.drawOval(cx - w * 0.66f, base - h * 0.10f, cx + w * 0.66f, base + h * 0.16f, paint)
        paint.color = 0xFF02060A.toInt()
        val tyre = if (truck) 0.44f else 0.34f
        canvas.drawRect(cx - w * 0.52f, base - h * tyre, cx - w * 0.29f, base, paint)
        canvas.drawRect(cx + w * 0.29f, base - h * tyre, cx + w * 0.52f, base, paint)

        // Cabin first, so the body overlaps its lower edge
        val half = w * s.roofWidth / 2f
        paint.color = spec.color
        path.quad(
            cx - half - w * 0.13f, base - h * s.deck, cx - half, base - h * s.roof,
            cx + half, base - h * s.roof, cx + half + w * 0.13f, base - h * s.deck
        )
        canvas.drawPath(path, paint)
        outline(canvas, spec.accent, w)
        paint.style = Paint.Style.FILL
        paint.color = 0xFF07131F.toInt()
        path.quad(
            cx - half - w * 0.07f, base - h * (s.deck + 0.03f), cx - half + w * 0.02f, base - h * (s.roof - 0.07f),
            cx + half - w * 0.02f, base - h * (s.roof - 0.07f), cx + half + w * 0.07f, base - h * (s.deck + 0.03f)
        )
        canvas.drawPath(path, paint)

        // Body with wide rear haunches
        paint.color = spec.color
        path.reset()
        path.moveTo(cx - w * 0.48f, base - h * 0.14f)
        path.lineTo(cx - w * 0.53f, base - h * 0.42f)
        path.lineTo(cx - w * 0.44f, base - h * s.deck)
        path.lineTo(cx + w * 0.44f, base - h * s.deck)
        path.lineTo(cx + w * 0.53f, base - h * 0.42f)
        path.lineTo(cx + w * 0.48f, base - h * 0.14f)
        path.close()
        canvas.drawPath(path, paint)
        outline(canvas, spec.accent, w)
        paint.style = Paint.Style.FILL

        // Diffuser and exhausts
        paint.color = 0xFF05090E.toInt()
        canvas.drawRect(cx - w * 0.34f, base - h * 0.24f, cx + w * 0.34f, base - h * 0.10f, paint)

        // Tail lights
        val light = if (braking) 0xFFFF2D2D.toInt() else 0xFFC01830.toInt()
        val top = base - h * (s.deck - 0.10f)
        val bottom = top + h * 0.09f
        paint.color = withAlpha(light, if (braking) 110 else 50)
        canvas.drawRect(cx - w * 0.50f, top - h * 0.05f, cx + w * 0.50f, bottom + h * 0.05f, paint)
        paint.color = light
        if (s.lightBar) {
            canvas.drawRect(cx - w * 0.46f, top, cx + w * 0.46f, bottom, paint)
        } else {
            canvas.drawRect(cx - w * 0.45f, top, cx - w * 0.17f, bottom, paint)
            canvas.drawRect(cx + w * 0.17f, top, cx + w * 0.45f, bottom, paint)
        }
        if (spec.style == BodyStyle.SUPER || spec.style == BodyStyle.HYPER) {
            paint.color = spec.accent
            canvas.drawRect(cx - w * 0.50f, base - h * (s.deck + 0.20f), cx + w * 0.50f, base - h * (s.deck + 0.14f), paint)
            canvas.drawRect(cx - w * 0.36f, base - h * (s.deck + 0.14f), cx - w * 0.32f, base - h * s.deck, paint)
            canvas.drawRect(cx + w * 0.32f, base - h * (s.deck + 0.14f), cx + w * 0.36f, base - h * s.deck, paint)
        }

        if (boosting) {
            for (side in floatArrayOf(-0.2f, 0.2f)) {
                paint.color = 0xAA19E3FF.toInt()
                canvas.drawCircle(cx + w * side, base - h * 0.17f, w * 0.085f, paint)
                paint.color = 0xFFFFFFFF.toInt()
                canvas.drawCircle(cx + w * side, base - h * 0.17f, w * 0.035f, paint)
            }
        }
    }

    /** Side windows, in the same units as the profile. */
    private fun glass(style: BodyStyle): FloatArray = when (style) {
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
    fun drawSide(canvas: Canvas, left: Float, base: Float, length: Float, spec: CarSpec) {
        val s = shape(spec.style)
        val p = s.profile
        val wheel = length * if (spec.style == BodyStyle.TRUCK) 0.115f else 0.092f
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(spec.accent, 55)
        canvas.drawOval(left, base - wheel * 0.25f, left + length, base + wheel * 0.45f, paint)

        paint.color = spec.color
        path.reset()
        path.moveTo(left + p[0] * length, base - p[1] * length)
        for (i in 2 until p.size step 2) path.lineTo(left + p[i] * length, base - p[i + 1] * length)
        path.close()
        canvas.drawPath(path, paint)
        outline(canvas, spec.accent, length * 0.5f)

        // Glasshouse
        val g = glass(spec.style)
        paint.style = Paint.Style.FILL
        paint.color = 0xFF07131F.toInt()
        path.reset()
        path.moveTo(left + g[0] * length, base - g[1] * length)
        for (i in 2 until g.size step 2) path.lineTo(left + g[i] * length, base - g[i + 1] * length)
        path.close()
        canvas.drawPath(path, paint)
        outline(canvas, withAlpha(spec.accent, 150), length * 0.3f)

        paint.style = Paint.Style.FILL
        paint.color = spec.accent
        canvas.drawRect(left + length * 0.08f, base - length * 0.105f, left + length * 0.92f, base - length * 0.092f, paint)
        paint.color = 0xFFFF2038.toInt()
        canvas.drawRect(left, base - p[3] * length, left + length * 0.025f, base - p[3] * length + length * 0.045f, paint)

        for (at in floatArrayOf(0.20f, 0.80f)) {
            val cx = left + length * at
            val cy = base - wheel
            paint.style = Paint.Style.FILL
            paint.color = 0xFF02060A.toInt()
            canvas.drawCircle(cx, cy, wheel, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = wheel * 0.12f
            paint.color = spec.accent
            canvas.drawCircle(cx, cy, wheel * 0.66f, paint)
            paint.color = 0xFF5B6B78.toInt()
            for (spoke in 0 until 3) {
                val a = spoke * Math.PI.toFloat() / 3f
                val dx = kotlin.math.cos(a) * wheel * 0.62f
                val dy = kotlin.math.sin(a) * wheel * 0.62f
                canvas.drawLine(cx - dx, cy - dy, cx + dx, cy + dy, paint)
            }
        }
    }

    private fun outline(canvas: Canvas, color: Int, w: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = (w * 0.016f).coerceAtLeast(1f)
        paint.color = color
        canvas.drawPath(path, paint)
    }
}
