package com.mux.carz.rendering

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.mux.carz.game.Car
import com.mux.carz.game.District
import com.mux.carz.game.Race
import com.mux.carz.game.Track
import kotlin.math.sin

/** Pseudo-3D road: segments are projected from the camera and painted far to near. */
class RoadRenderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val carPainter = CarPainter()
    private val scenery = Scenery()
    private var district: District? = null
    private var style = DistrictStyle.of(District.MARKET)
    private val xs = FloatArray(DRAW_SEGMENTS + 1)
    private val ys = FloatArray(DRAW_SEGMENTS + 1)
    private val scales = FloatArray(DRAW_SEGMENTS + 1)
    private var sky: LinearGradient? = null
    private var skyHeight = 0
    private var skyline = 0f

    fun draw(canvas: Canvas, race: Race, braking: Boolean) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        val track = race.track
        if (district != race.level.district) {
            district = race.level.district
            style = DistrictStyle.of(race.level.district)
            sky = null
        }
        val player = race.player
        val horizon = h * 0.40f
        val unit = h * 0.7f
        val camZ = player.distance - CAMERA_BACK
        val camX = player.x * 0.85f

        drawSky(canvas, w, h, horizon, track.curveAt(player.distance) * player.speed * 0.02f)

        val segment = Track.SEGMENT.toFloat()
        val base = kotlin.math.floor(camZ / segment).toInt()
        val offset = camZ / segment - base

        // Accumulate the bend so far segments swing further sideways.
        var bend = 0f
        var bendStep = -track.curveOfSegment(base) * offset * BEND
        for (n in 0..DRAW_SEGMENTS) {
            val z = ((n - offset) * segment).coerceAtLeast(NEAR)
            val scale = CAMERA_DEPTH / z
            scales[n] = scale
            xs[n] = w / 2f + scale * (bend - camX) * unit
            ys[n] = horizon + scale * CAMERA_HEIGHT * h / 2f
            bend += bendStep
            bendStep += track.curveOfSegment(base + n) * BEND
        }

        for (n in DRAW_SEGMENTS - 1 downTo 0) {
            drawSegment(canvas, track, base + n, n, w, unit)
            drawCars(canvas, race, camZ, n, w, unit, horizon, braking)
        }
        if (style.rain) drawRain(canvas, w, h, race.time + race.player.distance * 0.01f)
    }

    private fun drawSky(canvas: Canvas, w: Float, h: Float, horizon: Float, drift: Float) {
        if (sky == null || skyHeight != h.toInt()) {
            skyHeight = h.toInt()
            sky = LinearGradient(0f, 0f, 0f, horizon, style.skyTop, style.skyBottom, Shader.TileMode.CLAMP)
        }
        paint.style = Paint.Style.FILL
        paint.shader = sky
        canvas.drawRect(0f, 0f, w, horizon, paint)
        paint.shader = null

        skyline += drift
        // Two layers of towers give depth
        skylineLayer(canvas, w, h, horizon, w / 26f, skyline * 0.5f, 0.30f, 90)
        skylineLayer(canvas, w, h, horizon, w / 15f, skyline, 0.17f, 255)

        paint.color = 0xFF01050A.toInt()
        canvas.drawRect(0f, horizon, w, h, paint)
    }

    private fun skylineLayer(
        canvas: Canvas, w: Float, h: Float, horizon: Float, step: Float, scroll: Float, tallest: Float, alpha: Int
    ) {
        val shift = scroll.mod(step * 24f)
        var i = -1
        while (i * step - shift <= w) {
            val left = i * step - shift
            val n = i.mod(24)
            val tall = h * tallest * (0.3f + 0.7f * kotlin.math.abs(sin(n * 2.3f + tallest * 10f)))
            paint.color = withAlpha(style.tower, alpha)
            canvas.drawRect(left, horizon - tall, left + step * 0.82f, horizon, paint)
            paint.color = withAlpha(style.neon[n % style.neon.size], alpha / 2)
            canvas.drawRect(left, horizon - tall, left + step * 0.82f, horizon - tall + h * 0.004f, paint)
            paint.color = withAlpha(style.window, alpha / 3)
            var row = horizon - tall + h * 0.02f
            var k = 0
            while (row < horizon - h * 0.015f) {
                val at = left + step * 0.1f + ((n * 7 + k * 3) % 5) * step * 0.13f
                canvas.drawRect(at, row, at + step * 0.09f, row + h * 0.006f, paint)
                row += h * 0.022f
                k++
            }
            i++
        }
    }

    private fun drawRain(canvas: Canvas, w: Float, h: Float, t: Float) {
        paint.style = Paint.Style.FILL
        paint.strokeWidth = h * 0.0022f
        paint.color = 0x559FE8FF
        for (i in 0 until 90) {
            val x = (i * 137.5f + t * 90f).mod(w)
            val y = (i * 71.3f + t * h * 1.6f).mod(h)
            canvas.drawLine(x, y, x - h * 0.012f, y + h * 0.05f, paint)
        }
    }

    private fun drawSegment(canvas: Canvas, track: Track, index: Int, n: Int, w: Float, unit: Float) {
        val y1 = ys[n]
        val y2 = ys[n + 1]
        val x1 = xs[n]
        val x2 = xs[n + 1]
        val r1 = scales[n] * Track.ROAD_HALF_WIDTH * unit
        val r2 = scales[n + 1] * Track.ROAD_HALF_WIDTH * unit
        val wrapped = index.mod(track.segmentCount)
        val band = wrapped / 3 % 2 == 0
        val fade = (255 - n * 255 / DRAW_SEGMENTS).coerceIn(40, 255)
        paint.style = Paint.Style.FILL

        paint.color = if (!style.buildings) {
            if (band) 0xFF062238.toInt() else 0xFF05192C.toInt() // water below the bridge
        } else {
            if (band) 0xFF0A0C12.toInt() else 0xFF07090E.toInt()
        }
        canvas.drawRect(0f, y2, w, y1 + 1f, paint)

        paint.color = if (band) 0xFF0B1622.toInt() else 0xFF09121D.toInt()
        canvas.drawPath(path.quad(x1 - r1, y1 + 1f, x1 + r1, y1 + 1f, x2 + r2, y2, x2 - r2, y2), paint)

        // Neon kerbs
        paint.color = withAlpha(style.neon[if (band) 0 else 1], fade)
        for (side in intArrayOf(-1, 1)) {
            canvas.drawPath(
                path.quad(
                    x1 + side * r1, y1 + 1f, x1 + side * r1 * 1.08f, y1 + 1f,
                    x2 + side * r2 * 1.08f, y2, x2 + side * r2, y2
                ), paint
            )
        }

        if (band) {
            paint.color = withAlpha(0xD6F8FF, fade * 2 / 3)
            for (lane in floatArrayOf(-1f / 3f, 1f / 3f)) {
                canvas.drawPath(
                    path.quad(
                        x1 + r1 * (lane - 0.012f), y1 + 1f, x1 + r1 * (lane + 0.012f), y1 + 1f,
                        x2 + r2 * (lane + 0.012f), y2, x2 + r2 * (lane - 0.012f), y2
                    ), paint
                )
            }
        }

        // Start / finish: chequered strip
        if (wrapped == 0) {
            val cells = 12
            for (c in 0 until cells) {
                paint.color = if (c % 2 == 0) 0xFFD6F8FF.toInt() else 0xFF000000.toInt()
                val a = -1f + 2f * c / cells
                val b = -1f + 2f * (c + 1) / cells
                canvas.drawPath(path.quad(x1 + r1 * a, y1, x1 + r1 * b, y1, x2 + r2 * b, y2, x2 + r2 * a, y2), paint)
            }
            drawGantry(canvas, x1, y1, r1, scales[n] * unit)
        }
        if (wrapped != 0) {
            // Far props fade into the haze.
            scenery.draw(canvas, style, wrapped, x1, y1, r1, scales[n] * unit, fade)
        }
    }

    private fun drawGantry(canvas: Canvas, x: Float, y: Float, road: Float, metre: Float) {
        val top = y - metre * 6f
        paint.color = 0xFF19E3FF.toInt()
        canvas.drawRect(x - road * 1.15f, top, x - road * 1.10f, y, paint)
        canvas.drawRect(x + road * 1.10f, top, x + road * 1.15f, y, paint)
        canvas.drawRect(x - road * 1.15f, top, x + road * 1.15f, top + metre * 0.5f, paint)
    }

    private fun drawCars(
        canvas: Canvas, race: Race, camZ: Float, n: Int,
        w: Float, unit: Float, horizon: Float, braking: Boolean
    ) {
        val segment = Track.SEGMENT.toFloat()
        val h = canvas.height.toFloat()
        val visible = ArrayList<Pair<Float, Car>>(2)
        for (car in race.cars) {
            val ahead = if (car.isPlayer) CAMERA_BACK else race.track.gap(camZ, car.distance)
            if (ahead < MIN_CAR_DEPTH) continue
            val slot = kotlin.math.floor((camZ + ahead) / segment).toInt() -
                kotlin.math.floor(camZ / segment).toInt()
            if (slot == n) visible += ahead to car
        }
        visible.sortByDescending { it.first }
        for ((ahead, car) in visible) {
            // Interpolate the road centre between the two edges of this segment.
            val t = (((camZ + ahead) / segment).mod(1f)).coerceIn(0f, 1f)
            val scale = CAMERA_DEPTH / ahead
            val shift = race.player.x * 0.85f
            val near = xs[n] + (shift * scales[n] * unit)
            val far = xs[n + 1] + (shift * scales[n + 1] * unit)
            val centre = near + (far - near) * t - shift * scale * unit
            carPainter.draw(
                canvas,
                centre + car.x * scale * unit,
                horizon + scale * CAMERA_HEIGHT * h / 2f,
                scale * CAR_DRAW_WIDTH * unit,
                car.spec,
                braking = car.isPlayer && braking,
                boosting = car.boosting
            )
        }
    }

    private companion object {
        const val DRAW_SEGMENTS = 120
        const val CAMERA_BACK = 7f
        const val CAMERA_HEIGHT = 5f
        const val CAMERA_DEPTH = 0.95f
        const val NEAR = 1.5f
        const val MIN_CAR_DEPTH = 3f
        const val BEND = 0.035f
        const val CAR_DRAW_WIDTH = 2.3f
    }
}
