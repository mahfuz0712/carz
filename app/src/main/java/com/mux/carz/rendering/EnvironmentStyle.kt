package com.mux.carz.rendering

import com.mux.carz.game.EnvironmentType
import com.mux.carz.game.Scene
import com.mux.carz.game.TimeOfDay

/** The sky belongs to the time of day, whatever the place. */
class SkyStyle(val top: Int, val middle: Int, val horizon: Int)

/** Road and ground materials of a place, written in their daylight colours. */
class RoadStyle(
    val asphaltA: Int,
    val asphaltB: Int,
    val edgeLine: Int,
    val laneLine: Int,
    /** Painted kerbs in the city, a dirt shoulder in the village. */
    val kerbA: Int,
    val kerbB: Int,
    val pavementA: Int,
    val pavementB: Int,
    val groundA: Int,
    val groundB: Int
)

/** Darkens daylight colours at night and fades distant things into the air. */
class Lighting(val night: Boolean, private val red: Int, private val green: Int, private val blue: Int, val haze: Int) {
    fun apply(color: Int, distance: Float = 0f): Int {
        val r = (color shr 16 and 255) * red shr 8
        val g = (color shr 8 and 255) * green shr 8
        val b = (color and 255) * blue shr 8
        val lit = (color and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b
        return if (distance <= 0f) lit else mix(lit, haze, distance)
    }
}

class EnvironmentStyle(val scene: Scene, val sky: SkyStyle, val road: RoadStyle, val light: Lighting) {
    val night: Boolean get() = light.night

    companion object {
        private fun c(v: Long) = v.toInt()

        private val daySky = SkyStyle(c(0xFF1E88E5), c(0xFF64B5F6), c(0xFFD6F0FF))
        private val nightSky = SkyStyle(c(0xFF050A26), c(0xFF10205A), c(0xFF33427E))

        private val cityRoad = RoadStyle(
            asphaltA = c(0xFF5C616B), asphaltB = c(0xFF565B65),
            edgeLine = c(0xFFFFCA28), laneLine = c(0xFFFFFFFF),
            kerbA = c(0xFFE53935), kerbB = c(0xFFF5F5F5),
            pavementA = c(0xFFCFC8BC), pavementB = c(0xFFC2BAAD),
            groundA = c(0xFFAFA89C), groundB = c(0xFFA69F93)
        )
        private val villageRoad = RoadStyle(
            asphaltA = c(0xFF6B6862), asphaltB = c(0xFF65625C),
            edgeLine = c(0xFFF5F5F5), laneLine = c(0xFFFFE082),
            kerbA = c(0xFFB98A55), kerbB = c(0xFFAD7F4C),
            pavementA = c(0xFF8BC34A), pavementB = c(0xFF7CB342),
            groundA = c(0xFF6FBF3F), groundB = c(0xFF62B035)
        )

        private val day = Lighting(false, 256, 256, 256, c(0xFFCBE8FF))
        private val night = Lighting(true, 84, 98, 150, c(0xFF27336A))

        private val styles = Array(EnvironmentType.entries.size * TimeOfDay.entries.size) { i ->
            val scene = Scene(
                EnvironmentType.entries[i / TimeOfDay.entries.size],
                TimeOfDay.entries[i % TimeOfDay.entries.size]
            )
            val road = when (scene.environment) {
                EnvironmentType.CITY -> cityRoad
                EnvironmentType.VILLAGE -> villageRoad
            }
            when (scene.time) {
                TimeOfDay.DAY -> EnvironmentStyle(scene, daySky, road, day)
                TimeOfDay.NIGHT -> EnvironmentStyle(scene, nightSky, road, night)
            }
        }

        fun of(scene: Scene): EnvironmentStyle =
            styles[scene.environment.ordinal * TimeOfDay.entries.size + scene.time.ordinal]
    }
}
