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
    // In the left lane of the Bhashantek road, heading north.
    var x = -39.4f
        private set
    var z = 20f
        private set
    var heading = PI - 0.0997f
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

    private val top = min(spec.topSpeed * 0.55f, 38f)

    init {
        traffic.fill(x, z)
    }

    fun place(nx: Float, nz: Float, nheading: Float) {
        x = nx
        z = nz
        heading = nheading
        speed = 0f
    }

    fun update(input: DriveInput, dt: Float) {
        boosting = input.nitro && nitro > 0f && speed >= 0f
        nitro = if (boosting) (nitro - dt / 3.5f).coerceAtLeast(0f) else (nitro + dt / 14f).coerceAtMost(1f)
        val limit = if (map.offRoad(x, z) > 1.5f) top * 0.45f else top * if (boosting) 1.25f else 1f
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
        heading -= input.steer.coerceIn(-1f, 1f) * grip * 1.9f * dt
        heading = heading.mod(PI * 2f)
        x += sin(heading) * speed * dt
        z += cos(heading) * speed * dt
        x = x.coerceIn(-480f, 720f)
        z = z.coerceIn(-580f, 380f)

        collide()
        traffic.update(x, z, heading, dt)
    }

    /** The car is treated as two circles, nose and tail. */
    private fun collide() {
        for (end in -1..1 step 2) {
            val cx = x + sin(heading) * 1.2f * end
            val cz = z + cos(heading) * 1.2f * end
            for (b in map.buildings) {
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
                if (!a.solid) continue
                val pu = a.halfWidth + RADIUS - abs(cx - a.x)
                val pv = a.halfDepth + RADIUS - abs(cz - a.z)
                if (pu <= 0f || pv <= 0f) continue
                if (pu < pv) push(sign(cx - a.x) * pu, 0f) else push(0f, sign(cz - a.z) * pv)
            }
            for (o in traffic.vehicles) {
                if (!o.active) continue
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
