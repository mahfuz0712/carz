package com.mux.carz.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.mux.carz.game.CarCatalog
import com.mux.carz.game.Levels
import com.mux.carz.game.Race
import com.mux.carz.game.Scene
import com.mux.carz.rendering.RoadRenderer

/** A small live view of a place, painted by the same renderer as the race. */
@Composable
fun ScenePreview(scene: Scene, modifier: Modifier = Modifier, moving: Boolean = false) {
    val renderer = remember { RoadRenderer() }
    val race = remember {
        Race(Levels.get(1), CarCatalog.cars.first()).also { preview ->
            preview.cars.forEachIndexed { i, car -> car.distance = 60f + i * 12f }
            preview.player.distance = 60f
        }
    }
    var frame by remember { mutableLongStateOf(0L) }
    if (moving) {
        LaunchedEffect(Unit) {
            var last = 0L
            while (true) {
                withFrameNanos { now ->
                    if (last != 0L) {
                        val step = ((now - last) / 1_000_000_000f).coerceAtMost(0.05f) * 14f
                        for (car in race.cars) car.distance += step
                    }
                    last = now
                    frame = now
                }
            }
        }
    }
    Canvas(modifier) {
        // Reading the frame time makes the canvas repaint on every tick.
        if (frame < 0L) return@Canvas
        renderer.scene = scene
        drawIntoCanvas {
            val canvas = it.nativeCanvas
            canvas.save()
            canvas.clipRect(0f, 0f, size.width, size.height)
            renderer.draw(canvas, race, false, size.width, size.height)
            canvas.restore()
        }
    }
}
