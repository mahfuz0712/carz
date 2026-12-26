package com.mux.carz.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.mux.carz.game.CarSpec
import com.mux.carz.rendering.Brush
import com.mux.carz.rendering.CarPainter

/** Side view of a car, drawn by the same painter the game uses. */
@Composable
fun CarPreview(car: CarSpec, modifier: Modifier = Modifier) {
    val painter = remember { CarPainter() }
    val brush = remember { Brush() }
    Canvas(modifier) {
        val length = minOf(size.width * 0.96f, size.height * 2.3f)
        drawIntoCanvas {
            brush.canvas = it.nativeCanvas
            painter.drawSide(brush, (size.width - length) / 2f, size.height * 0.88f, length, car)
        }
    }
}
