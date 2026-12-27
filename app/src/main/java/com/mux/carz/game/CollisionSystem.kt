package com.mux.carz.game

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign

object CollisionSystem {
    const val CAR_LENGTH = 4.4f
    const val CAR_WIDTH = 2.1f

    fun overlaps(a: Car, b: Car, track: Track): Boolean =
        abs(a.air - b.air) < 1.4f &&
            abs(track.gap(a.distance, b.distance)) < CAR_LENGTH && abs(b.x - a.x) < CAR_WIDTH

    /** Separates two touching cars and trades speed. Returns true if they touched. */
    fun resolve(a: Car, b: Car, track: Track): Boolean {
        if (!overlaps(a, b, track)) return false
        val gap = track.gap(a.distance, b.distance)
        val dx = b.x - a.x
        val depthZ = CAR_LENGTH - abs(gap)
        val depthX = CAR_WIDTH - abs(dx)

        if (depthZ / CAR_LENGTH < depthX / CAR_WIDTH) {
            // Rear-end hit: the car behind loses speed, the car ahead gets a nudge.
            val front = if (gap >= 0f) b else a
            val rear = if (gap >= 0f) a else b
            if (rear.speed > front.speed) {
                val impact = rear.speed - front.speed
                rear.speed = front.speed * 0.9f
                front.speed += min(4f, impact * 0.25f)
            }
            rear.distance -= depthZ / 2f
            front.distance += depthZ / 2f
        } else {
            val direction = if (dx == 0f) 1f else sign(dx)
            a.x -= direction * depthX / 2f
            b.x += direction * depthX / 2f
            a.speed *= 0.985f
            b.speed *= 0.985f
        }
        return true
    }
}
