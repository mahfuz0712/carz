package com.mux.carz.rendering

import android.graphics.Path

/** Rectangle with the top-left and bottom-right corners cut: the HUD frame. */
fun Path.hudBox(left: Float, top: Float, right: Float, bottom: Float, cut: Float): Path {
    reset()
    moveTo(left + cut, top)
    lineTo(right, top)
    lineTo(right, bottom - cut)
    lineTo(right - cut, bottom)
    lineTo(left, bottom)
    lineTo(left, top + cut)
    close()
    return this
}

fun Path.quad(
    x1: Float, y1: Float, x2: Float, y2: Float,
    x3: Float, y3: Float, x4: Float, y4: Float
): Path {
    reset()
    moveTo(x1, y1)
    lineTo(x2, y2)
    lineTo(x3, y3)
    lineTo(x4, y4)
    close()
    return this
}

fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)
