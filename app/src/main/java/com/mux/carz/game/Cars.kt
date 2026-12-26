package com.mux.carz.game

enum class BodyStyle { COUPE, ROADSTER, MUSCLE, TRUCK, WEDGE, SUPER, GRAND, HYPER }

/** Static tuning and look of a car. Speeds are m/s, accelerations m/s². */
data class CarSpec(
    val id: String,
    val name: String,
    val style: BodyStyle,
    val topSpeed: Float,
    val acceleration: Float,
    val braking: Float,
    val handling: Float,
    val nitroBoost: Float,
    val color: Int,
    val accent: Int,
    val price: Int,
    val unlockLevel: Int
)

/** Original designs, so no manufacturer's name or shape is used. */
object CarCatalog {
    private fun car(
        id: String, name: String, style: BodyStyle, top: Int, accel: Int, brake: Int, grip: Float,
        nitro: Float, color: Long, accent: Long, price: Int, level: Int
    ) = CarSpec(
        id, name, style, top.toFloat(), accel.toFloat(), brake.toFloat(), grip, nitro,
        color.toInt(), accent.toInt(), price, level
    )

    val cars = listOf(
        car("vector", "VECTOR", BodyStyle.COUPE, 72, 17, 34, 12.0f, 1.20f, 0xFF12506E, 0xFF19E3FF, 0, 1),
        car("kite", "KITE RS", BodyStyle.ROADSTER, 73, 19, 33, 12.6f, 1.20f, 0xFF7A1F2B, 0xFFFF5252, 5, 2),
        car("brute", "BRUTE V8", BodyStyle.MUSCLE, 76, 18, 30, 10.4f, 1.24f, 0xFF3A3F47, 0xFFFFB000, 10, 3),
        car("mule", "MULE 4X4", BodyStyle.TRUCK, 74, 17, 40, 11.0f, 1.26f, 0xFF4A4A32, 0xFFFFB000, 15, 4),
        car("retro", "DELTA 85", BodyStyle.WEDGE, 77, 19, 33, 11.6f, 1.20f, 0xFF5B6670, 0xFFFF3344, 20, 6),
        car("bolt", "BOLT", BodyStyle.COUPE, 78, 22, 32, 11.4f, 1.20f, 0xFF0F3F9E, 0xFF2F7BFF, 30, 7),
        car("ronin", "RONIN GT", BodyStyle.GRAND, 80, 19, 35, 12.2f, 1.22f, 0xFF15151C, 0xFFFF3D8B, 40, 9),
        car("warden", "WARDEN", BodyStyle.MUSCLE, 82, 20, 34, 11.0f, 1.25f, 0xFF101820, 0xFFFF5252, 50, 11),
        car("viper", "SABLE S", BodyStyle.SUPER, 83, 22, 36, 12.6f, 1.20f, 0xFF6E5A00, 0xFFFFD54A, 65, 13),
        car("atlas", "ATLAS HD", BodyStyle.TRUCK, 81, 20, 44, 11.4f, 1.30f, 0xFF5A2E12, 0xFFFF8A33, 80, 14),
        car("phantom", "PHANTOM", BodyStyle.GRAND, 86, 20, 34, 11.6f, 1.20f, 0xFFB8C6D0, 0xFFD6F8FF, 100, 16),
        car("spectre", "SPECTRE X", BodyStyle.WEDGE, 87, 22, 37, 12.4f, 1.22f, 0xFF0B2E2E, 0xFF38FFC0, 130, 18),
        car("fury", "FURY R", BodyStyle.SUPER, 89, 23, 38, 12.8f, 1.22f, 0xFF8C0F14, 0xFFFF2D2D, 160, 20),
        car("titan", "TITAN", BodyStyle.MUSCLE, 90, 22, 42, 11.8f, 1.30f, 0xFF2B2B2B, 0xFFFFB000, 200, 22),
        car("nova", "NOVA H1", BodyStyle.HYPER, 93, 25, 40, 13.0f, 1.22f, 0xFF101A3A, 0xFF19E3FF, 250, 23),
        car("zenith", "ZENITH ZERO", BodyStyle.HYPER, 96, 26, 42, 13.4f, 1.24f, 0xFF050505, 0xFFFF2D55, 300, 25)
    )

    fun byId(id: String): CarSpec = cars.firstOrNull { it.id == id } ?: cars.first()
}

/** Mutable state of one car in a race. */
class Car(val spec: CarSpec, val isPlayer: Boolean) {
    /** Metres travelled since the start line; keeps growing across laps. */
    var distance = 0f

    /** Metres from the road centre, positive is right. */
    var x = 0f
    var speed = 0f
    var nitro = 1f
    var boosting = false
    var finishTime: Float? = null
}

data class DriveInput(
    val steer: Float = 0f,
    val throttle: Boolean = false,
    val brake: Boolean = false,
    val nitro: Boolean = false
)
