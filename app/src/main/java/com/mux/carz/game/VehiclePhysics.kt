package com.mux.carz.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object VehiclePhysics {
    /** The furthest a car can stray; buildings and trees stand beyond this. */
    const val BARRIER = 13f
    private const val GRAVITY = 20f
    private const val AIR_STEERING = 0.45f
    private const val COAST_DRAG = 6f
    private const val OFFROAD_DRAG = 20f
    private const val OFFROAD_LIMIT = 0.52f
    private const val CURVE_PULL = 1.5f
    private const val NITRO_DRAIN_SECONDS = 3.5f
    private const val NITRO_REFILL_SECONDS = 18f
    private val GEAR_LIMITS = floatArrayOf(0.16f, 0.32f, 0.48f, 0.64f, 0.82f, 1.0f)

    fun step(car: Car, input: DriveInput, curve: Float, dt: Float) {
        val spec = car.spec
        car.boosting = input.nitro && car.nitro > 0f && !input.brake
        car.nitro = if (car.boosting) {
            max(0f, car.nitro - dt / NITRO_DRAIN_SECONDS)
        } else {
            min(1f, car.nitro + dt / NITRO_REFILL_SECONDS)
        }
        val limit = spec.topSpeed * if (car.boosting) spec.nitroBoost else 1f

        var v = car.speed
        v = when {
            input.brake -> v - spec.braking * dt
            (input.throttle || car.boosting) && v <= limit -> {
                val ratio = v / limit
                val boost = if (car.boosting) 1.8f else 1f
                min(limit, v + spec.acceleration * boost * (1f - ratio * ratio * 0.85f) * dt)
            }
            else -> v - COAST_DRAG * dt
        }

        if (!car.airborne && abs(car.x) > Track.ROAD_HALF_WIDTH && v > spec.topSpeed * OFFROAD_LIMIT) {
            v -= OFFROAD_DRAG * dt
        }
        car.speed = max(0f, v)

        car.steer = input.steer.coerceIn(-1f, 1f)
        val grip = min(1f, car.speed / 20f) * if (car.airborne) AIR_STEERING else 1f
        val speedRatio = car.speed / spec.topSpeed
        car.x += car.steer * spec.handling * grip * dt
        car.x -= curve * speedRatio * speedRatio * CURVE_PULL * dt

        if (abs(car.x) > BARRIER) {
            car.x = car.x.coerceIn(-BARRIER, BARRIER)
            car.speed = max(0f, car.speed - OFFROAD_DRAG * dt)
        }
        car.distance += car.speed * dt

        if (car.air > 0f || car.lift > 0f) {
            car.lift -= GRAVITY * dt
            car.air += car.lift * dt
            if (car.air <= 0f) {
                car.air = 0f
                car.lift = 0f
            }
        }
    }

    /** Throws a car off a ramp; faster cars fly further. */
    fun jump(car: Car) {
        car.lift = 3f + car.speed * 0.08f
    }

    /** Gear 1..6 for the HUD and engine sound. */
    fun gear(speed: Float, topSpeed: Float): Int {
        val ratio = speed / topSpeed
        val index = GEAR_LIMITS.indexOfFirst { ratio <= it }
        return if (index < 0) GEAR_LIMITS.size else index + 1
    }

    /** Position within the current gear, 0..1. */
    fun revs(speed: Float, topSpeed: Float): Float {
        val gear = gear(speed, topSpeed)
        val low = if (gear == 1) 0f else GEAR_LIMITS[gear - 2]
        return ((speed / topSpeed - low) / (GEAR_LIMITS[gear - 1] - low)).coerceIn(0f, 1f)
    }
}
