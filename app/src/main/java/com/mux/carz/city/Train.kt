package com.mux.carz.city

import kotlin.math.hypot

/** Two metro trains shuttling along the viaduct, each keeping to the left-hand track. */
class Trains(private val map: CityMap) {
    class Carriage {
        var x = 0f
        var z = 0f
        var heading = 0f
        var front = false
    }

    private val starts = FloatArray(map.metro.size)
    private val total: Float

    init {
        for (i in 1 until map.metro.size) {
            starts[i] = starts[i - 1] + hypot(map.metro[i].first - map.metro[i - 1].first, map.metro[i].second - map.metro[i - 1].second)
        }
        total = starts.last()
    }

    val carriages = List(TRAINS * CARS) { Carriage() }

    fun update(time: Float) {
        val run = total - CARS * SPACING
        for (t in 0 until TRAINS) {
            val phase = (time * SPEED + t * run * 0.85f + 700f).mod(run * 2f)
            val forward = phase < run
            val head = if (forward) phase + CARS * SPACING else run * 2f - phase
            for (i in 0 until CARS) {
                val c = carriages[t * CARS + i]
                val along = if (forward) head - i * SPACING else head + i * SPACING
                place(c, along.coerceIn(0f, total), forward)
                c.front = i == 0
            }
        }
    }

    private fun place(c: Carriage, along: Float, forward: Boolean) {
        var i = 1
        while (i < starts.size - 1 && starts[i] < along) i++
        val (ax, az) = map.metro[i - 1]
        val (bx, bz) = map.metro[i]
        val length = starts[i] - starts[i - 1]
        val sign = if (forward) 1f else -1f
        val dx = (bx - ax) / length * sign
        val dz = (bz - az) / length * sign
        val t = (along - starts[i - 1]) / length
        c.x = ax + (bx - ax) * t + dz * TRACK
        c.z = az + (bz - az) * t - dx * TRACK
        c.heading = CityMap.heading(dx, dz)
    }

    companion object {
        const val TRAINS = 2
        const val CARS = 5
        const val SPACING = 13.8f
        const val SPEED = 22f
        const val TRACK = 1.75f
    }
}
