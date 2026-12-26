package com.mux.carz.rendering

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface

/** One paint and one path shared by all painters, so drawing a frame allocates nothing. */
class Brush {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val path = Path()
    lateinit var canvas: Canvas

    private fun fill(color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
    }

    fun rect(l: Float, t: Float, r: Float, b: Float, color: Int) {
        fill(color)
        canvas.drawRect(minOf(l, r), t, maxOf(l, r), b, paint)
    }

    fun round(l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int) {
        fill(color)
        canvas.drawRoundRect(minOf(l, r), t, maxOf(l, r), b, radius, radius, paint)
    }

    fun quad(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float, x4: Float, y4: Float, color: Int) {
        path.reset()
        path.moveTo(x1, y1)
        path.lineTo(x2, y2)
        path.lineTo(x3, y3)
        path.lineTo(x4, y4)
        path.close()
        fill(color)
        canvas.drawPath(path, paint)
    }

    fun triangle(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float, color: Int) {
        path.reset()
        path.moveTo(x1, y1)
        path.lineTo(x2, y2)
        path.lineTo(x3, y3)
        path.close()
        fill(color)
        canvas.drawPath(path, paint)
    }

    fun circle(x: Float, y: Float, radius: Float, color: Int) {
        fill(color)
        canvas.drawCircle(x, y, radius, paint)
    }

    fun oval(l: Float, t: Float, r: Float, b: Float, color: Int) {
        fill(color)
        canvas.drawOval(minOf(l, r), t, maxOf(l, r), b, paint)
    }

    fun line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float, color: Int) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width.coerceAtLeast(1f)
        paint.color = color
        canvas.drawLine(x1, y1, x2, y2, paint)
    }

    fun text(
        value: String, x: Float, y: Float, size: Float, color: Int,
        align: Paint.Align = Paint.Align.CENTER
    ) {
        fill(color)
        paint.typeface = FONT
        paint.textSize = size
        paint.textAlign = align
        canvas.drawText(value, x, y, paint)
    }

    companion object {
        val FONT: Typeface by lazy { Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC) }
    }
}

fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

/** Blend of two opaque colours; [t] = 0 gives [a], 1 gives [b]. */
fun mix(a: Int, b: Int, t: Float): Int {
    val k = (t.coerceIn(0f, 1f) * 256).toInt()
    val r = ((a shr 16 and 255) * (256 - k) + (b shr 16 and 255) * k) shr 8
    val g = ((a shr 8 and 255) * (256 - k) + (b shr 8 and 255) * k) shr 8
    val bl = ((a and 255) * (256 - k) + (b and 255) * k) shr 8
    return (a and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or bl
}

fun shade(color: Int, factor: Float): Int =
    if (factor < 1f) mix(color, 0xFF000000.toInt(), 1f - factor) else mix(color, -1, factor - 1f)

/** Stable pseudo-random number for roadside objects, so nothing flickers. */
fun hash(value: Int): Int {
    var v = value * -0x61c88647
    v = v xor (v ushr 15)
    v *= 0x2c1b3c6d
    v = v xor (v ushr 13)
    return v and 0x7fffffff
}
