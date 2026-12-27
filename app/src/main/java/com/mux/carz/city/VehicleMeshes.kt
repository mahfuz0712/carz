package com.mux.carz.city

/** Low-polygon models facing +z, standing on the ground at the origin. */
object VehicleMeshes {
    private val GLASS = c(0xFF2E4A63)
    private val TYRE = c(0xFF15171B)
    private val BUS_PAINT = intArrayOf(c(0xFFD7382F), c(0xFF2F6FC2), c(0xFF2C9455), c(0xFFE0A020))
    private val PAINT = intArrayOf(c(0xFFEDEDED), c(0xFF8E98A3), c(0xFF23262D), c(0xFF9C2B2B))
    private val BRIGHT = intArrayOf(c(0xFFE53935), c(0xFF1E88E5), c(0xFFFDD835), c(0xFF8E24AA))

    private fun c(v: Long) = v.toInt()

    private fun Mesh.part(x: Float, y0: Float, y1: Float, z: Float, halfX: Float, halfZ: Float, color: Int) =
        box(x, z, y0, y1, halfX, halfZ, color)

    private fun Mesh.wheels(halfTrack: Float, radius: Float, vararg at: Float) {
        for (z in at) for (s in -1..1 step 2) part(s * halfTrack, 0f, radius * 2f, z, 0.14f, radius, TYRE)
    }

    fun build(type: VehicleType, variant: Int): Mesh = Mesh().apply {
        val paint = PAINT[variant % 4]
        val bright = BRIGHT[variant % 4]
        when (type) {
            VehicleType.BUS -> {
                val body = BUS_PAINT[variant % 4]
                part(0f, 0.5f, 1.5f, 0f, 1.3f, 5f, body)
                part(0f, 1.5f, 2.4f, 0f, 1.24f, 4.9f, GLASS)
                for (i in -4..4) part(0f, 1.5f, 2.4f, i * 1.15f, 1.27f, 0.09f, body)
                part(0f, 2.4f, 3.1f, 0f, 1.3f, 5f, c(0xFFF1EBD8))
                part(0f, 0.95f, 1.15f, 0f, 1.32f, 4.6f, c(0xFFF5F5F5))
                part(0f, 3.1f, 3.3f, -1f, 1f, 2.6f, c(0xFF777777))
                wheels(1.25f, 0.5f, -3.4f, 3.4f)
            }
            VehicleType.CNG -> {
                val green = c(0xFF1E8A4C)
                part(0f, 0.3f, 0.95f, -0.2f, 0.7f, 1.1f, green)
                part(0f, 0.95f, 1.65f, -0.35f, 0.66f, 0.95f, c(0xFF2F3B33))
                // The cage of bars over the passenger doors
                for (i in -3..3) part(0f, 0.95f, 1.65f, -0.35f + i * 0.24f, 0.68f, 0.025f, green)
                part(0f, 1.65f, 1.85f, -0.3f, 0.72f, 1.05f, c(0xFFE8D44D))
                part(0f, 0.3f, 1.1f, 1.05f, 0.42f, 0.3f, green)
                part(0f, 1.1f, 1.65f, 0.95f, 0.55f, 0.04f, GLASS)
                wheels(0.62f, 0.27f, -0.85f)
                part(0f, 0f, 0.54f, 1.2f, 0.1f, 0.27f, TYRE)
            }
            VehicleType.RICKSHAW -> {
                wheels(0.55f, 0.36f, -0.7f)
                part(0f, 0f, 0.72f, 0.95f, 0.05f, 0.36f, TYRE)
                part(0f, 0.6f, 0.82f, -0.6f, 0.52f, 0.45f, bright)
                part(0f, 0.82f, 1.3f, -1f, 0.52f, 0.07f, bright)
                // Folding hood, painted as brightly as they come
                part(0f, 1.75f, 1.95f, -0.75f, 0.56f, 0.45f, BRIGHT[(variant + 1) % 4])
                for (s in -1..1 step 2) part(s * 0.5f, 0.82f, 1.75f, -1.05f, 0.03f, 0.03f, TYRE)
                part(0f, 0.55f, 0.65f, 0.35f, 0.05f, 0.65f, c(0xFF37474F))
                // Puller
                part(0f, 0.75f, 1.0f, 0.35f, 0.14f, 0.14f, c(0xFF37474F))
                part(0f, 1.0f, 1.55f, 0.4f, 0.22f, 0.16f, BRIGHT[(variant + 2) % 4])
                part(0f, 1.55f, 1.85f, 0.45f, 0.14f, 0.14f, c(0xFFB97F52))
            }
            VehicleType.MOTORBIKE -> {
                part(0f, 0f, 0.6f, -0.65f, 0.08f, 0.3f, TYRE)
                part(0f, 0f, 0.6f, 0.65f, 0.08f, 0.3f, TYRE)
                part(0f, 0.45f, 0.85f, 0f, 0.18f, 0.6f, bright)
                part(0f, 0.85f, 1.45f, -0.15f, 0.25f, 0.17f, c(0xFF37474F))
                part(0f, 1.45f, 1.78f, -0.1f, 0.17f, 0.17f, paint)
            }
            VehicleType.CAR, VehicleType.SUV -> {
                val tall = if (type == VehicleType.SUV) 0.3f else 0f
                val l = type.length / 2f
                val w = type.width / 2f
                part(0f, 0.35f, 0.95f + tall / 2f, 0f, w, l, paint)
                part(0f, 0.95f + tall / 2f, 1.45f + tall, -0.2f, w - 0.1f, l * 0.55f, GLASS)
                part(0f, 1.45f + tall, 1.55f + tall, -0.25f, w - 0.14f, l * 0.48f, paint)
                part(0f, 0.6f, 0.8f, -l, w * 0.8f, 0.03f, c(0xFFD32F2F))
                wheels(w - 0.05f, 0.34f, -l * 0.62f, l * 0.62f)
            }
            VehicleType.PICKUP -> {
                part(0f, 0.55f, 1.9f, 1.3f, 1f, 1f, paint)
                part(0f, 1.35f, 1.75f, 1.35f, 1.02f, 0.9f, GLASS)
                part(0f, 0.55f, 0.85f, -1f, 1f, 1.35f, paint)
                for (s in -1..1 step 2) part(s * 0.95f, 0.85f, 1.3f, -1f, 0.05f, 1.35f, paint)
                part(0f, 0.85f, 1.45f, -1f, 0.75f, 1f, c(0xFFC7A46B))
                wheels(0.95f, 0.4f, -1.5f, 1.6f)
            }
            VehicleType.TRUCK, VehicleType.COVERED_VAN -> {
                val l = type.length / 2f
                part(0f, 0.6f, 2.7f, l - 1.1f, 1.22f, 1.1f, if (type == VehicleType.TRUCK) c(0xFFE0A020) else c(0xFF2F6FC2))
                part(0f, 1.8f, 2.4f, l - 1f, 1.24f, 0.95f, GLASS)
                part(0f, 0.6f, 0.9f, -0.9f, 1.1f, l - 1f, c(0xFF37474F))
                if (type == VehicleType.TRUCK) {
                    // Open body with painted sides and a heap of goods
                    for (s in -1..1 step 2) {
                        part(s * 1.18f, 0.9f, 2.1f, -1.15f, 0.07f, l - 1.25f, bright)
                        part(s * 1.2f, 1.35f, 1.6f, -1.15f, 0.07f, l - 1.35f, BRIGHT[(variant + 2) % 4])
                    }
                    part(0f, 0.9f, 2.4f, -1.3f, 0.95f, l - 1.8f, c(0xFFB08D57))
                } else {
                    part(0f, 0.9f, 3.2f, -1.1f, 1.2f, l - 1.2f, paint)
                    part(0f, 1.8f, 2.2f, -1.1f, 1.22f, l - 1.6f, bright)
                }
                wheels(1.15f, 0.5f, -l + 1.2f, l - 1.2f)
            }
            VehicleType.AMBULANCE -> {
                part(0f, 0.45f, 2.2f, -0.4f, 1f, 2f, c(0xFFF5F5F5))
                part(0f, 0.45f, 1.5f, 2f, 1f, 0.5f, c(0xFFF5F5F5))
                part(0f, 1.5f, 2.0f, 1.62f, 0.9f, 0.05f, GLASS)
                part(0f, 1.1f, 1.35f, -0.4f, 1.02f, 1.9f, c(0xFFD32F2F))
                part(-0.45f, 2.2f, 2.45f, 0.6f, 0.3f, 0.15f, c(0xFFE53935))
                part(0.45f, 2.2f, 2.45f, 0.6f, 0.3f, 0.15f, c(0xFF1E88E5))
                wheels(0.95f, 0.38f, -1.6f, 1.6f)
            }
        }
    }

    /** The player's sports car in its own colours. */
    fun player(color: Int, accent: Int): Mesh = Mesh().apply {
        part(0f, 0.3f, 0.8f, 0f, 1f, 2.1f, color)
        part(0f, 0.8f, 0.88f, 1.45f, 0.82f, 0.6f, color)
        part(0f, 0.8f, 1.25f, -0.35f, 0.78f, 0.9f, GLASS)
        part(0f, 1.25f, 1.34f, -0.45f, 0.74f, 0.7f, color)
        for (s in -1..1 step 2) {
            part(s * 0.16f, 0.88f, 0.9f, 1.45f, 0.07f, 0.6f, accent)
            part(s * 0.16f, 1.34f, 1.36f, -0.45f, 0.07f, 0.7f, accent)
            part(s * 0.7f, 0.8f, 1.1f, -1.85f, 0.05f, 0.1f, TYRE)
            part(s * 0.62f, 0.5f, 0.68f, -2.1f, 0.24f, 0.04f, c(0xFFFF3B30))
        }
        part(0f, 1.1f, 1.18f, -1.9f, 1f, 0.25f, accent)
        wheels(0.98f, 0.38f, -1.35f, 1.35f)
    }

    fun person(variant: Int): Mesh = Mesh().apply {
        for (s in -1..1 step 2) part(s * 0.11f, 0f, 0.8f, 0f, 0.08f, 0.09f, c(0xFF37474F))
        part(0f, 0.8f, 1.45f, 0f, 0.24f, 0.14f, BRIGHT[variant % 4])
        part(0f, 1.45f, 1.75f, 0f, 0.14f, 0.14f, c(0xFFC08A5E))
        part(0f, 1.72f, 1.82f, -0.02f, 0.15f, 0.15f, c(0xFF211711))
    }
}
