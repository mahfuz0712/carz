package com.mux.carz.rendering

import android.graphics.Canvas
import com.mux.carz.game.Car
import com.mux.carz.game.EnvironmentType
import com.mux.carz.game.FeatureKind
import com.mux.carz.game.Race
import com.mux.carz.game.Scene
import com.mux.carz.game.Track
import com.mux.carz.rendering.RoadView.Companion.DRAW_SEGMENTS
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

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
    private val people = PeoplePainter()
    private val extras = FeaturePainter()
    private var cameraHeight = 0f
    private var camZ = 0f
    /** Track features by the slice they stand in this frame, as linked lists. */
    private val featureHead = IntArray(DRAW_SEGMENTS)
    private var featureNext = IntArray(64)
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
        camZ = player.distance - CAMERA_BACK
        cameraHeight = track.heightAt(player.distance - 2f) + player.air * 0.35f
        view.time = race.time
        view.playerDistance = player.distance
        view.playerX = player.x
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
        collectFeatures(race)

        // Everything that stands in front of the buildings
        collectCars(race, camZ)
        var next = 0
        for (n in DRAW_SEGMENTS - 1 downTo 0) {
            // Cut off whatever a nearer hill crest hides.
            val hidden = view.ys[n] > view.clips[n] + 2f
            if (hidden) {
                canvas.save()
                canvas.clipRect(0f, 0f, width, view.clips[n])
            }
            places.props(brush, style, view, n)
            people.draw(brush, style, view, n)
            var i = featureHead[n]
            while (i >= 0) {
                feature(race, i)
                i = featureNext[i]
            }
            while (next < carCount && slot(camZ, depths[next]) >= n) {
                car(cars[next]!!, depths[next], camZ, braking)
                next++
            }
            if (hidden) canvas.restore()
        }
        effects(race)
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
            val rise = track.heightAt(camZ + z) - cameraHeight
            view.ys[n] = view.horizon + scale * (CAMERA_HEIGHT - rise) * h / 2f
            view.clips[n] = if (n == 0) h else minOf(view.clips[n - 1], view.ys[n])
            bend += bendStep
            bendStep += track.curveOfSegment(view.base + n) * BEND
        }
    }

    private fun slice(n: Int) {
        val y1 = view.ys[n] + 1f
        val y2 = view.ys[n + 1]
        if (y2 > view.height || y2 >= y1) return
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
        // Zebra crossing just before the traffic lights
        val signals = if (village) VillageScenery.SIGNALS else CityScenery.SIGNALS
        if (index % signals == signals / 2) {
            val white = light.apply(-1, haze)
            for (i in 0 until 8) strip(n, -5.2f + i * 1.35f, -4.5f + i * 1.35f, white)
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
            val inner1 = view.x(n, side * 15.5f)
            val inner2 = view.x(n + 1, side * 15.5f)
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
        fun sx(z: Float, lateral: Float) = view.width / 2f + CAMERA_DEPTH / z * (lateral - camX) * view.unit
        fun sy(z: Float) = groundY(z)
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

    /** Screen height of the road surface [ahead] metres from the camera. */
    private fun groundY(ahead: Float): Float {
        val rise = view.track.heightAt(camZ + ahead) - cameraHeight
        return view.horizon + CAMERA_DEPTH / ahead * (CAMERA_HEIGHT - rise) * view.height / 2f
    }

    /** Screen x of a point [lateral] metres from the road centre, [ahead] metres from the camera. */
    private fun groundX(ahead: Float, lateral: Float): Float {
        val n = slot(camZ, ahead).coerceIn(0, DRAW_SEGMENTS - 1)
        // Interpolate the road centre between the two edges of this slice.
        val t = ((camZ + ahead) / Track.SEGMENT).mod(1f).coerceIn(0f, 1f)
        val middle = view.width / 2f
        val bendNear = (view.xs[n] - middle) / (view.scales[n] * view.unit) + cameraOffset
        val bendFar = (view.xs[n + 1] - middle) / (view.scales[n + 1] * view.unit) + cameraOffset
        val bend = bendNear + (bendFar - bendNear) * t
        return middle + (bend - cameraOffset + lateral) * CAMERA_DEPTH / ahead * view.unit
    }

    private fun car(car: Car, ahead: Float, camZ: Float, braking: Boolean) {
        val x = groundX(ahead, car.x)
        val y = groundY(ahead)
        val metre = CAMERA_DEPTH / ahead * view.unit
        val width = CAR_DRAW_WIDTH * metre
        if (abs(car.x) > HALF && car.speed > 8f && !car.airborne) dust(x, y, width, car)
        carPainter.draw(
            brush, x, y, width, car.spec,
            braking = car.isPlayer && braking,
            boosting = car.boosting,
            night = style.night,
            lift = car.air * metre,
            lean = car.steer * min(1f, car.speed / 30f)
        )
    }

    /** Puffs thrown up behind the wheels off the road. */
    private fun dust(x: Float, y: Float, width: Float, car: Car) {
        val ground = if (style.scene.environment == EnvironmentType.VILLAGE) DIRT else GRIT
        val color = style.light.apply(ground)
        for (i in 0 until 8) {
            val t = (view.time * 2.6f + i * 0.37f + car.spec.topSpeed).mod(1f)
            val side = if (i % 2 == 0) -1f else 1f
            val cx = x + side * width * (0.45f + t * 0.45f)
            val cy = y - width * t * 0.4f
            brush.circle(cx, cy, width * (0.08f + t * 0.16f), withAlpha(color, (150 * (1f - t)).toInt()))
        }
    }

    private fun collectFeatures(race: Race) {
        val features = race.track.features
        if (featureNext.size < features.size) featureNext = IntArray(features.size)
        featureHead.fill(-1)
        for (i in features.indices) {
            val ahead = race.track.gap(camZ, features[i].distance)
            if (ahead < MIN_FEATURE_DEPTH) continue
            val n = slot(camZ, ahead)
            if (n !in 0 until DRAW_SEGMENTS) continue
            featureNext[i] = featureHead[n]
            featureHead[n] = i
        }
    }

    private fun feature(race: Race, i: Int) {
        val feature = race.track.features[i]
        // Ramps stay; everything else disappears once taken.
        if (feature.kind != FeatureKind.RAMP && race.isTaken(i)) return
        val ahead = race.track.gap(camZ, feature.distance)
        if (feature.kind == FeatureKind.RAMP) {
            val end = ahead + 4f
            extras.ramp(
                brush, style,
                groundX(ahead, feature.x - 1.9f), groundX(ahead, feature.x + 1.9f), groundY(ahead),
                groundX(end, feature.x - 1.9f), groundX(end, feature.x + 1.9f),
                groundY(end) - 1.1f * CAMERA_DEPTH / end * view.unit, groundY(end)
            )
        } else {
            extras.item(brush, style, feature.kind, groundX(ahead, feature.x), groundY(ahead), CAMERA_DEPTH / ahead * view.unit, view.time)
        }
    }

    /** Speed streaks on nitro and flying bits after a smash. */
    private fun effects(race: Race) {
        val w = view.width
        val h = view.height
        if (race.player.boosting) {
            for (i in 0 until 14) {
                val t = (race.time * 2.2f + i * 0.173f).mod(1f)
                val side = if (i % 2 == 0) -1f else 1f
                val x = w / 2f + side * w * (0.18f + t * 0.36f)
                val y = h * (0.42f + (i % 7 - 2) * 0.07f * (0.5f + t))
                brush.line(x, y, x + side * w * 0.07f * t, y + (y - h * 0.42f) * 0.18f * t, h * 0.006f, withAlpha(-1, (170 * t).toInt()))
            }
        }
        val since = race.time - race.smashedAt
        if (since in 0f..0.6f) {
            val cx = w / 2f
            val cy = groundY(CAMERA_BACK) - h * 0.1f
            for (i in 0 until 16) {
                val a = i * 0.41f + 3.4f
                val reach = h * (0.08f + (i % 5) * 0.05f) * since * 2.4f
                val x = cx + cos(a) * reach * 1.6f
                val y = cy + sin(a) * reach + h * since * since * 0.5f
                val size = h * 0.016f * (1f - since)
                brush.rect(x - size, y - size, x + size, y + size, if (i % 3 == 0) DEBRIS_LIGHT else DEBRIS_DARK)
            }
        }
    }

    private companion object {
        const val CAMERA_BACK = 7f
        const val CAMERA_HEIGHT = 5f
        const val CAMERA_DEPTH = 0.95f
        const val NEAR = 1.5f
        const val MIN_CAR_DEPTH = 3f
        const val BEND = 0.035f
        const val CAR_DRAW_WIDTH = 2.45f
        const val HORIZON = 0.42f
        const val UNIT = 0.62f
        const val HALF = Track.ROAD_HALF_WIDTH
        const val KERB = 6.55f
        const val PAVEMENT = 15.5f
        const val MIN_FEATURE_DEPTH = 3.5f
        val DIRT = 0xFFC9A06A.toInt()
        val GRIT = 0xFFB9B2A6.toInt()
        val DEBRIS_LIGHT = 0xFFFFC766.toInt()
        val DEBRIS_DARK = 0xFF9C5A2B.toInt()
    }
}
