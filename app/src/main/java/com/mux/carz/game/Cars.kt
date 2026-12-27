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
        car("vector", "VECTOR", BodyStyle.COUPE, 72, 17, 34, 12.0f, 1.20f, 0xFF1E88E5, 0xFFFFFFFF, 0, 1),
        car("kite", "KITE RS", BodyStyle.ROADSTER, 73, 19, 33, 12.6f, 1.20f, 0xFFE53935, 0xFFFFE082, 5, 2),
        car("brute", "BRUTE V8", BodyStyle.MUSCLE, 76, 18, 30, 10.4f, 1.24f, 0xFFFB8C00, 0xFF212121, 10, 3),
        car("mule", "MULE 4X4", BodyStyle.TRUCK, 74, 17, 40, 11.0f, 1.26f, 0xFF43A047, 0xFFF5F5F5, 15, 4),
        car("retro", "DELTA 85", BodyStyle.WEDGE, 77, 19, 33, 11.6f, 1.20f, 0xFF00ACC1, 0xFFFF7043, 20, 6),
        car("bolt", "BOLT", BodyStyle.COUPE, 78, 22, 32, 11.4f, 1.20f, 0xFF3949AB, 0xFFFFEB3B, 30, 7),
        car("ronin", "RONIN GT", BodyStyle.GRAND, 80, 19, 35, 12.2f, 1.22f, 0xFF8E24AA, 0xFFF8BBD0, 40, 9),
        car("warden", "WARDEN", BodyStyle.MUSCLE, 82, 20, 34, 11.0f, 1.25f, 0xFF263238, 0xFFEF5350, 50, 11),
        car("viper", "SABLE S", BodyStyle.SUPER, 83, 22, 36, 12.6f, 1.20f, 0xFFFDD835, 0xFF212121, 65, 13),
        car("atlas", "ATLAS HD", BodyStyle.TRUCK, 81, 20, 44, 11.4f, 1.30f, 0xFF8D6E63, 0xFFFFCC80, 80, 14),
        car("phantom", "PHANTOM", BodyStyle.GRAND, 86, 20, 34, 11.6f, 1.20f, 0xFFECEFF1, 0xFF1565C0, 100, 16),
        car("spectre", "SPECTRE X", BodyStyle.WEDGE, 87, 22, 37, 12.4f, 1.22f, 0xFF00897B, 0xFFB2FF59, 130, 18),
        car("fury", "FURY R", BodyStyle.SUPER, 89, 23, 38, 12.8f, 1.22f, 0xFFC62828, 0xFFFFFFFF, 160, 20),
        car("titan", "TITAN", BodyStyle.MUSCLE, 90, 22, 42, 11.8f, 1.30f, 0xFF546E7A, 0xFFFFC107, 200, 22),
        car("nova", "NOVA H1", BodyStyle.HYPER, 93, 25, 40, 13.0f, 1.22f, 0xFFF4511E, 0xFFFFFFFF, 250, 23),
        car("zenith", "ZENITH ZERO", BodyStyle.HYPER, 96, 26, 42, 13.4f, 1.24f, 0xFFD81B60, 0xFFFFD54F, 300, 25)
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
    /** Steering applied on the last step, -1..1; the painter leans the car with it. */
    var steer = 0f
    /** Metres above the road and vertical speed while jumping. */
    var air = 0f
    var lift = 0f
    val airborne: Boolean get() = air > 0f
    var finishTime: Float? = null
}

data class DriveInput(
    val steer: Float = 0f,
    val throttle: Boolean = false,
    val brake: Boolean = false,
    val nitro: Boolean = false
)
