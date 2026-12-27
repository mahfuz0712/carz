package com.mux.carz.city

import com.mux.carz.game.CarSpec
import com.mux.carz.game.DriveInput
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin

/** The player's car, free to go anywhere in the city. */
class FreeDrive(val map: CityMap, val spec: CarSpec, val traffic: Traffic = Traffic(map)) {
    // On the Mirpur 10 road under the metro, heading north.
    var x = 29.6f
        private set
    var z = 92f
        private set
    var y = 0f
        private set
    var heading = CityMap.heading(-0.362f, -0.932f)
        private set
    /** Nose up or down on a ramp, radians. */
    var pitch = 0f
        private set
    /** Last steering input, for the steering wheel. */
    var steer = 0f
        private set
    /** Metres per second; negative when reversing. */
    var speed = 0f
        private set
    var nitro = 1f
        private set
    var boosting = false
        private set
    /** Counts bumps, so the screen can react to new ones. */
    var bumps = 0
        private set

    private val top = min(spec.topSpeed * 0.6f, 44f)

    init {
        traffic.fill(x, z)
    }

    fun place(nx: Float, nz: Float, nheading: Float, ny: Float = 0f) {
        y = ny
        x = nx
        z = nz
        heading = nheading
        speed = 0f
    }

    fun update(input: DriveInput, dt: Float) {
        boosting = input.nitro && nitro > 0f && speed >= 0f
        nitro = if (boosting) (nitro - dt / 3.5f).coerceAtLeast(0f) else (nitro + dt / 14f).coerceAtMost(1f)
        val limit = if (y < 0.3f && map.offRoad(x, z) > 1.5f) top * 0.45f else top * if (boosting) 1.25f else 1f
        val push = spec.acceleration * 0.55f * if (boosting) 1.8f else 1f
        when {
            // Holding brake at a standstill reverses.
            input.brake && speed > 0.3f -> speed = maxOf(0f, speed - 22f * dt)
            input.brake -> speed = maxOf(-7f, speed - 6f * dt)
            input.throttle && speed < 0f -> speed = min(0f, speed + 22f * dt)
            input.throttle || boosting -> if (speed < limit) speed = min(limit, speed + push * dt)
            else -> speed -= sign(speed) * min(abs(speed), 4f * dt)
        }
        if (speed > limit) speed = maxOf(limit, speed - 14f * dt)

        // Tight turns at town speed, gentler when fast.
        val grip = (speed / 6f).coerceIn(-1f, 1f) / (1f + abs(speed) / 34f)
        steer += (input.steer.coerceIn(-1f, 1f) - steer) * min(1f, dt * 12f)
        heading -= input.steer.coerceIn(-1f, 1f) * grip * 1.9f * dt
        heading = heading.mod(PI * 2f)
        x += sin(heading) * speed * dt
        z += cos(heading) * speed * dt
        x = x.coerceIn(-500f, 1150f)
        z = z.coerceIn(-2650f, 1350f)

        ride()
        collide()
        traffic.update(x, y, z, dt)
    }

    /** Follows ramps and keeps the car between the railings of elevated roads. */
    private fun ride() {
        var deck = map.deckNear(x, z, y)
        if (deck != null && y <= CityMap.STEP && deck.distanceTo(x, z) > deck.kind.width / 2f) deck = null
        if (deck != null) {
            val along = deck.project(x, z)
            val cx = deck.a.x + deck.dx * along
            val cz = deck.a.z + deck.dz * along
            val d = hypot(x - cx, z - cz)
            val room = deck.kind.width / 2f - 1f
            // High enough to fall off: the railing holds the car in.
            if (y > 0.6f && d > room) {
                x = cx + (x - cx) / d * room
                z = cz + (z - cz) / d * room
                if (abs(speed) > 6f) bumps++
                speed *= 0.97f
            }
        }
        val before = y
        y = deck?.yAt(deck.project(x, z)) ?: maxOf(0f, y - 0.5f)
        val moved = abs(speed) / 60f
        val slope = if (moved > 0.02f) ((y - before) / moved).coerceIn(-0.3f, 0.3f) * sign(speed) else 0f
        pitch += (slope - pitch) * 0.15f
    }

    /** The car is treated as two circles, nose and tail. */
    private fun collide() {
        for (end in -1..1 step 2) {
            val cx = x + sin(heading) * 1.2f * end
            val cz = z + cos(heading) * 1.2f * end
            if (y < 2f) for (p in map.pillarGrid.at(cx, cz)) {
                val d = hypot(cx - p.x, cz - p.z)
                if (d < RADIUS + 0.8f && d > 0.001f) push((cx - p.x) / d * (RADIUS + 0.8f - d), (cz - p.z) / d * (RADIUS + 0.8f - d))
            }
            if (y < 3f) for (b in map.buildingGrid.at(cx, cz)) {
                if (abs(b.x - cx) > b.radius + 2f || abs(b.z - cz) > b.radius + 2f) continue
                val dx = cx - b.x
                val dz = cz - b.z
                val u = dx * b.cos + dz * b.sin
                val v = -dx * b.sin + dz * b.cos
                val pu = b.halfWidth + RADIUS - abs(u)
                val pv = b.halfDepth + RADIUS - abs(v)
                if (pu <= 0f || pv <= 0f) continue
                if (pu < pv) push(b.cos * sign(u) * pu, b.sin * sign(u) * pu)
                else push(-b.sin * sign(v) * pv, b.cos * sign(v) * pv)
            }
            for (a in map.areas) {
                if (!a.solid || y > 1f) continue
                val pu = a.halfWidth + RADIUS - abs(cx - a.x)
                val pv = a.halfDepth + RADIUS - abs(cz - a.z)
                if (pu <= 0f || pv <= 0f) continue
                if (pu < pv) push(sign(cx - a.x) * pu, 0f) else push(0f, sign(cz - a.z) * pv)
            }
            for (o in traffic.vehicles) {
                if (!o.active || abs(o.y - y) > 2f) continue
                // Each vehicle is a row of circles along its length.
                val half = (o.type.length - o.type.width) / 2f
                val ox = sin(o.heading)
                val oz = cos(o.heading)
                val t = ((cx - o.x) * ox + (cz - o.z) * oz).coerceIn(-half, half)
                val dx = cx - (o.x + ox * t)
                val dz = cz - (o.z + oz * t)
                val d = hypot(dx, dz)
                val overlap = RADIUS + o.type.width / 2f - d
                if (overlap > 0f && d > 0.001f) {
                    push(dx / d * overlap, dz / d * overlap)
                    o.speed *= 0.5f
                }
            }
        }
    }

    private fun push(dx: Float, dz: Float) {
        x += dx
        z += dz
        if (abs(speed) > 4f) bumps++
        speed *= 0.6f
    }

    private companion object {
        const val RADIUS = 1.1f
        const val PI = 3.14159265f
    }
}
