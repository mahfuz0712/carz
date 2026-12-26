package com.mux.carz.rendering

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/** Vector rear view of a sports car, so no bitmap assets are needed. */
class CarPainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    /** [cx] is the centre, [base] the ground line, [w] the car width in pixels. */
    fun draw(canvas: Canvas, cx: Float, base: Float, w: Float, color: Int, braking: Boolean, boosting: Boolean) {
        val h = w * 0.58f
        paint.style = Paint.Style.FILL

        // Underglow and tyres
        paint.color = withAlpha(color, 60)
        canvas.drawOval(cx - w * 0.62f, base - h * 0.12f, cx + w * 0.62f, base + h * 0.14f, paint)
        paint.color = 0xFF02060A.toInt()
        canvas.drawRect(cx - w * 0.50f, base - h * 0.34f, cx - w * 0.30f, base, paint)
        canvas.drawRect(cx + w * 0.30f, base - h * 0.34f, cx + w * 0.50f, base, paint)

        // Body
        paint.color = 0xFF0A1826.toInt()
        path.quad(
            cx - w * 0.50f, base - h * 0.14f, cx - w * 0.46f, base - h * 0.58f,
            cx + w * 0.46f, base - h * 0.58f, cx + w * 0.50f, base - h * 0.14f
        )
        canvas.drawPath(path, paint)
        outline(canvas, color, w)

        // Cabin
        paint.style = Paint.Style.FILL
        paint.color = 0xFF06101A.toInt()
        path.quad(
            cx - w * 0.33f, base - h * 0.58f, cx - w * 0.20f, base - h,
            cx + w * 0.20f, base - h, cx + w * 0.33f, base - h * 0.58f
        )
        canvas.drawPath(path, paint)
        outline(canvas, color, w)

        // Spoiler stripe and tail lights
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawRect(cx - w * 0.44f, base - h * 0.62f, cx + w * 0.44f, base - h * 0.55f, paint)
        paint.color = if (braking) 0xFFFF2D2D.toInt() else 0xFF9A2030.toInt()
        canvas.drawRect(cx - w * 0.42f, base - h * 0.44f, cx - w * 0.16f, base - h * 0.34f, paint)
        canvas.drawRect(cx + w * 0.16f, base - h * 0.44f, cx + w * 0.42f, base - h * 0.34f, paint)

        if (boosting) {
            for (side in floatArrayOf(-0.2f, 0.2f)) {
                paint.color = 0xAA19E3FF.toInt()
                canvas.drawCircle(cx + w * side, base - h * 0.2f, w * 0.085f, paint)
                paint.color = 0xFFFFFFFF.toInt()
                canvas.drawCircle(cx + w * side, base - h * 0.2f, w * 0.035f, paint)
            }
        }
    }

    private fun outline(canvas: Canvas, color: Int, w: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = (w * 0.018f).coerceAtLeast(1f)
        paint.color = color
        canvas.drawPath(path, paint)
    }
}
