package com.mux.carz.game

/** Static tuning of a car. Speeds are m/s, accelerations m/s². */
data class CarSpec(
    val id: String,
    val name: String,
    val topSpeed: Float,
    val acceleration: Float,
    val braking: Float,
    val handling: Float,
    val nitroBoost: Float,
    val color: Int
)

object CarCatalog {
    val cars = listOf(
        CarSpec("vector", "VECTOR", 72f, 17f, 34f, 12.5f, 1.20f, 0xFF19E3FF.toInt()),
        CarSpec("bolt", "BOLT", 76f, 21f, 30f, 10.5f, 1.20f, 0xFF2F7BFF.toInt()),
        CarSpec("phantom", "PHANTOM", 84f, 15f, 30f, 10f, 1.18f, 0xFFD6F8FF.toInt()),
        CarSpec("titan", "TITAN", 78f, 16f, 38f, 11f, 1.28f, 0xFFFFB000.toInt())
    )

    fun byId(id: String): CarSpec = cars.firstOrNull { it.id == id } ?: cars.first()
}

/** Mutable state of one car in a race. */
class Car(val spec: CarSpec, val isPlayer: Boolean, val color: Int = spec.color) {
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
