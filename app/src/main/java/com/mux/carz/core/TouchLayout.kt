package com.mux.carz.core

import com.mux.carz.game.DriveInput

enum class Control { LEFT, RIGHT, GAS, BRAKE, NITRO, PAUSE }

data class Zone(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun contains(x: Float, y: Float) = x >= left && x <= right && y >= top && y <= bottom
    val cx get() = (left + right) / 2f
    val cy get() = (top + bottom) / 2f
}

/** On-screen control positions for a landscape view of the given size. */
class TouchLayout(width: Float, height: Float, private val autoThrottle: Boolean) {
    private val u = height / 100f
    private val margin = 5f * u

    val zones: Map<Control, Zone> = buildMap {
        val big = 24f * u
        val bottom = height - margin
        put(Control.LEFT, Zone(margin, bottom - big, margin + big, bottom))
        put(Control.RIGHT, Zone(margin + big + 3f * u, bottom - big, margin + 2 * big + 3f * u, bottom))
        val right = width - margin
        val pedal = Zone(right - big, bottom - big, right, bottom)
        val second = Zone(right - 2 * big - 3f * u, bottom - big, right - big - 3f * u, bottom)
        if (autoThrottle) {
            put(Control.BRAKE, pedal)
            put(Control.NITRO, second)
        } else {
            put(Control.GAS, pedal)
            put(Control.BRAKE, second)
            put(Control.NITRO, Zone(right - big, bottom - 2 * big - 3f * u, right, bottom - big - 3f * u))
        }
        put(Control.PAUSE, Zone(right - 12f * u, margin, right, margin + 12f * u))
    }

    fun hit(x: Float, y: Float): Control? = zones.entries.firstOrNull { it.value.contains(x, y) }?.key

    fun input(held: Set<Control>): DriveInput = DriveInput(
        steer = (if (Control.RIGHT in held) 1f else 0f) - (if (Control.LEFT in held) 1f else 0f),
        throttle = autoThrottle || Control.GAS in held,
        brake = Control.BRAKE in held,
        nitro = Control.NITRO in held
    )
}
