package com.mux.carz.data

import android.content.Context
import com.mux.carz.core.ControlMode
import com.mux.carz.game.CarCatalog
import com.mux.carz.game.EnvironmentType
import com.mux.carz.game.Scene
import com.mux.carz.game.TimeOfDay
import com.mux.carz.game.Progress

data class Record(val bestScore: Int, val bestTime: Float?)

data class Settings(
    val music: Boolean,
    val effects: Boolean,
    val autoThrottle: Boolean,
    val controls: ControlMode,
    val tiltSensitivity: Float,
    val track: Int = 0,
    /** Lower frame rate and view distance in the 3D city. */
    val batterySaver: Boolean = false,
    /** Which 3D camera was last used. */
    val camera: Int = 0
)

/** Settings, progress and per-level records, kept in SharedPreferences. */
class GameStore(context: Context) {
    private val prefs = context.getSharedPreferences("carz", Context.MODE_PRIVATE)

    var settings: Settings
        get() = Settings(
            prefs.getBoolean("music", true),
            prefs.getBoolean("effects", true),
            prefs.getBoolean("autoThrottle", false),
            ControlMode.entries.firstOrNull { it.name == prefs.getString("controls", null) }
                ?: ControlMode.BUTTONS,
            prefs.getFloat("tilt", 1f),
            prefs.getInt("track", 0),
            prefs.getBoolean("batterySaver", false),
            prefs.getInt("camera", 0)
        )
        set(value) {
            prefs.edit()
                .putBoolean("music", value.music)
                .putBoolean("effects", value.effects)
                .putBoolean("autoThrottle", value.autoThrottle)
                .putString("controls", value.controls.name)
                .putFloat("tilt", value.tiltSensitivity)
                .putInt("track", value.track)
                .putBoolean("batterySaver", value.batterySaver)
                .putInt("camera", value.camera)
                .apply()
        }

    var scene: Scene
        get() = Scene(
            EnvironmentType.entries.firstOrNull { it.name == prefs.getString("environment", null) }
                ?: EnvironmentType.CITY,
            TimeOfDay.entries.firstOrNull { it.name == prefs.getString("time", null) } ?: TimeOfDay.DAY
        )
        set(value) = prefs.edit()
            .putString("environment", value.environment.name)
            .putString("time", value.time.name)
            .apply()

    var carId: String
        get() = prefs.getString("car", null) ?: CarCatalog.cars.first().id
        set(value) = prefs.edit().putString("car", value).apply()

    var progress: Progress
        get() = Progress(
            coins = prefs.getInt("coins", 0),
            drivingSeconds = prefs.getFloat("driving", 0f),
            owned = prefs.getStringSet("owned", null)?.toSet() ?: Progress().owned,
            unlockedLevel = prefs.getInt("unlocked", 1),
            stars = prefs.getString("stars", "").orEmpty().split(',').mapNotNull { entry ->
                val (level, count) = entry.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
                (level.toIntOrNull() ?: return@mapNotNull null) to (count.toIntOrNull() ?: return@mapNotNull null)
            }.toMap()
        )
        set(value) {
            prefs.edit()
                .putInt("coins", value.coins)
                .putFloat("driving", value.drivingSeconds)
                .putStringSet("owned", value.owned)
                .putInt("unlocked", value.unlockedLevel)
                .putString("stars", value.stars.entries.joinToString(",") { "${it.key}:${it.value}" })
                .apply()
        }

    fun record(level: Int): Record = Record(
        prefs.getInt("score_level$level", 0),
        prefs.getFloat("time_level$level", 0f).takeIf { it > 0f }
    )

    /** Saves any improvement and returns true for a new best score. */
    fun submit(level: Int, score: Int, time: Float): Boolean {
        val old = record(level)
        val edit = prefs.edit()
        val newBest = score > old.bestScore
        if (newBest) edit.putInt("score_level$level", score)
        if (old.bestTime == null || time < old.bestTime) edit.putFloat("time_level$level", time)
        edit.apply()
        return newBest
    }

    /** Clears best scores and times. Coins, cars and levels stay. */
    fun clearRecords() {
        val edit = prefs.edit()
        prefs.all.keys.filter { it.startsWith("score_") || it.startsWith("time_") }.forEach { edit.remove(it) }
        edit.apply()
    }
}
