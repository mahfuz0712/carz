package com.mux.carz.game

import kotlin.math.abs
import kotlin.math.max

/** Drives an opponent through the same physics as the player. */
class AiDriver(val car: Car, private val skill: Float, private val homeLane: Float) {
    private var lane = homeLane

    fun decide(track: Track, field: List<Car>, playerDistance: Float): DriveInput {
        val blocker = field.firstOrNull {
            it !== car && track.gap(car.distance, it.distance) in 0f..28f && abs(it.x - car.x) < 2.6f
        }
        lane = when {
            blocker == null -> homeLane
            blocker.x > 0f -> blocker.x - 3.4f
            else -> blocker.x + 3.4f
        }.coerceIn(-4.5f, 4.5f)

        val bend = max(abs(track.curveAt(car.distance)), abs(track.curveAt(car.distance + 60f)))
        // Gentle rubber band keeps the race close without making rivals unbeatable.
        val band = ((playerDistance - car.distance) / 4000f).coerceIn(-0.04f, 0.04f)
        val target = car.spec.topSpeed * (skill + band) * (1f - bend * 0.025f)

        return DriveInput(
            steer = ((lane - car.x) / 1.5f + track.curveAt(car.distance) * 0.15f).coerceIn(-1f, 1f),
            throttle = car.speed < target,
            brake = car.speed > target + 6f
        )
    }
}
