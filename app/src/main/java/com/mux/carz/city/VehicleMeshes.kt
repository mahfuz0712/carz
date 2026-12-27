package com.mux.carz.city

import kotlin.math.cos
import kotlin.math.sin

/** Smooth models facing +z, standing on the ground at the origin. The driver's side is -x. */
object VehicleMeshes {
    private val GLASS = c(0xFF2A4458)
    private val TYRE = c(0xFF17181B)
    private val RIM = c(0xFFC9D0D8)
    private val DARK = c(0xFF23262B)
    private val CHROME = c(0xFFD7DDE3)
    private val HEAD = c(0xFFFFF6D0)
    private val TAIL = c(0xFFE5332A)
    private val BUS_PAINT = intArrayOf(c(0xFFD7382F), c(0xFF2F6FC2), c(0xFF2C9455), c(0xFFE0A020))
    private val PAINT = intArrayOf(c(0xFFE9ECEF), c(0xFF8E98A3), c(0xFF2A2E37), c(0xFFA32F2F))
    private val BRIGHT = intArrayOf(c(0xFFE53935), c(0xFF1E88E5), c(0xFFFDD835), c(0xFF8E24AA))
    private val SKIN = intArrayOf(c(0xFFD7A173), c(0xFFB97F52), c(0xFFE6B98F), c(0xFF9A6641))

    private fun c(v: Long) = v.toInt()
    private fun s(z: Float, y0: Float, y1: Float, w0: Float, w1: Float = w0) = Section(z, y0, y1, w0, w1)

    private fun Mesh.using(m: Float, block: Mesh.() -> Unit) {
        val old = material
        material = m
        block()
        material = old
    }

    private fun Mesh.body(color: Int, square: Float, vararg sections: Section) =
        using(Material.PAINT) { loft(sections.toList(), color, square) }

    private fun Mesh.glass(square: Float, vararg sections: Section) =
        using(Material.GLASS) { loft(sections.toList(), GLASS, square) }

    /** A tyre with a hub, its axle running across the car. */
    fun Mesh.wheel(x: Float, y: Float, z: Float, radius: Float, width: Float) {
        tube(x - width / 2f, y, z, x + width / 2f, y, z, radius, radius, TYRE, 14)
        using(Material.PAINT) {
            val face = width / 2f + 0.012f
            tube(x - face, y, z, x + face, y, z, radius * 0.62f, radius * 0.62f, RIM, 12)
            tube(x - face - 0.01f, y, z, x + face + 0.01f, y, z, radius * 0.18f, radius * 0.18f, DARK, 8)
        }
    }

    private fun Mesh.wheels(half: Float, radius: Float, vararg at: Float) {
        for (z in at) for (side in -1..1 step 2) wheel(side * half, radius, z, radius, 0.26f)
    }

    private fun Mesh.lights(half: Float, y: Float, front: Float, back: Float) {
        using(Material.LAMP) {
            for (side in -1..1 step 2) {
                ball(side * half, y, front, 0.14f, 0.09f, 0.06f, HEAD, 8, 4)
                ball(side * half, y, back, 0.14f, 0.09f, 0.05f, TAIL, 8, 4)
            }
        }
    }

    /** A seated person, hips at height [y]; used for drivers and riders. */
    private fun Mesh.rider(x: Float, y: Float, z: Float, shirt: Int, skin: Int) {
        tube(x, y, z, x, y + 0.55f, z + 0.1f, 0.17f, 0.2f, shirt)
        ball(x, y + 0.8f, z + 0.13f, 0.14f, 0.16f, 0.14f, skin)
        ball(x, y + 0.87f, z + 0.11f, 0.15f, 0.11f, 0.15f, DARK)
        for (side in -1..1 step 2) {
            tube(x + side * 0.12f, y, z, x + side * 0.15f, y - 0.1f, z + 0.42f, 0.09f, 0.07f, DARK, 6)
            tube(x + side * 0.15f, y - 0.1f, z + 0.42f, x + side * 0.16f, y - 0.55f, z + 0.55f, 0.07f, 0.05f, DARK, 6)
            tube(x + side * 0.22f, y + 0.5f, z + 0.1f, x + side * 0.2f, y + 0.28f, z + 0.5f, 0.06f, 0.045f, shirt, 6)
        }
    }

    fun build(type: VehicleType, variant: Int): Mesh = Mesh().apply {
        val paint = PAINT[variant % 4]
        val bright = BRIGHT[variant % 4]
        when (type) {
            VehicleType.BUS -> {
                val color = BUS_PAINT[variant % 4]
                body(color, 7f, s(-5f, 0.6f, 1.55f, 1.18f), s(-4.8f, 0.45f, 1.55f, 1.3f), s(4.6f, 0.45f, 1.55f, 1.3f), s(5f, 0.6f, 1.55f, 1.1f))
                glass(7f, s(-4.92f, 1.5f, 2.45f, 1.24f), s(4.93f, 1.5f, 2.45f, 1.15f))
                body(c(0xFFF3EEDC), 3.5f, s(-5f, 2.4f, 2.95f, 1.1f), s(-4.7f, 2.4f, 3.15f, 1.3f, 1.2f), s(4.6f, 2.4f, 3.15f, 1.3f, 1.2f), s(5f, 2.4f, 2.95f, 1.05f))
                for (i in -3..3) for (side in -1..1 step 2) tube(side * 1.25f, 1.5f, i * 1.3f, side * 1.22f, 2.45f, i * 1.3f, 0.07f, 0.07f, color, 6)
                for (side in -1..1 step 2) using(Material.PAINT) { box(side * 1.31f, 0f, 0.95f, 1.15f, 0.02f, 4.5f, c(0xFFF5F5F5)) }
                // Roof rack
                for (side in -1..1 step 2) tube(side * 0.9f, 3.32f, -3.5f, side * 0.9f, 3.32f, 1.5f, 0.04f, 0.04f, CHROME, 6)
                for (i in 0..5) tube(-0.9f, 3.32f, -3.5f + i, 0.9f, 3.32f, -3.5f + i, 0.03f, 0.03f, CHROME, 6)
                lights(0.85f, 0.85f, 5f, -5f)
                wheels(1.2f, 0.52f, -3.4f, 3.3f)
            }
            VehicleType.CNG -> {
                val green = c(0xFF1C8A4B)
                body(green, 3.2f, s(-1.3f, 0.45f, 0.9f, 0.55f), s(-1.05f, 0.32f, 1f, 0.7f), s(0.45f, 0.32f, 0.98f, 0.7f), s(1.15f, 0.35f, 1.05f, 0.5f, 0.45f), s(1.38f, 0.45f, 0.85f, 0.25f, 0.2f))
                using(Material.PAINT) {
                    loft(listOf(s(-1.28f, 1.6f, 1.78f, 0.55f), s(-1f, 1.6f, 1.92f, 0.72f, 0.6f), s(0.7f, 1.6f, 1.9f, 0.7f, 0.56f), s(1.02f, 1.58f, 1.72f, 0.55f)), c(0xFFE8CF45), 3f)
                }
                for (side in -1..1 step 2) {
                    tube(side * 0.6f, 0.95f, 1.08f, side * 0.56f, 1.65f, 0.96f, 0.035f, 0.035f, green, 6)
                    // The cage over the passenger doors
                    for (i in 0..5) tube(side * 0.68f, 0.95f, -1.05f + i * 0.24f, side * 0.68f, 1.65f, -1.05f + i * 0.24f, 0.018f, 0.018f, green, 5, false)
                    tube(side * 0.68f, 1.28f, -1.1f, side * 0.68f, 1.28f, 0.2f, 0.018f, 0.018f, green, 5, false)
                }
                body(green, 6f, s(-1.27f, 0.9f, 1.66f, 0.66f, 0.62f), s(-1.12f, 0.9f, 1.66f, 0.66f, 0.62f))
                glass(5f, s(0.98f, 1.02f, 1.58f, 0.55f, 0.52f), s(1.03f, 1.02f, 1.58f, 0.55f, 0.52f))
                rider(0f, 0.85f, 0.45f, bright, SKIN[variant % 4])
                wheels(0.62f, 0.27f, -0.85f)
                wheel(0f, 0.27f, 1.15f, 0.27f, 0.16f)
                lights(0.32f, 0.82f, 1.38f, -1.31f)
            }
            VehicleType.RICKSHAW -> {
                for (side in -1..1 step 2) wheel(side * 0.56f, 0.36f, -0.7f, 0.36f, 0.06f)
                wheel(0f, 0.36f, 0.95f, 0.36f, 0.06f)
                val frame = c(0xFF2F3B45)
                tube(0f, 0.36f, 0.95f, 0f, 0.95f, 0.72f, 0.035f, 0.035f, frame, 6)
                tube(0f, 0.95f, 0.72f, 0f, 0.55f, 0.2f, 0.035f, 0.035f, frame, 6)
                tube(0f, 0.55f, 0.2f, 0f, 0.5f, -0.7f, 0.035f, 0.035f, frame, 6)
                tube(-0.24f, 1.02f, 0.72f, 0.24f, 1.02f, 0.72f, 0.025f, 0.025f, CHROME, 6)
                body(bright, 4f, s(-1.02f, 0.62f, 0.85f, 0.5f), s(-0.28f, 0.62f, 0.85f, 0.5f))
                body(bright, 5f, s(-1.05f, 0.82f, 1.35f, 0.5f), s(-0.95f, 0.82f, 1.35f, 0.5f))
                // Folding hood, painted as brightly as they come
                using(Material.PAINT) {
                    loft(listOf(s(-1.12f, 1.35f, 1.6f, 0.52f), s(-0.95f, 1.6f, 1.92f, 0.56f, 0.4f), s(-0.55f, 1.82f, 2.02f, 0.55f, 0.36f), s(-0.3f, 1.8f, 1.94f, 0.5f, 0.34f)), BRIGHT[(variant + 1) % 4], 2.6f)
                }
                for (side in -1..1 step 2) tube(side * 0.5f, 0.85f, -1.02f, side * 0.5f, 1.75f, -0.9f, 0.022f, 0.022f, TYRE, 5)
                rider(0f, 0.95f, 0.25f, BRIGHT[(variant + 2) % 4], SKIN[(variant + 1) % 4])
                rider(-0.2f, 0.9f, -0.75f, PAINT[(variant + 1) % 4], SKIN[variant % 4])
            }
            VehicleType.MOTORBIKE -> {
                wheel(0f, 0.3f, -0.65f, 0.3f, 0.12f)
                wheel(0f, 0.3f, 0.68f, 0.3f, 0.1f)
                body(bright, 2.6f, s(-0.55f, 0.5f, 0.68f, 0.1f), s(-0.15f, 0.42f, 0.8f, 0.19f), s(0.3f, 0.45f, 0.95f, 0.2f), s(0.55f, 0.55f, 0.85f, 0.12f))
                tube(0f, 0.3f, 0.68f, 0f, 1f, 0.45f, 0.045f, 0.045f, CHROME, 6)
                tube(-0.3f, 1.02f, 0.44f, 0.3f, 1.02f, 0.44f, 0.025f, 0.025f, DARK, 6)
                rider(0f, 0.85f, -0.2f, PAINT[(variant + 2) % 4], SKIN[variant % 4])
                using(Material.PAINT) { ball(0f, 1.7f, -0.07f, 0.18f, 0.18f, 0.19f, bright) }
                lights(0f, 0.85f, 0.62f, -0.6f)
            }
            VehicleType.CAR, VehicleType.SUV -> {
                val tall = if (type == VehicleType.SUV) 0.28f else 0f
                val l = type.length / 2f
                val w = type.width / 2f
                body(paint, 3.6f, s(-l, 0.55f, 0.92f + tall, w * 0.82f), s(-l + 0.25f, 0.36f, 1.02f + tall, w), s(l * 0.3f, 0.36f, 1f + tall, w), s(l - 0.4f, 0.38f, 0.85f + tall, w * 0.97f), s(l, 0.48f, 0.7f + tall, w * 0.8f))
                val back = if (type == VehicleType.SUV) -l + 0.2f else -l * 0.62f
                glass(3.2f, s(back, 0.98f + tall, 1.06f + tall, w - 0.14f), s(back + 0.35f, 0.98f + tall, 1.46f + tall, w - 0.1f, w - 0.28f), s(l * 0.12f, 0.98f + tall, 1.48f + tall, w - 0.1f, w - 0.28f), s(l * 0.45f, 0.95f + tall, 1.03f + tall, w - 0.16f))
                body(paint, 3f, s(back + 0.3f, 1.42f + tall, 1.5f + tall, w - 0.3f), s(back + 0.8f, 1.45f + tall, 1.56f + tall, w - 0.26f), s(l * 0.1f, 1.44f + tall, 1.53f + tall, w - 0.3f))
                lights(w * 0.62f, 0.68f + tall / 2f, l - 0.03f, -l)
                wheels(w - 0.1f, 0.34f, -l * 0.62f, l * 0.62f)
            }
            VehicleType.PICKUP -> {
                body(paint, 5f, s(0.3f, 0.55f, 1.25f, 0.98f), s(1.9f, 0.55f, 1.2f, 0.98f), s(2.45f, 0.6f, 1.05f, 0.85f))
                glass(4f, s(0.35f, 1.2f, 1.75f, 0.94f, 0.82f), s(1.5f, 1.2f, 1.75f, 0.94f, 0.82f), s(1.95f, 1.15f, 1.25f, 0.9f))
                body(paint, 3f, s(0.35f, 1.72f, 1.86f, 0.84f), s(1.5f, 1.72f, 1.86f, 0.84f))
                body(paint, 8f, s(-2.45f, 0.55f, 0.85f, 1f), s(0.25f, 0.55f, 0.85f, 1f))
                using(Material.PAINT) { for (side in -1..1 step 2) box(side * 0.96f, -1.1f, 0.82f, 1.3f, 0.05f, 1.35f, paint) }
                for (i in 0..2) body(c(0xFFC7A46B), 2.6f, s(-2.2f + i * 0.75f, 0.85f, 1.3f, 0.6f), s(-1.6f + i * 0.75f, 0.85f, 1.45f, 0.7f, 0.5f))
                lights(0.6f, 0.9f, 2.45f, -2.46f)
                wheels(0.92f, 0.42f, -1.5f, 1.6f)
            }
            VehicleType.TRUCK, VehicleType.COVERED_VAN -> {
                val l = type.length / 2f
                val cab = if (type == VehicleType.TRUCK) c(0xFFE0A020) else c(0xFF2F6FC2)
                body(cab, 6f, s(l - 2.2f, 0.7f, 1.85f, 1.2f), s(l - 0.15f, 0.7f, 1.85f, 1.2f), s(l, 0.8f, 1.8f, 1.05f))
                glass(6f, s(l - 2.1f, 1.8f, 2.45f, 1.16f, 1.08f), s(l - 0.1f, 1.8f, 2.45f, 1.14f, 1.04f))
                body(cab, 3f, s(l - 2.2f, 2.4f, 2.75f, 1.15f), s(l - 0.3f, 2.4f, 2.8f, 1.15f), s(l - 0.05f, 2.4f, 2.62f, 1.05f))
                box(0f, -0.9f, 0.65f, 0.9f, 1.05f, l - 1f, DARK)
                if (type == VehicleType.TRUCK) {
                    // Open body with painted sides and a heap of goods
                    for (side in -1..1 step 2) using(Material.PAINT) {
                        box(side * 1.18f, -1.15f, 0.9f, 2.1f, 0.06f, l - 1.25f, bright)
                        box(side * 1.25f, -1.15f, 1.35f, 1.6f, 0.02f, l - 1.35f, BRIGHT[(variant + 2) % 4])
                        for (i in 0..4) box(side * 1.26f, -l + 0.4f + i * (l * 2f - 3.2f) / 4f, 0.9f, 2.2f, 0.03f, 0.06f, c(0xFFFDD835))
                    }
                    box(0f, -l + 0.15f, 0.9f, 2.1f, 1.18f, 0.06f, bright)
                    loft(listOf(s(-l + 0.3f, 0.95f, 1.9f, 0.9f), s(-l * 0.5f, 0.95f, 2.7f, 1.12f, 0.6f), s(l - 3f, 0.95f, 2.4f, 1.1f, 0.6f), s(l - 2.4f, 0.95f, 1.8f, 0.8f)), c(0xFFB08D57), 2.6f)
                } else {
                    body(paint, 10f, s(-l, 0.9f, 3.2f, 1.22f), s(l - 2.35f, 0.9f, 3.2f, 1.22f))
                    for (side in -1..1 step 2) using(Material.PAINT) { box(side * 1.235f, -1.15f, 1.8f, 2.25f, 0.01f, l - 1.6f, bright) }
                }
                lights(0.75f, 1f, l, -l)
                wheels(1.12f, 0.52f, -l + 1.2f, l - 1.2f)
            }
            VehicleType.AMBULANCE -> {
                val white = c(0xFFF5F6F7)
                body(white, 6f, s(-2.45f, 0.5f, 2.2f, 1f), s(1.2f, 0.5f, 2.2f, 1f), s(1.7f, 0.5f, 1.7f, 0.98f), s(2.35f, 0.5f, 1.35f, 0.95f), s(2.5f, 0.6f, 1.15f, 0.8f))
                glass(4f, s(1.3f, 1.5f, 2.05f, 0.9f), s(2f, 1.35f, 1.55f, 0.9f))
                using(Material.PAINT) { for (side in -1..1 step 2) box(side * 1.005f, -0.4f, 1.15f, 1.38f, 0.01f, 1.9f, c(0xFFD32F2F)) }
                using(Material.LAMP) {
                    ball(-0.42f, 2.28f, 0.7f, 0.3f, 0.14f, 0.15f, c(0xFFE53935))
                    ball(0.42f, 2.28f, 0.7f, 0.3f, 0.14f, 0.15f, c(0xFF2F8BFF))
                }
                lights(0.65f, 0.85f, 2.49f, -2.46f)
                wheels(0.92f, 0.38f, -1.6f, 1.6f)
            }
        }
    }

    /** The player's sports car in its own colours; [cabin] is left off for the view from inside. */
    fun player(color: Int, accent: Int, cabin: Boolean = true): Mesh = Mesh().apply {
        body(color, 3.4f, s(-2.15f, 0.45f, 0.86f, 0.86f, 0.8f), s(-1.85f, 0.28f, 0.95f, 1.03f, 0.95f), s(-0.9f, 0.28f, 0.9f, 1.02f, 0.9f), s(0.2f, 0.28f, 0.84f, 0.94f, 0.84f), s(1.25f, 0.28f, 0.8f, 1.02f, 0.9f), s(1.85f, 0.3f, 0.66f, 0.96f, 0.8f), s(2.2f, 0.34f, 0.46f, 0.72f, 0.6f))
        using(Material.PAINT) {
            for (side in -1..1 step 2) {
                strip(side * 0.2f, 0.7f, side * 0.2f, 1.6f, 0.13f, 0.853f, accent, 0.765f)
                box(side * 0.98f, -0.3f, 0.34f, 0.44f, 0.05f, 1.2f, DARK)
            }
        }
        if (cabin) {
            glass(2.8f, s(-1.45f, 0.86f, 0.95f, 0.72f), s(-0.85f, 0.86f, 1.3f, 0.8f, 0.55f), s(0f, 0.82f, 1.33f, 0.8f, 0.55f), s(0.75f, 0.78f, 0.86f, 0.74f))
            body(color, 2.6f, s(-0.95f, 1.24f, 1.34f, 0.52f), s(-0.45f, 1.28f, 1.4f, 0.56f), s(0.05f, 1.26f, 1.36f, 0.52f))
            using(Material.PAINT) { for (side in -1..1 step 2) ball(side * 0.98f, 1f, 0.55f, 0.14f, 0.08f, 0.1f, color) }
            for (side in -1..1 step 2) tube(side * 0.68f, 0.9f, -1.85f, side * 0.68f, 1.2f, -1.95f, 0.045f, 0.045f, DARK, 6)
            body(accent, 2.4f, s(-2.12f, 1.18f, 1.25f, 1f), s(-1.78f, 1.2f, 1.25f, 1f))
        }
        lights(0.62f, 0.6f, 2.05f, -2.15f)
        tube(-0.45f, 0.45f, -2.19f, -0.45f, 0.45f, -2.1f, 0.09f, 0.09f, CHROME, 10)
        tube(0.45f, 0.45f, -2.19f, 0.45f, 0.45f, -2.1f, 0.09f, 0.09f, CHROME, 10)
        for (z in floatArrayOf(-1.35f, 1.35f)) for (side in -1..1 step 2) wheel(side * 0.93f, 0.4f, z, 0.4f, 0.32f)
    }

    /** What the driver sees: dashboard, pillars, roof edge, mirror and the passenger seat. */
    fun interior(color: Int): Mesh = Mesh().apply {
        val trim = c(0xFF1A1C20)
        val leather = c(0xFF2B2E35)
        loft(listOf(s(0.5f, 0.72f, 0.96f, 0.92f, 0.9f), s(0.72f, 0.72f, 1f, 0.92f, 0.9f), s(0.92f, 0.72f, 0.88f, 0.9f)), trim, 5f)
        // Instrument hood and two dials in front of the driver, a screen in the middle
        loft(listOf(s(0.44f, 0.94f, 1.04f, 0.2f), s(0.6f, 0.94f, 1.07f, 0.23f)), leather, 3f, -0.42f)
        using(Material.LAMP) {
            for (dx in floatArrayOf(-0.5f, -0.34f)) tube(dx, 1f, 0.435f, dx, 1f, 0.425f, 0.06f, 0.06f, c(0xFF38C8FF), 12)
            box(-0.04f, 0.5f, 0.9f, 1f, 0.1f, 0.01f, c(0xFF1F6F5C))
        }
        for (side in -1..1 step 2) {
            tube(side * 0.93f, 0.92f, 0.82f, side * 0.68f, 1.6f, 0.16f, 0.026f, 0.022f, trim, 8)
            // Door tops and wing mirrors
            box(side * 0.95f, -0.2f, 0.55f, 0.94f, 0.06f, 0.8f, leather)
            tube(side * 0.95f, 0.95f, 0.62f, side * 1.08f, 1.02f, 0.66f, 0.025f, 0.025f, trim, 6)
            using(Material.PAINT) { ball(side * 1.13f, 1.04f, 0.66f, 0.11f, 0.07f, 0.06f, color) }
        }
        tube(-0.68f, 1.59f, 0.18f, 0.68f, 1.59f, 0.18f, 0.035f, 0.035f, trim, 8)
        box(0f, -0.3f, 1.62f, 1.65f, 0.72f, 0.45f, trim)
        tube(-0.02f, 1.58f, 0.3f, -0.02f, 1.53f, 0.42f, 0.012f, 0.012f, trim, 6)
        box(-0.02f, 0.455f, 1.47f, 1.55f, 0.11f, 0.012f, trim)
        using(Material.GLASS) { box(-0.02f, 0.44f, 1.48f, 1.54f, 0.095f, 0.006f, c(0xFF7D93A8)) }
        box(0f, 0.15f, 0.3f, 0.62f, 0.14f, 0.45f, leather)
        loft(listOf(s(-0.75f, 0.35f, 1.15f, 0.22f), s(-0.6f, 0.35f, 1.1f, 0.24f)), leather, 3f, 0.42f)
    }

    /** Wheel rim and spokes, centred on the origin and facing the driver along -z. */
    fun steeringWheel(): Mesh = Mesh().apply {
        val grip = c(0xFF141519)
        val r = 0.18f
        for (i in 0 until 18) {
            val a = i * 0.349066f
            val b = (i + 1) * 0.349066f
            tube(cos(a) * r, sin(a) * r, 0f, cos(b) * r, sin(b) * r, 0f, 0.022f, 0.022f, grip, 8, false)
        }
        for (a in floatArrayOf(0f, 3.14159f, -1.5708f)) tube(0f, 0f, 0f, cos(a) * r, sin(a) * r, 0f, 0.018f, 0.014f, grip, 6)
        ball(0f, 0f, 0f, 0.055f, 0.055f, 0.03f, c(0xFF8E98A3))
        // Hands on the wheel
        for (side in -1..1 step 2) ball(side * r * 0.95f, 0.045f, -0.01f, 0.035f, 0.05f, 0.035f, c(0xFFC08A5E))
    }

    /** A walker caught at one of four moments of a step. */
    fun person(variant: Int, frame: Int): Mesh = Mesh().apply {
        val shirt = intArrayOf(c(0xFFE53935), c(0xFF1E88E5), c(0xFF43A047), c(0xFFFB8C00), c(0xFF8E24AA), c(0xFF00897B))[variant % 6]
        val trousers = intArrayOf(c(0xFF2F3A4A), c(0xFF3949AB), c(0xFF5D4037))[variant % 3]
        val skin = SKIN[variant % 4]
        val hair = c(0xFF1E140E)
        val woman = variant % 3 == 2
        val swing = floatArrayOf(0.34f, 0f, -0.34f, 0f)[frame % 4]
        for (side in -1..1 step 2) {
            val x = side * 0.1f
            val step = swing * side
            val lift = if (step == 0f && frame % 4 == if (side > 0) 1 else 3) 0.09f else 0f
            tube(x, 0.9f, 0f, x, 0.48f + lift, step * 0.55f + lift, 0.095f, 0.07f, trousers, 8)
            tube(x, 0.48f + lift, step * 0.55f + lift, x, 0.07f + lift, step, 0.07f, 0.05f, trousers, 8)
            ball(x, 0.06f + lift, step + 0.05f, 0.065f, 0.055f, 0.13f, DARK, 8, 4)
            // Arms swing against the legs
            val arm = -step * 0.7f
            tube(side * 0.24f, 1.42f, 0f, side * 0.28f, 1.13f, arm * 0.5f, 0.065f, 0.05f, shirt, 7)
            tube(side * 0.28f, 1.13f, arm * 0.5f, side * 0.27f, 0.87f, arm + 0.06f, 0.045f, 0.035f, skin, 7)
            ball(side * 0.27f, 0.84f, arm + 0.07f, 0.038f, 0.05f, 0.038f, skin, 6, 4)
        }
        loft(listOf(Section(-0.11f, 0.86f, 1.42f, 0.16f, 0.2f), Section(0f, 0.84f, 1.5f, 0.18f, 0.24f), Section(0.11f, 0.88f, 1.42f, 0.15f, 0.19f)), shirt, 2.8f, 0f, 12)
        // A long kameez on some
        if (woman) tube(0f, 1f, 0f, 0f, 0.55f, 0f, 0.17f, 0.25f, shirt, 10, false)
        tube(0f, 1.46f, 0f, 0f, 1.56f, 0f, 0.055f, 0.055f, skin, 8)
        ball(0f, 1.67f, 0f, 0.12f, 0.145f, 0.125f, skin)
        ball(0f, 1.73f, -0.025f, 0.132f, 0.11f, 0.138f, hair)
        if (woman) ball(0f, 1.62f, -0.08f, 0.12f, 0.17f, 0.08f, if (variant % 2 == 0) hair else BRIGHT[variant % 4])
    }

    /** True when a camera at [distance] across and height [y] would be inside this vehicle. */
    fun swallows(type: VehicleType, distance: Float, y: Float) = distance < type.length / 2f + 2.8f && y < 4.2f

    /** A soft round patch of shade, strongest in the middle; its red channel is the strength. */
    fun shadow(): Mesh = Mesh().apply {
        for (i in 0 until 20) {
            val a = i * 0.314159f
            val b = (i + 1) * 0.314159f
            quad(0f, 0f, 0f, 0f, 0f, 0f, cos(b), 0f, sin(b), cos(a), 0f, sin(a), -1, 1f, 1f, 0f, 0f)
        }
    }
}
