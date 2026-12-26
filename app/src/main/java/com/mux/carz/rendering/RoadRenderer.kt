package com.mux.carz.rendering

import android.graphics.Canvas
import com.mux.carz.game.Car
import com.mux.carz.game.EnvironmentType
import com.mux.carz.game.Race
import com.mux.carz.game.Scene
import com.mux.carz.game.Track
import com.mux.carz.rendering.RoadView.Companion.DRAW_SEGMENTS
import kotlin.math.floor

/** Pseudo-3D road: slices are projected from the camera and painted far to near. */
class RoadRenderer(scene: Scene = Scene()) {
    var scene: Scene = scene
        set(value) {
            field = value
            style = EnvironmentStyle.of(value)
        }

    private var style = EnvironmentStyle.of(scene)
    private val brush = Brush()
    private val view = RoadView()
    private val sky = SkyPainter()
    private val carPainter = CarPainter()
    private val city = CityScenery()
    private val village = VillageScenery()
    private var skyline = 0f

    /** Cars found in front of the camera this frame and their distance from it. */
    private var cars = arrayOfNulls<Car>(8)
    private var depths = FloatArray(8)
    private var carCount = 0
    private var cameraOffset = 0f

    private val scenery: RoadsideScenery
        get() = when (style.scene.environment) {
            EnvironmentType.CITY -> city
            EnvironmentType.VILLAGE -> village
        }

    /** Draws into the [width] by [height] area at the canvas origin. */
    fun draw(canvas: Canvas, race: Race, braking: Boolean, width: Float, height: Float) {
        brush.canvas = canvas
        val track = race.track
        val player = race.player
        val camZ = player.distance - CAMERA_BACK
        val camX = player.x * 0.85f
        cameraOffset = camX
        project(track, camZ, camX, width, height)

        skyline += track.curveAt(player.distance) * player.speed * 0.02f
        sky.draw(brush, style, view, race.time, skyline)
        val places = scenery
        places.backdrop(brush, style, view, skyline)
        // Fill behind the farthest slice
        brush.rect(0f, view.horizon, width, height, style.light.apply(style.road.groundA, 0.85f))

        // Ground, road and buildings
        for (n in DRAW_SEGMENTS - 1 downTo 0) {
            slice(n)
            places.structures(brush, style, view, n)
        }
        if (style.night) headlights(race, camX)

        // Everything that stands in front of the buildings
        collectCars(race, camZ)
        var next = 0
        for (n in DRAW_SEGMENTS - 1 downTo 0) {
            places.props(brush, style, view, n)
            while (next < carCount && slot(camZ, depths[next]) >= n) {
                car(cars[next]!!, depths[next], camZ, braking)
                next++
            }
        }
    }

    private fun project(track: Track, camZ: Float, camX: Float, w: Float, h: Float) {
        view.width = w
        view.height = h
        view.track = track
        view.horizon = h * HORIZON
        view.unit = h * UNIT
        val segment = Track.SEGMENT.toFloat()
        view.base = floor(camZ / segment).toInt()
        val offset = camZ / segment - view.base
        // Accumulate the bend so far slices swing further sideways.
        var bend = 0f
        var bendStep = -track.curveOfSegment(view.base) * offset * BEND
        for (n in 0..DRAW_SEGMENTS) {
            val z = ((n - offset) * segment).coerceAtLeast(NEAR)
            val scale = CAMERA_DEPTH / z
            view.scales[n] = scale
            view.xs[n] = w / 2f + scale * (bend - camX) * view.unit
            view.ys[n] = view.horizon + scale * CAMERA_HEIGHT * h / 2f
            bend += bendStep
            bendStep += track.curveOfSegment(view.base + n) * BEND
        }
    }

    private fun slice(n: Int) {
        val y1 = view.ys[n] + 1f
        val y2 = view.ys[n + 1]
        if (y2 > view.height) return
        val index = view.index(n)
        val band = index / 3 % 2 == 0
        val haze = view.haze(n)
        val light = style.light
        val road = style.road
        val village = style.scene.environment == EnvironmentType.VILLAGE

        brush.rect(0f, y2, view.width, y1, light.apply(if (band) road.groundA else road.groundB, haze))
        if (village) fields(n, index, y1, y2, haze)

        strip(n, -PAVEMENT, PAVEMENT, light.apply(if (band) road.pavementA else road.pavementB, haze))
        // Paving joints
        if (!village && index % 2 == 0 && view.metre(n) > 5f) {
            for (side in -1..1 step 2) {
                brush.line(view.x(n, side * KERB), view.ys[n], view.x(n, side * PAVEMENT), view.ys[n], view.metre(n) * 0.05f, light.apply(0xFF9E968A.toInt(), haze))
            }
        }
        val fineBand = index % 2 == 0
        strip(n, -KERB, KERB, light.apply(if (fineBand) road.kerbA else road.kerbB, haze))
        strip(n, -HALF, HALF, light.apply(if (band) road.asphaltA else road.asphaltB, haze))

        val edge = light.apply(road.edgeLine, haze)
        strip(n, -HALF + 0.25f, -HALF + 0.5f, edge)
        strip(n, HALF - 0.5f, HALF - 0.25f, edge)
        if (index % 4 < 2) {
            val lane = light.apply(road.laneLine, haze)
            if (village) {
                strip(n, -0.14f, 0.14f, lane)
            } else {
                strip(n, -2.11f, -1.89f, lane)
                strip(n, 1.89f, 2.11f, lane)
            }
        }
        if (!village) {
            // Zebra crossing just before the traffic lights
            if (index % 46 == 22) {
                val white = light.apply(-1, haze)
                for (i in 0 until 8) strip(n, -5.2f + i * 1.35f, -4.5f + i * 1.35f, white)
            }
        }
        if (index == 0) {
            for (i in 0 until 12) {
                strip(n, -HALF + i, -HALF + i + 1f, if (i % 2 == 0) light.apply(-1) else 0xFF1B1B1B.toInt())
            }
        }
    }

    /** Crop fields beyond the verge, changing every few dozen metres. */
    private fun fields(n: Int, index: Int, y1: Float, y2: Float, haze: Float) {
        for (side in -1..1 step 2) {
            val kind = hash(index / 20 * 2 + side + 100) % 5
            if (kind > 2) continue
            val base = if (kind == 0) 0xFFE9C64A.toInt() else if (kind == 1) 0xFF9BCB45.toInt() else 0xFFA9713F.toInt()
            val color = style.light.apply(if (index % 2 == 0) base else shade(base, 0.86f), haze)
            val inner1 = view.x(n, side * 14f)
            val inner2 = view.x(n + 1, side * 14f)
            val outer = if (side < 0) 0f else view.width
            if ((side < 0 && inner1 < 0f && inner2 < 0f) || (side > 0 && inner1 > view.width && inner2 > view.width)) continue
            brush.quad(inner1, y1, outer, y1, outer, y2, inner2, y2, color)
        }
    }

    /** A band of road between [from] and [to] metres from the centre. */
    private fun strip(n: Int, from: Float, to: Float, color: Int) {
        brush.quad(
            view.x(n, from), view.ys[n] + 1f, view.x(n, to), view.ys[n] + 1f,
            view.x(n + 1, to), view.ys[n + 1], view.x(n + 1, from), view.ys[n + 1], color
        )
    }

    /** The player's beam on the road at night. */
    private fun headlights(race: Race, camX: Float) {
        val x = race.player.x
        val h = view.height
        fun sx(z: Float, lateral: Float) = view.width / 2f + CAMERA_DEPTH / z * (lateral - camX) * view.unit
        fun sy(z: Float) = view.horizon + CAMERA_DEPTH / z * CAMERA_HEIGHT * h / 2f
        val start = CAMERA_BACK + 2f
        for (i in 0 until 3) {
            val reach = 20f + i * 9f
            val spread = 2.2f + i * 0.9f
            brush.quad(
                sx(start, x - 0.9f), sy(start), sx(start, x + 0.9f), sy(start),
                sx(reach, x + spread), sy(reach), sx(reach, x - spread), sy(reach), 0x0EFFF3C4
            )
        }
    }

    private fun slot(camZ: Float, depth: Float): Int {
        val segment = Track.SEGMENT.toFloat()
        return floor((camZ + depth) / segment).toInt() - view.base
    }

    /** Gathers visible cars, farthest first, reusing the same arrays every frame. */
    private fun collectCars(race: Race, camZ: Float) {
        if (cars.size < race.cars.size) {
            cars = arrayOfNulls(race.cars.size)
            depths = FloatArray(race.cars.size)
        }
        carCount = 0
        for (i in race.cars.indices) {
            val car = race.cars[i]
            val ahead = if (car.isPlayer) CAMERA_BACK else race.track.gap(camZ, car.distance)
            if (ahead < MIN_CAR_DEPTH || slot(camZ, ahead) >= DRAW_SEGMENTS) continue
            var at = carCount
            while (at > 0 && depths[at - 1] < ahead) {
                cars[at] = cars[at - 1]
                depths[at] = depths[at - 1]
                at--
            }
            cars[at] = car
            depths[at] = ahead
            carCount++
        }
    }

    private fun car(car: Car, ahead: Float, camZ: Float, braking: Boolean) {
        val n = slot(camZ, ahead).coerceIn(0, DRAW_SEGMENTS - 1)
        // Interpolate the road centre between the two edges of this slice.
        val t = ((camZ + ahead) / Track.SEGMENT).mod(1f).coerceIn(0f, 1f)
        val scale = CAMERA_DEPTH / ahead
        val camX = view.width / 2f
        val near = view.xs[n] - camX
        val far = view.xs[n + 1] - camX
        // Road centre at this exact depth, from the bend of the slice plus the camera offset.
        val bendNear = near / (view.scales[n] * view.unit) + cameraOffset
        val bendFar = far / (view.scales[n + 1] * view.unit) + cameraOffset
        val bend = bendNear + (bendFar - bendNear) * t
        carPainter.draw(
            brush,
            camX + (bend - cameraOffset + car.x) * scale * view.unit,
            view.horizon + scale * CAMERA_HEIGHT * view.height / 2f,
            scale * CAR_DRAW_WIDTH * view.unit,
            car.spec,
            braking = car.isPlayer && braking,
            boosting = car.boosting,
            night = style.night
        )
    }

    private companion object {
        const val CAMERA_BACK = 7f
        const val CAMERA_HEIGHT = 5f
        const val CAMERA_DEPTH = 0.95f
        const val NEAR = 1.5f
        const val MIN_CAR_DEPTH = 3f
        const val BEND = 0.035f
        const val CAR_DRAW_WIDTH = 2.3f
        const val HORIZON = 0.42f
        const val UNIT = 0.62f
        const val HALF = Track.ROAD_HALF_WIDTH
        const val KERB = 6.55f
        const val PAVEMENT = 14f
    }
}
